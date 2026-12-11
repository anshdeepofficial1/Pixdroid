package com.pixdroid.app.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pixdroid.app.core.model.CreateMode
import com.pixdroid.app.core.model.label
import com.pixdroid.app.core.model.subtitle
import com.pixdroid.app.ui.AppViewModel
import com.pixdroid.app.ui.PixNavigator
import com.pixdroid.app.ui.components.GradientOrb
import com.pixdroid.app.ui.components.clickableNoRipple
import com.pixdroid.app.ui.icons.PixIcon
import com.pixdroid.app.ui.icons.PixSymbols
import com.pixdroid.app.ui.navigation.Routes

@Composable
fun CreateHubScreen(viewModel: AppViewModel, nav: PixNavigator) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val credits by viewModel.credits.collectAsStateWithLifecycle()
    val presets by viewModel.presets.collectAsStateWithLifecycle()

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp)
    ) {
        Spacer(Modifier.height(18.dp))
        Text("Create", style = MaterialTheme.typography.displaySmall)
        Spacer(Modifier.height(4.dp))
        Text(
            "One model, four workflows. Everything is local-first.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(18.dp))

        Box(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(
                    Brush.linearGradient(
                        listOf(
                            MaterialTheme.colorScheme.primary,
                            MaterialTheme.colorScheme.tertiary
                        )
                    )
                )
        ) {
            GradientOrb(Modifier.align(Alignment.TopEnd), size = 170)
            Column(Modifier.padding(22.dp)) {
                Text("Active preset", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f))
                Spacer(Modifier.height(6.dp))
                val active = presets.firstOrNull { it.id == settings.defaultPresetByMode[CreateMode.SINGLE.name] }
                    ?: presets.firstOrNull { it.isBuiltIn }
                Text(active?.name ?: "Maximum Quality", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onPrimary)
                Spacer(Modifier.height(6.dp))
                Text(
                    "${settings.generation.resolution.let { if (it == 0) "1K" else if (it == 1) "2K" else "4K" }}   " +
                        "%.1f MP   %d steps".format(settings.generation.megapixels, settings.generation.steps),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                )
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HubPill("${credits.credits?.let { "%.2f".format(it) } ?: " "} credits")
                    HubPill("${presets.size} presets")
                }
            }
        }

        Spacer(Modifier.height(20.dp))
        Text("Workflows", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(10.dp))

        ModeTile(
            mode = CreateMode.SINGLE,
            icon = PixSymbols.Photo,
            onClick = { nav.to(Routes.SINGLE) }
        )
        Spacer(Modifier.height(10.dp))
        ModeTile(
            mode = CreateMode.BATCH,
            icon = PixSymbols.Layers,
            onClick = { nav.to(Routes.BATCH) },
            badge = "Up to ${settings.batch.maxBatchSize} images"
        )
        Spacer(Modifier.height(10.dp))
        ModeTile(
            mode = CreateMode.REFERENCE,
            icon = PixSymbols.Compare,
            onClick = { nav.to(Routes.REFERENCE) }
        )
        Spacer(Modifier.height(10.dp))
        ModeTile(
            mode = CreateMode.ENHANCE,
            icon = PixSymbols.HighQuality,
            onClick = { nav.to(Routes.ENHANCE) }
        )

        Spacer(Modifier.height(20.dp))
        Row(
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .clickableNoRipple { nav.to(Routes.PRESETS) }
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PixIcon(PixSymbols.Tune, null, size = 22.dp, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.size(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Presets", style = MaterialTheme.typography.titleSmall)
                Text("Maximum Quality, Credit Saver, Fast, Character Consistency", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            PixIcon(PixSymbols.ChevronRight, null, size = 20.dp)
        }
        Spacer(Modifier.height(28.dp))
    }
}

@Composable
private fun HubPill(text: String) {
    Text(
        text,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.16f))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onPrimary
    )
}

@Composable
private fun ModeTile(
    mode: CreateMode,
    icon: String,
    onClick: () -> Unit,
    badge: String? = null
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .clickableNoRipple(onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(46.dp).clip(RoundedCornerShape(15.dp))
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            PixIcon(icon, null, size = 22.dp, tint = MaterialTheme.colorScheme.onPrimaryContainer, filled = true)
        }
        Spacer(Modifier.size(14.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(mode.label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                if (badge != null) {
                    Spacer(Modifier.size(8.dp))
                    Text(
                        badge,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(MaterialTheme.colorScheme.tertiaryContainer)
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
            }
            Text(mode.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        PixIcon(PixSymbols.ChevronRight, null, size = 20.dp, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
