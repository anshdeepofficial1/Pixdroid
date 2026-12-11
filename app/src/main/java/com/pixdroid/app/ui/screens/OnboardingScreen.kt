package com.pixdroid.app.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialShapes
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon
import com.pixdroid.app.core.designsystem.LocalPixMotion
import com.pixdroid.app.core.designsystem.MorphShape
import com.pixdroid.app.ui.AppViewModel
import com.pixdroid.app.ui.common.IconAction
import com.pixdroid.app.ui.components.InfoNote
import com.pixdroid.app.ui.components.PrimaryButton
import com.pixdroid.app.ui.icons.PixIcon
import com.pixdroid.app.ui.icons.PixSymbols
import kotlinx.coroutines.launch
import kotlin.math.absoluteValue

private data class OnboardPage(
    val icon: String,
    val shape: RoundedPolygon,
    val title: String,
    val body: String
)

/**
 * Four-step welcome. The hero is one shape that morphs as you swipe, so each idea has its own
 * silhouette: a cookie for single edits, a clover for batches, a sun for pairing and a gem for
 * the API key that unlocks everything.
 */
@Composable
fun OnboardingScreen(viewModel: AppViewModel, onDone: () -> Unit) {
    val pages = remember {
        listOf(
            OnboardPage(
                PixSymbols.AutoAwesome, MaterialShapes.Cookie9Sided,
                "Describe the edit, Pixdroid does the rest",
                "Change a background, the lighting or a whole style with one sentence. Edit a single photo, a batch, match a reference or enhance quality."
            ),
            OnboardPage(
                PixSymbols.Photos, MaterialShapes.Clover4Leaf,
                "Edit up to 500 photos at once",
                "Batch mode applies one prompt to every photo and keeps working in the background until the queue is done."
            ),
            OnboardPage(
                PixSymbols.Merge, MaterialShapes.Sunny,
                "Two photos, one credit",
                "Smart Pairing sends compatible photos together, then splits and checks each result before saving it to Pictures/Pixdroid."
            ),
            OnboardPage(
                PixSymbols.Key, MaterialShapes.Gem,
                "Connect your VModel key",
                "Pixdroid uses your own VModel account. Paste your API key now, or add it later from Settings."
            )
        )
    }
    val pager = rememberPagerState(pageCount = { pages.size })
    val scope = rememberCoroutineScope()
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val motion = LocalPixMotion.current.scale
    var key by remember { mutableStateOf("") }
    var reveal by remember { mutableStateOf(false) }
    val lastPage = pages.lastIndex
    val onKeyPage = pager.currentPage == lastPage

    fun finish() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        onDone()
    }

    // Morph between the shape of the settled page and its neighbour as the pager moves.
    val offset = pager.currentPageOffsetFraction
    val fromIndex = pager.currentPage
    val toIndex = (if (offset >= 0f) fromIndex + 1 else fromIndex - 1).coerceIn(0, lastPage)
    val morph = remember(fromIndex, toIndex) { Morph(pages[fromIndex].shape, pages[toIndex].shape) }
    val progress = if (fromIndex == toIndex) 0f else offset.absoluteValue

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 24.dp)
    ) {
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Pixdroid", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            if (!onKeyPage) {
                TextButton(onClick = { scope.launch { pager.animateScrollToPage(lastPage) } }) { Text("Skip") }
            }
        }

        Box(
            Modifier.fillMaxWidth().height(if (onKeyPage) 150.dp else 260.dp),
            contentAlignment = Alignment.Center
        ) {
            val heroSize by animateDpAsState(if (onKeyPage) 112.dp else 200.dp, label = "hero")
            Box(
                Modifier
                    .size(heroSize)
                    .graphicsLayer { rotationZ = (fromIndex + offset) * 40f * motion }
                    .clip(MorphShape(morph, progress))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                AnimatedContent(pages[pager.currentPage].icon, label = "icon") { icon ->
                    PixIcon(
                        icon, null,
                        size = heroSize * 0.36f,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        filled = true,
                        modifier = Modifier.graphicsLayer { rotationZ = -(fromIndex + offset) * 40f * motion }
                    )
                }
            }
        }

        HorizontalPager(
            state = pager,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) { page ->
            val item = pages[page]
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.Start
            ) {
                Text(item.title, style = MaterialTheme.typography.headlineLarge)
                Spacer(Modifier.height(12.dp))
                Text(
                    item.body,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (page == lastPage) {
                    Spacer(Modifier.height(24.dp))
                    OutlinedTextField(
                        value = key,
                        onValueChange = { key = it.trim() },
                        label = { Text("VModel API key") },
                        placeholder = { Text("Paste key here") },
                        singleLine = true,
                        shape = MaterialTheme.shapes.large,
                        visualTransformation = if (reveal) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
                        trailingIcon = {
                            IconAction(if (reveal) PixSymbols.VisibilityOff else PixSymbols.Visibility, if (reveal) "Hide key" else "Show key") {
                                reveal = !reveal
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(12.dp))
                    InfoNote(
                        "Encrypted with Android Keystore and sent only to VModel. Find it in your VModel account under API keys.",
                        icon = PixSymbols.Shield
                    )
                }
            }
        }

        // Page indicator: the current page stretches into a pill.
        Row(
            Modifier.fillMaxWidth().padding(vertical = 16.dp),
            horizontalArrangement = Arrangement.Center
        ) {
            pages.indices.forEach { index ->
                val width by animateDpAsState(if (index == pager.currentPage) 28.dp else 8.dp, label = "dot")
                Box(
                    Modifier
                        .padding(horizontal = 4.dp)
                        .size(width = width, height = 8.dp)
                        .clip(CircleShape)
                        .background(
                            if (index == pager.currentPage) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outlineVariant
                        )
                )
            }
        }

        if (onKeyPage) {
            PrimaryButton(
                if (key.isNotBlank()) "Save key and start" else "Start without a key",
                {
                    if (key.length >= 8) viewModel.saveApiKey(key)
                    key = ""
                    finish()
                },
                Modifier.fillMaxWidth(),
                icon = if (key.isNotBlank()) PixSymbols.Save else PixSymbols.ArrowForward,
                enabled = key.isEmpty() || key.length >= 8
            )
        } else {
            PrimaryButton(
                "Next",
                { scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } },
                Modifier.fillMaxWidth(),
                icon = PixSymbols.ArrowForward
            )
        }
        Spacer(Modifier.height(12.dp))
    }
}
