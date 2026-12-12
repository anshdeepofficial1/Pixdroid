package com.pixdroid.app.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.pixdroid.app.BuildConfig
import com.pixdroid.app.ui.AppViewModel
import com.pixdroid.app.ui.PixNavigator
import com.pixdroid.app.ui.components.IconBubble
import com.pixdroid.app.ui.components.PixCard
import com.pixdroid.app.ui.components.SectionHeader
import com.pixdroid.app.ui.components.clickableNoRipple
import com.pixdroid.app.ui.icons.PixIcon
import com.pixdroid.app.ui.icons.PixSymbols
import com.pixdroid.app.ui.navigation.Routes

@Composable
fun SettingsHomeScreen(viewModel: AppViewModel, nav: PixNavigator) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val credits by viewModel.credits.collectAsStateWithLifecycle()
    val hasKey = viewModel.hasApiKey()

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp)
    ) {
        Spacer(Modifier.height(18.dp))
        Text("Settings", style = MaterialTheme.typography.displaySmall)
        Spacer(Modifier.height(14.dp))

        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .clickable { nav.to(Routes.PROFILE) }
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier.size(56.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                val avatar = profile?.avatarUri
                if (!avatar.isNullOrBlank()) {
                    AsyncImage(model = avatar, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                } else {
                    PixIcon(PixSymbols.Person, null, size = 26.dp, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(profile?.displayName ?: "Creator", style = MaterialTheme.typography.titleLarge)
                Text("Local profile, never uploaded", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            PixIcon(PixSymbols.ChevronRight, null, size = 20.dp)
        }

        Spacer(Modifier.height(12.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(
                    if (hasKey) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.tertiaryContainer
                )
                .clickable { nav.to(Routes.API_CONFIG) }
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            com.pixdroid.app.core.designsystem.ShapeBadge(
                if (hasKey) com.pixdroid.app.core.designsystem.PixShapes.Burst else com.pixdroid.app.core.designsystem.PixShapes.Key,
                48.dp,
                if (hasKey) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary
            ) {
                PixIcon(
                    if (hasKey) PixSymbols.CheckCircle else PixSymbols.Key, null,
                    size = 22.dp, filled = true,
                    tint = if (hasKey) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onTertiary
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    if (hasKey) "VModel key connected" else "Add your VModel API key",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    if (hasKey) viewModel.apiKeyMasked() else "Add your own key to start generating",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                if (!hasKey) "Add" else if (credits.credits != null) "%.2f".format(credits.credits) else "Manage",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
        }

        Spacer(Modifier.height(20.dp))
        Text("Craft", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            QuickTile("Appearance", PixSymbols.Palette, Modifier.weight(1f)) { nav.to(Routes.APPEARANCE) }
            QuickTile("Generation", PixSymbols.Tune, Modifier.weight(1f)) { nav.to(Routes.GENERATION) }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            QuickTile("Batch", PixSymbols.Layers, Modifier.weight(1f)) { nav.to(Routes.BATCH_SETTINGS) }
            QuickTile("Enhance", PixSymbols.HighQuality, Modifier.weight(1f)) { nav.to(Routes.ENHANCEMENT_SETTINGS) }
        }

        Spacer(Modifier.height(20.dp))
        SettingsGroup("Images & storage") {
            SettingsLink(PixSymbols.Storage, "Storage & filenames", settings.storage.resultsFolder) { nav.to(Routes.STORAGE) }
            SettingsLink(PixSymbols.Photo, "Gallery", "Grid, sort and viewer") { nav.to(Routes.GALLERY) }
            SettingsLink(PixSymbols.Zip, "Export", "ZIP limit, compression, metadata") { nav.to(Routes.EXPORT_SETTINGS) }
            SettingsLink(PixSymbols.Reference, "Reference editing", "Identity and composition") {
                nav.to(Routes.REFERENCE_SETTINGS)
            }
        }

        SettingsGroup("Automation") {
            SettingsLink(PixSymbols.Queue, "Background & queue", "Recovery, battery, resume") { nav.to(Routes.BACKGROUND) }
            SettingsLink(PixSymbols.Wifi, "Network", "Timeouts, polling, retries") { nav.to(Routes.NETWORK) }
            SettingsLink(PixSymbols.Notifications, "Notifications", "Progress, alerts, sound") { nav.to(Routes.NOTIFICATIONS) }
            SettingsLink(PixSymbols.Credit, "Credits", "Price per task and warnings") { nav.to(Routes.CREDITS) }
        }

        SettingsGroup("Privacy & security") {
            SettingsLink(PixSymbols.Lock, "Privacy", "App lock, PIN, history") { nav.to(Routes.PRIVACY) }
            SettingsLink(PixSymbols.Key, "API configuration", viewModel.apiKeyMasked()) { nav.to(Routes.API_CONFIG) }
            SettingsLink(PixSymbols.Developer, "Advanced", "Model, thresholds, developer options") { nav.to(Routes.ADVANCED) }
        }

        SettingsGroup("Pixdroid") {
            SettingsLink(PixSymbols.Tune, "Presets", "Built-in and custom recipes") { nav.to(Routes.SETTINGS_PRESETS) }
            SettingsLink(PixSymbols.Analytics, "Statistics", "Lifetime activity") { nav.to(Routes.STATISTICS) }
            SettingsLink(PixSymbols.Restore, "Import & export", "Preferences without credentials") { nav.to(Routes.IMPORT_EXPORT) }
            SettingsLink(PixSymbols.Help, "Help", "Permissions and troubleshooting") { nav.to(Routes.HELP) }
            SettingsLink(PixSymbols.Download, "Updates & about", "Version ${BuildConfig.VERSION_NAME}") { nav.to(Routes.ABOUT) }
        }

        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun QuickTile(label: String, icon: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(
        modifier
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconBubble(icon, size = 36)
        Spacer(Modifier.width(10.dp))
        Text(label, style = MaterialTheme.typography.titleSmall)
    }
}
