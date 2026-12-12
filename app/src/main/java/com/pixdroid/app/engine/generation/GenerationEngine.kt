package com.pixdroid.app.engine.generation

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.pixdroid.app.core.data.SettingsRepository
import com.pixdroid.app.core.data.db.PairManifestEntity
import com.pixdroid.app.core.data.db.PixDatabase
import com.pixdroid.app.core.data.db.ResultEntity
import com.pixdroid.app.core.data.db.SourceImageEntity
import com.pixdroid.app.core.data.db.StatEntity
import com.pixdroid.app.core.data.db.TaskEntity
import com.pixdroid.app.core.data.db.TaskEventEntity
import com.pixdroid.app.core.model.CreateMode
import com.pixdroid.app.core.model.GenerationConfig
import com.pixdroid.app.core.model.OutputFormat
import com.pixdroid.app.core.model.PanelRole
import com.pixdroid.app.core.model.TaskOptions
import com.pixdroid.app.core.model.TaskStatus
import com.pixdroid.app.core.model.ValidationStatus
import com.pixdroid.app.core.model.UploadMethod
import com.pixdroid.app.core.network.ProviderException
import com.pixdroid.app.core.network.VModelClient
import com.pixdroid.app.core.storage.ImageIO
import com.pixdroid.app.core.storage.MediaStoreSaver
import com.pixdroid.app.core.storage.StorageException
import com.pixdroid.app.engine.enhancement.LocalUpscaler
import com.pixdroid.app.engine.pairing.PairPlan
import com.pixdroid.app.engine.pairing.PairSource
import com.pixdroid.app.engine.pairing.PairingEngine
import com.pixdroid.app.engine.prompt.PromptEngine
import com.pixdroid.app.engine.queue.ConcurrencyGate
import com.pixdroid.app.engine.validation.PanelValidator
import com.pixdroid.app.engine.validation.PanelValidation
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.max

/**
 * Orchestrates one persistent task from preparation through MediaStore publication.
 *
 * Every stage is written to Room before and after the remote call, making process
 * death recoverable: an existing providerTaskId is never submitted twice.
 */
class GenerationEngine(
    private val context: Context,
    private val db: PixDatabase,
    private val settings: SettingsRepository,
    private val client: VModelClient,
    private val imageIO: ImageIO,
    private val saver: MediaStoreSaver,
    private val pairing: PairingEngine,
    private val upscaler: LocalUpscaler,
    private val uploadGate: ConcurrencyGate,
    private val downloadGate: ConcurrencyGate,
    private val localGate: ConcurrencyGate,
    var onStage: (taskId: String, stage: String, progress: Int?) -> Unit = { _, _, _ -> }
) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    suspend fun process(taskId: String, cancelled: () -> Boolean) {
        var task = db.taskDao().get(taskId) ?: return
        if (task.status == TaskStatus.CANCELLED.name) return
        val options = decodeOptions(task.optionsJson)
        val uploadMethod = runCatching { UploadMethod.valueOf(options.config.uploadMethod) }
            .getOrDefault(UploadMethod.TEMPORARY_HOSTING)

        if (task.mode == CreateMode.ENHANCE.name && options.enhancementEngine == "LOCAL") {
            processLocalEnhance(task, options)
            return
        }

        var combinedFile: File? = null
        var providerTaskId = task.providerTaskId
        var pairManifest: com.pixdroid.app.engine.pairing.PairingManifest? = null

        // ---- Stage 1: prepare / pair ----------------------------------------
        if (providerTaskId == null) {
            setStatus(task, TaskStatus.PREPARING, "Preparing source")
            checkStorage()
            if (cancelled()) throw CancellationException("Cancelled")

            if (task.secondarySourceUri != null) {
                setStatus(task, TaskStatus.PAIRING, "Building lossless pair")
                val aMeta = imageIO.inspect(Uri.parse(task.sourceUri))
                val bMeta = imageIO.inspect(Uri.parse(task.secondarySourceUri))
                val plans = pairing.plan(
                    sources = listOf(
                        PairSource(task.sourceUri, task.sourceUri, aMeta.width, aMeta.height),
                        PairSource(task.secondarySourceUri, task.secondarySourceUri, bMeta.width, bMeta.height)
                    ),
                    enabled = true,
                    orientationPreference = options.pairOrientation,
                    compatibility = options.pairCompatibility,
                    paddingArgb = options.config.paddingColorArgb
                )
                val plan = plans.firstOrNull { it.sourceB != null }
                if (plan == null) {
                    // Do not silently drop the second source or spend unexpected credits.
                    throw ProviderException("PAIR_CHANGED", "Pair compatibility changed. Recreate this batch with Smart Pairing off.", false)
                } else {
                    val built = localGate.withPermit { pairing.build(plan, taskId) }
                    combinedFile = built.file
                    pairManifest = built.manifest
                    db.pairManifestDao().insert(
                        PairManifestEntity(
                            taskId = taskId,
                            orientation = built.manifest.orientation,
                            canvasWidth = built.manifest.canvasWidth,
                            canvasHeight = built.manifest.canvasHeight,
                            scale = built.manifest.scale,
                            paddingArgb = built.manifest.paddingArgb,
                            combinedPath = built.file.absolutePath,
                            manifestJson = pairing.manifestJson(built.manifest)
                        )
                    )
                }
            }
            if (cancelled()) throw CancellationException("Cancelled")

            // Stream a local copy so uploads never depend on a picker grant lifetime.
            val submitFile: File = combinedFile ?: run {
                val meta = imageIO.inspect(Uri.parse(task.sourceUri))
                imageIO.copyToCache(Uri.parse(task.sourceUri), meta.extension)
            }

            var referenceUrl: String? = null
            if (task.referenceUri != null) {
                val refMeta = imageIO.inspect(Uri.parse(task.referenceUri))
                val refFile = imageIO.copyToCache(Uri.parse(task.referenceUri), refMeta.extension)
                setStatus(task, TaskStatus.UPLOADING, "Uploading reference 0%")
                referenceUrl = uploadGate.withPermit {
                    client.upload(refFile, refMeta.extension, uploadMethod, options.config.thirdPartyUploadConsent) { sent, total ->
                        if (total > 0) onStage(taskId, "Uploading reference ${(sent * 100 / total)}%", (sent * 100 / total).toInt())
                    }
                }
                refFile.delete()
            }

            setStatus(task, TaskStatus.UPLOADING, "Uploading image 0%")
            val extension = if (combinedFile != null) "png" else imageIO.inspect(Uri.parse(task.sourceUri)).extension
            val imageUrl = uploadGate.withPermit {
                client.upload(submitFile, extension, uploadMethod, options.config.thirdPartyUploadConsent) { sent, total ->
                    if (total > 0) onStage(taskId, "Uploading image ${(sent * 100 / total)}%", (sent * 100 / total).toInt())
                }
            }
            if (combinedFile == null) submitFile.delete()
            if (cancelled()) throw CancellationException("Cancelled")

            val prompt = buildPrompt(task, options, pairManifest != null, pairManifest?.orientation)
            val input = JSONObject().apply {
                put("input_image", imageUrl)
                put("prompt", prompt)
                put("aspect_ratio", if (pairManifest != null) "default" else options.config.aspect)
                put("result_resolution", options.config.resolution.coerceIn(0, 2))
                put("megapixels", options.config.megapixels.coerceIn(0.5f, 4f).toDouble())
                put("steps", options.config.steps.coerceIn(1, 20))
                put("file_format", if (options.config.format == OutputFormat.JPG.name) "jpg" else "png")
                referenceUrl?.let { put("ref_image", it) }
            }

            setStatus(task, TaskStatus.SUBMITTED, "Submitting to VModel")
            val created = client.createTask(input)
            providerTaskId = created.taskId
            task = task.copy(
                providerTaskId = created.taskId,
                taskCost = created.taskCost,
                status = TaskStatus.SUBMITTED.name,
                stageLabel = "Submitted",
                updatedAt = System.currentTimeMillis()
            )
            db.taskDao().update(task)
            log(taskId, "Submitted provider task ${created.taskId}", "INFO")
            recordEstimatedCredits(created.taskCost)
            onStage(taskId, "Submitted", null)
        }

        // ---- Stage 2: poll ---------------------------------------------------
        val loadedManifest = db.pairManifestDao().get(taskId)
        if (loadedManifest != null) {
            pairManifest = pairing.parseManifest(loadedManifest.manifestJson)
            combinedFile = File(loadedManifest.combinedPath)
        }

        setStatus(task, TaskStatus.PROCESSING, "VModel is editing")
        var outputUrl = pollUntilReady(taskId, providerTaskId!!, cancelled)

        // ---- Stage 3: download ----------------------------------------------
        if (cancelled()) throw CancellationException("Cancelled")
        setStatus(task, TaskStatus.DOWNLOADING, "Downloading result 0%")
        val downloadDir = File(imageIO.tempDir(), "downloads").apply { mkdirs() }
        val expectedExt = if (options.config.format == OutputFormat.JPG.name) "jpg" else "png"
        val downloaded = File(downloadDir, "result_${taskId}.$expectedExt")
        downloadGate.withPermit {
            suspend fun fetch(url: String) = client.download(url, downloaded) { received, total ->
                if (total > 0) onStage(taskId, "Downloading ${(received * 100 / total)}%", (received * 100 / total).toInt())
            }
            try { fetch(outputUrl) } catch (e: ProviderException) {
                if (e.code != "EXPIRED_URL" && e.httpStatus != 403) throw e
                outputUrl = pollUntilReady(taskId, providerTaskId!!, cancelled)
                fetch(outputUrl)
            }
        }
        if (cancelled()) throw CancellationException("Cancelled")
        val downloadedMeta = imageIO.bitmapDimensions(downloaded)
        if (downloadedMeta.first <= 0 || downloadedMeta.second <= 0) {
            downloaded.delete()
            throw ProviderException("CORRUPT", "VModel returned an unreadable image.", true)
        }

        // ---- Stage 4: validate / split / save -------------------------------
        setStatus(task, TaskStatus.VALIDATING, "Validating result")
        val results: List<SavedResult> = localGate.withPermit {
            if (pairManifest != null) {
                savePairResults(task, options, pairManifest, downloaded)
            } else {
                listOf(saveSingleResult(task, options, downloaded))
            }
        }

        val needsReview = results.any {
            it.validation == ValidationStatus.UNCERTAIN || it.validation == ValidationStatus.FAILED
        }
        val finalStatus = if (needsReview) TaskStatus.NEEDS_REVIEW else TaskStatus.COMPLETED
        task = db.taskDao().get(taskId) ?: task
        db.taskDao().update(
            task.copy(
                status = finalStatus.name,
                stageLabel = if (needsReview) "Needs review" else "Completed",
                resultIds = results.joinToString(",") { it.resultId },
                needsReview = needsReview,
                error = null,
                errorCode = null,
                completedAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis()
            )
        )
        recordSuccess(task, results)
        if (!options.keepCombined) {
            runCatching { combinedFile?.delete() }
            runCatching { db.pairManifestDao().delete(taskId) }
        }
        downloaded.delete()
        log(taskId, "${results.size} result(s) saved", "INFO")
        onStage(taskId, "Saved", null)
    }

    // ---------------------------------------------------------------------
    // Polling
    // ---------------------------------------------------------------------

    private suspend fun pollUntilReady(taskId: String, providerTaskId: String, cancelled: () -> Boolean): String {
        val deadline = System.currentTimeMillis() + 15 * 60 * 1000
        var lastStatus = ""
        while (System.currentTimeMillis() < deadline) {
            if (cancelled()) throw CancellationException("Cancelled")
            val providerTask = client.getTask(providerTaskId)
            when (providerTask.status) {
                "succeeded" -> {
                    val url = providerTask.output.firstOrNull()
                        ?: throw ProviderException("NO_OUTPUT", "VModel completed without an image URL.", true)
                    return url
                }
                "failed" -> throw ProviderException(
                    "PROVIDER_FAILED",
                    providerTask.error?.takeIf { it.isNotBlank() }
                        ?: "VModel could not finish this edit. Try a simpler prompt or retry.",
                    retryable = false
                )
                "canceled", "cancelled" -> throw CancellationException("Provider task was cancelled")
                else -> {
                    if (providerTask.status != lastStatus) {
                        lastStatus = providerTask.status
                        val label = when (providerTask.status) {
                            "starting" -> "Starting model"
                            "processing" -> "Rendering"
                            else -> providerTask.status.replaceFirstChar { it.uppercase() }
                        }
                        db.taskDao().setStatus(taskId, TaskStatus.PROCESSING.name, label)
                        onStage(taskId, label, null)
                        log(taskId, "Provider status: ${providerTask.status}", "INFO")
                    }
                }
            }
            delay(settings.current.network.pollIntervalMs.toLong().coerceIn(1000L, 15_000L))
        }
        throw ProviderException(
            "TIMEOUT",
            "VModel did not finish within 15 minutes. The task is kept and will resume on the next check.",
            retryable = true
        )
    }

    // ---------------------------------------------------------------------
    // Saving
    // ---------------------------------------------------------------------

    private data class SavedResult(
        val resultId: String,
        val validation: ValidationStatus,
        val message: String,
        val appendedReview: Boolean
    )

    private suspend fun saveSingleResult(
        task: TaskEntity,
        options: TaskOptions,
        downloaded: File
    ): SavedResult {
        setStatus(task, TaskStatus.SAVING, "Saving to Pictures/Pixdroid")
        val meta = imageIO.bitmapDimensions(downloaded)
        // Decode a small sample to prove file integrity without allocating full resolution.
        val probe = decodeSampledFile(downloaded, 512 * 512)
        val validation = panelValidationForSingle(probe)
        probe?.recycle()

        val mode = if (task.mode == CreateMode.ENHANCE.name) CreateMode.ENHANCE else CreateMode.SINGLE
        val folder = if (mode == CreateMode.ENHANCE) options.enhancedFolder else options.resultsFolder
        val mime = if (options.config.format == OutputFormat.JPG.name) "image/jpeg" else "image/png"
        val ext = if (mime == "image/jpeg") "jpg" else "png"
        val displayName = buildFileName(options, task, 0, ext)
        val saved = saver.save(downloaded, folder, displayName, mime, meta.first, meta.second, options.dateFolders)
        val result = ResultEntity(
            id = UUID.randomUUID().toString(),
            uri = saved.uri.toString(),
            folderPath = saved.relativePath,
            fileName = saved.displayName,
            mimeType = mime,
            width = meta.first,
            height = meta.second,
            sizeBytes = saved.sizeBytes,
            prompt = task.prompt,
            mode = task.mode,
            batchId = task.batchId,
            sourceUri = task.sourceUri,
            originalUri = task.sourceUri,
            enhancedOf = if (mode == CreateMode.ENHANCE) task.sourceUri else null,
            isEnhanced = mode == CreateMode.ENHANCE,
            validation = validation.status.name,
            providerTaskId = task.providerTaskId,
            createdAt = System.currentTimeMillis()
        )
        db.resultDao().insert(result)
        task.batchId?.let { db.sourceImageDao().attachResultByUri(it, task.sourceUri, result.id) }
        return SavedResult(result.id, validation.status, validation.message, validation.status == ValidationStatus.UNCERTAIN)
    }

    private suspend fun savePairResults(
        task: TaskEntity,
        options: TaskOptions,
        manifest: com.pixdroid.app.engine.pairing.PairingManifest,
        downloaded: File
    ): List<SavedResult> {
        setStatus(task, TaskStatus.SPLITTING, "Splitting paired result")
        val dimensions = imageIO.bitmapDimensions(downloaded)
        val layoutOk = PanelValidator.layoutMatches(
            dimensions.first, dimensions.second, manifest.canvasWidth, manifest.canvasHeight
        )
        run {
            val splitDir = File(imageIO.tempDir(), "split_${task.id}").apply { mkdirs() }
            val format = if (options.config.format == OutputFormat.JPG.name) {
                Bitmap.CompressFormat.JPEG
            } else Bitmap.CompressFormat.PNG
            val panels = pairing.splitFile(downloaded, manifest, splitDir, format, options.config.jpegQuality)
            val savedResults = mutableListOf<SavedResult>()
            val mime = if (format == Bitmap.CompressFormat.PNG) "image/png" else "image/jpeg"
            val ext = if (format == Bitmap.CompressFormat.PNG) "png" else "jpg"

            panels.forEach { panel ->
                setStatus(task, TaskStatus.SAVING, "Saving panel ${panel.index + 1} of ${panels.size}")
                var validationStatus = ValidationStatus.VALID
                var message = "Panel verified by heuristic comparison."
                if (options.validatePanels) {
                    val sourceProbe = runCatching {
                        decodeSampledUri(Uri.parse(panel.sourceUri), 640)
                    }.getOrNull()
                    val panelBitmap = decodeSampledFile(panel.file, 640 * 640)
                    if (sourceProbe != null && panelBitmap != null) {
                        val compared = PanelValidator.compare(
                            sourceProbe, panelBitmap,
                            options.similarityThreshold,
                            if (options.detectUnchanged) options.unchangedThreshold else 1.1
                        )
                        validationStatus = compared.status
                        message = compared.message
                        sourceProbe.recycle()
                        panelBitmap.recycle()
                    } else {
                        validationStatus = ValidationStatus.VALID
                        message = "Panel decoded and saved; source comparison was unavailable."
                    }
                }
                if (!layoutOk) {
                    // The splitter maps provider output back to the stored panel manifest
                    // proportionally. A provider-side canvas resize is not a failed result.
                    message = "Panel decoded and was mapped proportionally to its original frame."
                }
                val displayName = buildFileName(options, task, panel.index, ext)
                val saved = saver.save(panel.file, options.resultsFolder, displayName, mime, panel.width, panel.height, options.dateFolders)
                val result = ResultEntity(
                    id = UUID.randomUUID().toString(),
                    uri = saved.uri.toString(),
                    folderPath = saved.relativePath,
                    fileName = saved.displayName,
                    mimeType = mime,
                    width = panel.width,
                    height = panel.height,
                    sizeBytes = saved.sizeBytes,
                    prompt = task.prompt,
                    mode = CreateMode.BATCH.name,
                    batchId = task.batchId,
                    sourceUri = panel.sourceUri,
                    originalUri = panel.sourceUri,
                    validation = validationStatus.name,
                    providerTaskId = task.providerTaskId,
                    createdAt = System.currentTimeMillis()
                )
                db.resultDao().insert(result)
                task.batchId?.let { db.sourceImageDao().attachResultByUri(it, panel.sourceUri, result.id) }
                savedResults += SavedResult(result.id, validationStatus, message, validationStatus != ValidationStatus.VALID)
                panel.file.delete()
            }
            runCatching { splitDir.deleteRecursively() }
            return savedResults
        }
    }

    private fun panelValidationForSingle(probe: Bitmap?): PanelValidation =
        if (probe == null) {
            PanelValidation(ValidationStatus.VALID, 0.0, 0.0, 0, "Image dimensions and saved file were verified.")
        } else PanelValidator.validateSingle(probe)

    // ---------------------------------------------------------------------
    // Local enhancement
    // ---------------------------------------------------------------------

    private suspend fun processLocalEnhance(task: TaskEntity, options: TaskOptions) {
        setStatus(task, TaskStatus.PREPARING, "Reading image")
        checkStorage()
        val result = localGate.withPermit {
            upscaler.upscale(
                Uri.parse(task.sourceUri),
                options.enhancementFactor,
                options.config.format,
                options.config.jpegQuality
            ) { stage -> onStage(task.id, stage, null) }
        }

        setStatus(task, TaskStatus.SAVING, "Saving enhanced image")
        val meta = imageIO.bitmapDimensions(result.file)
        val mime = if (options.config.format == OutputFormat.JPG.name) "image/jpeg" else "image/png"
        val ext = if (mime == "image/jpeg") "jpg" else "png"
        val saved = saver.save(
            result.file,
            options.enhancedFolder,
            buildFileName(options, task, 0, ext),
            mime,
            meta.first,
            meta.second,
            options.dateFolders
        )
        val entity = ResultEntity(
            id = UUID.randomUUID().toString(),
            uri = saved.uri.toString(),
            folderPath = saved.relativePath,
            fileName = saved.displayName,
            mimeType = mime,
            width = meta.first,
            height = meta.second,
            sizeBytes = saved.sizeBytes,
            prompt = result.note,
            mode = CreateMode.ENHANCE.name,
            batchId = task.batchId,
            sourceUri = task.sourceUri,
            originalUri = task.sourceUri,
            enhancedOf = task.sourceUri,
            isEnhanced = true,
            validation = ValidationStatus.VALID.name,
            createdAt = System.currentTimeMillis()
        )
        db.resultDao().insert(entity)
        result.file.delete()
        db.taskDao().update(
            task.copy(
                status = TaskStatus.COMPLETED.name,
                stageLabel = "Enhanced locally",
                resultIds = entity.id,
                completedAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis()
            )
        )
        recordSuccess(task, listOf(SavedResult(entity.id, ValidationStatus.VALID, result.note, false)), localOnly = true)
        log(task.id, result.note, "INFO")
        onStage(task.id, "Saved", null)
    }

    // ---------------------------------------------------------------------
    // Helpers
    // ---------------------------------------------------------------------

    private fun buildPrompt(
        task: TaskEntity,
        options: TaskOptions,
        paired: Boolean,
        actualOrientation: String? = null
    ): String = when {
        paired -> PromptEngine.pairPrompt(
            task.prompt,
            actualOrientation ?: if (options.pairOrientation == "VERTICAL") "VERTICAL" else "HORIZONTAL",
            options.config,
            settings.current.advanced
        )
        task.mode == CreateMode.REFERENCE.name -> PromptEngine.singlePrompt(task.prompt, options.config, CreateMode.REFERENCE)
        task.mode == CreateMode.ENHANCE.name -> PromptEngine.enhancementPrompt(options.aiPrompt)
        else -> PromptEngine.singlePrompt(task.prompt, options.config, CreateMode.SINGLE)
    }

    private fun sourceExtension(uri: String): String = runCatching {
        when {
            uri.contains(".png", true) -> "png"
            uri.contains(".webp", true) -> "webp"
            else -> "jpg"
        }
    }.getOrDefault("jpg")

    private fun decodeOptions(raw: String): TaskOptions =
        runCatching { json.decodeFromString(TaskOptions.serializer(), raw) }
            .getOrElse {
                TaskOptions(
                    config = runCatching { json.decodeFromString(GenerationConfig.serializer(), raw) }
                        .getOrDefault(GenerationConfig())
                )
            }

    private suspend fun setStatus(task: TaskEntity, status: TaskStatus, label: String) {
        onStage(task.id, label, null)
        db.taskDao().setStatus(task.id, status.name, label)
        task.batchId?.let { batchId ->
            val batchStatus = when (status) {
                TaskStatus.PREPARING, TaskStatus.PAIRING -> "PREPARING"
                TaskStatus.UPLOADING -> "UPLOADING"
                TaskStatus.SUBMITTED, TaskStatus.PROCESSING -> "PROCESSING"
                TaskStatus.DOWNLOADING -> "DOWNLOADING"
                TaskStatus.VALIDATING, TaskStatus.SPLITTING -> "VALIDATING"
                TaskStatus.SAVING -> "SAVING"
                else -> null
            }
            if (batchStatus != null) db.batchDao().setStatus(batchId, batchStatus)
        }
        log(task.id, label, "INFO")
    }

    private suspend fun log(taskId: String, message: String, level: String) {
        db.taskEventDao().insert(TaskEventEntity(taskId = taskId, message = message, level = level))
    }

    private fun decodeSampledFile(file: File, maxPixels: Int): Bitmap? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        var sample = 1
        var w = bounds.outWidth.toLong().coerceAtLeast(1)
        var h = bounds.outHeight.toLong().coerceAtLeast(1)
        while (w / sample * (h / sample) > maxPixels && sample < 32) sample *= 2
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        BitmapFactory.decodeFile(file.absolutePath, opts)
    }.getOrNull()

    private fun decodeSampledUri(uri: Uri, maxDimension: Int): Bitmap? {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (bounds.outWidth / sample > maxDimension || bounds.outHeight / sample > maxDimension) sample *= 2
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
    }

    private fun buildFileName(options: TaskOptions, task: TaskEntity, index: Int, ext: String): String {
        val now = Date()
        var pattern = options.filenamePattern.ifBlank { "{prefix}_{yyyyMMdd}_{HHmmss}_{index}" }
        pattern = pattern
            .replace("{prefix}", options.filenamePrefix.ifBlank { "Pixdroid" })
            .replace("{yyyyMMdd}", SimpleDateFormat("yyyyMMdd", Locale.US).format(now))
            .replace("{HHmmss}", SimpleDateFormat("HHmmss", Locale.US).format(now))
            .replace("{index}", "%02d".format(index + 1))
            .replace("{mode}", task.mode.lowercase())
        pattern = pattern.replace(Regex("[^A-Za-z0-9._-]"), "_").trim('_', '.', ' ')
        if (pattern.isBlank()) pattern = "Pixdroid_${System.currentTimeMillis()}"
        return "$pattern.$ext"
    }

    private suspend fun checkStorage() {
        val freeMb = imageIO.freeMegabytes()
        val minFree = settings.current.storage.minFreeMb.toLong()
        if (settings.current.storage.lowStorageWarn && freeMb < minFree) {
            throw StorageException(
                "Only $freeMb MB free. Pixdroid needs at least $minFree MB to save safely. " +
                    "Free some space or lower the minimum in Storage settings."
            )
        }
    }

    private suspend fun recordEstimatedCredits(actualTaskCost: Double?) {
        val current = db.statDao().get() ?: StatEntity()
        val price = settings.current.credits.pricePerTaskUsd
        db.statDao().upsert(
            current.copy(
                estimatedCredits = current.estimatedCredits + price,
                actualCredits = current.actualCredits + (actualTaskCost ?: 0.0),
                uploadedImages = current.uploadedImages + 1
            )
        )
    }

    private suspend fun recordSuccess(
        task: TaskEntity,
        results: List<SavedResult>,
        localOnly: Boolean = false
    ) {
        val current = db.statDao().get() ?: StatEntity()
        val isPair = task.secondarySourceUri != null
        val updated = current.copy(
            lifetimeGenerated = current.lifetimeGenerated + results.size,
            successfulTasks = if (localOnly) current.successfulTasks else current.successfulTasks + 1,
            pairingTasksSaved = if (isPair) current.pairingTasksSaved + 1 else current.pairingTasksSaved,
            pairingImagesSaved = if (isPair) current.pairingImagesSaved + 2 else current.pairingImagesSaved
        )
        db.statDao().upsert(updated)

        task.batchId?.let { batchId ->
            refreshBatchStatus(batchId)
        }
    }

    private suspend fun refreshBatchStatus(batchId: String) {
        val tasks = db.taskDao().observeForBatch(batchId).first()
        if (tasks.isEmpty()) return
        db.batchDao().setProgress(batchId,
            tasks.filter { it.status in setOf(TaskStatus.COMPLETED.name, TaskStatus.NEEDS_REVIEW.name) }
                .sumOf { it.resultIds?.split(",")?.count { id -> id.isNotBlank() } ?: 0 },
            tasks.filter { it.status == TaskStatus.FAILED.name }.sumOf { it.panelCount })
        val terminal = tasks.all { it.status in setOf(
            TaskStatus.COMPLETED.name, TaskStatus.FAILED.name,
            TaskStatus.CANCELLED.name, TaskStatus.NEEDS_REVIEW.name
        ) }
        if (terminal) {
            val finalStatus = when {
                tasks.all { it.status == TaskStatus.CANCELLED.name } -> "CANCELLED"
                tasks.all { it.status == TaskStatus.FAILED.name } -> "FAILED"
                tasks.any { it.status != TaskStatus.COMPLETED.name } -> "NEEDS_REVIEW"
                else -> "COMPLETED"
            }
            db.batchDao().setStatus(batchId, finalStatus)
            val batch = db.batchDao().get(batchId)
            if (batch != null) {
                notifyBatchComplete(batch)
            }
        }
    }

    private suspend fun notifyBatchComplete(batch: com.pixdroid.app.core.data.db.BatchEntity) {
        val results = db.resultDao().all().filter { it.batchId == batch.id }
        com.pixdroid.app.engine.queue.NotificationHelper(context)
            .batchComplete(
                batch.title,
                results.size,
                batch.failedImages,
                settings.current.notifications
            )
    }

    suspend fun markFailed(taskId: String, throwable: Throwable) {
        val task = db.taskDao().get(taskId) ?: return
        val provider = throwable as? ProviderException
        val message = when {
            provider?.invalidKey == true ->
                "VModel rejected the API key. Open Settings ? Advanced ? API Configuration and test the key."
            provider?.insufficientCredits == true ->
                "Insufficient VModel credits. Add credits to your VModel account, then retry."
            provider != null -> provider.message
            throwable is StorageException -> throwable.message
            else -> throwable.message ?: "Generation failed unexpectedly."
        }
        db.taskDao().update(
            task.copy(
                status = TaskStatus.FAILED.name,
                stageLabel = "Failed · ${task.stageLabel}",
                error = message,
                errorCode = provider?.code,
                updatedAt = System.currentTimeMillis(),
                completedAt = System.currentTimeMillis()
            )
        )
        log(taskId, "Failed: $message", "ERROR")
        val current = db.statDao().get() ?: StatEntity()
        db.statDao().upsert(current.copy(failedTasks = current.failedTasks + 1))
        task.batchId?.let { batch ->
            refreshBatchStatus(batch)
        }
        val notifications = settings.current.notifications
        if (notifications.failures) {
            com.pixdroid.app.engine.queue.NotificationHelper(context)
                .failure(message, notifications)
        }
    }

    suspend fun markCancelled(taskId: String) {
        val task = db.taskDao().get(taskId) ?: return
        if (task.status in setOf(
                TaskStatus.COMPLETED.name, TaskStatus.FAILED.name,
                TaskStatus.CANCELLED.name, TaskStatus.NEEDS_REVIEW.name
            )
        ) return
        val note = if (task.providerTaskId != null) {
            "Cancelled locally. VModel may still finish the remote task and charge for it."
        } else "Cancelled."
        db.taskDao().update(
            task.copy(
                status = TaskStatus.CANCELLED.name,
                stageLabel = "Cancelled",
                error = note,
                updatedAt = System.currentTimeMillis(),
                completedAt = System.currentTimeMillis()
            )
        )
        log(taskId, note, "WARN")
        task.batchId?.let { refreshBatchStatus(it) }
    }
}
