package com.pixdroid.app.ui.screens

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import kotlinx.serialization.json.Json
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import kotlinx.coroutines.launch
import com.pixdroid.app.ui.AppViewModel
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.pixdroid.app.core.model.GenerationConfig
import com.pixdroid.app.core.model.OutputFormat
import com.pixdroid.app.core.model.UploadMethod
import com.pixdroid.app.ui.components.Chip
import com.pixdroid.app.ui.components.InfoNote
import com.pixdroid.app.ui.components.PixCard
import com.pixdroid.app.ui.components.PrimaryButton
import com.pixdroid.app.ui.components.SecondaryButton
import com.pixdroid.app.ui.components.SliderRow
import com.pixdroid.app.ui.components.SwitchRow
import com.pixdroid.app.ui.components.clickableNoRipple
import com.pixdroid.app.ui.icons.PixIcon
import com.pixdroid.app.ui.icons.PixSymbols

internal val GenerationConfigSaver = Saver<GenerationConfig, String>(
    save = { Json.encodeToString(GenerationConfig.serializer(), it) },
    restore = { Json.decodeFromString(GenerationConfig.serializer(), it) }
)
internal val ImageUrisSaver = listSaver<List<Uri>, String>(
    save = { list -> list.map { it.toString() } },
    restore = { list -> list.map { Uri.parse(it) } }
)

@Composable
fun PromptField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String = "Editing prompt",
    placeholder: String = "Describe the edit - light, mood, colour, texture..."
) {
    Column(modifier) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text(label) },
            placeholder = { Text(placeholder, style = MaterialTheme.typography.bodySmall) },
            minLines = 3,
            maxLines = 8,
            shape = RoundedCornerShape(20.dp),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            supportingText = {
                Text("${value.length} characters", style = MaterialTheme.typography.labelSmall)
            }
        )
    }
}

@Composable
fun SelectedImageStrip(
    uris: List<Uri>,
    onRemove: ((Int) -> Unit)? = null,
    onMove: ((Int, Int) -> Unit)? = null,
    onAdd: (() -> Unit)? = null,
    tileSize: Int = 108
) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(vertical = 2.dp)
    ) {
        itemsIndexed(uris) { index, uri ->
            Box(
                Modifier
                    .size(tileSize.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            ) {
                AsyncImage(
                    model = uri,
                    contentDescription = "Selected image ${index + 1}",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                if (onRemove != null) {
                    Box(
                        Modifier
                            .align(Alignment.TopEnd)
                            .padding(5.dp)
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f))
                            .clickableNoRipple { onRemove(index) },
                        contentAlignment = Alignment.Center
                    ) {
                        PixIcon(PixSymbols.Close, "Remove", size = 14.dp)
                    }
                }
                if (onMove != null && uris.size > 1) {
                    Row(
                        Modifier.align(Alignment.BottomCenter).padding(4.dp)
                    ) {
                        Box(
                            Modifier.size(24.dp).clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.8f))
                                .clickableNoRipple { if (index > 0) onMove(index, index - 1) },
                            contentAlignment = Alignment.Center
                        ) { PixIcon(PixSymbols.ChevronLeft, "Move earlier", size = 14.dp) }
                        Spacer(Modifier.width(4.dp))
                        Box(
                            Modifier.size(24.dp).clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.8f))
                                .clickableNoRipple { if (index < uris.lastIndex) onMove(index, index + 1) },
                            contentAlignment = Alignment.Center
                        ) { PixIcon(PixSymbols.ChevronRight, "Move later", size = 14.dp) }
                    }
                }
            }
        }
        if (onAdd != null) {
            item {
                Box(
                    Modifier
                        .size(tileSize.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .clickableNoRipple(onAdd),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        PixIcon(PixSymbols.Add, "Add image", size = 24.dp, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(4.dp))
                        Text("Add", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
fun AddImagesCard(
    title: String,
    hint: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    height: Int = 170
) {
    Box(
        modifier
            .fillMaxWidth()
            .height(height.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .clickableNoRipple(onClick),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(20.dp)) {
            Box(
                Modifier.size(52.dp).clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                PixIcon(PixSymbols.Add, null, size = 26.dp, tint = MaterialTheme.colorScheme.onPrimaryContainer)
            }
            Spacer(Modifier.height(12.dp))
            Text(title, style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(3.dp))
            Text(
                hint,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
    }
}

@Composable
fun QualityControls(
    config: GenerationConfig,
    onChange: (GenerationConfig) -> Unit
) {
    PixCard {
        Text("Quality", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(12.dp))
        Text("Resolution", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(0 to "1K", 1 to "2K", 2 to "4K").forEach { (value, label) ->
                Chip(label, config.resolution == value, { onChange(config.copy(resolution = value)) })
            }
        }
        Spacer(Modifier.height(12.dp))
        Text("Format", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip("PNG", config.format == OutputFormat.PNG.name, { onChange(config.copy(format = OutputFormat.PNG.name)) })
            Chip("JPG", config.format == OutputFormat.JPG.name, { onChange(config.copy(format = OutputFormat.JPG.name)) })
        }
        Spacer(Modifier.height(12.dp))
        SliderRow(
            title = "Megapixels",
            value = config.megapixels,
            onValueChange = { onChange(config.copy(megapixels = it)) },
            valueLabel = "%.1f MP".format(config.megapixels),
            range = 0.5f..4f,
            steps = 6
        )
        SliderRow(
            title = "Steps",
            value = config.steps.toFloat(),
            onValueChange = { onChange(config.copy(steps = it.toInt())) },
            valueLabel = "${config.steps}",
            subtitle = "More steps can improve fidelity but cost more time.",
            range = 1f..20f,
            steps = 18
        )
        Spacer(Modifier.height(10.dp))
        Text("Aspect", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))
        val aspects = listOf("default", "1:1", "3:2", "2:3", "4:3", "3:4", "16:9", "9:16", "21:9", "9:21")
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(aspects.size) { index ->
                val aspect = aspects[index]
                Chip(
                    if (aspect == "default") "Auto" else aspect,
                    config.aspect == aspect,
                    { onChange(config.copy(aspect = aspect)) }
                )
            }
        }
    }
}

@Composable
fun MissingKeyNotice(nav: com.pixdroid.app.ui.PixNavigator) {
    InfoNote("Generation needs your own VModel API key. Tap here to configure it once; it is encrypted with the Android Keystore.")
    Spacer(Modifier.height(8.dp))
    com.pixdroid.app.ui.components.SecondaryButton(
        "Open API configuration",
        { nav.to(com.pixdroid.app.ui.navigation.Routes.API_CONFIG) },
        icon = PixSymbols.Key
    )
}

@Composable
fun SubmitBar(
    label: String,
    enabled: Boolean,
    loading: Boolean,
    onClick: () -> Unit,
    supporting: String? = null,
    viewModel: AppViewModel? = null,
    cloud: Boolean = true
) {
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    var ask by remember { mutableStateOf(false) }
    var choosing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    Column {
        if (supporting != null) {
            Text(
                supporting,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }
        PrimaryButton(label, {
            focus.clearFocus(force = true)
            keyboard?.hide()
            val advanced = viewModel?.container?.settings?.current?.advanced
            if (cloud && advanced != null && (!advanced.uploadChoiceMade || (advanced.temporaryUpload && !advanced.temporaryHostAccepted))) ask = true
            else onClick()
        }, Modifier.fillMaxWidth(), icon = PixSymbols.AutoAwesome, enabled = enabled && !choosing, loading = loading || choosing)
    }
    if (ask && viewModel != null) {
        UploadChoiceDialog(
            onDismiss = { ask = false },
            onChoose = { temp ->
                ask = false
                choosing = true
                scope.launch {
                    try {
                        viewModel.container.settings.update { it.copy(advanced = it.advanced.copy(temporaryUpload = temp, uploadChoiceMade = true, temporaryHostAccepted = temp)) }
                        onClick()
                    } finally { choosing = false }
                }
            }
        )
    }
}

@Composable
fun UploadChoiceDialog(onDismiss: () -> Unit, onChoose: (Boolean) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Choose image upload") },
        text = { Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("V-Editor accepts image URLs. Its direct photo-upload endpoint can return 404 for API accounts.")
            InfoNote("Recommended: temporary TmpFiles hosting. Your selected images receive unlisted public links for 1 hour. Only upload images you own or have permission to share; never upload sensitive or intimate photos. The VModel key is never shared.")
        } },
        confirmButton = { TextButton(onClick = { onChoose(true) }) { Text("Use temporary hosting") } },
        dismissButton = { TextButton(onClick = { onChoose(false) }) { Text("Use direct upload") } }
    )
}

@Composable
fun ModelSummary() {
    PixCard(container = MaterialTheme.colorScheme.secondaryContainer) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PixIcon(PixSymbols.AutoAwesome, null, size = 24.dp, tint = MaterialTheme.colorScheme.onSecondaryContainer)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("V-Editor", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
                Text("VModel cloud · image-to-image · up to 4K canvas", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer)
            }
        }
    }
}

fun GenerationConfig.uploadReady(): Boolean =
    uploadMethod != UploadMethod.ASK_EVERY_TIME.name &&
        (uploadMethod != UploadMethod.TEMPORARY_HOSTING.name || thirdPartyUploadConsent)

@Composable
fun UploadMethodCard(
    config: GenerationConfig,
    savedMethod: String,
    onConfigChange: (GenerationConfig) -> Unit,
    onSavedMethodChange: (UploadMethod) -> Unit,
    nav: com.pixdroid.app.ui.PixNavigator
) {
    val saved = runCatching { UploadMethod.valueOf(savedMethod) }.getOrDefault(UploadMethod.DIRECT_VMODEL)
    val active = runCatching { UploadMethod.valueOf(config.uploadMethod) }.getOrDefault(saved)
    PixCard {
        Text("Upload method", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        Text(
            when (saved) {
                UploadMethod.DIRECT_VMODEL -> "Selected: Direct VModel Upload"
                UploadMethod.TEMPORARY_HOSTING -> "Selected: Temporary Image Hosting"
                UploadMethod.ASK_EVERY_TIME -> "Selected: Ask Every Time"
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(10.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item { Chip("Direct VModel", saved == UploadMethod.DIRECT_VMODEL, {
                onSavedMethodChange(UploadMethod.DIRECT_VMODEL)
                onConfigChange(config.copy(uploadMethod = UploadMethod.DIRECT_VMODEL.name, thirdPartyUploadConsent = false))
            }) }
            item { Chip("Temporary host", saved == UploadMethod.TEMPORARY_HOSTING, {
                onSavedMethodChange(UploadMethod.TEMPORARY_HOSTING)
                onConfigChange(config.copy(uploadMethod = UploadMethod.TEMPORARY_HOSTING.name, thirdPartyUploadConsent = false))
            }) }
            item { Chip("Ask every time", saved == UploadMethod.ASK_EVERY_TIME, {
                onSavedMethodChange(UploadMethod.ASK_EVERY_TIME)
                onConfigChange(config.copy(uploadMethod = UploadMethod.ASK_EVERY_TIME.name, thirdPartyUploadConsent = false))
            }) }
        }
        if (saved == UploadMethod.ASK_EVERY_TIME) {
            Spacer(Modifier.height(12.dp))
            Text("For this generation", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip("Direct", active == UploadMethod.DIRECT_VMODEL, {
                    onConfigChange(config.copy(uploadMethod = UploadMethod.DIRECT_VMODEL.name, thirdPartyUploadConsent = false))
                })
                Chip("Temporary", active == UploadMethod.TEMPORARY_HOSTING, {
                    onConfigChange(config.copy(uploadMethod = UploadMethod.TEMPORARY_HOSTING.name, thirdPartyUploadConsent = false))
                })
            }
        }
        if (active == UploadMethod.TEMPORARY_HOSTING) {
            Spacer(Modifier.height(8.dp))
            SwitchRow(
                "Allow this third-party upload",
                config.thirdPartyUploadConsent,
                { onConfigChange(config.copy(thirdPartyUploadConsent = it)) },
                subtitle = "Creates a public unlisted one-hour link. Your VModel API key is never sent to the host.",
                icon = PixSymbols.Shield
            )
        }
        Spacer(Modifier.height(8.dp))
        SecondaryButton("Review upload configuration", { nav.to(com.pixdroid.app.ui.navigation.Routes.API_CONFIG) }, icon = PixSymbols.Tune)
    }
}
