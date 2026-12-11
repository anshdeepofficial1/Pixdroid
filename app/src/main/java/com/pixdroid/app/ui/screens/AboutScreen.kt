package com.pixdroid.app.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pixdroid.app.BuildConfig
import com.pixdroid.app.ui.AppViewModel
import com.pixdroid.app.ui.PixNavigator
import com.pixdroid.app.ui.common.PixTopBar
import com.pixdroid.app.ui.components.GradientOrb
import com.pixdroid.app.ui.components.InfoNote
import com.pixdroid.app.ui.components.PixCard
import com.pixdroid.app.ui.components.PrimaryButton
import com.pixdroid.app.ui.components.SecondaryButton
import com.pixdroid.app.ui.icons.PixIcon
import com.pixdroid.app.ui.icons.PixSymbols
import com.pixdroid.app.ui.navigation.Routes
import kotlinx.coroutines.launch

@Composable
fun AboutScreen(viewModel: AppViewModel, nav: PixNavigator) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp)
    ) {
        PixTopBar("About Pixdroid", onBack = { nav.back() })
        Box(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(
                    Brush.linearGradient(
                        listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary)
                    )
                )
        ) {
            GradientOrb(Modifier.align(Alignment.TopEnd), size = 200)
            Column(Modifier.padding(24.dp)) {
                Text("Pixdroid", style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.onPrimary)
                Text(
                    "Version ${BuildConfig.VERSION_NAME} · ${if (BuildConfig.DEBUG) "debug" else "release"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    "A native Android studio for AI image editing, built around VModel v-editor and a deterministic on-device pairing engine.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f)
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        PixCard {
            Text("Model", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(4.dp))
            Text(settings.advanced.modelName, style = MaterialTheme.typography.bodyMedium)
            Text(settings.advanced.modelVersion, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            Text("Endpoint", style = MaterialTheme.typography.titleSmall)
            Text(settings.advanced.baseUrl, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(12.dp))
        PixCard {
            Text("Honesty notes", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(8.dp))
            Text("• On-device enhancement interpolates pixels; it is not AI super-resolution.", style = MaterialTheme.typography.bodySmall)
            Text("• Smart Pairing uses one provider task for two compatible images; watermarks or provider limits may still apply.", style = MaterialTheme.typography.bodySmall)
            Text("• Output resolutions follow the provider's returned file. Pixdroid reports the real dimensions it saved.", style = MaterialTheme.typography.bodySmall)
            Text("• Your API key is required. Pixdroid has no bundled key and no proxy server.", style = MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.height(12.dp))
        PixCard {
            Text("Packages", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(6.dp))
            Text("Jetpack Compose · Material 3 Expressive · Room · DataStore · OkHttp · Coil · Kotlinx Serialization", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(12.dp))
        SecondaryButton("Privacy & security", { nav.to(Routes.PRIVACY) }, icon = PixSymbols.Shield)
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
fun HelpScreen(viewModel: AppViewModel, nav: PixNavigator) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp)
    ) {
        PixTopBar("Help", onBack = { nav.back() }, subtitle = "Permissions and troubleshooting")
        PixCard {
            Text("Getting started", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            HelpLine("1", "Add your VModel API key in Settings → Advanced → Developer options → Authentication → API Configuration.")
            HelpLine("2", "Pick a workflow on the Create tab.")
            HelpLine("3", "Watch real stages in Processing. Results save automatically.")
        }
        Spacer(Modifier.height(12.dp))
        PixCard {
            Text("Why can't I generate?", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Text("• No key: add one and test the connection.", style = MaterialTheme.typography.bodySmall)
            Text("• 401/403: the key is invalid or lacks task permission.", style = MaterialTheme.typography.bodySmall)
            Text("• 402: insufficient VModel credits.", style = MaterialTheme.typography.bodySmall)
            Text("• Timeout: Pixdroid keeps the provider task id and retries polling; it does not resubmit automatically.", style = MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.height(12.dp))
        PixCard {
            Text("Where are my images?", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Text("Results: Pictures/Pixdroid/Results/YYYY-MM-DD", style = MaterialTheme.typography.bodySmall)
            Text("Enhanced: Pictures/Pixdroid/Enhanced", style = MaterialTheme.typography.bodySmall)
            Text("ZIP exports: Downloads via MediaStore", style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(8.dp))
            Text("They survive uninstall and appear in your system gallery.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(12.dp))
        PixCard {
            Text("Smart Pairing", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Text(
                "Pairing composes two compatible photos into one canvas, edits them in a single provider task, then splits the result using the recorded panel geometry. " +
                    "Panels are validated with perceptual hashing. An odd image is always edited individually.",
                style = MaterialTheme.typography.bodySmall
            )
        }
        Spacer(Modifier.height(12.dp))
        InfoNote("Pixdroid stores images through MediaStore and keeps metadata in Room. No image binaries live in the database.")
        Spacer(Modifier.height(12.dp))
        SecondaryButton("Open activity log", { nav.to(Routes.LOGS) }, icon = PixSymbols.Description)
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun HelpLine(index: String, text: String) {
    Row(Modifier.padding(vertical = 4.dp)) {
        Box(
            Modifier.size(22.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) { Text(index, style = MaterialTheme.typography.labelSmall) }
        Spacer(Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.bodySmall)
    }
}

private data class OnboardPage(
    val icon: String,
    val title: String,
    val body: String
)

@Composable
fun OnboardingScreen(viewModel: AppViewModel, onDone: () -> Unit) {
    val pages = listOf(
        OnboardPage(
            PixSymbols.AutoAwesome,
            "Edit with intent",
            "Single, Batch, Reference and Enhance — one consistent studio with a real prompt pipeline."
        ),
        OnboardPage(
            PixSymbols.Merge,
            "Smart Pairing 2.0",
            "Two compatible photos, one provider task, validated panels. Credits saved without losing a frame."
        ),
        OnboardPage(
            PixSymbols.Shield,
            "Local-first by design",
            "Results save straight to Pictures/Pixdroid. Your VModel key stays encrypted in the Android Keystore."
        )
    )
    val pager = rememberPagerState(pageCount = { pages.size })
    val scope = rememberCoroutineScope()
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val context = androidx.compose.ui.platform.LocalContext.current

    Column(Modifier.fillMaxSize().padding(24.dp)) {
        Spacer(Modifier.height(30.dp))
        Text("Pixdroid", style = MaterialTheme.typography.displaySmall)
        Text("AI image studio", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(24.dp))
        HorizontalPager(
            state = pager,
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) { page ->
            val item = pages[page]
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Box(
                    Modifier
                        .size(128.dp)
                        .clip(RoundedCornerShape(40.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primaryContainer,
                                    MaterialTheme.colorScheme.tertiaryContainer
                                )
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    PixIcon(item.icon, null, size = 56.dp, tint = MaterialTheme.colorScheme.onPrimaryContainer, filled = true)
                }
                Spacer(Modifier.height(28.dp))
                Text(item.title, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
                Spacer(Modifier.height(10.dp))
                Text(
                    item.body,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(vertical = 18.dp),
            horizontalArrangement = Arrangement.Center
        ) {
            pages.indices.forEach { index ->
                Box(
                    Modifier
                        .padding(horizontal = 4.dp)
                        .size(width = if (index == pager.currentPage) 22.dp else 8.dp, height = 8.dp)
                        .clip(CircleShape)
                        .background(
                            if (index == pager.currentPage) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surfaceContainerHighest
                        )
                )
            }
        }
        PrimaryButton(
            if (pager.currentPage == pages.lastIndex) "Start creating" else "Next",
            {
                if (pager.currentPage == pages.lastIndex) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                    onDone()
                } else {
                    scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
                }
            },
            Modifier.fillMaxWidth(),
            icon = PixSymbols.ArrowForward
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "You will add your own VModel API key after this. Pixdroid does not include one.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

