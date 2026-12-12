package com.pixdroid.app.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pixdroid.app.core.model.AnimationIntensity
import com.pixdroid.app.core.model.CreateMode
import com.pixdroid.app.core.model.Density
import com.pixdroid.app.core.model.FailedPanelRetry
import com.pixdroid.app.core.model.OutputFormat
import com.pixdroid.app.core.model.PairCompatibility
import com.pixdroid.app.core.model.PairOrientation
import com.pixdroid.app.core.model.ProcessingPolicy
import com.pixdroid.app.core.model.ThemeMode
import com.pixdroid.app.core.model.label
import com.pixdroid.app.ui.AppViewModel
import com.pixdroid.app.ui.PixNavigator
import com.pixdroid.app.ui.components.Chip
import com.pixdroid.app.ui.components.InfoNote
import com.pixdroid.app.ui.components.SliderRow
import com.pixdroid.app.ui.components.SwitchRow
import com.pixdroid.app.ui.components.clickableNoRipple
import com.pixdroid.app.ui.icons.PixSymbols
import kotlinx.coroutines.launch

@Composable
fun AppearanceScreen(viewModel: AppViewModel, nav: PixNavigator) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val a = settings.appearance
    val scope = rememberCoroutineScope()
    val accents = listOf(
        0xFF5B3FD1 to "Violet",
        0xFF7C4DFF to "Iris",
        0xFF9A5C85 to "Mauve",
        0xFF2E6F5E to "Jade",
        0xFFB2543C to "Clay",
        0xFF2F5FA6 to "Ocean"
    )

    SettingsScaffold(
        "Appearance", "Theme, colour and motion", nav::back,
        onReset = { scope.launch { viewModel.resetSection("appearance") } }
    ) {
        SettingsGroup("Theme") {
            OptionRow(
                "Mode",
                listOf(
                    ThemeMode.SYSTEM.name to "System",
                    ThemeMode.LIGHT.name to "Light",
                    ThemeMode.DARK.name to "Dark",
                    ThemeMode.AMOLED.name to "AMOLED"
                ),
                a.theme,
                { viewModel.updateSettings { s -> s.copy(appearance = s.appearance.copy(theme = it)) } },
                subtitle = "AMOLED uses true black surfaces"
            )
            SwitchRow(
                "Dynamic colour", a.dynamicColor,
                { viewModel.updateSettings { s -> s.copy(appearance = s.appearance.copy(dynamicColor = it)) } },
                subtitle = "Uses your wallpaper palette on Android 12+",
                icon = PixSymbols.Palette
            )
        }
        Spacer(Modifier.height(4.dp))
        SettingsGroup("Accent") {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(vertical = 6.dp)) {
                accents.forEach { (value, name) ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color(value))
                                .then(
                                    if (a.accentArgb == value) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                    else Modifier
                                )
                                .clickableNoRipple {
                                    viewModel.updateSettings { s -> s.copy(appearance = s.appearance.copy(accentArgb = value)) }
                                }
                        )
                        Text(name, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 4.dp))
                    }
                }
            }
            Text(
                "Accent applies when dynamic colour is off.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(4.dp))
        SettingsGroup("Layout") {
            OptionRow(
                "Density",
                listOf(Density.COMPACT.name to "Compact", Density.DEFAULT.name to "Default", Density.COMFORTABLE.name to "Roomy"),
                a.density,
                { viewModel.updateSettings { s -> s.copy(appearance = s.appearance.copy(density = it)) } }
            )
            SliderRow(
                "Text size", a.fontScale,
                { viewModel.updateSettings { s -> s.copy(appearance = s.appearance.copy(fontScale = it)) } },
                "%.0f%%".format(a.fontScale * 100),
                range = 0.85f..1.3f
            )
            SwitchRow(
                "Adaptive layouts", a.adaptiveLayouts,
                { viewModel.updateSettings { s -> s.copy(appearance = s.appearance.copy(adaptiveLayouts = it)) } },
                subtitle = "Uses wider grids and side panels on large screens",
                icon = PixSymbols.AspectRatio
            )
        }
        Spacer(Modifier.height(4.dp))
        SettingsGroup("Motion") {
            OptionRow(
                "Animation intensity",
                listOf(
                    AnimationIntensity.FULL.name to "Full",
                    AnimationIntensity.REDUCED.name to "Reduced",
                    AnimationIntensity.NONE.name to "None"
                ),
                a.animationIntensity,
                { viewModel.updateSettings { s -> s.copy(appearance = s.appearance.copy(animationIntensity = it)) } }
            )
            SwitchRow(
                "Remove animations", a.reducedMotion,
                { viewModel.updateSettings { s -> s.copy(appearance = s.appearance.copy(reducedMotion = it)) } },
                subtitle = "Overrides the intensity setting"
            )
            SwitchRow(
                "Haptics", a.haptics,
                { viewModel.updateSettings { s -> s.copy(appearance = s.appearance.copy(haptics = it)) } },
                subtitle = "Light feedback on primary actions",
                icon = PixSymbols.TouchApp
            )
        }
        ResetHint("Reset restores system theme, dynamic colour and default density.")
    }
}

@Composable
fun GenerationScreen(viewModel: AppViewModel, nav: PixNavigator) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val g = settings.generation
    val scope = rememberCoroutineScope()

    SettingsScaffold(
        "Generation", "Defaults for new edits", nav::back,
        onReset = { scope.launch { viewModel.resetSection("generation") } }
    ) {
        SettingsGroup("Workflow") {
            OptionRow(
                "Default mode",
                CreateMode.values().map { it.name to it.label },
                g.defaultMode,
                { viewModel.updateSettings { s -> s.copy(generation = s.generation.copy(defaultMode = it)) } }
            )
        }
        SettingsGroup("Quality") {
            OptionRow(
                "Result resolution",
                listOf("0" to "1K", "1" to "2K", "2" to "4K"),
                g.resolution.toString(),
                { viewModel.updateSettings { s -> s.copy(generation = s.generation.copy(resolution = it.toInt())) } },
                subtitle = "Provider-side resolution request"
            )
            SliderRow(
                "Megapixels", g.megapixels,
                { viewModel.updateSettings { s -> s.copy(generation = s.generation.copy(megapixels = it)) } },
                "%.1f MP".format(g.megapixels), range = 0.5f..4f, steps = 6
            )
            SliderRow(
                "Steps", g.steps.toFloat(),
                { viewModel.updateSettings { s -> s.copy(generation = s.generation.copy(steps = it.toInt())) } },
                "${g.steps}", range = 1f..20f, steps = 18,
                subtitle = "Higher can improve fidelity at a time cost"
            )
            OptionRow(
                "Format",
                listOf(OutputFormat.PNG.name to "PNG", OutputFormat.JPG.name to "JPG"),
                g.format,
                { viewModel.updateSettings { s -> s.copy(generation = s.generation.copy(format = it)) } }
            )
            if (g.format == OutputFormat.JPG.name) {
                SliderRow(
                    "JPEG quality", g.jpegQuality.toFloat(),
                    { viewModel.updateSettings { s -> s.copy(generation = s.generation.copy(jpegQuality = it.toInt())) } },
                    "${g.jpegQuality}", range = 60f..100f, steps = 39
                )
            }
        }
        SettingsGroup("Framing") {
            OptionRow(
                "Aspect ratio",
                listOf("default" to "Auto", "1:1" to "1:1", "3:2" to "3:2", "2:3" to "2:3", "4:3" to "4:3", "16:9" to "16:9"),
                g.aspect,
                { viewModel.updateSettings { s -> s.copy(generation = s.generation.copy(aspect = it)) } }
            )
            SwitchRow(
                "Preserve original aspect", g.preserveAspect,
                { viewModel.updateSettings { s -> s.copy(generation = s.generation.copy(preserveAspect = it)) } },
                subtitle = "Requests no aspect change for single edits"
            )
            SwitchRow(
                "Preserve composition", settings.batch.preserveComposition,
                { viewModel.updateSettings { s -> s.copy(batch = s.batch.copy(preserveComposition = it)) } },
                subtitle = "Adds framing-preservation instructions to prompts"
            )
        }
        SettingsGroup("Prompt") {
            SwitchRow(
                "Optimise prompts", g.promptOptimization,
                { viewModel.updateSettings { s -> s.copy(generation = s.generation.copy(promptOptimization = it)) } },
                subtitle = "Adds structure and preservation guidance",
                icon = PixSymbols.AutoAwesome
            )
            SwitchRow(
                "Remember last prompt", g.rememberPrompt,
                { viewModel.updateSettings { s -> s.copy(generation = s.generation.copy(rememberPrompt = it)) } },
                icon = PixSymbols.History
            )
            SwitchRow(
                "Remember session", g.rememberSession,
                { viewModel.updateSettings { s -> s.copy(generation = s.generation.copy(rememberSession = it)) } },
                subtitle = "Keeps drafts across app restarts"
            )
            com.pixdroid.app.ui.screens.PromptField(
                g.defaultPrompt,
                { value -> viewModel.updateSettings { s -> s.copy(generation = s.generation.copy(defaultPrompt = value)) } },
                label = "Default prompt"
            )
        }
        SettingsGroup("Saving") {
            SwitchRow(
                "Auto-save results", g.autoSave,
                { viewModel.updateSettings { s -> s.copy(generation = s.generation.copy(autoSave = it)) } },
                subtitle = "Publishes to Pictures/Pixdroid as soon as a task finishes",
                icon = PixSymbols.Save
            )
        }
    }
}

@Composable
fun BatchSettingsScreen(viewModel: AppViewModel, nav: PixNavigator) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val b = settings.batch
    val scope = rememberCoroutineScope()

    SettingsScaffold(
        "Batch & pairing", "Queue width and pairing rules", nav::back,
        onReset = { scope.launch { viewModel.resetSection("batch") } }
    ) {
        SettingsGroup("Smart Pairing") {
            SwitchRow(
                "Enable Smart Pairing", b.smartPairing,
                { viewModel.updateSettings { s -> s.copy(batch = s.batch.copy(smartPairing = it)) } },
                subtitle = "Two compatible photos share one provider task",
                icon = PixSymbols.Merge
            )
            OptionRow(
                "Orientation",
                listOf(
                    PairOrientation.AUTO.name to "Auto",
                    PairOrientation.HORIZONTAL.name to "Side by side",
                    PairOrientation.VERTICAL.name to "Stacked"
                ),
                b.pairingOrientation,
                { viewModel.updateSettings { s -> s.copy(batch = s.batch.copy(pairingOrientation = it)) } }
            )
            OptionRow(
                "Compatibility",
                listOf(PairCompatibility.RELATIVE.name to "Relative", PairCompatibility.STRICT.name to "Strict"),
                b.compatibility,
                { viewModel.updateSettings { s -> s.copy(batch = s.batch.copy(compatibility = it)) } },
                subtitle = "Relative allows small aspect differences, padded without cropping"
            )
            SwitchRow(
                "Validate panels", b.validatePanels,
                { viewModel.updateSettings { s -> s.copy(batch = s.batch.copy(validatePanels = it)) } },
                subtitle = "Perceptual check compares each panel with its source"
            )
            SwitchRow(
                "Detect unchanged panels", b.detectUnchanged,
                { viewModel.updateSettings { s -> s.copy(batch = s.batch.copy(detectUnchanged = it)) } },
                subtitle = "Flags a panel that appears untouched"
            )
            OptionRow(
                "Failed panel handling",
                listOf(
                    FailedPanelRetry.AUTO.name to "Auto retry",
                    FailedPanelRetry.MANUAL.name to "Ask me",
                    FailedPanelRetry.NEVER.name to "Never"
                ),
                b.failedPanelRetry,
                { viewModel.updateSettings { s -> s.copy(batch = s.batch.copy(failedPanelRetry = it)) } }
            )
            InfoNote("Odd images are always processed individually. No selection is ever silently discarded.")
        }
        SettingsGroup("Processing policy") {
            OptionRow(
                "Default policy",
                listOf(ProcessingPolicy.CREDIT_SAVER.name to "Credit Saver", ProcessingPolicy.MAX_QUALITY.name to "Max Quality"),
                b.policy,
                { viewModel.updateSettings { s -> s.copy(batch = s.batch.copy(policy = it)) } },
                subtitle = "Max Quality disables pairing to keep every image independent"
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0xFFFFFFFF to "White", 0xFF000000 to "Black", 0xFF5B3FD1 to "Violet").forEach { (value, name) ->
                    Chip(name, b.paddingColorArgb == value, {
                        viewModel.updateSettings { s -> s.copy(batch = s.batch.copy(paddingColorArgb = value)) }
                    })
                }
            }
            Text(
                "Padding fills the unused canvas area when paired photos differ in aspect.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp)
            )
        }
        SettingsGroup("Concurrency") {
            SliderRow(
                "Concurrent provider tasks", b.maxTasks.toFloat(),
                { viewModel.updateSettings { s -> s.copy(batch = s.batch.copy(maxTasks = it.toInt())) } },
                "${b.maxTasks}", range = 1f..12f, steps = 10,
                subtitle = "Default 8"
            )
            SliderRow(
                "Parallel uploads", b.maxUploads.toFloat(),
                { viewModel.updateSettings { s -> s.copy(batch = s.batch.copy(maxUploads = it.toInt())) } },
                "${b.maxUploads}", range = 1f..6f, steps = 4, subtitle = "Default 2"
            )
            SliderRow(
                "Parallel downloads", b.maxDownloads.toFloat(),
                { viewModel.updateSettings { s -> s.copy(batch = s.batch.copy(maxDownloads = it.toInt())) } },
                "${b.maxDownloads}", range = 1f..6f, steps = 4, subtitle = "Default 2"
            )
            SliderRow(
                "Local workers", b.localWorkers.toFloat(),
                { viewModel.updateSettings { s -> s.copy(batch = s.batch.copy(localWorkers = it.toInt())) } },
                "${b.localWorkers}", range = 1f..4f, steps = 2, subtitle = "Default 1; image decoding is memory hungry"
            )
        }
        SettingsGroup("Limits") {
            SliderRow(
                "Maximum batch size", b.maxBatchSize.coerceIn(10, 50).toFloat(),
                { viewModel.updateSettings { s -> s.copy(batch = s.batch.copy(maxBatchSize = it.toInt())) } },
                "${b.maxBatchSize.coerceAtMost(50)} images", range = 10f..50f, steps = 3
            )
            SwitchRow(
                "Keep combined canvas", settings.storage.keepCombined,
                { value -> viewModel.updateSettings { s -> s.copy(storage = s.storage.copy(keepCombined = value)) } },
                subtitle = "Saves the paired canvas alongside split panels"
            )
        }
    }
}

@Composable
fun ReferenceSettingsScreen(viewModel: AppViewModel, nav: PixNavigator) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val r = settings.reference
    val scope = rememberCoroutineScope()

    SettingsScaffold(
        "Reference editing", "Identity and composition", nav::back,
        onReset = { scope.launch { viewModel.resetSection("reference") } }
    ) {
        SettingsGroup {
            SwitchRow("Keep the same face", r.sameFace, { viewModel.updateSettings { s -> s.copy(reference = s.reference.copy(sameFace = it)) } }, icon = PixSymbols.Person)
            SwitchRow("Keep the same pose", r.samePose, { viewModel.updateSettings { s -> s.copy(reference = s.reference.copy(samePose = it)) } }, icon = PixSymbols.CropFree)
            SwitchRow("Identity preservation", r.identityPreservation, { viewModel.updateSettings { s -> s.copy(reference = s.reference.copy(identityPreservation = it)) } }, subtitle = "Adds explicit identity instructions to the prompt")
            SwitchRow("Composition preservation", r.compositionPreservation, { viewModel.updateSettings { s -> s.copy(reference = s.reference.copy(compositionPreservation = it)) } }, subtitle = "Keeps framing, crop and camera angle")
            SwitchRow("Remember last reference", r.rememberReference, { viewModel.updateSettings { s -> s.copy(reference = s.reference.copy(rememberReference = it)) } }, subtitle = "Reuses the same style reference next time")
            SwitchRow("Optimise prompt", r.promptOptimization, { viewModel.updateSettings { s -> s.copy(reference = s.reference.copy(promptOptimization = it)) } }, icon = PixSymbols.AutoAwesome)
        }
        ResetHint("Reference edits still send two images: one subject, one style.")
    }
}

@Composable
fun EnhancementSettingsScreen(viewModel: AppViewModel, nav: PixNavigator) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val e = settings.enhancement
    val scope = rememberCoroutineScope()

    SettingsScaffold(
        "Enhancement", "On-device or VModel AI", nav::back,
        onReset = { scope.launch { viewModel.resetSection("enhancement") } }
    ) {
        SettingsGroup("Engine") {
            OptionRow(
                "Default engine",
                listOf("LOCAL" to "On-device", "AI" to "VModel AI"),
                e.engine,
                { viewModel.updateSettings { s -> s.copy(enhancement = s.enhancement.copy(engine = it)) } }
            )
            InfoNote(
                "On-device enhancement resamples and sharpens; it never invents detail and is not labelled AI. " +
                    "AI enhancement uses your key and credits."
            )
            OptionRow(
                "Scale factor",
                listOf("1" to "1x", "2" to "2x", "3" to "3x", "4" to "4x"),
                e.factor.toString(),
                { viewModel.updateSettings { s -> s.copy(enhancement = s.enhancement.copy(factor = it.toInt())) } }
            )
            OptionRow(
                "Output format",
                listOf(OutputFormat.PNG.name to "PNG", OutputFormat.JPG.name to "JPG"),
                e.format,
                { viewModel.updateSettings { s -> s.copy(enhancement = s.enhancement.copy(format = it)) } }
            )
        }
        SettingsGroup("Behaviour") {
            SwitchRow("Keep the original", e.preserveOriginal, { viewModel.updateSettings { s -> s.copy(enhancement = s.enhancement.copy(preserveOriginal = it)) } }, subtitle = "Originals are never overwritten")
            SwitchRow("Auto-enhance new results", e.autoEnhance, { viewModel.updateSettings { s -> s.copy(enhancement = s.enhancement.copy(autoEnhance = it)) } }, subtitle = "Queues an enhancement after a result is saved")
            SliderRow(
                "Local concurrency", e.concurrency.toFloat(),
                { viewModel.updateSettings { s -> s.copy(enhancement = s.enhancement.copy(concurrency = it.toInt())) } },
                "${e.concurrency}", range = 1f..4f, steps = 2
            )
        }
        SettingsGroup("AI prompt") {
            com.pixdroid.app.ui.screens.PromptField(
                e.aiPrompt,
                { value -> viewModel.updateSettings { s -> s.copy(enhancement = s.enhancement.copy(aiPrompt = value)) } },
                label = "Preservation prompt"
            )
        }
    }
}
