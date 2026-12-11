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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pixdroid.app.ui.AppViewModel
import com.pixdroid.app.ui.common.biometricsAvailable
import com.pixdroid.app.ui.common.requireFragmentActivity
import com.pixdroid.app.ui.common.showBiometricPrompt
import com.pixdroid.app.ui.components.GradientOrb
import com.pixdroid.app.ui.components.PrimaryButton
import com.pixdroid.app.ui.components.SecondaryButton
import com.pixdroid.app.ui.components.clickableNoRipple
import com.pixdroid.app.ui.icons.PixIcon
import com.pixdroid.app.ui.icons.PixSymbols

@Composable
fun LockScreen(viewModel: AppViewModel, onUnlocked: () -> Unit) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    fun submit(candidate: String) {
        if (viewModel.verifyPin(candidate)) {
            onUnlocked()
        } else {
            error = "Incorrect PIN. Try again."
            pin = ""
        }
    }

    fun tryBiometric() {
        val activity = requireFragmentActivity(context) ?: return
        showBiometricPrompt(
            activity,
            title = "Unlock Pixdroid",
            subtitle = "Confirm it is you",
            onSuccess = { onUnlocked() },
            onFailure = { message -> error = message }
        )
    }

    LaunchedEffect(Unit) {
        if (settings.privacy.biometric && biometricsAvailable(context) && viewModel.hasPin()) {
            tryBiometric()
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        GradientOrb(Modifier.align(Alignment.TopEnd), size = 300)
        Column(
            Modifier
                .fillMaxSize()
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                Modifier.size(76.dp).clip(RoundedCornerShape(26.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                PixIcon(PixSymbols.Lock, null, size = 34.dp, tint = MaterialTheme.colorScheme.onPrimaryContainer, filled = true)
            }
            Spacer(Modifier.height(18.dp))
            Text("Pixdroid is locked", style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(6.dp))
            Text(
                "Enter your PIN to open your studio.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(24.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                repeat(4) { index ->
                    val filled = pin.length > index
                    Box(
                        Modifier.size(14.dp).clip(CircleShape).background(
                            if (filled) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surfaceContainerHighest
                        )
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                error ?: " ",
                style = MaterialTheme.typography.bodySmall,
                color = if (error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(14.dp))

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9")).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        row.forEach { digit -> KeypadKey(digit) {
                            if (pin.length < 8) {
                                error = null
                                pin += digit
                                if (pin.length == 4 && viewModel.verifyPin(pin)) onUnlocked()
                            }
                        } }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    KeypadKey("?") { if (pin.isNotEmpty()) pin = pin.dropLast(1) }
                    KeypadKey("0") {
                        if (pin.length < 8) {
                            error = null
                            pin += "0"
                        }
                    }
                    KeypadKey("OK") {
                        if (pin.length >= 4) submit(pin) else error = "PIN must be at least 4 digits."
                    }
                }
            }

            Spacer(Modifier.height(22.dp))
            if (settings.privacy.biometric && biometricsAvailable(context)) {
                SecondaryButton("Use biometrics", { tryBiometric() }, icon = PixSymbols.Fingerprint)
            }
            Spacer(Modifier.height(8.dp))
            PrimaryButton(
                "Unlock",
                { if (pin.length >= 4) submit(pin) else error = "PIN must be at least 4 digits." },
                Modifier.fillMaxWidth(),
                icon = PixSymbols.Lock
            )
        }
    }
}

@Composable
private fun KeypadKey(label: String, onClick: () -> Unit) {
    Box(
        Modifier
            .size(width = 78.dp, height = 54.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickableNoRipple(onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            style = if (label.length > 1) MaterialTheme.typography.labelLarge
            else MaterialTheme.typography.titleLarge
        )
    }
}
