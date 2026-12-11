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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pixdroid.app.BuildConfig
import com.pixdroid.app.core.model.AdvancedSettings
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

    SettingsScaffold(
        "Credits", "Estimates and warnings", nav::back,
        onReset = { scope.launch { viewModel.resetSection("credits") } }
    ) {
        SettingsGroup("Live balance") {
            Text(
                credits.credits?.let { "%.2f".format(it) } ?: if (viewModel.hasApiKey()) "Not loaded" else "No API key",
                style = MaterialTheme.typography.displaySmall
            )
            Text("VModel credits", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(10.dp))
            SecondaryButton("Refresh balance", { viewModel.refreshCredits() }, icon = PixSymbols.Refresh)
            credits.error?.let {
                Spacer(Modifier.height(8.dp))
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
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
            SettingsLink(PixSymbols.Developer, "Developer options", "Authentication ? API Configuration") { nav.to(Routes.DEVELOPER) }
            SettingsLink(PixSymbols.Key, "API configuration", viewModel.apiKeyMasked()) { nav.to(Routes.API_CONFIG) }
        }
    }
}

@Composable
fun DeveloperScreen(viewModel: AppViewModel, nav: PixNavigator) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val unlocked = viewModel.developerSessionValid() || !settings.privacy.protectDeveloper
    val context = LocalContext.current

    SettingsScaffold("Developer options", "Authentication and diagnostics", nav::back) {
        SettingsGroup("Authentication") {
            SettingsLink(PixSymbols.Key, "API Configuration", viewModel.apiKeyMasked()) { nav.to(Routes.API_CONFIG) }
            SettingsLink(PixSymbols.Shield, "Privacy & app lock", "PIN and biometric protection") { nav.to(Routes.PRIVACY) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (unlocked) {
                    SecondaryButton("Lock session", { viewModel.lockDeveloperSession() }, icon = PixSymbols.Lock)
                } else {
                    PrimaryButton("Unlock session", {
                        val activity = requireFragmentActivity(context)
                        if (settings.privacy.biometric && activity != null && biometricsAvailable(context)) {
                            showBiometricPrompt(activity, "Unlock developer options", "Authenticate to manage the API key",
                                onSuccess = { viewModel.unlockDeveloperSession() },
                                onFailure = { })
                        } else {
                            nav.to(Routes.PRIVACY)
                        }
                    }, icon = PixSymbols.Fingerprint)
                }
            }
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
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var sessionUnlocked by remember { mutableStateOf(viewModel.developerSessionValid()) }
    var key by remember { mutableStateOf("") }
    var reveal by remember { mutableStateOf(false) }
    var testing by remember { mutableStateOf(false) }
    var testMessage by remember { mutableStateOf<String?>(null) }
    val needsAuth = settings.privacy.protectDeveloper && !sessionUnlocked
    val hasKey = viewModel.hasApiKey()

    SettingsScaffold("API Configuration", "Your own VModel key", nav::back) {
        if (needsAuth) {
            SettingsGroup("Authentication required") {
                InfoNote("Developer options are protected. Authenticate to view or change the API key.")
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val activity = requireFragmentActivity(context)
                    if (settings.privacy.biometric && activity != null && biometricsAvailable(context)) {
                        PrimaryButton("Unlock with biometrics", {
                            showBiometricPrompt(activity, "Unlock API configuration", "Confirm it is you",
                                onSuccess = { viewModel.unlockDeveloperSession(); sessionUnlocked = true },
                                onFailure = { })
                        }, icon = PixSymbols.Fingerprint)
                    }
                    SecondaryButton("Use PIN", { nav.to(Routes.PRIVACY) }, icon = PixSymbols.Key)
                }
            }
            return@SettingsScaffold
        }

        SettingsGroup("Current key") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    viewModel.apiKeyMasked(),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    if (hasKey) "Encrypted" else "Missing",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (hasKey) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                )
            }
            Spacer(Modifier.height(8.dp))
            InfoNote("Create a key in your VModel account. Pixdroid never asks for your VModel password and never sends the key anywhere except api.vmodel.ai.")
        }

        SettingsGroup(if (hasKey) "Replace key" else "Add key") {
            OutlinedTextField(
                value = key,
                onValueChange = { key = it.trim() },
                label = { Text("VModel API key") },
                singleLine = true,
                visualTransformation = if (reveal) androidx.compose.ui.text.input.VisualTransformation.None
                else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                trailingIcon = {
                    IconAction(if (reveal) PixSymbols.VisibilityOff else PixSymbols.Visibility, "Toggle visibility") {
                        reveal = !reveal
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PrimaryButton(
                    "Save encrypted",
                    {
                        if (key.isNotBlank()) {
                            viewModel.saveApiKey(key)
                            key = ""
                            testMessage = null
                        }
                    },
                    enabled = key.isNotBlank(),
                    icon = PixSymbols.Save
                )
                SecondaryButton("Test connection", {
                    testing = true
                    testMessage = null
                    scope.launch {
                        val result = viewModel.testConnection()
                        testing = false
                        testMessage = result.fold(
                            onSuccess = { "Connected. Balance: %.2f credits.".format(it) },
                            onFailure = { it.message ?: "Connection failed." }
                        )
                    }
                }, icon = PixSymbols.Wifi, enabled = hasKey && !testing)
            }
            if (testing) {
                Spacer(Modifier.height(8.dp))
                Text("Testing...", style = MaterialTheme.typography.bodySmall)
            }
            testMessage?.let {
                Spacer(Modifier.height(8.dp))
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
        }

        SettingsGroup("Account") {
            Text(
                credits.credits?.let { "%.2f credits".format(it) } ?: "Balance not loaded",
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SecondaryButton("Refresh balance", { viewModel.refreshCredits() }, icon = PixSymbols.Refresh)
                if (hasKey) {
                    SecondaryButton("Remove key", {
                        viewModel.clearApiKey()
                        testMessage = null
                    }, icon = PixSymbols.Delete)
                }
            }
        }

        SettingsGroup("Security") {
            Text("* AES-GCM with a non-exportable Android Keystore key", style = MaterialTheme.typography.bodySmall)
            Text("* Masked in every UI surface", style = MaterialTheme.typography.bodySmall)
            Text("* Excluded from preference exports and backups", style = MaterialTheme.typography.bodySmall)
            Text("* Redacted from activity logs", style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(8.dp))
            SecondaryButton("Lock developer session", { viewModel.lockDeveloperSession(); sessionUnlocked = false }, icon = PixSymbols.Lock)
        }
    }
}
