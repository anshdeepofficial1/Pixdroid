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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pixdroid.app.core.model.CreateMode
import com.pixdroid.app.core.model.GenerationConfig
import com.pixdroid.app.ui.AppViewModel
import com.pixdroid.app.ui.PixNavigator
import com.pixdroid.app.ui.common.PixTopBar
import com.pixdroid.app.ui.common.rememberImagePicker
import com.pixdroid.app.ui.components.Chip
import com.pixdroid.app.ui.components.InfoNote
import com.pixdroid.app.ui.components.PixCard
import com.pixdroid.app.ui.components.SwitchRow
import com.pixdroid.app.ui.components.clickableNoRipple
import com.pixdroid.app.ui.icons.PixSymbols
import com.pixdroid.app.ui.navigation.Routes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun CreateEnhanceScreen(viewModel: AppViewModel, nav: PixNavigator) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var uris by rememberSaveable(stateSaver = ImageUrisSaver) { mutableStateOf<List<Uri>>(emptyList()) }
    var factor by rememberSaveable { mutableStateOf(settings.enhancement.factor.coerceIn(1, 4)) }
    var engine by rememberSaveable { mutableStateOf(settings.enhancement.engine) }
    var prompt by rememberSaveable { mutableStateOf(settings.enhancement.aiPrompt) }
    var submitting by remember { mutableStateOf(false) }
    var estimate by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var sourceSize by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    val pick = rememberImagePicker(multiple = true, maxItems = 500) { picked ->
        uris = (uris + picked).distinctBy { it.toString() }
    }

    LaunchedEffect(uris, factor, engine) {
        estimate = null
        sourceSize = null
        val first = uris.firstOrNull() ?: return@LaunchedEffect
        withContext(Dispatchers.IO) {
            val meta = runCatching { viewModel.container.imageIO.inspect(first) }.getOrNull()
            if (meta != null) {
                sourceSize = meta.width to meta.height
                estimate = if (engine == "LOCAL") {
                    viewModel.container.upscaler.estimate(meta.width to meta.height, factor)
                } else {
                    (meta.width * factor) to (meta.height * factor)
                }
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        PixTopBar("Enhance", onBack = { nav.back() }, subtitle = "More pixels, honestly described")
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
        ) {
            if (uris.isEmpty()) {
                AddImagesCard("Choose photos", "Enhance one or many", pick, height = 200)
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${uris.size} image${if (uris.size == 1) "" else "s"}", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.weight(1f))
                    Text(
                        "Add more",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.clickableNoRipple(pick)
                    )
                }
                Spacer(Modifier.height(10.dp))
                SelectedImageStrip(
                    uris = uris,
                    onRemove = { index -> uris = uris.toMutableList().also { it.removeAt(index) } },
                    onAdd = pick,
                    tileSize = 92
                )
            }

            Spacer(Modifier.height(18.dp))
            Text("Engine", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip("On-device", engine == "LOCAL", { engine = "LOCAL" }, icon = PixSymbols.Phone)
                Chip("VModel AI", engine == "AI", { engine = "AI" }, icon = PixSymbols.AutoAwesome)
            }
            Spacer(Modifier.height(8.dp))
            if (engine == "LOCAL") {
                InfoNote(
                    "On-device enhancement resamples with high-quality filtering and light edge restoration. " +
                        "It adds no invented detail - it is not AI super-resolution, and Pixdroid never labels it as such."
                )
            } else {
                InfoNote(
                    "AI enhancement sends the image to VModel v-editor with a preservation prompt. " +
                        "It uses your API key and credits, and can still alter fine detail. Review the result."
                )
            }

            Spacer(Modifier.height(14.dp))
            Text("Scale", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(1, 2, 3, 4).forEach { value ->
                    Chip("${value}x", factor == value, { factor = value })
                }
            }

            Spacer(Modifier.height(14.dp))
            if (engine == "LOCAL") {
                InfoNote(
                    "Safety cap: ${"%,d".format(com.pixdroid.app.engine.enhancement.LocalUpscaler.MAX_OUTPUT_PIXELS)} pixels " +
                        "and ${com.pixdroid.app.engine.enhancement.LocalUpscaler.MAX_OUTPUT_DIMENSION}px per side to protect memory."
                )
            }

            if (estimate != null) {
                Spacer(Modifier.height(14.dp))
                PixCard {
                    Text("Output preview", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(8.dp))
                    val src = sourceSize
                    if (src != null) {
                        Text(
                            "${src.first} x ${src.second}  ->  ${estimate!!.first} x ${estimate!!.second}",
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Spacer(Modifier.height(4.dp))
                        val srcPixels = src.first.toLong() * src.second
                        val outPixels = estimate!!.first.toLong() * estimate!!.second
                        Text(
                            "%.1f MP -> %.1f MP".format(srcPixels / 1_000_000.0, outPixels / 1_000_000.0),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            if (engine == "AI") {
                PromptField(prompt, { prompt = it }, label = "Enhancement prompt")
                Spacer(Modifier.height(10.dp))
                if (!viewModel.hasApiKey()) {
                    MissingKeyNotice(nav)
                    Spacer(Modifier.height(8.dp))
                }
            }

            PixCard {
                SwitchRow(
                    "Keep the original",
                    settings.enhancement.preserveOriginal,
                    { value -> viewModel.updateSettings { it.copy(enhancement = it.enhancement.copy(preserveOriginal = value)) } },
                    subtitle = "Enhanced files go to Pictures/Pixdroid/Enhanced",
                    icon = PixSymbols.Storage
                )
                SwitchRow(
                    "PNG output",
                    settings.enhancement.format == "PNG",
                    { value ->
                        viewModel.updateSettings {
                            it.copy(enhancement = it.enhancement.copy(format = if (value) "PNG" else "JPG"))
                        }
                    },
                    subtitle = "PNG is lossless but larger",
                    icon = PixSymbols.HighQuality
                )
            }
            Spacer(Modifier.height(90.dp))
        }
        Box(Modifier.padding(horizontal = 18.dp, vertical = 10.dp)) {
            SubmitBar(
                label = when {
                    uris.isEmpty() -> "Select photos"
                    uris.size == 1 -> "Enhance image"
                    else -> "Enhance ${uris.size} images"
                },
                enabled = uris.isNotEmpty() && !submitting && (engine == "LOCAL" || prompt.isNotBlank()),
                loading = submitting,
                viewModel = viewModel,
                cloud = engine != "LOCAL",
                onClick = {
                    submitting = true
                    scope.launch {
                        val config = GenerationConfig.from(settings, CreateMode.ENHANCE)
                            .copy(format = settings.enhancement.format)
                        val count = viewModel.submitEnhance(uris, factor, engine, config, prompt)
                        if (count > 0) nav.to(Routes.PROCESSING)
                        submitting = false
                    }
                },
                supporting = if (engine == "LOCAL") "Runs fully on-device - no credits used" else "Uses VModel credits per image"
            )
        }
    }
}
