package com.pixdroid.app.ui.screens.settings

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pixdroid.app.BuildConfig
import com.pixdroid.app.core.data.db.StatEntity
import com.pixdroid.app.ui.AppViewModel
import com.pixdroid.app.ui.PixNavigator
import com.pixdroid.app.ui.common.PixTopBar
import com.pixdroid.app.ui.common.formatBytes
import com.pixdroid.app.ui.common.rememberImagePicker
import com.pixdroid.app.ui.icons.PixIcon
import com.pixdroid.app.ui.components.InfoNote
import com.pixdroid.app.ui.components.PixCard
import com.pixdroid.app.ui.components.PrimaryButton
import com.pixdroid.app.ui.components.SecondaryButton
import com.pixdroid.app.ui.components.StatTile
import com.pixdroid.app.ui.icons.PixSymbols
import com.pixdroid.app.ui.navigation.Routes
import com.pixdroid.app.ui.screens.PresetsScreen
import kotlinx.coroutines.launch

@Composable
fun StatisticsScreen(viewModel: AppViewModel, nav: PixNavigator) {
    val stats by viewModel.stats.collectAsStateWithLifecycle()
    val s = stats ?: StatEntity()
    val scope = rememberCoroutineScope()
    var confirmReset by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxWidth()) {
        PixTopBar(
            "Statistics", onBack = { nav.back() }, subtitle = "Stored on this device only",
            actions = {
                com.pixdroid.app.ui.components.IconAction(PixSymbols.Delete, "Reset statistics") { confirmReset = true }
            }
        )
        Column(Modifier.padding(horizontal = 18.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile("Images created", "${s.lifetimeGenerated}", Modifier.weight(1f), icon = PixSymbols.Photos)
                StatTile("Successful tasks", "${s.successfulTasks}", Modifier.weight(1f), icon = PixSymbols.CheckCircle)
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile("Failed tasks", "${s.failedTasks}", Modifier.weight(1f), icon = PixSymbols.Error,
                    accent = MaterialTheme.colorScheme.error)
                StatTile("Uploads", "${s.uploadedImages}", Modifier.weight(1f), icon = PixSymbols.Upload)
            }
            Spacer(Modifier.height(10.dp))
            PixCard {
                Text("Smart Pairing", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile("Pair tasks", "${s.pairingTasksSaved}", Modifier.weight(1f), icon = PixSymbols.Merge)
                    StatTile("Images paired", "${s.pairingImagesSaved}", Modifier.weight(1f), icon = PixSymbols.Layers)
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "Each paired task edits two images in one provider call.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(10.dp))
            PixCard {
                Text("Spend", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                com.pixdroid.app.ui.components.LabeledValue("Estimated credits", "%.2f".format(s.estimatedCredits))
                com.pixdroid.app.ui.components.LabeledValue("Provider-reported cost", "%.4f".format(s.actualCredits))
                com.pixdroid.app.ui.components.LabeledValue("Downloaded", formatBytes(s.bytesDownloaded))
                Spacer(Modifier.height(8.dp))
                InfoNote("Provider-reported cost is only recorded when VModel returns task_cost. Estimates use your configured price.")
            }
            Spacer(Modifier.height(20.dp))
        }
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Reset statistics?") },
            text = { Text("Counters return to zero. Images and settings are untouched.") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch { viewModel.clearStats() }
                    confirmReset = false
                }) { Text("Reset") }
            },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun ProfileScreen(viewModel: AppViewModel, nav: PixNavigator) {
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var name by remember(profile?.displayName) { mutableStateOf(profile?.displayName ?: "Creator") }
    val pickAvatar = rememberImagePicker(multiple = false, maxItems = 1) { images ->
        images.firstOrNull()?.let { viewModel.setAvatar(it.toString()) }
    }

    Column(Modifier.fillMaxWidth()) {
        PixTopBar("Profile", onBack = { nav.back() }, subtitle = "Local to this device")
        Column(Modifier.padding(horizontal = 18.dp)) {
            PixCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(84.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        val avatar = profile?.avatarUri
                        if (!avatar.isNullOrBlank()) AsyncImage(avatar, "Profile photo", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        else PixIcon(PixSymbols.Person, "Profile photo", size = 36.dp, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                    Spacer(Modifier.size(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Profile photo", style = MaterialTheme.typography.titleMedium)
                        Text("Visible only inside Pixdroid", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SecondaryButton(if (profile?.avatarUri.isNullOrBlank()) "Choose" else "Change", pickAvatar, icon = PixSymbols.Photo)
                            if (!profile?.avatarUri.isNullOrBlank()) SecondaryButton("Remove", { viewModel.setAvatar("") }, icon = PixSymbols.Delete)
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            PixCard {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(40) },
                    label = { Text("Display name") },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrimaryButton("Save", { viewModel.updateDisplayName(name) }, icon = PixSymbols.Save)
                    SecondaryButton("Reset", { name = "Creator"; viewModel.updateDisplayName("Creator") }, icon = PixSymbols.Restore)
                }
            }
            Spacer(Modifier.height(12.dp))
            PixCard {
                Text("Install identity", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(4.dp))
                Text(
                    profile?.installId?.take(18)?.plus("...") ?: "...",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "This random identifier is created on install. It is never linked to a VModel account and never leaves the device.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(12.dp))
            PixCard {
                Text("Quick links", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SecondaryButton("Statistics", { nav.to(Routes.STATISTICS) }, icon = PixSymbols.Analytics)
                    SecondaryButton("Presets", { nav.to(Routes.SETTINGS_PRESETS) }, icon = PixSymbols.Tune)
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
fun PresetsSettingsScreen(viewModel: AppViewModel, nav: PixNavigator) {
    PresetsScreen(viewModel, nav, pickForUse = false)
}

@Composable
fun ImportExportScreen(viewModel: AppViewModel, nav: PixNavigator) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var importing by remember { mutableStateOf(false) }
    var text by remember { mutableStateOf("") }
    var result by remember { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxWidth()) {
        PixTopBar("Import & export", onBack = { nav.back() }, subtitle = "Preferences only - never credentials")
        Column(Modifier.padding(horizontal = 18.dp)) {
            SettingsGroup("Export") {
                InfoNote(
                    "The export contains appearance, generation, batch, storage, network and privacy preferences. " +
                        "Your VModel API key and PIN are stored in the Keystore and are never included."
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SecondaryButton("Copy JSON", {
                        clipboard.setText(AnnotatedString(viewModel.exportSettings()))
                        result = "Copied ${settings.version}-schema preferences to the clipboard."
                    }, icon = PixSymbols.Share)
                    SecondaryButton("Share file", {
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "application/json"
                            putExtra(Intent.EXTRA_TEXT, viewModel.exportSettings())
                        }
                        context.startActivity(Intent.createChooser(intent, "Export preferences"))
                    }, icon = PixSymbols.UploadFile)
                }
            }
            SettingsGroup("Import") {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Paste exported JSON") },
                    minLines = 4,
                    maxLines = 10,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                PrimaryButton("Import preferences", {
                    scope.launch {
                        val ok = viewModel.importSettings(text)
                        result = if (ok) "Preferences imported. Credentials were untouched." else "Import failed: invalid document."
                        if (ok) text = ""
                    }
                }, enabled = text.isNotBlank(), icon = PixSymbols.Save)
            }
            result?.let {
                Spacer(Modifier.height(8.dp))
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.height(12.dp))
            SettingsGroup("Reset") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SecondaryButton("Reset appearance", { scope.launch { viewModel.resetSection("appearance") } })
                    SecondaryButton("Reset generation", { scope.launch { viewModel.resetSection("generation") } })
                }
                Spacer(Modifier.height(6.dp))
                SecondaryButton("Open presets", { nav.to(Routes.SETTINGS_PRESETS) }, icon = PixSymbols.Tune)
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
fun AboutSectionScreen(viewModel: AppViewModel, nav: PixNavigator) {
    Column(Modifier.fillMaxWidth()) {
        PixTopBar("About", onBack = { nav.back() })
        Column(Modifier.padding(horizontal = 18.dp)) {
            Text("Pixdroid ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(6.dp))
            Text("Powered by VModel v-editor", style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(10.dp))
            PixCard {
                Text("Build", style = MaterialTheme.typography.titleSmall)
                Text("versionCode ${BuildConfig.VERSION_CODE}", style = MaterialTheme.typography.bodySmall)
                Text(BuildConfig.APPLICATION_ID, style = MaterialTheme.typography.bodySmall)
                Text("Debug build: ${BuildConfig.DEBUG}", style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}
