package com.pixdroid.app.ui.screens.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.pixdroid.app.core.designsystem.PixShapes
import com.pixdroid.app.core.designsystem.ShapeBadge
import com.pixdroid.app.core.model.AppSettings
import com.pixdroid.app.ui.AppViewModel
import com.pixdroid.app.ui.common.biometricsAvailable
import com.pixdroid.app.ui.common.requireFragmentActivity
import com.pixdroid.app.ui.common.showBiometricPrompt
import com.pixdroid.app.ui.components.PixCard
import com.pixdroid.app.ui.components.PrimaryButton
import com.pixdroid.app.ui.components.SecondaryButton
import com.pixdroid.app.ui.icons.PixIcon
import com.pixdroid.app.ui.icons.PixSymbols

/**
 * Describes whether protected developer screens (API configuration) can be shown.
 *
 * The gate only blocks when there is something to authenticate with. A fresh install has no
 * PIN and may have no biometrics, and the user must still be able to enter their first API key.
 */
enum class GateState { OPEN, LOCKED }

fun gateState(viewModel: AppViewModel, settings: AppSettings, biometricReady: Boolean): GateState {
    if (!settings.privacy.protectDeveloper) return GateState.OPEN
    if (viewModel.developerSessionValid()) return GateState.OPEN
    val hasCredential = viewModel.hasPin() || biometricReady
    return if (hasCredential) GateState.LOCKED else GateState.OPEN
}

/**
 * Inline unlock panel: PIN field plus optional biometrics. Never navigates away, so the user
 * always has a way forward from the API key screen.
 */
@Composable
fun DeveloperUnlockPanel(
    viewModel: AppViewModel,
    settings: AppSettings,
    onUnlocked: () -> Unit,
    title: String = "Unlock API settings",
    message: String = "Your API key is protected. Enter your app PIN to continue."
) {
    val context = LocalContext.current
    val activity = requireFragmentActivity(context)
    val biometricReady = settings.privacy.biometric && activity != null && biometricsAvailable(context)
    val hasPin = remember { viewModel.hasPin() }
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var attempts by remember { mutableIntStateOf(0) }

    fun promptBiometric() {
        if (activity == null) return
        showBiometricPrompt(
            activity, title, "Confirm it is you",
            onSuccess = { viewModel.unlockDeveloperSession(); onUnlocked() },
            onFailure = { }
        )
    }

    fun submit() {
        if (pin.length < 4) return
        if (viewModel.verifyPin(pin)) {
            viewModel.unlockDeveloperSession()
            error = null
            onUnlocked()
        } else {
            attempts++
            pin = ""
            error = "That PIN is not correct. Try again."
        }
    }

    LaunchedEffect(Unit) { if (biometricReady) promptBiometric() }

    PixCard(container = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(8.dp))
            ShapeBadge(
                shape = PixShapes.Key,
                size = 84.dp,
                color = MaterialTheme.colorScheme.primaryContainer,
                selected = error != null
            ) {
                PixIcon(PixSymbols.Lock, null, size = 34.dp, tint = MaterialTheme.colorScheme.onPrimaryContainer, filled = true)
            }
            Spacer(Modifier.height(18.dp))
            Text(title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
            Spacer(Modifier.height(6.dp))
            Text(
                if (hasPin) message else "Use your fingerprint or face to continue.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(20.dp))
            if (hasPin) {
                OutlinedTextField(
                    value = pin,
                    onValueChange = { pin = it.filter(Char::isDigit).take(8); error = null },
                    label = { Text("App PIN") },
                    singleLine = true,
                    isError = error != null,
                    supportingText = { Text(error ?: "4 to 8 digits") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                PrimaryButton("Unlock", { submit() }, Modifier.fillMaxWidth(), icon = PixSymbols.Lock, enabled = pin.length >= 4)
            }
            AnimatedVisibility(biometricReady) {
                Column {
                    Spacer(Modifier.height(10.dp))
                    SecondaryButton("Use fingerprint or face", { promptBiometric() }, Modifier.fillMaxWidth(), icon = PixSymbols.Fingerprint)
                }
            }
            if (attempts >= 3) {
                Spacer(Modifier.height(12.dp))
                Text(
                    "Forgot your PIN? Remove it from Settings > Privacy & security after unlocking with biometrics, or clear app data to start over.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
internal fun rememberBiometricReady(settings: AppSettings): Boolean {
    val context = LocalContext.current
    return settings.privacy.biometric && requireFragmentActivity(context) != null && biometricsAvailable(context)
}
