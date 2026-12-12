package com.pixdroid.app.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.pixdroid.app.BuildConfig
import com.pixdroid.app.core.update.AppRelease
import com.pixdroid.app.core.update.ReleaseUpdater
import com.pixdroid.app.ui.components.PixCard
import com.pixdroid.app.ui.components.SecondaryButton
import com.pixdroid.app.ui.icons.PixSymbols
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun UpdateCard() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var release by remember { mutableStateOf<AppRelease?>(null) }
    var apk by remember { mutableStateOf<File?>(null) }
    var status by remember { mutableStateOf("Installed version ${BuildConfig.VERSION_NAME}") }
    var loading by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    PixCard {
        Text("App updates", style = MaterialTheme.typography.titleLarge)
        Text(status, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (loading) {
            Spacer(Modifier.height(8.dp))
            if (release != null) LinearWavyProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
            else LoadingIndicator(Modifier.size(32.dp))
        }
        Spacer(Modifier.height(8.dp))
        Button(enabled = !loading, onClick = {
            scope.launch {
                loading = true
                try {
                    when {
                        apk != null -> {
                            if (context.packageManager.canRequestPackageInstalls()) ReleaseUpdater.install(context, apk!!)
                            else { status = "Allow installation from Pixdroid, then tap Install update."; ReleaseUpdater.openInstallPermission(context) }
                        }
                        release != null -> {
                            progress = 0f
                            status = "Downloading Pixdroid ${release!!.version}…"
                            apk = ReleaseUpdater.download(context, release!!) { progress = it }
                            status = "Verified update ready. Your API key and settings will remain on this device."
                        }
                        else -> {
                            status = "Checking GitHub releases…"
                            release = ReleaseUpdater.check()
                            status = release?.let { "Pixdroid ${it.version} is available." } ?: "You're up to date."
                        }
                    }
                } catch (e: Exception) { status = e.message ?: "Update failed. Try again." }
                finally { loading = false }
            }
        }, modifier = Modifier.fillMaxWidth()) {
            Text(when { apk != null -> "Install update"; release != null -> "Download update"; else -> "Check for updates" })
        }
        Spacer(Modifier.height(6.dp))
        SecondaryButton("View GitHub releases", {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(ReleaseUpdater.releasesPage)))
        }, icon = PixSymbols.Link)
    }
}

@Composable
fun StartupUpdateBanner() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var release by remember { mutableStateOf<AppRelease?>(null) }
    var dismissed by remember { mutableStateOf(false) }
    var downloading by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        release = runCatching { ReleaseUpdater.check() }.getOrNull()
    }
    val available = release ?: return
    if (dismissed) return

    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        tonalElevation = 2.dp
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Pixdroid ${available.version} is ready", style = MaterialTheme.typography.titleSmall)
                    Text(
                        error ?: if (downloading) "Downloading and verifying update…" else "Update securely without losing settings or results.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                TextButton(enabled = !downloading, onClick = {
                    scope.launch {
                        downloading = true
                        error = null
                        runCatching {
                            val apk = ReleaseUpdater.download(context, available) { progress = it }
                            if (context.packageManager.canRequestPackageInstalls()) {
                                ReleaseUpdater.install(context, apk)
                            } else {
                                ReleaseUpdater.openInstallPermission(context)
                                error = "Allow installs from Pixdroid, then tap Update again."
                            }
                        }.onFailure { error = it.message ?: "Update failed. Try again." }
                        downloading = false
                    }
                }) { Text(if (downloading) "${(progress * 100).toInt()}%" else "Update") }
                TextButton(enabled = !downloading, onClick = { dismissed = true }) { Text("Later") }
            }
            if (downloading) LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
        }
    }
}
