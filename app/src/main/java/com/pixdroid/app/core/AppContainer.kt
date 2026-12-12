package com.pixdroid.app.core

import android.content.Context
import com.pixdroid.app.core.data.SettingsRepository
import com.pixdroid.app.core.data.db.PixDatabase
import com.pixdroid.app.core.data.db.StatEntity
import com.pixdroid.app.core.network.VModelClient
import com.pixdroid.app.core.security.SecureStore
import com.pixdroid.app.core.storage.GalleryScanner
import com.pixdroid.app.core.storage.ImageIO
import com.pixdroid.app.core.storage.MediaStoreSaver
import com.pixdroid.app.core.storage.ZipExporter
import com.pixdroid.app.core.update.GitHubUpdater
import com.pixdroid.app.engine.enhancement.LocalUpscaler
import com.pixdroid.app.engine.generation.BatchPlanner
import com.pixdroid.app.engine.generation.GenerationEngine
import com.pixdroid.app.engine.pairing.PairingEngine
import com.pixdroid.app.engine.queue.ConcurrencyGate
import com.pixdroid.app.engine.queue.NotificationHelper
import com.pixdroid.app.engine.queue.QueueManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * Manual dependency container. Chosen over Hilt to keep the release build small and
 * deterministic while preserving a single, testable composition root.
 */
class AppContainer(context: Context) {

    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val settings = SettingsRepository(context, scope)
    val secure = SecureStore(context)
    val db = PixDatabase.build(context)
    val imageIO = ImageIO(context)
    val saver = MediaStoreSaver(context)
    val zipExporter = ZipExporter(context)
    val galleryScanner = GalleryScanner(context, db.resultDao())
    val presets = PresetRepository(db, scope)
    val credits = CreditsRepository()
    val updater = GitHubUpdater(context)

    val client = VModelClient(
        tokenProvider = { secure.apiKey() },
        configProvider = { settings.current.advanced },
        networkProvider = { settings.current.network }
    )

    val pairing = PairingEngine(imageIO)
    val upscaler = LocalUpscaler(imageIO)
    val notifications = NotificationHelper(context)

    private val uploadGate = ConcurrencyGate { settings.current.batch.maxUploads }
    private val downloadGate = ConcurrencyGate { settings.current.batch.maxDownloads }
    private val localGate = ConcurrencyGate { settings.current.batch.localWorkers }

    val engine = GenerationEngine(
        context = context,
        db = db,
        settings = settings,
        client = client,
        imageIO = imageIO,
        saver = saver,
        pairing = pairing,
        upscaler = upscaler,
        uploadGate = uploadGate,
        downloadGate = downloadGate,
        localGate = localGate
    )

    val planner = BatchPlanner(db, settings, imageIO, pairing)

    val queue = QueueManager(context, scope, db, settings, engine, planner)

    init {
        engine.onStage = { taskId, stage, _ -> queue.reportStage(taskId, stage) }
        scope.launch {
            seedProfile()
            seedStats()
            presets.seedBuiltIns()
        }
        notifications.ensureChannels()
    }

    private suspend fun seedProfile() {
        if (db.profileDao().get() == null) {
            db.profileDao().upsert(
                com.pixdroid.app.core.data.db.ProfileEntity(
                    displayName = "Creator",
                    installId = UUID.randomUUID().toString()
                )
            )
        }
    }

    private suspend fun seedStats() {
        if (db.statDao().get() == null) {
            db.statDao().upsert(StatEntity())
        }
    }
}
