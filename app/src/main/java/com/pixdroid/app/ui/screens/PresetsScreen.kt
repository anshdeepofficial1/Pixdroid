package com.pixdroid.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pixdroid.app.core.model.CreateMode
import com.pixdroid.app.core.model.OutputFormat
import com.pixdroid.app.core.model.PresetConfig
import com.pixdroid.app.core.model.ProcessingPolicy
import com.pixdroid.app.ui.AppViewModel
import com.pixdroid.app.ui.PixNavigator
import com.pixdroid.app.ui.common.PixTopBar
import com.pixdroid.app.ui.components.Chip
import com.pixdroid.app.ui.components.IconAction
import com.pixdroid.app.ui.components.InfoNote
import com.pixdroid.app.ui.components.PixCard
import com.pixdroid.app.ui.components.PrimaryButton
import com.pixdroid.app.ui.components.SectionHeader
import com.pixdroid.app.ui.components.SecondaryButton
import com.pixdroid.app.ui.components.SliderRow
import com.pixdroid.app.ui.components.SwitchRow
import com.pixdroid.app.ui.components.clickableNoRipple
import com.pixdroid.app.ui.icons.PixIcon
import com.pixdroid.app.ui.icons.PixSymbols
import com.pixdroid.app.ui.navigation.Routes
import kotlinx.coroutines.launch

@Composable
fun PresetsScreen(viewModel: AppViewModel, nav: PixNavigator, pickForUse: Boolean = false) {
    val presets by viewModel.presets.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var importing by remember { mutableStateOf(false) }
    var importText by remember { mutableStateOf("") }

    Column(Modifier.fillMaxSize()) {
        PixTopBar(
            "Presets",
            onBack = { nav.back() },
            subtitle = "Capture a complete look once",
            actions = {
                IconAction(PixSymbols.Add, "New preset") { nav.to(Routes.presetEditor()) }
            }
        )
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            item {
                InfoNote("Applying a preset updates your saved generation defaults. It never rewrites an already submitted task.")
            }
            items(presets, key = { it.id }) { preset ->
                val c = preset.config
                Column(
                    Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .clickableNoRipple {
                            viewModel.updateSettings { s ->
                                s.copy(
                                    generation = s.generation.copy(
                                        resolution = c.resolution,
                                        megapixels = c.megapixels,
                                        steps = c.steps,
                                        format = c.format,
                                        aspect = c.aspect,
                                        sameFace = c.sameFace,
                                        samePose = c.samePose
                                    ),
                                    batch = s.batch.copy(
                                        smartPairing = c.smartPairing,
                                        policy = c.policy
                                    )
                                )
                            }
                            if (pickForUse) nav.back()
                        }
                        .padding(16.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(preset.name, style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(3.dp))
                            Text(
                                "${if (c.resolution == 0) "1K" else if (c.resolution == 1) "2K" else "4K"}   " +
                                    "%.1f MP   %d steps   %s".format(c.megapixels, c.steps, c.format),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (preset.isBuiltIn) {
                            Text(
                                "Built-in",
                                modifier = Modifier.clip(RoundedCornerShape(50.dp))
                                    .background(MaterialTheme.colorScheme.secondaryContainer)
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                        IconAction(PixSymbols.Share, "Export preset") {
                            val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(
                                    android.content.Intent.EXTRA_TEXT,
                                    viewModel.container.presets.export(preset)
                                )
                            }
                            context.startActivity(android.content.Intent.createChooser(intent, "Export preset"))
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Chip(ProcessingPolicy.valueOf(c.policy).name.lowercase().replace('_', ' '), false, {})
                        SecondaryButton("Edit", { nav.to(Routes.presetEditor(preset.id)) })
                        if (!preset.isBuiltIn) {
                            SecondaryButton("Delete", { viewModel.deletePreset(preset.id) })
                        }
                    }
                }
            }
            item {
                Spacer(Modifier.height(6.dp))
                SecondaryButton("Import preset JSON", { importing = true }, icon = PixSymbols.UploadFile)
                Spacer(Modifier.height(20.dp))
            }
        }
    }

    if (importing) {
        AlertDialog(
            onDismissRequest = { importing = false },
            title = { Text("Import preset") },
            text = {
                OutlinedTextField(
                    value = importText,
                    onValueChange = { importText = it },
                    label = { Text("Paste preset JSON") },
                    minLines = 4,
                    maxLines = 8
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    runCatching {
                        val config = viewModel.container.presets.importPreset("Imported preset", importText)
                        viewModel.savePreset("Imported preset", config)
                    }
                    importText = ""
                    importing = false
                }) { Text("Import") }
            },
            dismissButton = { TextButton(onClick = { importing = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun PresetEditorScreen(viewModel: AppViewModel, nav: PixNavigator, presetId: String) {
    val presets by viewModel.presets.collectAsStateWithLifecycle()
    val existing = presets.firstOrNull { it.id == presetId }
    var name by remember(existing?.id) { mutableStateOf(existing?.name ?: "Custom preset") }
    var config by remember(existing?.id) {
        mutableStateOf(
            existing?.config ?: PresetConfig()
        )
    }

    Column(Modifier.fillMaxSize()) {
        PixTopBar(
            if (existing == null) "New preset" else "Edit preset",
            onBack = { nav.back() },
            subtitle = "Complete, reproducible quality recipe"
        )
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp)
        ) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Preset name") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(18.dp)
            )
            Spacer(Modifier.height(14.dp))
            PixCard {
                Text("Resolution", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0 to "1K", 1 to "2K", 2 to "4K").forEach { (value, label) ->
                        Chip(label, config.resolution == value, { config = config.copy(resolution = value) })
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text("Format", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip("PNG", config.format == OutputFormat.PNG.name, { config = config.copy(format = OutputFormat.PNG.name) })
                    Chip("JPG", config.format == OutputFormat.JPG.name, { config = config.copy(format = OutputFormat.JPG.name) })
                }
                Spacer(Modifier.height(12.dp))
                SliderRow(
                    "Megapixels", config.megapixels,
                    { config = config.copy(megapixels = it) },
                    "%.1f MP".format(config.megapixels),
                    range = 0.5f..4f, steps = 6
                )
                SliderRow(
                    "Steps", config.steps.toFloat(),
                    { config = config.copy(steps = it.toInt()) },
                    "${config.steps}", range = 1f..20f, steps = 18
                )
                Spacer(Modifier.height(8.dp))
                Text("Aspect", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("default", "1:1", "3:2", "2:3", "4:3", "16:9").forEach { aspect ->
                        Chip(if (aspect == "default") "Auto" else aspect, config.aspect == aspect, {
                            config = config.copy(aspect = aspect)
                        })
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            PixCard {
                SwitchRow("Smart Pairing", config.smartPairing, { config = config.copy(smartPairing = it) }, icon = PixSymbols.Merge,
                    subtitle = "Only applies to Batch")
                SwitchRow("Same face", config.sameFace, { config = config.copy(sameFace = it) }, icon = PixSymbols.Person)
                SwitchRow("Same pose", config.samePose, { config = config.copy(samePose = it) }, icon = PixSymbols.CropFree)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(ProcessingPolicy.CREDIT_SAVER to "Credit Saver", ProcessingPolicy.MAX_QUALITY to "Max Quality").forEach { (p, label) ->
                        Chip(label, config.policy == p.name, { config = config.copy(policy = p.name) })
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (existing != null && existing.isBuiltIn) {
                    infoBanner("Built-in presets are read-only. Saving creates a custom copy.")
                }
            }
            Spacer(Modifier.height(20.dp))
        }
        Row(Modifier.padding(18.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PrimaryButton(
                "Save preset",
                {
                    viewModel.savePreset(name, config, if (existing?.isBuiltIn == true) null else existing?.id)
                    nav.back()
                },
                Modifier.weight(1f),
                icon = PixSymbols.Save
            )
            if (!existing?.isBuiltIn.orTrue()) {
                SecondaryButton("Delete", {
                    existing?.let { viewModel.deletePreset(it.id) }
                    nav.back()
                }, icon = PixSymbols.Delete)
            }
        }
    }
}

@Composable
private fun infoBanner(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

private fun Boolean?.orTrue(): Boolean = this ?: true
