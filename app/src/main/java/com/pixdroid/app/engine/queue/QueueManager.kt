package com.pixdroid.app.engine.queue

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.ContextCompat
import com.pixdroid.app.core.data.SettingsRepository
import com.pixdroid.app.core.data.db.PixDatabase
import com.pixdroid.app.core.data.db.TaskEntity
import com.pixdroid.app.core.model.CreateMode
import com.pixdroid.app.core.model.GenerationConfig
import com.pixdroid.app.core.model.TaskOptions
import com.pixdroid.app.core.model.TaskStatus
import com.pixdroid.app.core.network.ProviderException
import com.pixdroid.app.engine.generation.BatchPlanner
import com.pixdroid.app.engine.generation.GenerationEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

data class QueueSnapshot(
    val active: Int = 0,
    val queued: Int = 0,
    val paused: Boolean = false,
    val stage: String = "Idle",
    val running: Boolean = false
)

/**
 * Persistent, resumable generation queue.
 *
 * Remote task concurrency and upload/download concurrency are enforced with
 * semaphores. Pausing stops new submissions; already submitted remote tasks keep
 * polling. Stopping never pretends a remote provider task was cancelled.
 */
class QueueManager(
    private val context: Context,
    private val scope: CoroutineScope,
    private val db: PixDatabase,
    private val settings: SettingsRepository,
    private val engine: GenerationEngine,
    private val planner: BatchPlanner
) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private val _paused = MutableStateFlow(false)
    val paused: StateFlow<Boolean> = _paused.asStateFlow()

    private val _snapshot = MutableStateFlow(QueueSnapshot())
    val snapshot: StateFlow<QueueSnapshot> = _snapshot.asStateFlow()

    private val wake = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    private val activeJobs = ConcurrentHashMap<String, kotlinx.coroutines.Job>()
    private val cancelledIds = ConcurrentHashMap.newKeySet<String>()
    private val _taskStages = MutableStateFlow<Map<String, String>>(emptyMap())
    val taskStages = _taskStages.asStateFlow()
    private val latestStage = ConcurrentHashMap<String, String>()

    init {
        scope.launch {
            recoverInterrupted()
            loop()
        }
    }

    // ---------------------------------------------------------------------
    // Submission API
    // ---------------------------------------------------------------------

    suspend fun submitSingle(
        uri: Uri,
        prompt: String,
        config: GenerationConfig,
        mode: CreateMode = CreateMode.SINGLE,
        referenceUri: Uri? = null
    ): String {
        require(prompt.isNotBlank()) { "Enter an editing prompt." }
        val options = snapshotOptions(config)
        val taskId = UUID.randomUUID().toString()
        db.taskDao().insert(
            TaskEntity(
                id = taskId,
                mode = mode.name,
                prompt = prompt,
                userPrompt = prompt,
                status = TaskStatus.QUEUED.name,
                stageLabel = "Queued",
                sourceUri = uri.toString(),
                referenceUri = referenceUri?.toString(),
                optionsJson = json.encodeToString(TaskOptions.serializer(), options)
            )
        )
        kick()
        return taskId
    }

    suspend fun submitBatch(
        uris: List<Uri>,
        prompt: String,
        config: GenerationConfig,
        referenceUri: Uri? = null
    ): com.pixdroid.app.engine.generation.BatchSubmission {
        val result = planner.createBatch(uris, prompt, config, CreateMode.BATCH, referenceUri)
        kick()
        return result
    }

    suspend fun submitEnhance(
        uris: List<Uri>,
        factor: Int,
        engineName: String,
        config: GenerationConfig,
        aiPrompt: String
    ): Int {
        require(uris.isNotEmpty()) { "Select at least one image to enhance." }
        val base = snapshotOptions(config)
        val options = base.copy(
            enhancementEngine = engineName,
            enhancementFactor = factor.coerceIn(1, 4),
            aiPrompt = aiPrompt
        )
        uris.forEach { uri ->
            db.taskDao().insert(
                TaskEntity(
                    id = UUID.randomUUID().toString(),
                    mode = CreateMode.ENHANCE.name,
                    prompt = aiPrompt,
                    userPrompt = aiPrompt,
                    status = TaskStatus.QUEUED.name,
                    stageLabel = "Queued",
                    sourceUri = uri.toString(),
                    optionsJson = json.encodeToString(TaskOptions.serializer(), options)
                )
            )
        }
        kick()
        return uris.size
    }

    private fun snapshotOptions(config: GenerationConfig): TaskOptions {
        val s = settings.current
        return TaskOptions(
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
    }

    fun kick() {
        wake.tryEmit(Unit)
        startService()
    }

    fun reportStage(taskId: String, stage: String) {
        latestStage[taskId] = stage
        _taskStages.update { it + (taskId to stage) }
        _snapshot.value = _snapshot.value.copy(stage = stage)
    }

    // ---------------------------------------------------------------------
    // Controls
    // ---------------------------------------------------------------------

    fun pause() {
        _paused.value = true
        scope.launch { updateSnapshot() }
    }

    fun resume() {
        _paused.value = false
        kick()
    }

    suspend fun retryTask(taskId: String, freshRequest: Boolean) {
        val task = db.taskDao().get(taskId) ?: return
        if (activeJobs.containsKey(taskId)) return
        if (!freshRequest && task.errorCode == "SUBMIT_UNCERTAIN") return
        cancelledIds.remove(taskId)
        val reset = if (freshRequest) {
            task.copy(
                providerTaskId = null,
                taskCost = null,
                resultIds = null,
                error = null,
                errorCode = null,
                attempts = 0,
                needsReview = false,
                status = TaskStatus.QUEUED.name,
                stageLabel = "Queued",
                completedAt = null,
                updatedAt = System.currentTimeMillis()
            )
        } else {
            task.copy(
                error = null,
                errorCode = null,
                status = TaskStatus.QUEUED.name,
                stageLabel = "Queued",
                completedAt = null,
                updatedAt = System.currentTimeMillis()
            )
        }
        db.taskDao().update(reset)
        task.batchId?.let { db.batchDao().setStatus(it, "QUEUED") }
        kick()
    }

    suspend fun stopAll(): Int {
        _paused.value = true
        val queued = db.taskDao().nextQueued(1000)
        queued.forEach {
            cancelledIds += it.id
            engine.markCancelled(it.id)
        }
        val running = activeJobs.keys.toList()
        running.forEach { taskId ->
            cancelledIds += taskId
            activeJobs[taskId]?.cancel()
        }
        updateSnapshot()
        return queued.size + running.size
    }

    suspend fun stopBatch(batchId: String): Int {
        val tasks = db.taskDao().observeForBatch(batchId).first()
        var count = 0
        tasks.filter { it.status == TaskStatus.QUEUED.name }.forEach {
            cancelledIds += it.id
            engine.markCancelled(it.id)
            count++
        }
        tasks.filter { activeJobs.containsKey(it.id) }.forEach {
            cancelledIds += it.id
            activeJobs[it.id]?.cancel()
            count++
        }
        db.batchDao().setStatus(batchId, "CANCELLED")
        updateSnapshot()
        return count
    }

    suspend fun clearFinished() {
        db.taskDao().clearFinished()
        updateSnapshot()
    }

    // ---------------------------------------------------------------------
    // Recovery
    // ---------------------------------------------------------------------

    private suspend fun recoverInterrupted() {
        if (!settings.current.background.autoRecover) return
        val all = db.taskDao().observeAll().first()
        val terminal = setOf(
            TaskStatus.COMPLETED.name, TaskStatus.FAILED.name,
            TaskStatus.CANCELLED.name, TaskStatus.NEEDS_REVIEW.name
        )
        all.filter { it.status !in terminal && it.status != TaskStatus.QUEUED.name }
            .forEach { task ->
                if (task.status == TaskStatus.SUBMITTED.name && task.providerTaskId == null) {
                    engine.markFailed(task.id, ProviderException("SUBMIT_UNCERTAIN", "Submission interrupted before task ID was saved. Check VModel account before retrying.", false))
                    return@forEach
                }
                db.taskDao().update(
                    task.copy(
                        status = TaskStatus.QUEUED.name,
                        stageLabel = "Recovered after interruption",
                        updatedAt = System.currentTimeMillis()
                    )
                )
                db.taskEventDao().insert(
                    com.pixdroid.app.core.data.db.TaskEventEntity(
                        taskId = task.id,
                        message = "Recovered: previously ${task.status}. Provider task id is preserved.",
                        level = "INFO"
                    )
                )
            }
    }

    // ---------------------------------------------------------------------
    // Scheduler
    // ---------------------------------------------------------------------

    private suspend fun loop() {
        while (currentCoroutineContext().isActive) {
            var progressed = false
            try {
                val max = settings.current.batch.maxTasks.coerceIn(1, 12)
                if (!_paused.value && activeJobs.size < max) {
                    val next = db.taskDao().nextQueued(1)
                    if (next.isNotEmpty()) {
                        launchTask(next.first())
                        progressed = true
                    }
                }
            } catch (t: Throwable) {
                if (t is CancellationException) throw t
            }
            updateSnapshot()
            if (!progressed) {
                withTimeoutOrNull(1500) { wake.first() }
            }
        }
    }

    private fun launchTask(task: TaskEntity) {
        if (activeJobs.containsKey(task.id)) return
        val job = scope.launch {
            runTask(task.id)
        }
        activeJobs[task.id] = job
        job.invokeOnCompletion {
            activeJobs.remove(task.id)
            latestStage.remove(task.id)
            _taskStages.update { it - task.id }
            scope.launch { updateSnapshot() }
            wake.tryEmit(Unit)
            maybeStopService()
        }
        scope.launch { updateSnapshot() }
        startService()
    }

    private suspend fun runTask(taskId: String) {
        var attempt = 0
        while (currentCoroutineContext().isActive) {
            if (cancelledIds.contains(taskId)) {
                engine.markCancelled(taskId)
                return
            }
            try {
                engine.process(taskId) { cancelledIds.contains(taskId) }
                return
            } catch (cancelled: CancellationException) {
                withContext(NonCancellable) { engine.markCancelled(taskId) }
                return
            } catch (t: Throwable) {
                val retryable = (t as? ProviderException)?.retryable == true &&
                    attempt < settings.current.network.retryLimit
                if (retryable) {
                    attempt++
                    val base = settings.current.network.backoffBaseMs.toLong().coerceAtLeast(500L)
                    val waitMs = (base * (1L shl (attempt - 1).coerceAtMost(5))).coerceAtMost(60_000L)
                    val task = db.taskDao().get(taskId) ?: return
                    db.taskDao().update(
                        task.copy(
                            status = TaskStatus.AWAITING_RETRY.name,
                            stageLabel = "Retrying in ${waitMs / 1000}s",
                            attempts = task.attempts + 1,
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                    reportStage(taskId, "Retrying in ${waitMs / 1000}s")
                    delay(waitMs)
                    if (cancelledIds.contains(taskId)) {
                        engine.markCancelled(taskId)
                        return
                    }
                    continue
                }
                withContext(NonCancellable) { engine.markFailed(taskId, t) }
                return
            }
        }
    }

    private suspend fun updateSnapshot() {
        val active = activeJobs.size
        val queued = runCatching { db.taskDao().queuedCount() }.getOrDefault(0)
        val stage = latestStage.values.lastOrNull() ?: if (queued > 0) "Queued" else "Idle"
        _snapshot.value = QueueSnapshot(
            active = active,
            queued = queued,
            paused = _paused.value,
            stage = stage,
            running = active > 0 || queued > 0
        )
        if (active == 0 && queued == 0) {
            maybeStopService()
        }
    }

    // ---------------------------------------------------------------------
    // Foreground service lifecycle
    // ---------------------------------------------------------------------

    private fun startService() {
        runCatching {
            ContextCompat.startForegroundService(
                context,
                Intent(context, GenerationService::class.java).setAction(GenerationService.ACTION_START)
            )
        }
    }

    private fun maybeStopService() {
        if (activeJobs.isEmpty() && _snapshot.value.queued == 0) {
            runCatching {
                context.startService(
                    Intent(context, GenerationService::class.java).setAction(GenerationService.ACTION_STOP)
                )
            }
        }
    }
}
