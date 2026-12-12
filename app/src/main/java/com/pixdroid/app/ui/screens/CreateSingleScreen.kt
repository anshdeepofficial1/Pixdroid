package com.pixdroid.app.ui.screens

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.pixdroid.app.core.model.CreateMode
import com.pixdroid.app.core.model.GenerationConfig
import com.pixdroid.app.ui.AppViewModel
import com.pixdroid.app.ui.PixNavigator
import com.pixdroid.app.ui.common.PixTopBar
import com.pixdroid.app.ui.common.rememberImagePicker
import com.pixdroid.app.ui.components.PixCard
import com.pixdroid.app.ui.components.SecondaryButton
import com.pixdroid.app.ui.components.SwitchRow
import com.pixdroid.app.ui.icons.PixSymbols
import com.pixdroid.app.ui.navigation.Routes
import kotlinx.coroutines.launch

@Composable
fun CreateSingleScreen(viewModel: AppViewModel, nav: PixNavigator) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var uriValue by rememberSaveable { mutableStateOf("") }
    val uri = uriValue.takeIf { it.isNotBlank() }?.let(Uri::parse)
    var prompt by rememberSaveable { mutableStateOf(if (settings.generation.rememberPrompt) settings.generation.defaultPrompt else "") }
    var config by remember { mutableStateOf(GenerationConfig.from(settings, CreateMode.SINGLE)) }
    var submitting by remember { mutableStateOf(false) }
    val pick = rememberImagePicker(multiple = false) { picked -> picked.firstOrNull()?.let { uriValue = it.toString() } }

    Column(Modifier.fillMaxSize()) {
        PixTopBar("Single edit", onBack = { nav.back() }, subtitle = "One photo, one prompt")
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
        ) {
            if (uri == null) {
                AddImagesCard("Choose a photo", "Your original is never modified", pick, height = 210)
            } else {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(300.dp)
                        .clip(RoundedCornerShape(26.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                ) {
                    AsyncImage(
                        model = uri,
                        contentDescription = "Selected photo",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Spacer(Modifier.height(10.dp))
                SecondaryButton("Replace photo", pick, icon = PixSymbols.Photo)
            }
            Spacer(Modifier.height(18.dp))
            PromptField(prompt, { prompt = it })
            Spacer(Modifier.height(8.dp))
            if (!viewModel.hasApiKey()) {
                MissingKeyNotice(nav)
                Spacer(Modifier.height(8.dp))
            }
            ModelSummary()
            Spacer(Modifier.height(12.dp))
            UploadMethodCard(config, settings.advanced.uploadMethod, { config = it }, { method ->
                viewModel.updateSettings { it.copy(advanced = it.advanced.copy(uploadMethod = method.name, temporaryUpload = false)) }
            }, nav)
            Spacer(Modifier.height(12.dp))
            QualityControls(config) { config = it }
            Spacer(Modifier.height(10.dp))
            PixCard {
                SwitchRow(
                    "Optimise prompt",
                    config.promptOptimization,
                    { config = config.copy(promptOptimization = it) },
                    subtitle = "Adds structure and preservation instructions",
                    icon = PixSymbols.AutoAwesome
                )
                SwitchRow(
                    "Remember this prompt",
                    settings.generation.rememberPrompt,
                    { value -> viewModel.updateSettings { it.copy(generation = it.generation.copy(rememberPrompt = value)) } },
                    subtitle = "Stores it as the default for the next edit",
                    icon = PixSymbols.History
                )
            }
            Spacer(Modifier.height(20.dp))
        }
        Box(Modifier.padding(horizontal = 18.dp, vertical = 10.dp)) {
            SubmitBar(
                label = if (uri == null) "Select a photo" else "Create image",
                enabled = uri != null && prompt.isNotBlank() && config.uploadReady() && viewModel.hasApiKey() && !submitting,
                loading = submitting,
                onClick = {
                    val selected = uri ?: return@SubmitBar
                    submitting = true
                    scope.launch {
                        val id = viewModel.submitSingle(selected, prompt.trim(), config, CreateMode.SINGLE)
                        submitting = false
                        if (id != null) nav.to(Routes.PROCESSING)
                    }
                },
                supporting = "Estimated cost: $%.2f - saved directly to Pictures/Pixdroid".format(
                    settings.credits.pricePerTaskUsd
                )
            )
        }
    }
}

@Composable
fun CreateReferenceScreen(viewModel: AppViewModel, nav: PixNavigator) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var contentValue by rememberSaveable { mutableStateOf("") }
    var referenceValue by rememberSaveable { mutableStateOf("") }
    val content = contentValue.takeIf { it.isNotBlank() }?.let(Uri::parse)
    val reference = referenceValue.takeIf { it.isNotBlank() }?.let(Uri::parse)
    var prompt by rememberSaveable { mutableStateOf("") }
    var config by remember {
        mutableStateOf(
            GenerationConfig.from(settings, CreateMode.REFERENCE).copy(
                sameFace = settings.reference.sameFace,
                samePose = settings.reference.samePose
            )
        )
    }
    var submitting by remember { mutableStateOf(false) }
    val pickContent = rememberImagePicker(false) { it.firstOrNull()?.let { uri -> contentValue = uri.toString() } }
    val pickReference = rememberImagePicker(false) { it.firstOrNull()?.let { uri -> referenceValue = uri.toString() } }

    Column(Modifier.fillMaxSize()) {
        PixTopBar("Reference edit", onBack = { nav.back() }, subtitle = "Borrow a look, keep your subject")
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
        ) {
            Text("Your subject", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(8.dp))
            if (content == null) {
                AddImagesCard("Choose the photo to edit", "Composition and identity are preserved", pickContent, height = 150)
            } else {
                UriPreview(content!!, 220.dp)
                Spacer(Modifier.height(8.dp))
                SecondaryButton("Replace subject photo", pickContent, icon = PixSymbols.Photo)
            }
            Spacer(Modifier.height(16.dp))
            Text("Reference", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(8.dp))
            if (reference == null) {
                AddImagesCard("Choose a style reference", "The look transfers; the subject stays yours", pickReference, height = 150)
            } else {
                UriPreview(reference!!, 180.dp)
                Spacer(Modifier.height(8.dp))
                SecondaryButton("Replace reference", pickReference, icon = PixSymbols.Compare)
            }
            Spacer(Modifier.height(18.dp))
            PromptField(prompt, { prompt = it }, placeholder = "Optional direction - e.g. warm cinematic grade, soft window light")
            Spacer(Modifier.height(10.dp))
            PixCard {
                SwitchRow("Keep the same face", config.sameFace, { config = config.copy(sameFace = it) }, icon = PixSymbols.Person)
                SwitchRow("Keep the same pose", config.samePose, { config = config.copy(samePose = it) }, icon = PixSymbols.CropFree)
                SwitchRow("Preserve composition", config.preserveComposition, { config = config.copy(preserveComposition = it) }, icon = PixSymbols.Crop)
            }
            Spacer(Modifier.height(10.dp))
            if (!viewModel.hasApiKey()) {
                MissingKeyNotice(nav)
                Spacer(Modifier.height(8.dp))
            }
            ModelSummary()
            Spacer(Modifier.height(12.dp))
            UploadMethodCard(config, settings.advanced.uploadMethod, { config = it }, { method ->
                viewModel.updateSettings { it.copy(advanced = it.advanced.copy(uploadMethod = method.name, temporaryUpload = false)) }
            }, nav)
            Spacer(Modifier.height(12.dp))
            QualityControls(config) { config = it }
            Spacer(Modifier.height(20.dp))
        }
        Box(Modifier.padding(horizontal = 18.dp, vertical = 10.dp)) {
            SubmitBar(
                label = if (content == null || reference == null) "Select both photos" else "Create with reference",
                enabled = content != null && reference != null && config.uploadReady() && viewModel.hasApiKey() && !submitting,
                loading = submitting,
                onClick = {
                    val subject = content ?: return@SubmitBar
                    val style = reference ?: return@SubmitBar
                    submitting = true
                    scope.launch {
                        val id = viewModel.submitSingle(
                            subject,
                            prompt.ifBlank { "Apply the visual style of the reference image while preserving the subject." },
                            config,
                            CreateMode.REFERENCE,
                            style
                        )
                        submitting = false
                        if (id != null) nav.to(Routes.PROCESSING)
                    }
                },
                supporting = "Two uploads per task - 1 task"
            )
        }
    }
}

@Composable
private fun UriPreview(uri: Uri, height: androidx.compose.ui.unit.Dp) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(22.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
    ) {
        AsyncImage(
            model = uri,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
    }
}
