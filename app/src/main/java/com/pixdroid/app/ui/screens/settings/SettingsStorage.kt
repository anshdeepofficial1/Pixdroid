package com.pixdroid.app.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pixdroid.app.core.model.GalleryLayout
import com.pixdroid.app.core.model.SortOrder
import com.pixdroid.app.ui.AppViewModel
import com.pixdroid.app.ui.PixNavigator
import com.pixdroid.app.ui.components.Chip
import com.pixdroid.app.ui.components.InfoNote
import com.pixdroid.app.ui.components.SecondaryButton
import com.pixdroid.app.ui.components.SliderRow
import com.pixdroid.app.ui.components.SwitchRow
import com.pixdroid.app.ui.icons.PixSymbols
import kotlinx.coroutines.launch

@Composable
fun StorageScreen(viewModel: AppViewModel, nav: PixNavigator) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val s = settings.storage
    val scope = rememberCoroutineScope()

    SettingsScaffold(
        "Storage", "Folders, names and cleanup", nav::back,
        onReset = { scope.launch { viewModel.resetSection("storage") } }
    ) {
        SettingsGroup("Folders") {
            Text("Results", style = MaterialTheme.typography.labelLarge)
            Text(s.resultsFolder, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(10.dp))
            Text("Enhanced", style = MaterialTheme.typography.labelLarge)
            Text(s.enhancedFolder, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(10.dp))
            Text("Exports", style = MaterialTheme.typography.labelLarge)
            Text(s.exportsFolder, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            InfoNote("Pixdroid writes through MediaStore, so images are visible in your gallery and survive uninstall. Paths are fixed to protect MediaStore scoping.")
        }
        SettingsGroup("Organisation") {
            SwitchRow("Date subfolders", s.dateFolders, { value -> viewModel.updateSettings { it.copy(storage = it.storage.copy(dateFolders = value)) } },
                subtitle = "Saves into Results/YYYY-MM-DD")
            OutlinedTextField(
                value = s.filenamePrefix,
                onValueChange = { value -> viewModel.updateSettings { it.copy(storage = it.storage.copy(filenamePrefix = value.take(24))) } },
                label = { Text("Filename prefix") },
                modifier = Modifier.padding(vertical = 6.dp)
            )
            OutlinedTextField(
                value = s.filenamePattern,
                onValueChange = { value -> viewModel.updateSettings { it.copy(storage = it.storage.copy(filenamePattern = value.take(96))) } },
                label = { Text("Filename pattern") },
                supportingText = { Text("Tokens: {prefix} {yyyyMMdd} {HHmmss} {index} {mode}") },
                modifier = Modifier.padding(vertical = 6.dp)
            )
        }
        SettingsGroup("Behaviour") {
            SwitchRow("Keep source files", s.keepSources, { value -> viewModel.updateSettings { it.copy(storage = it.storage.copy(keepSources = value)) } }, subtitle = "Never touches your originals")
            SwitchRow("Keep combined canvas", s.keepCombined, { value -> viewModel.updateSettings { it.copy(storage = it.storage.copy(keepCombined = value)) } }, subtitle = "Saves the paired canvas for auditing")
            SwitchRow("Low storage warning", s.lowStorageWarn, { value -> viewModel.updateSettings { it.copy(storage = it.storage.copy(lowStorageWarn = value)) } }, icon = PixSymbols.Storage)
            SliderRow(
                "Minimum free space", s.minFreeMb.toFloat(),
                { value -> viewModel.updateSettings { it.copy(storage = it.storage.copy(minFreeMb = value.toInt())) } },
                "${s.minFreeMb} MB", range = 128f..4096f, steps = 30
            )
            SliderRow(
                "Temp cleanup", s.tempCleanupDays.toFloat(),
                { value -> viewModel.updateSettings { it.copy(storage = it.storage.copy(tempCleanupDays = value.toInt())) } },
                "${s.tempCleanupDays} days", range = 1f..30f, steps = 28
            )
            SliderRow(
                "Thumbnail cache", s.thumbnailCacheMb.toFloat(),
                { value -> viewModel.updateSettings { it.copy(storage = it.storage.copy(thumbnailCacheMb = value.toInt())) } },
                "${s.thumbnailCacheMb} MB", range = 64f..1024f, steps = 14
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SecondaryButton("Clear temp files", { viewModel.clearTemp() }, icon = PixSymbols.Delete)
        }
    }
}

@Composable
fun GallerySettingsScreen(viewModel: AppViewModel, nav: PixNavigator) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val g = settings.gallery
    val scope = rememberCoroutineScope()

    SettingsScaffold(
        "Gallery", "Layout and viewer", nav::back,
        onReset = { scope.launch { viewModel.resetSection("gallery") } }
    ) {
        SettingsGroup("Layout") {
            OptionRow(
                "Style",
                listOf(GalleryLayout.GRID.name to "Grid", GalleryLayout.MASONRY.name to "Masonry"),
                g.layout,
                { viewModel.updateSettings { s -> s.copy(gallery = s.gallery.copy(layout = it)) } }
            )
            SliderRow(
                "Columns", g.columns.toFloat(),
                { viewModel.updateSettings { s -> s.copy(gallery = s.gallery.copy(columns = it.toInt())) } },
                "${g.columns}", range = 2f..5f, steps = 2
            )
            OptionRow(
                "Sort",
                listOf(SortOrder.NEWEST.name to "Newest", SortOrder.OLDEST.name to "Oldest", SortOrder.NAME.name to "Name"),
                g.sort,
                { viewModel.updateSettings { s -> s.copy(gallery = s.gallery.copy(sort = it)) } }
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("BLACK" to "Black", "SURFACE" to "Surface").forEach { (value, label) ->
                    Chip(label, g.viewerBackground == value, {
                        viewModel.updateSettings { s -> s.copy(gallery = s.gallery.copy(viewerBackground = value)) }
                    })
                }
            }
        }
        SettingsGroup("Overlays") {
            SwitchRow("Group by date", g.groupByDate, { viewModel.updateSettings { s -> s.copy(gallery = s.gallery.copy(groupByDate = it)) } })
            SwitchRow("Show resolution", g.showResolution, { viewModel.updateSettings { s -> s.copy(gallery = s.gallery.copy(showResolution = it)) } })
            SwitchRow("Show file size", g.showFileSize, { viewModel.updateSettings { s -> s.copy(gallery = s.gallery.copy(showFileSize = it)) } })
            SwitchRow("Show mode badge", g.showMode, { viewModel.updateSettings { s -> s.copy(gallery = s.gallery.copy(showMode = it)) } })
            SwitchRow("Show saved state", g.showSaved, { viewModel.updateSettings { s -> s.copy(gallery = s.gallery.copy(showSaved = it)) } })
        }
        SettingsGroup("Viewer") {
            SwitchRow("Double-tap zoom", g.doubleTapZoom, { viewModel.updateSettings { s -> s.copy(gallery = s.gallery.copy(doubleTapZoom = it)) } })
            SwitchRow("Confirm before delete", g.confirmDelete, { viewModel.updateSettings { s -> s.copy(gallery = s.gallery.copy(confirmDelete = it)) } }, subtitle = "Strongly recommended")
            OptionRow(
                "Share format",
                listOf("ORIGINAL" to "Original", "JPG" to "JPG", "PNG" to "PNG"),
                g.shareFormat,
                { viewModel.updateSettings { s -> s.copy(gallery = s.gallery.copy(shareFormat = it)) } }
            )
        }
        SettingsGroup("Index") {
            InfoNote("If files were added or removed outside Pixdroid, rebuild the index. It never deletes images.")
            SecondaryButton("Rebuild gallery index", { viewModel.rebuildGallery() }, icon = PixSymbols.Refresh)
        }
    }
}

@Composable
fun ExportSettingsScreen(viewModel: AppViewModel, nav: PixNavigator) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val e = settings.exports
    val scope = rememberCoroutineScope()

    SettingsScaffold(
        "Export", "Archives and downloads", nav::back,
        onReset = { scope.launch { viewModel.resetSection("exports") } }
    ) {
        SettingsGroup {
            SwitchRow("Auto-download results", e.autoDownload, { viewModel.updateSettings { s -> s.copy(exports = s.exports.copy(autoDownload = it)) } }, subtitle = "Required for automatic saving")
            SwitchRow("Preserve quality", e.preserveQuality, { viewModel.updateSettings { s -> s.copy(exports = s.exports.copy(preserveQuality = it)) } }, subtitle = "No extra recompression when saving")
            SwitchRow("Wi-Fi only downloads", e.wifiOnlyDownloads, { viewModel.updateSettings { s -> s.copy(exports = s.exports.copy(wifiOnlyDownloads = it)) } }, icon = PixSymbols.Wifi)
            SwitchRow("Include metadata", e.exportMetadata, { viewModel.updateSettings { s -> s.copy(exports = s.exports.copy(exportMetadata = it)) } }, subtitle = "Adds pixdroid-export.json to ZIP archives")
            SliderRow(
                "ZIP image limit", e.zipLimit.toFloat(),
                { viewModel.updateSettings { s -> s.copy(exports = s.exports.copy(zipLimit = it.toInt())) } },
                "${e.zipLimit}", range = 10f..500f, steps = 48
            )
            SliderRow(
                "ZIP compression", e.zipCompression.toFloat(),
                { viewModel.updateSettings { s -> s.copy(exports = s.exports.copy(zipCompression = it.toInt())) } },
                "${e.zipCompression} / 9", range = 0f..9f, steps = 8
            )
            SliderRow(
                "Parallel downloads", e.parallelDownloads.toFloat(),
                { viewModel.updateSettings { s -> s.copy(exports = s.exports.copy(parallelDownloads = it.toInt())) } },
                "${e.parallelDownloads}", range = 1f..4f, steps = 2
            )
            SliderRow(
                "Download retries", e.retryLimit.toFloat(),
                { viewModel.updateSettings { s -> s.copy(exports = s.exports.copy(retryLimit = it.toInt())) } },
                "${e.retryLimit}", range = 0f..8f, steps = 7
            )
        }
    }
}

@Composable
fun NotificationsScreen(viewModel: AppViewModel, nav: PixNavigator) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val n = settings.notifications
    val scope = rememberCoroutineScope()
    fun set(transform: (com.pixdroid.app.core.model.NotificationSettings) -> com.pixdroid.app.core.model.NotificationSettings) =
        viewModel.updateSettings { it.copy(notifications = transform(it.notifications)) }

    SettingsScaffold(
        "Notifications", "What reaches your status bar", nav::back,
        onReset = { scope.launch { viewModel.resetSection("notifications") } }
    ) {
        SettingsGroup("Events") {
            SwitchRow("Progress notification", n.progress, { set { c -> c.copy(progress = it) } }, subtitle = "Ongoing foreground service", icon = PixSymbols.Notifications)
            SwitchRow("Batch complete", n.batchDone, { set { c -> c.copy(batchDone = it) } })
            SwitchRow("Each image saved", n.imageDone, { set { c -> c.copy(imageDone = it) } })
            SwitchRow("Task failures", n.failures, { set { c -> c.copy(failures = it) } })
            SwitchRow("Download failures", n.downloadFailures, { set { c -> c.copy(downloadFailures = it) } })
            SwitchRow("Low storage", n.lowStorage, { set { c -> c.copy(lowStorage = it) } }, icon = PixSymbols.Storage)
            SwitchRow("Low credits", n.lowCredit, { set { c -> c.copy(lowCredit = it) } }, icon = PixSymbols.Credit)
        }
        SettingsGroup("Feedback") {
            SwitchRow("Sound", n.sound, { set { c -> c.copy(sound = it) } })
            SwitchRow("Vibration", n.vibration, { set { c -> c.copy(vibration = it) } })
            InfoNote("Android may still require you to allow notifications. Open system settings if nothing appears.")
            val context = androidx.compose.ui.platform.LocalContext.current
            SecondaryButton("Open notification settings", {
                val intent = android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName)
                    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                runCatching { context.startActivity(intent) }
            })
        }
    }
}

@Composable
fun BackgroundScreen(viewModel: AppViewModel, nav: PixNavigator) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val b = settings.background
    val scope = rememberCoroutineScope()
    fun set(transform: (com.pixdroid.app.core.model.BackgroundSettings) -> com.pixdroid.app.core.model.BackgroundSettings) =
        viewModel.updateSettings { it.copy(background = transform(it.background)) }

    SettingsScaffold(
        "Background & queue", "Recovery and lifetime", nav::back,
        onReset = { scope.launch { viewModel.resetSection("background") } }
    ) {
        SettingsGroup {
            SwitchRow("Continue in background", b.continueInBackground, { set { c -> c.copy(continueInBackground = it) } }, subtitle = "Keeps the foreground service alive while processing", icon = PixSymbols.Queue)
            SwitchRow("Resume on start", b.resumeOnStart, { set { c -> c.copy(resumeOnStart = it) } }, subtitle = "Restarts the queue when Pixdroid opens")
            SwitchRow("Auto-recover interrupted tasks", b.autoRecover, { set { c -> c.copy(autoRecover = it) } }, subtitle = "Requeues tasks that were mid-stage at process death")
            SwitchRow("Battery saver awareness", b.batterySaver, { set { c -> c.copy(batterySaver = it) } }, icon = PixSymbols.Battery)
            SwitchRow("Pause on low battery", b.pauseLowBattery, { set { c -> c.copy(pauseLowBattery = it) } })
            SwitchRow("Pause on low storage", b.pauseLowStorage, { set { c -> c.copy(pauseLowStorage = it) } })
            SwitchRow("Keep screen on", b.keepScreenOn, { set { c -> c.copy(keepScreenOn = it) } }, subtitle = "Only while Pixdroid is open")
            SwitchRow("Confirm before stopping", b.stopConfirmation, { set { c -> c.copy(stopConfirmation = it) } })
        }
        SettingsGroup("Queue controls") {
            InfoNote("Pausing stops new submissions. Already submitted remote tasks continue and may still be charged.")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SecondaryButton("Pause queue", { viewModel.pauseQueue() }, icon = PixSymbols.Pause)
                SecondaryButton("Resume", { viewModel.resumeQueue() }, icon = PixSymbols.Play)
            }
            Spacer(Modifier.height(8.dp))
            SecondaryButton("Stop all tasks", { viewModel.stopAll() }, icon = PixSymbols.Stop)
        }
    }
}

@Composable
fun NetworkScreen(viewModel: AppViewModel, nav: PixNavigator) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val n = settings.network
    val scope = rememberCoroutineScope()
    fun set(transform: (com.pixdroid.app.core.model.NetworkSettings) -> com.pixdroid.app.core.model.NetworkSettings) =
        viewModel.updateSettings { it.copy(network = transform(it.network)) }

    SettingsScaffold(
        "Network", "Timeouts, polling and retries", nav::back,
        onReset = { scope.launch { viewModel.resetSection("network") } }
    ) {
        SettingsGroup("Connection") {
            SwitchRow("Wi-Fi only", n.wifiOnly, { set { c -> c.copy(wifiOnly = it) } }, subtitle = "Blocks mobile data for generation", icon = PixSymbols.Wifi)
            SwitchRow("Allow mobile data", n.allowMobile, { set { c -> c.copy(allowMobile = it) } })
            SliderRow(
                "Connect timeout", n.connectTimeoutMs.toFloat(),
                { set { c -> c.copy(connectTimeoutMs = it.toInt()) } },
                "${n.connectTimeoutMs / 1000}s", range = 5000f..60000f, steps = 11
            )
            SliderRow(
                "Upload timeout", n.uploadTimeoutMs.toFloat(),
                { set { c -> c.copy(uploadTimeoutMs = it.toInt()) } },
                "${n.uploadTimeoutMs / 1000}s", range = 30000f..600000f, steps = 19
            )
            SliderRow(
                "Download timeout", n.downloadTimeoutMs.toFloat(),
                { set { c -> c.copy(downloadTimeoutMs = it.toInt()) } },
                "${n.downloadTimeoutMs / 1000}s", range = 30000f..900000f, steps = 29
            )
        }
        SettingsGroup("Polling") {
            SliderRow(
                "Poll interval", n.pollIntervalMs.toFloat(),
                { set { c -> c.copy(pollIntervalMs = it.toInt()) } },
                "%.1fs".format(n.pollIntervalMs / 1000f), range = 1000f..15000f, steps = 13,
                subtitle = "How often Pixdroid checks a VModel task"
            )
            SliderRow(
                "Retry limit", n.retryLimit.toFloat(),
                { set { c -> c.copy(retryLimit = it.toInt()) } },
                "${n.retryLimit}", range = 0f..10f, steps = 9
            )
            SliderRow(
                "Backoff base", n.backoffBaseMs.toFloat(),
                { set { c -> c.copy(backoffBaseMs = it.toInt()) } },
                "%.1fs".format(n.backoffBaseMs / 1000f), range = 500f..10000f, steps = 18,
                subtitle = "Exponential from this base, capped at 60s"
            )
        }
    }
}

