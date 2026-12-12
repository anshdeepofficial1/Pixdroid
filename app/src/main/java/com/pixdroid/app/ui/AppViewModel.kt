package com.pixdroid.app.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pixdroid.app.PixdroidApplication
import com.pixdroid.app.core.AppContainer
import com.pixdroid.app.core.data.db.BatchEntity
import com.pixdroid.app.core.data.db.CollectionEntity
import com.pixdroid.app.core.data.db.CollectionResultCrossRef
import com.pixdroid.app.core.data.db.ResultEntity
import com.pixdroid.app.core.data.db.TaskEntity
import com.pixdroid.app.core.model.AppSettings
import com.pixdroid.app.core.model.CreateMode
import com.pixdroid.app.core.model.GenerationConfig
import com.pixdroid.app.core.model.TaskStatus
import com.pixdroid.app.core.model.isTerminal
import kotlinx.coroutines.flow.first
import com.pixdroid.app.core.storage.ZipExportReport
import com.pixdroid.app.engine.generation.BatchSubmission
import com.pixdroid.app.engine.queue.QueueSnapshot
import com.pixdroid.app.core.CreditsState
import com.pixdroid.app.core.Preset
import com.pixdroid.app.core.data.db.PresetEntity
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

class AppViewModel(application: Application) : AndroidViewModel(application) {

    val container: AppContainer = (application as PixdroidApplication).container

    val settings: StateFlow<AppSettings> = container.settings.settings
    val queue: StateFlow<QueueSnapshot> = container.queue.snapshot
    val taskStages = container.queue.taskStages
    val credits: StateFlow<CreditsState> = container.credits.state

    val results = container.db.resultDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val favorites = container.db.resultDao().observeFavorites()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val collections = container.db.collectionDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val batches = container.db.batchDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val activeTasks = container.db.taskDao().observeActive()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val allTasks = container.db.taskDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val stats = container.db.statDao().observe()
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val profile = container.db.profileDao().observe()
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val presets = container.presets.presets
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 6)
    val messages = _messages.asSharedFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy

    private val _preparedPrompt = MutableStateFlow<String?>(null)
    val preparedPrompt: StateFlow<String?> = _preparedPrompt

    // Detail screens recompose frequently while task progress is written to Room.
    // Returning a newly stateIn()'d flow on every recomposition briefly publishes
    // its null/empty initial value and was the source of the processing-screen flash.
    private val batchFlows = ConcurrentHashMap<String, StateFlow<BatchEntity?>>()
    private val batchTaskFlows = ConcurrentHashMap<String, StateFlow<List<TaskEntity>>>()
    private val collectionResultFlows = ConcurrentHashMap<String, StateFlow<List<ResultEntity>>>()
    private val resultFlows = ConcurrentHashMap<String, StateFlow<ResultEntity?>>()

    // ------------------------------------------------------------------
    // Settings
    // ------------------------------------------------------------------

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        container.settings.updateAsync(transform)
    }

    suspend fun resetSection(section: String) {
        container.settings.resetSection(section)
        _messages.tryEmit("Section restored to defaults")
    }

    fun setOnboardingComplete(value: Boolean = true) {
        updateSettings { it.copy(onboardingComplete = value) }
    }

    fun exportSettings(): String = container.settings.exportJson()

    suspend fun importSettings(raw: String): Boolean {
        val parsed = container.settings.importJson(raw)
        return parsed.fold(
            onSuccess = {
                container.settings.replaceAll(it)
                _messages.tryEmit("Preferences imported")
                true
            },
            onFailure = {
                _messages.tryEmit("That file is not a valid Pixdroid preference export")
                false
            }
        )
    }

    // ------------------------------------------------------------------
    // Credentials
    // ------------------------------------------------------------------

    fun saveApiKey(key: String) {
        container.secure.saveApiKey(key)
        container.credits.clear()
        _messages.tryEmit("API key encrypted in the Android Keystore")
    }

    fun clearApiKey() {
        container.secure.clearApiKey()
        container.credits.clear()
        _messages.tryEmit("API key removed from this device")
    }

    fun apiKeyMasked(): String = container.secure.maskedApiKey()
    fun hasApiKey(): Boolean = container.secure.hasApiKey()
    fun setPin(pin: String) = container.secure.setPin(pin)
    fun verifyPin(pin: String): Boolean = container.secure.verifyPin(pin)
    fun hasPin(): Boolean = container.secure.hasPin()
    fun clearPin() = container.secure.clearPin()
    fun unlockDeveloperSession() = container.secure.unlockDeveloperSession()
    fun lockDeveloperSession() = container.secure.lockDeveloperSession()
    fun developerSessionValid(): Boolean = container.secure.isDeveloperSessionValid()

    fun refreshCredits() = viewModelScope.launch {
        container.credits.refresh(container.client, container.secure)
    }

    suspend fun testConnection(): Result<Double> = runCatching { container.client.credits() }
        .onSuccess { _messages.tryEmit("Connected to VModel   $it credits") }
        .onFailure { _messages.tryEmit(it.message ?: "Connection failed") }

    // ------------------------------------------------------------------
    // Generation
    // ------------------------------------------------------------------

    suspend fun submitSingle(
        uri: Uri,
        prompt: String,
        config: GenerationConfig,
        mode: CreateMode = CreateMode.SINGLE,
        referenceUri: Uri? = null
    ): String? = runCatching {
        if (!hasApiKey()) {
            _messages.tryEmit("Add your VModel API key in Settings ? Advanced ? Developer Options")
            return@runCatching null
        }
        val id = container.queue.submitSingle(uri, prompt, config, mode, referenceUri)
        _messages.tryEmit("Added to the queue")
        id
    }.getOrElse {
        _messages.tryEmit(it.message ?: "Could not queue this image")
        null
    }

    suspend fun submitBatch(
        uris: List<Uri>,
        prompt: String,
        config: GenerationConfig,
        referenceUri: Uri? = null
    ): BatchSubmission? = runCatching {
        if (!hasApiKey()) {
            _messages.tryEmit("Add your VModel API key in Settings ? Advanced ? Developer Options")
            return@runCatching null
        }
        if (uris.isEmpty()) {
            _messages.tryEmit("Select at least one image")
            return@runCatching null
        }
        val submission = container.queue.submitBatch(uris, prompt, config, referenceUri)
        _messages.tryEmit(
            "${submission.taskCount} task${if (submission.taskCount == 1) "" else "s"} queued for ${submission.imageCount} images"
        )
        submission
    }.getOrElse {
        _messages.tryEmit(it.message ?: "Could not start this batch")
        null
    }

    suspend fun submitEnhance(
        uris: List<Uri>,
        factor: Int,
        engine: String,
        config: GenerationConfig,
        aiPrompt: String
    ): Int = runCatching {
        if (engine != "LOCAL" && !hasApiKey()) {
            _messages.tryEmit("AI enhancement needs your VModel API key")
            return@runCatching 0
        }
        val count = container.queue.submitEnhance(uris, factor, engine, config, aiPrompt)
        _messages.tryEmit("$count image${if (count == 1) "" else "s"} queued for enhancement")
        count
    }.getOrElse {
        _messages.tryEmit(it.message ?: "Could not start enhancement")
        0
    }

    fun pauseQueue() {
        container.queue.pause()
        _messages.tryEmit("Queue paused. Remote tasks already submitted keep processing.")
    }

    fun resumeQueue() = container.queue.resume()

    fun retryTask(id: String, freshRequest: Boolean) = viewModelScope.launch {
        container.queue.retryTask(id, freshRequest)
        _messages.tryEmit(if (freshRequest) "Re-submitting this image" else "Resuming this task")
    }

    fun stopAll() = viewModelScope.launch {
        val count = container.queue.stopAll()
        _messages.tryEmit("Stopped $count task${if (count == 1) "" else "s"}")
    }

    fun stopBatch(batchId: String) = viewModelScope.launch {
        val count = container.queue.stopBatch(batchId)
        _messages.tryEmit("Stopped $count task${if (count == 1) "" else "s"} in this batch")
    }

    fun clearFinished() = viewModelScope.launch {
        container.queue.clearFinished()
        _messages.tryEmit("Finished tasks cleared")
    }

    // ------------------------------------------------------------------
    // Results
    // ------------------------------------------------------------------

    fun toggleFavorite(result: ResultEntity) = viewModelScope.launch {
        container.db.resultDao().setFavorite(result.id, !result.isFavorite)
    }

    fun deleteResult(result: ResultEntity, deleteFile: Boolean) = viewModelScope.launch {
        if (deleteFile) container.saver.delete(Uri.parse(result.uri))
        container.db.resultDao().delete(result.id)
        _messages.tryEmit(if (deleteFile) "Image deleted from device" else "Removed from the Pixdroid index")
    }

    fun createCollection(name: String) = viewModelScope.launch {
        if (name.isBlank()) return@launch
        container.db.collectionDao().upsert(
            CollectionEntity(id = UUID.randomUUID().toString(), name = name.trim())
        )
        _messages.tryEmit("Collection created")
    }

    fun deleteCollection(collection: CollectionEntity) = viewModelScope.launch {
        container.db.collectionDao().delete(collection.id)
        _messages.tryEmit("Collection deleted. Images stay in Pixdroid.")
    }

    fun addToCollection(collectionId: String, resultIds: List<String>) = viewModelScope.launch {
        resultIds.forEach { id ->
            container.db.collectionDao().addResult(
                CollectionResultCrossRef(collectionId = collectionId, resultId = id)
            )
        }
        _messages.tryEmit("Added ${resultIds.size} image${if (resultIds.size == 1) "" else "s"} to the collection")
    }

    fun removeFromCollection(collectionId: String, resultId: String) = viewModelScope.launch {
        container.db.collectionDao().removeResult(collectionId, resultId)
    }

    suspend fun exportZip(
        results: List<ResultEntity>,
        limit: Int,
        compression: Int,
        metadata: Boolean,
        onProgress: (Int, Int) -> Unit
    ): ZipExportReport? = runCatching {
        container.zipExporter.export(
            results = results,
            folder = settings.value.storage.exportsFolder,
            compression = compression,
            includeMetadata = metadata,
            limit = limit,
            onProgress = onProgress
        ).also {
            container.db.resultDao().markExported(results.take(limit).map { r -> r.id })
            _messages.tryEmit("ZIP saved   ${it.included} images")
        }
    }.getOrElse {
        _messages.tryEmit(it.message ?: "ZIP export failed")
        null
    }

    fun rebuildGallery() = viewModelScope.launch {
        _busy.value = true
        runCatching {
            container.galleryScanner.rebuild(
                settings.value.storage.resultsFolder,
                settings.value.storage.enhancedFolder
            )
        }.onSuccess {
            _messages.tryEmit("Gallery index rebuilt   ${it.added} new, ${it.existing} known")
        }.onFailure {
            _messages.tryEmit(it.message ?: "Rebuild failed")
        }
        _busy.value = false
    }

    fun clearTemp() = viewModelScope.launch {
        container.imageIO.clearTemp()
        _messages.tryEmit("Temporary files cleared")
    }

    // ------------------------------------------------------------------
    // Presets & profile
    // ------------------------------------------------------------------

    fun savePreset(name: String, config: com.pixdroid.app.core.model.PresetConfig, id: String? = null) =
        viewModelScope.launch {
            container.presets.save(name, config, id)
            _messages.tryEmit("Preset saved")
        }

    fun deletePreset(id: String) = viewModelScope.launch {
        container.presets.delete(id)
        _messages.tryEmit("Preset deleted")
    }

    fun deletePreset(preset: Preset) = deletePreset(preset.id)

    fun updateDisplayName(name: String) = viewModelScope.launch {
        val current = container.db.profileDao().get()
        container.db.profileDao().upsert(
            (current ?: com.pixdroid.app.core.data.db.ProfileEntity(installId = UUID.randomUUID().toString()))
                .copy(displayName = name.trim().ifBlank { "Creator" })
        )
    }

    fun setAvatar(uri: String) = viewModelScope.launch {
        val current = container.db.profileDao().get()
        container.db.profileDao().upsert(
            (current ?: com.pixdroid.app.core.data.db.ProfileEntity(installId = UUID.randomUUID().toString()))
                .copy(avatarUri = uri)
        )
    }

    fun clearStats() = viewModelScope.launch {
        container.db.statDao().clear()
        container.db.statDao().upsert(com.pixdroid.app.core.data.db.StatEntity())
        _messages.tryEmit("Statistics reset")
    }

    fun batch(id: String): StateFlow<BatchEntity?> = batchFlows.getOrPut(id) {
        container.db.batchDao().observe(id)
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)
    }

    fun preparePrompt(prompt: String) { _preparedPrompt.value = prompt }
    fun consumePreparedPrompt() { _preparedPrompt.value = null }

    fun clearActivityHistory() = viewModelScope.launch {
        container.db.taskEventDao().clearAll()
        _messages.tryEmit("Activity history cleared")
    }

    fun deleteBatchHistory(id: String) = viewModelScope.launch {
        val tasks = container.db.taskDao().observeForBatch(id).first()
        if (tasks.any { !TaskStatus.valueOf(it.status).isTerminal }) {
            _messages.tryEmit("Stop this batch before deleting its history")
            return@launch
        }
        container.db.taskDao().deleteFinishedForBatch(id)
        container.db.batchDao().delete(id)
        _messages.tryEmit("Batch history deleted; saved images were kept")
    }

    fun confirmAlreadySaved(result: ResultEntity) {
        _messages.tryEmit("Saved in ${result.folderPath}")
    }

    fun tasksForBatch(id: String): StateFlow<List<TaskEntity>> = batchTaskFlows.getOrPut(id) {
        container.db.taskDao().observeForBatch(id)
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    }

    fun collectionResults(id: String): StateFlow<List<ResultEntity>> = collectionResultFlows.getOrPut(id) {
        container.db.collectionDao().observeResults(id)
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    }

    fun result(id: String): StateFlow<ResultEntity?> = resultFlows.getOrPut(id) {
        container.db.resultDao().observe(id)
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)
    }

    fun taskEvents(taskId: String) = container.db.taskEventDao().observeForTask(taskId)
    fun recentEvents() = container.db.taskEventDao().observeRecent()
}
