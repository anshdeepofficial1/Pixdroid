package com.pixdroid.app.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pixdroid.app.BuildConfig
import com.pixdroid.app.core.designsystem.PixShapes
import com.pixdroid.app.core.designsystem.ShapeBadge
import com.pixdroid.app.ui.components.PixCard
import com.pixdroid.app.ui.icons.PixIcon
import com.pixdroid.app.core.model.AdvancedSettings
import com.pixdroid.app.core.model.UploadMethod
import com.pixdroid.app.ui.AppViewModel
import com.pixdroid.app.ui.PixNavigator
import com.pixdroid.app.ui.common.biometricsAvailable
import com.pixdroid.app.ui.common.requireFragmentActivity
import com.pixdroid.app.ui.common.showBiometricPrompt
import com.pixdroid.app.ui.components.IconAction
import com.pixdroid.app.ui.components.InfoNote
import com.pixdroid.app.ui.components.PrimaryButton
import com.pixdroid.app.ui.components.SecondaryButton
import com.pixdroid.app.ui.components.SliderRow
import com.pixdroid.app.ui.components.SwitchRow
import com.pixdroid.app.ui.components.Chip
import com.pixdroid.app.ui.icons.PixSymbols
import com.pixdroid.app.ui.navigation.Routes
import kotlinx.coroutines.launch

@Composable
private fun PinDialog(
    title: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var pin by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = pin,
                onValueChange = { pin = it.filter { c -> c.isDigit() }.take(8) },
                label = { Text("PIN (4-8 digits)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(pin); pin = "" }, enabled = pin.length in 4..8) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun PrivacyScreen(viewModel: AppViewModel, nav: PixNavigator) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val p = settings.privacy
    val context = LocalContext.current
    var settingPin by remember { mutableStateOf(false) }
    var clearingPin by remember { mutableStateOf(false) }
    var hasPin by remember { mutableStateOf(viewModel.hasPin()) }
    val scope = rememberCoroutineScope()
    fun set(transform: (com.pixdroid.app.core.model.PrivacySettings) -> com.pixdroid.app.core.model.PrivacySettings) =
        viewModel.updateSettings { it.copy(privacy = transform(it.privacy)) }

    SettingsScaffold(
        "Privacy & security", "Local protection for your work", nav::back,
        onReset = { scope.launch { viewModel.resetSection("privacy") } }
    ) {
        SettingsGroup("App lock") {
            SwitchRow(
                "Lock Pixdroid", p.appLock,
                { value ->
                    if (value && !hasPin) settingPin = true
                    else set { c -> c.copy(appLock = value) }
                },
                subtitle = if (hasPin) "Requires a PIN or biometrics each launch" else "Set a PIN first",
                icon = PixSymbols.Lock
            )
            SwitchRow(
                "Biometric unlock", p.biometric,
                { set { c -> c.copy(biometric = it) } },
                subtitle = if (biometricsAvailable(context)) "Fingerprint or face" else "No biometrics enrolled on this device",
                enabled = p.appLock
            )
            SwitchRow(
                "Protect developer options", p.protectDeveloper,
                { set { c -> c.copy(protectDeveloper = it) } },
                subtitle = "API configuration asks for authentication",
                icon = PixSymbols.Developer
            )
            if (!hasPin) {
                PrimaryButton("Set app PIN", { settingPin = true }, Modifier.fillMaxWidth(), icon = PixSymbols.Key)
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SecondaryButton("Change PIN", { settingPin = true }, icon = PixSymbols.Edit)
                    SecondaryButton("Remove PIN", { clearingPin = true }, icon = PixSymbols.Delete)
                }
            }
        }
        SettingsGroup("Data handling") {
            SwitchRow(
                "Save prompt history", p.savePromptHistory,
                { set { c -> c.copy(savePromptHistory = it) } },
                subtitle = "Stores prompts in the local database only"
            )
            SwitchRow(
                "Redact diagnostics", p.redactDiagnostics,
                { set { c -> c.copy(redactDiagnostics = it) } },
                subtitle = "Hides keys and tokens from the activity log",
                icon = PixSymbols.Shield
            )
            InfoNote("Your API key is encrypted with a hardware-backed Android Keystore key. Pixdroid never writes it to logs, exports or backups.")
            Spacer(Modifier.height(8.dp))
            SecondaryButton("Clear all prompt drafts", { viewModel.clearTemp() }, icon = PixSymbols.Delete)
        }
    }

    if (settingPin) {
        PinDialog("Set app PIN", { settingPin = false }) { pin ->
            viewModel.setPin(pin)
            hasPin = true
            settingPin = false
            set { c -> c.copy(appLock = true) }
        }
    }
    if (clearingPin) {
        AlertDialog(
            onDismissRequest = { clearingPin = false },
            title = { Text("Remove app PIN?") },
            text = { Text("App lock will be disabled because the PIN is the fallback for biometrics.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.clearPin()
                    hasPin = false
                    set { c -> c.copy(appLock = false) }
                    clearingPin = false
                }) { Text("Remove") }
            },
            dismissButton = { TextButton(onClick = { clearingPin = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun CreditsScreen(viewModel: AppViewModel, nav: PixNavigator) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val credits by viewModel.credits.collectAsStateWithLifecycle()
    val c = settings.credits
    val scope = rememberCoroutineScope()
    var manual by remember(c.manualBalance) { mutableStateOf(c.manualBalance?.toString().orEmpty()) }

    LaunchedEffect(viewModel.hasApiKey()) {
        if (viewModel.hasApiKey()) viewModel.refreshCredits()
    }

    SettingsScaffold(
        "Credits", "Estimates and warnings", nav::back,
        onReset = { scope.launch { viewModel.resetSection("credits") } }
    ) {
        SettingsGroup("Live balance") {
            Text(
                (c.manualBalance ?: credits.credits)?.let { "%.2f".format(it) } ?: if (viewModel.hasApiKey()) "Checking…" else "No API key",
                style = MaterialTheme.typography.displaySmall
            )
            Text(if (c.manualBalance != null) "Adjusted balance" else "Live VModel credits", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(10.dp))
            SecondaryButton("Refresh balance", { viewModel.refreshCredits() }, icon = PixSymbols.Refresh)
            credits.error?.let {
                Spacer(Modifier.height(8.dp))
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
        }
        SettingsGroup("Adjust displayed balance") {
            OutlinedTextField(
                value = manual,
                onValueChange = { manual = it.filter { ch -> ch.isDigit() || ch == '.' }.take(12) },
                label = { Text("Credits") },
                placeholder = { Text("For example, 97") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PrimaryButton("Use adjusted", {
                    manual.toDoubleOrNull()?.takeIf { it >= 0 }?.let { value ->
                        viewModel.updateSettings { s -> s.copy(credits = s.credits.copy(manualBalance = value)) }
                    }
                }, enabled = manual.toDoubleOrNull()?.let { it >= 0 } == true, icon = PixSymbols.Save)
                SecondaryButton("Use live", {
                    manual = ""
                    viewModel.updateSettings { s -> s.copy(credits = s.credits.copy(manualBalance = null)) }
                    viewModel.refreshCredits()
                }, icon = PixSymbols.Refresh)
            }
            Text("This only corrects the number shown in Pixdroid; it cannot change your VModel account balance.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        SettingsGroup("Planning") {
            SliderRow(
                "Low credit warning", c.lowCreditThreshold.toFloat(),
                { value -> viewModel.updateSettings { s -> s.copy(credits = s.credits.copy(lowCreditThreshold = value.toDouble())) } },
                "%.0f".format(c.lowCreditThreshold), range = 10f..2000f, steps = 39
            )
            SliderRow(
                "Assumed price per task", c.pricePerTaskUsd.toFloat(),
                { value -> viewModel.updateSettings { s -> s.copy(credits = s.credits.copy(pricePerTaskUsd = value.toDouble())) } },
                "$%.3f".format(c.pricePerTaskUsd), range = 0.005f..0.2f, steps = 38,
                subtitle = "Used for estimates only; VModel bills the real cost"
            )
            SwitchRow(
                "Require approval over threshold", c.requireApproval,
                { value -> viewModel.updateSettings { s -> s.copy(credits = s.credits.copy(requireApproval = value)) } },
                subtitle = "Shows a confirmation before large batches"
            )
        }
    }
}

@Composable
fun AdvancedScreen(viewModel: AppViewModel, nav: PixNavigator) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val a = settings.advanced
    val scope = rememberCoroutineScope()
    fun set(transform: (AdvancedSettings) -> AdvancedSettings) =
        viewModel.updateSettings { it.copy(advanced = transform(it.advanced)) }

    SettingsScaffold(
        "Advanced", "Model and heuristics", nav::back,
        onReset = { scope.launch { viewModel.resetSection("advanced") } }
    ) {
        SettingsGroup("Model") {
            Text("vmodel/v-editor", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(4.dp))
            Text(a.modelVersion, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            Text(a.baseUrl, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            InfoNote("The version hash and base URL are fixed to the verified public contract. Changing them is intentionally blocked.")
            SwitchRow(
                "Respect provider defaults", a.respectProviderDefaults,
                { set { c -> c.copy(respectProviderDefaults = it) } },
                subtitle = "Omits inputs the provider already defaults"
            )
            SwitchRow(
                "Verbose logging", a.verboseLogging,
                { set { c -> c.copy(verboseLogging = it) } },
                subtitle = "Never logs tokens or image bytes"
            )
        }
        SettingsGroup("Panel heuristics") {
            SliderRow(
                "Unchanged threshold", a.unchangedThreshold.toFloat(),
                { set { c -> c.copy(unchangedThreshold = it.toDouble()) } },
                "%.3f".format(a.unchangedThreshold), range = 0.9f..1f, steps = 19,
                subtitle = "Higher means a panel must be more identical to flag as unchanged"
            )
            SliderRow(
                "Similarity threshold", a.similarityThreshold.toFloat(),
                { set { c -> c.copy(similarityThreshold = it.toDouble()) } },
                "%.2f".format(a.similarityThreshold), range = 0.6f..0.99f, steps = 38,
                subtitle = "Minimum structural agreement with the source panel"
            )
        }
        SettingsGroup("Pairing prompts") {
            OutlinedTextField(
                value = a.horizontalTemplate,
                onValueChange = { value -> set { c -> c.copy(horizontalTemplate = value) } },
                label = { Text("Horizontal (LEFT / RIGHT)") },
                minLines = 3,
                maxLines = 8,
                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)
            )
            OutlinedTextField(
                value = a.verticalTemplate,
                onValueChange = { value -> set { c -> c.copy(verticalTemplate = value) } },
                label = { Text("Vertical (TOP / BOTTOM)") },
                minLines = 3,
                maxLines = 8,
                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)
            )
            Text("Tokens: {prompt}, {faces}, {poses}, {composition}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        SettingsGroup("Developer") {
            SettingsLink(PixSymbols.Developer, "Developer options", "API key and diagnostics") { nav.to(Routes.DEVELOPER) }
            SettingsLink(PixSymbols.Key, "API configuration", viewModel.apiKeyMasked()) { nav.to(Routes.API_CONFIG) }
        }
    }
}

@Composable
fun DeveloperScreen(viewModel: AppViewModel, nav: PixNavigator) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val biometricReady = rememberBiometricReady(settings)
    var refresh by remember { mutableStateOf(0) }
    val state = remember(refresh, settings.privacy) { gateState(viewModel, settings, biometricReady) }
    var showUnlock by remember { mutableStateOf(false) }

    SettingsScaffold("Developer options", "API key and diagnostics", nav::back) {
        SettingsGroup("Authentication") {
            SettingsLink(PixSymbols.Key, "API configuration", viewModel.apiKeyMasked()) { nav.to(Routes.API_CONFIG) }
            SettingsLink(PixSymbols.Shield, "Privacy & app lock", if (viewModel.hasPin()) "PIN is set" else "No PIN set") { nav.to(Routes.PRIVACY) }
            Spacer(Modifier.height(8.dp))
            if (state == GateState.OPEN) {
                if (viewModel.developerSessionValid()) {
                    SecondaryButton("Lock session", { viewModel.lockDeveloperSession(); refresh++ }, icon = PixSymbols.Lock)
                } else if (settings.privacy.protectDeveloper) {
                    InfoNote("Set an app PIN in Privacy & security to protect your API key.", icon = PixSymbols.Shield)
                }
            } else if (!showUnlock) {
                PrimaryButton("Unlock session", { showUnlock = true }, icon = PixSymbols.Lock)
            }
        }
        if (showUnlock && state == GateState.LOCKED) {
            DeveloperUnlockPanel(viewModel, settings, onUnlocked = { showUnlock = false; refresh++ })
            Spacer(Modifier.height(14.dp))
        }
        SettingsGroup("Diagnostics") {
            Text("Pixdroid ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})", style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(4.dp))
            Text(
                "Model ${settings.advanced.modelName}",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                "Active tasks: ${viewModel.activeTasks.value.size}",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SecondaryButton("Activity log", { nav.to(Routes.LOGS) }, icon = PixSymbols.Description)
                SecondaryButton("Queue", { nav.to(Routes.QUEUE) }, icon = PixSymbols.Queue)
            }
            Spacer(Modifier.height(10.dp))
            InfoNote("Diagnostics are redacted. API keys and tokens never appear in logs, exports or screenshots generated by Pixdroid.")
        }
        SettingsGroup("Reset") {
            SecondaryButton("Reset all preferences", {
                viewModel.updateSettings { com.pixdroid.app.core.model.AppSettings.DEFAULTS.copy(onboardingComplete = true) }
            }, icon = PixSymbols.Restore)
            Spacer(Modifier.height(6.dp))
            Text("Credentials are stored separately and are not reset here.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun ApiConfigScreen(viewModel: AppViewModel, nav: PixNavigator) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val credits by viewModel.credits.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val uriHandler = LocalUriHandler.current
    val biometricReady = rememberBiometricReady(settings)
    var refresh by remember { mutableStateOf(0) }
    val gate = remember(refresh, settings.privacy) { gateState(viewModel, settings, biometricReady) }
    var key by remember { mutableStateOf("") }
    var reveal by remember { mutableStateOf(false) }
    var testing by remember { mutableStateOf(false) }
    var testResult by remember { mutableStateOf<Result<Double>?>(null) }
    var saved by remember { mutableStateOf(false) }
    val hasKey = remember(refresh) { viewModel.hasApiKey() }
    val masked = remember(refresh) { viewModel.apiKeyMasked() }

    fun runTest() {
        testing = true
        testResult = null
        scope.launch {
            testResult = viewModel.testConnection()
            testing = false
        }
    }

    SettingsScaffold("API key", "Connect your VModel account", nav::back) {
        if (gate == GateState.LOCKED) {
            DeveloperUnlockPanel(viewModel, settings, onUnlocked = { refresh++ })
            return@SettingsScaffold
        }

        // Status
        PixCard(container = if (hasKey) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ShapeBadge(
                    shape = if (hasKey) PixShapes.Burst else PixShapes.Key,
                    size = 56.dp,
                    color = if (hasKey) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondaryContainer,
                    selected = saved
                ) {
                    PixIcon(
                        if (hasKey) PixSymbols.CheckCircle else PixSymbols.Key, null, size = 26.dp, filled = true,
                        tint = if (hasKey) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        if (hasKey) "VModel connected" else "Connect VModel",
                        style = MaterialTheme.typography.titleLarge,
                        color = if (hasKey) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        if (hasKey) "Ready for image generation"
                        else "Add your key to start editing photos",
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (hasKey) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        Spacer(Modifier.height(14.dp))

        SettingsGroup(if (hasKey) "Replace key" else "Paste your key") {
            OutlinedTextField(
                value = key,
                onValueChange = { key = it.trim(); saved = false },
                label = { Text("VModel API key") },
                placeholder = { Text("Paste key here") },
                singleLine = true,
                shape = MaterialTheme.shapes.large,
                visualTransformation = if (reveal) androidx.compose.ui.text.input.VisualTransformation.None
                else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
                trailingIcon = {
                    IconAction(if (reveal) PixSymbols.VisibilityOff else PixSymbols.Visibility, if (reveal) "Hide key" else "Show key") {
                        reveal = !reveal
                    }
                },
                supportingText = { Text("Stored encrypted on this phone only") },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            PrimaryButton(
                if (hasKey) "Save new key" else "Save key",
                {
                    if (key.isNotBlank()) {
                        viewModel.saveApiKey(key)
                        key = ""
                        reveal = false
                        saved = true
                        refresh++
                        runTest()
                    }
                },
                Modifier.fillMaxWidth(),
                enabled = key.length >= 8,
                icon = PixSymbols.Save
            )
            Spacer(Modifier.height(10.dp))
            SecondaryButton(
                "Where do I find my key?",
                { runCatching { uriHandler.openUri("https://vmodel.ai/") } },
                Modifier.fillMaxWidth(),
                icon = PixSymbols.Help
            )
        }

        if (hasKey) {
            SettingsGroup("Connection") {
                when {
                    testing -> Row(verticalAlignment = Alignment.CenterVertically) {
                        androidx.compose.material3.LoadingIndicator(Modifier.size(32.dp))
                        Spacer(Modifier.width(12.dp))
                        Text("Checking your key with VModel", style = MaterialTheme.typography.bodyMedium)
                    }
                    testResult != null -> {
                        val r = testResult!!
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            PixIcon(
                                if (r.isSuccess) PixSymbols.CheckCircle else PixSymbols.Error, null, size = 22.dp, filled = true,
                                tint = if (r.isSuccess) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                r.fold(
                                    onSuccess = { "VModel connected" },
                                    onFailure = { "Connection check failed. Try again when your internet is stable." }
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (r.isSuccess) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error
                            )
                        }
                    }
                    else -> Text(
                        "Checks the key by reading your credit balance. No credits are used.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SecondaryButton("Test connection", { runTest() }, icon = PixSymbols.Wifi, enabled = !testing)
                    SecondaryButton("Remove key", {
                        viewModel.clearApiKey()
                        testResult = null
                        saved = false
                        refresh++
                    }, icon = PixSymbols.Delete)
                }
            }
        }

        SettingsGroup("V-Editor model & image transfer") {
            Text("vmodel/v-editor", style = MaterialTheme.typography.titleMedium)
            Text("Version " + settings.advanced.modelVersion.take(12) + "… · $0.01 per model request",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            SecondaryButton("View model documentation", { uriHandler.openUri("https://vmodel.ai/models/vmodel/v-editor/") }, Modifier.fillMaxWidth(), icon = PixSymbols.Info)
            Spacer(Modifier.height(8.dp))
            Text("Upload method", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    UploadMethod.TEMPORARY_HOSTING to "Temporary Image Hosting",
                    UploadMethod.ASK_EVERY_TIME to "Ask Every Time"
                ).forEach { (method, label) ->
                    Chip(label, settings.advanced.uploadMethod == method.name ||
                        (method == UploadMethod.TEMPORARY_HOSTING && settings.advanced.uploadMethod == UploadMethod.DIRECT_VMODEL.name), {
                        viewModel.updateSettings { it.copy(advanced = it.advanced.copy(uploadMethod = method.name, temporaryUpload = false)) }
                    })
                }
            }
            Spacer(Modifier.height(8.dp))
            InfoNote("VModel's official API accepts HTTPS image URLs and does not document direct file upload. Temporary hosting creates a public unlisted one-hour link, asks for consent on every generation, and never receives your VModel key.")
        }

        SettingsGroup("How your key is kept") {
            InfoNote("Encrypted with a hardware-backed Android Keystore key and sent only to api.vmodel.ai.", icon = PixSymbols.Shield)
            Spacer(Modifier.height(8.dp))
            InfoNote("Hidden on every screen, left out of backups and exports, and removed from activity logs.", icon = PixSymbols.VisibilityOff)
            if (settings.privacy.protectDeveloper && !viewModel.hasPin()) {
                Spacer(Modifier.height(12.dp))
                SecondaryButton("Protect with a PIN", { nav.to(Routes.PRIVACY) }, Modifier.fillMaxWidth(), icon = PixSymbols.Lock)
            }
            if (viewModel.developerSessionValid()) {
                Spacer(Modifier.height(8.dp))
                SecondaryButton("Lock now", { viewModel.lockDeveloperSession(); refresh++ }, Modifier.fillMaxWidth(), icon = PixSymbols.Lock)
            }
        }
    }
}
