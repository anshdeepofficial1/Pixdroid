package com.pixdroid.app.engine.generation

import android.net.Uri
import androidx.room.withTransaction
import com.pixdroid.app.core.data.SettingsRepository
import com.pixdroid.app.core.data.db.BatchEntity
import com.pixdroid.app.core.data.db.PixDatabase
import com.pixdroid.app.core.data.db.SourceImageEntity
import com.pixdroid.app.core.data.db.TaskEntity
import com.pixdroid.app.core.model.CreateMode
import com.pixdroid.app.core.model.GenerationConfig
import com.pixdroid.app.core.model.TaskOptions
import com.pixdroid.app.core.model.TaskStatus
import com.pixdroid.app.core.storage.ImageIO
import com.pixdroid.app.engine.pairing.PairSource
import com.pixdroid.app.engine.pairing.PairingEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.util.UUID
import kotlin.math.ceil

data class BatchSubmission(
    val batchId: String,
    val imageCount: Int,
    val taskCount: Int,
    val pairCount: Int,
    val singles: Int,
    val estimatedCredits: Double,
    val estimatedSavings: Double,
    val unreadable: Int
)

/**
 * Turns selected images   one common prompt into a persistent batch plan.
 *
 * Pairing is decided once, at submission, using real image dimensions. The stored
 * task options snapshot means later preference changes never alter submitted work.
 */
class BatchPlanner(
    private val db: PixDatabase,
    private val settings: SettingsRepository,
    private val imageIO: ImageIO,
    private val pairing: PairingEngine
) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    suspend fun createBatch(
        uris: List<Uri>,
        prompt: String,
        config: GenerationConfig,
        mode: CreateMode = CreateMode.BATCH,
        referenceUri: Uri? = null
    ): BatchSubmission = withContext(Dispatchers.IO) {
        require(uris.isNotEmpty()) { "Select at least one image." }
        require(prompt.isNotBlank()) { "Enter one common editing prompt." }

        val s = settings.current
        val maxBatch = s.batch.maxBatchSize.coerceIn(1, 500)
        val selected = uris.take(maxBatch)
        val batchId = UUID.randomUUID().toString()

        val metas = selected.mapIndexed { index, uri ->
            val meta = runCatching { imageIO.inspect(uri) }.getOrNull()
            Triple(uri, meta, index)
        }
        val unreadable = metas.count { it.second == null }
        val readable = metas.mapNotNull { (uri, meta, _) ->
            meta?.let { PairSource(uri.toString(), uri.toString(), it.width, it.height) }
        }

        val usePairing = mode == CreateMode.BATCH && config.smartPairing &&
            config.policy != "MAX_QUALITY"
        val plans = pairing.plan(
            sources = readable,
            enabled = usePairing,
            orientationPreference = s.batch.pairingOrientation,
            compatibility = s.batch.compatibility,
            paddingArgb = config.paddingColorArgb
        )

        val opts = TaskOptions(
            config = config,
            pairOrientation = s.batch.pairingOrientation,
            pairCompatibility = s.batch.compatibility,
            validatePanels = s.batch.validatePanels,
            detectUnchanged = s.batch.detectUnchanged,
            keepCombined = s.storage.keepCombined,
            dateFolders = s.storage.dateFolders,
            filenamePrefix = s.storage.filenamePrefix,
            filenamePattern = s.storage.filenamePattern,
            resultsFolder = s.storage.resultsFolder,
            enhancedFolder = s.storage.enhancedFolder,
            unchangedThreshold = s.advanced.unchangedThreshold,
            similarityThreshold = s.advanced.similarityThreshold
        )
        val optionsJson = json.encodeToString(TaskOptions.serializer(), opts)
        val now = System.currentTimeMillis()
        val pairCount = plans.count { it.sourceB != null }

        val title = prompt.trim().replace("\n", " ").let {
            if (it.length > 46) it.take(46).trimEnd() + "..." else it
        }.ifBlank { "${mode.label} batch" }

        // Publish the batch header, sources and every task as one database commit.
        // UI observers can never see a QUEUED batch with zero tasks.
        db.withTransaction {
            db.batchDao().upsert(BatchEntity(
                id = batchId,
                title = title,
                mode = mode.name,
                commonPrompt = prompt,
                status = "QUEUED",
                totalImages = selected.size,
                taskCount = plans.size + unreadable,
                createdAt = now,
                updatedAt = now
            ))

        db.sourceImageDao().insertAll(
            metas.mapIndexed { position, (uri, meta, _) ->
                SourceImageEntity(
                    id = UUID.randomUUID().toString(),
                    batchId = batchId,
                    uri = uri.toString(),
                    width = meta?.width ?: 0,
                    height = meta?.height ?: 0,
                    position = position,
                    displayName = meta?.displayName ?: "Image ${position + 1}",
                    addedAt = now
                )
            }
        )

        plans.forEachIndexed { index, plan ->
            val task = TaskEntity(
                id = UUID.randomUUID().toString(),
                batchId = batchId,
                mode = mode.name,
                prompt = prompt,
                userPrompt = prompt,
                status = TaskStatus.QUEUED.name,
                stageLabel = "Queued",
                sourceUri = plan.sourceA.uri,
                secondarySourceUri = plan.sourceB?.uri,
                referenceUri = referenceUri?.toString(),
                optionsJson = optionsJson,
                panelCount = if (plan.sourceB != null) 2 else 1,
                createdAt = now + index
            )
            db.taskDao().insert(task)
        }

        // Unreadable selections are kept as explicit tasks so they surface an error
        // instead of disappearing from the batch.
        metas.filter { it.second == null }.forEachIndexed { index, (uri, _, _) ->
            db.taskDao().insert(
                TaskEntity(
                    id = UUID.randomUUID().toString(),
                    batchId = batchId,
                    mode = mode.name,
                    prompt = prompt,
                    userPrompt = prompt,
                    status = TaskStatus.QUEUED.name,
                    stageLabel = "Queued",
                    sourceUri = uri.toString(),
                    referenceUri = referenceUri?.toString(),
                    optionsJson = optionsJson,
                    panelCount = 1,
                    createdAt = now + plans.size + index
                )
            )
        }
        }

        val taskTotal = plans.size + unreadable
        val price = s.credits.pricePerTaskUsd
        val savings = (selected.size - taskTotal) * price
        BatchSubmission(
            batchId = batchId,
            imageCount = selected.size,
            taskCount = taskTotal,
            pairCount = pairCount,
            singles = taskTotal - pairCount,
            estimatedCredits = taskTotal * price,
            estimatedSavings = savings,
            unreadable = unreadable
        )
    }

    fun estimate(
        imageCount: Int,
        pairCompatible: Int,
        pricePerTask: Double,
        smartPairing: Boolean
    ): Pair<Int, Double> {
        if (!smartPairing) return imageCount to 0.0
        val pairs = pairCompatible / 2
        val tasks = imageCount - pairs
        return tasks to pairs * pricePerTask
    }
}

private val CreateMode.label: String
    get() = when (this) {
        CreateMode.SINGLE -> "Single"
        CreateMode.BATCH -> "Batch"
        CreateMode.REFERENCE -> "Reference"
        CreateMode.ENHANCE -> "Enhance"
    }
