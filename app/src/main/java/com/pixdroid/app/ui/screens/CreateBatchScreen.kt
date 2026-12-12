package com.pixdroid.app.ui.screens

import android.net.Uri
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pixdroid.app.core.model.CreateMode
import com.pixdroid.app.core.model.GenerationConfig
import com.pixdroid.app.core.model.PairCompatibility
import com.pixdroid.app.core.model.PairOrientation
import com.pixdroid.app.ui.AppViewModel
import com.pixdroid.app.ui.PixNavigator
import com.pixdroid.app.ui.common.PixTopBar
import com.pixdroid.app.ui.common.rememberImagePicker
import com.pixdroid.app.ui.components.Chip
import com.pixdroid.app.ui.components.InfoNote
import com.pixdroid.app.ui.components.PixCard
import com.pixdroid.app.ui.components.SectionHeader
import com.pixdroid.app.ui.components.SwitchRow
import com.pixdroid.app.ui.components.clickableNoRipple
import com.pixdroid.app.ui.icons.PixIcon
import com.pixdroid.app.ui.icons.PixSymbols
import com.pixdroid.app.ui.navigation.Routes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun CreateBatchScreen(viewModel: AppViewModel, nav: PixNavigator) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val preparedPrompt by viewModel.preparedPrompt.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val max = settings.batch.maxBatchSize.coerceIn(1, 50)
    var uris by rememberSaveable(
        stateSaver = Saver(
            save = { ArrayList(it.map(Uri::toString)) },
            restore = { saved -> saved.map(Uri::parse) }
        )
    ) { mutableStateOf<List<Uri>>(emptyList()) }
    var prompt by rememberSaveable { mutableStateOf("") }
    var config by remember { mutableStateOf(GenerationConfig.from(settings, CreateMode.BATCH)) }
    var submitting by remember { mutableStateOf(false) }
    var plannedTasks by remember { mutableStateOf<Int?>(null) }
    var plannedPairs by remember { mutableStateOf(0) }
    var planning by remember { mutableStateOf(false) }

    LaunchedEffect(preparedPrompt) {
        preparedPrompt?.takeIf { it.isNotBlank() }?.let {
            prompt = it
            viewModel.consumePreparedPrompt()
        }
    }

    val pick = rememberImagePicker(multiple = true, maxItems = 50) { picked ->
        uris = (uris + picked).distinctBy { it.toString() }.take(max)
    }

    LaunchedEffect(uris, config.smartPairing, settings.batch.pairingOrientation, settings.batch.compatibility) {
        if (uris.isEmpty()) {
            plannedTasks = null
            plannedPairs = 0
            return@LaunchedEffect
        }
        planning = true
        val outcome = withContext(Dispatchers.IO) {
            runCatching {
                val sources = uris.map { uri ->
                    val meta = viewModel.container.imageIO.inspect(uri)
                    com.pixdroid.app.engine.pairing.PairSource(uri.toString(), uri.toString(), meta.width, meta.height)
                }
                val plans = viewModel.container.pairing.plan(
                    sources = sources,
                    enabled = config.smartPairing && config.policy != "MAX_QUALITY",
                    orientationPreference = settings.batch.pairingOrientation,
                    compatibility = settings.batch.compatibility,
                    paddingArgb = config.paddingColorArgb
                )
                plans.size to plans.count { it.sourceB != null }
            }.getOrNull()
        }
        plannedTasks = outcome?.first
        plannedPairs = outcome?.second ?: 0
        planning = false
    }

    Column(Modifier.fillMaxSize()) {
        PixTopBar("Batch", onBack = { nav.back() }, subtitle = "One prompt, up to $max images")
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
        ) {
            if (uris.isEmpty()) {
                AddImagesCard("Select photos", "Pick up to $max images at once", pick, height = 200)
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${uris.size} selected", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "max $max",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.weight(1f))
                    if (uris.size < max) {
                        Text(
                            "Add more",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.clickableNoRipple(pick)
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                SelectedImageStrip(
                    uris = uris,
                    onRemove = { index -> uris = uris.toMutableList().also { it.removeAt(index) } },
                    onMove = { from, to ->
                        uris = uris.toMutableList().also { list ->
                            val item = list.removeAt(from)
                            list.add(to, item)
                        }
                    },
                    onAdd = if (uris.size < max) pick else null,
                    tileSize = 100
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "Use the arrows to reorder. Unmatched photos remain individual edits.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(18.dp))
            PromptField(
                prompt,
                { prompt = it },
                label = "One prompt for all images",
                placeholder = "e.g. Golden-hour film grade, warm highlights, consistent skin tones"
            )
            Spacer(Modifier.height(8.dp))
            InfoNote("Every image in this batch receives the same prompt. Individual prompts belong in Single mode.")

            Spacer(Modifier.height(12.dp))
            ModelSummary()
            Spacer(Modifier.height(12.dp))
            UploadMethodCard(config, settings.advanced.uploadMethod, { config = it }, { method ->
                viewModel.updateSettings { it.copy(advanced = it.advanced.copy(uploadMethod = method.name, temporaryUpload = false)) }
            }, nav)
            Spacer(Modifier.height(12.dp))
            PixCard {
                SwitchRow(
                    "Smart Pairing 2.0",
                    config.smartPairing,
                    { config = config.copy(smartPairing = it) },
                    subtitle = "Combines two compatible images into one canvas task",
                    icon = PixSymbols.Merge
                )
                SwitchRow(
                    "Validate each panel",
                    settings.batch.validatePanels,
                    { value -> viewModel.updateSettings { it.copy(batch = it.batch.copy(validatePanels = value)) } },
                    subtitle = "Independent heuristic check after splitting",
                    icon = PixSymbols.Shield
                )
                SwitchRow(
                    "Detect unchanged panels",
                    settings.batch.detectUnchanged,
                    { value -> viewModel.updateSettings { it.copy(batch = it.batch.copy(detectUnchanged = value)) } },
                    subtitle = "Flags a panel that looks untouched",
                    icon = PixSymbols.Compare
                )
                Spacer(Modifier.height(10.dp))
                Text("Orientation", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(PairOrientation.AUTO to "Auto", PairOrientation.HORIZONTAL to "Side", PairOrientation.VERTICAL to "Stack")
                        .forEach { (value, label) ->
                            Chip(label, settings.batch.pairingOrientation == value.name, {
                                viewModel.updateSettings { it.copy(batch = it.batch.copy(pairingOrientation = value.name)) }
                            })
                        }
                }
                Spacer(Modifier.height(10.dp))
                Text("Compatibility", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(PairCompatibility.RELATIVE to "Relative", PairCompatibility.STRICT to "Strict")
                        .forEach { (value, label) ->
                            Chip(label, settings.batch.compatibility == value.name, {
                                viewModel.updateSettings { it.copy(batch = it.batch.copy(compatibility = value.name)) }
                            })
                        }
                }
            }

            Spacer(Modifier.height(12.dp))
            PairingEstimate(
                images = uris.size,
                tasks = plannedTasks,
                pairs = plannedPairs,
                planning = planning,
                price = settings.credits.pricePerTaskUsd,
                smart = config.smartPairing && config.policy != "MAX_QUALITY"
            )

            Spacer(Modifier.height(12.dp))
            if (!viewModel.hasApiKey()) {
                MissingKeyNotice(nav)
                Spacer(Modifier.height(8.dp))
            }
            QualityControls(config) { config = it }
            Spacer(Modifier.height(8.dp))
            Row(
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .clickableNoRipple { nav.to(Routes.BATCH_SETTINGS) }
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PixIcon(PixSymbols.Tune, null, size = 18.dp, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(10.dp))
                Text("Concurrency: ${settings.batch.maxTasks} tasks - ${settings.batch.maxUploads} uploads - ${settings.batch.maxDownloads} downloads", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                PixIcon(PixSymbols.ChevronRight, null, size = 18.dp)
            }
            Spacer(Modifier.height(20.dp))
        }
        Box(Modifier.padding(horizontal = 18.dp, vertical = 10.dp)) {
            SubmitBar(
                label = when {
                    uris.isEmpty() -> "Select photos"
                    prompt.isBlank() -> "Add a prompt"
                    plannedTasks != null -> "Start batch - $plannedTasks tasks"
                    else -> "Start batch"
                },
                enabled = uris.isNotEmpty() && prompt.isNotBlank() && plannedTasks != null && config.uploadReady() && viewModel.hasApiKey() && !submitting && !planning,
                loading = submitting,
                onClick = {
                    submitting = true
                    scope.launch {
                        val submission = viewModel.submitBatch(uris, prompt.trim(), config)
                        submitting = false
                        if (submission != null) nav.to(Routes.batchDetail(submission.batchId))
                    }
                },
                supporting = if (plannedTasks != null) {
                    "Estimated $%.2f · %d source images".format(
                        (plannedTasks ?: 0) * settings.credits.pricePerTaskUsd, uris.size
                    )
                } else null
            )
        }
    }
}

@Composable
private fun PairingEstimate(
    images: Int,
    tasks: Int?,
    pairs: Int,
    planning: Boolean,
    price: Double,
    smart: Boolean
) {
    val container = MaterialTheme.colorScheme.surfaceContainerHigh
    Column(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(container)
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PixIcon(PixSymbols.Layers, null, size = 18.dp, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(8.dp))
            Text("Task estimate", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            if (planning) Text("Calculating...", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) {
            EstimateItem("Images", "$images")
            EstimateItem("Tasks", tasks?.toString() ?: "-")
            EstimateItem("Pairs", if (smart) "$pairs" else "0")
            EstimateItem("Cost", tasks?.let { "$%.2f".format(it * price) } ?: "-")
        }
        if (smart && pairs > 0 && tasks != null) {
            Spacer(Modifier.height(8.dp))
            Text(
                "Smart Pairing saves ${pairs} task${if (pairs == 1) "" else "s"} · $%.2f".format(pairs * price),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "Estimates use your configured price ($%.2f per task). Paired outputs share the selected canvas resolution.".format(price),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun EstimateItem(label: String, value: String) {
    Column {
        Text(value, style = MaterialTheme.typography.titleMedium)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
