package com.pixdroid.app.ui.screens

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.pixdroid.app.core.data.db.ResultEntity
import com.pixdroid.app.ui.AppViewModel
import com.pixdroid.app.ui.PixNavigator
import com.pixdroid.app.ui.common.PixTopBar
import com.pixdroid.app.ui.common.formatBytes
import com.pixdroid.app.ui.common.formatDateTime
import com.pixdroid.app.ui.components.IconAction
import com.pixdroid.app.ui.components.InfoNote
import com.pixdroid.app.ui.components.LabeledValue
import com.pixdroid.app.ui.components.PrimaryButton
import com.pixdroid.app.ui.components.SecondaryButton
import com.pixdroid.app.ui.components.StageBar
import com.pixdroid.app.ui.components.clickableNoRipple
import com.pixdroid.app.ui.icons.PixIcon
import com.pixdroid.app.ui.icons.PixSymbols
import com.pixdroid.app.ui.navigation.Routes

@Composable
fun ViewerScreen(viewModel: AppViewModel, nav: PixNavigator, resultId: String) {
    val result by viewModel.result(resultId).collectAsStateWithLifecycle()
    val context = LocalContext.current
    var confirmDelete by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(Color.Black)) {
        PixTopBar(
            title = result?.fileName ?: "Image",
            onBack = { nav.back() },
            subtitle = result?.let { "${it.width} x ${it.height}   ${formatBytes(it.sizeBytes)}" },
            actions = {
                result?.let { r ->
                    IconAction(
                        if (r.isFavorite) PixSymbols.Favorite else PixSymbols.FavoriteBorder,
                        "Favourite"
                    ) { viewModel.toggleFavorite(r) }
                    IconAction(PixSymbols.Compare, "Compare with original") { nav.to(Routes.compare(r.id)) }
                    IconAction(PixSymbols.Share, "Share") { shareResults(context, listOf(r)) }
                }
            }
        )
        val r = result
        if (r == null) {
            Box(Modifier.weight(1f).fillMaxWidth())
        } else {
            ZoomableImage(
                model = r.uri,
                modifier = Modifier.weight(1f).fillMaxWidth()
            )
            Column(
                Modifier
                    .fillMaxWidth()
                    .height(240.dp)
                    .background(MaterialTheme.colorScheme.surface)
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp)
            ) {
                Text("Details", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                LabeledValue("Mode", r.mode.lowercase().replaceFirstChar { it.uppercase() })
                LabeledValue("Dimensions", "${r.width} x ${r.height}")
                LabeledValue("File size", formatBytes(r.sizeBytes))
                LabeledValue("Created", formatDateTime(r.createdAt))
                LabeledValue("Validation", when (r.validation) {
                    "VALID" -> "Verified"
                    "UNCERTAIN" -> "Needs review"
                    "FAILED" -> "Failed check"
                    else -> "Not applicable"
                })
                LabeledValue("Folder", r.folderPath)
                if (r.providerTaskId != null) LabeledValue("VModel task", r.providerTaskId!!)
                Spacer(Modifier.height(10.dp))
                Text("Prompt", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(4.dp))
                Text(r.prompt.ifBlank { "No prompt stored." }, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SecondaryButton("Compare", { nav.to(Routes.compare(r.id)) }, icon = PixSymbols.Compare)
                    SecondaryButton("Delete", { confirmDelete = true }, icon = PixSymbols.Delete)
                }
                if (confirmDelete) {
                    Spacer(Modifier.height(12.dp))
                    InfoNote("Delete the image from your device as well? This cannot be undone.", icon = "warning")
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PrimaryButton("Delete file", {
                            confirmDelete = false
                            viewModel.deleteResult(r, deleteFile = true)
                            nav.back()
                        }, icon = PixSymbols.Delete)
                        SecondaryButton("Remove from index", {
                            confirmDelete = false
                            viewModel.deleteResult(r, deleteFile = false)
                            nav.back()
                        })
                    }
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }
}

@Composable
fun ZoomableImage(model: Any, modifier: Modifier = Modifier) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    val state = rememberTransformableState { zoomChange, panChange, _ ->
        scale = (scale * zoomChange).coerceIn(1f, 6f)
        offset = if (scale > 1f) offset + panChange else Offset.Zero
    }
    Box(modifier.clip(RoundedCornerShape(0.dp)), contentAlignment = Alignment.Center) {
        AsyncImage(
            model = model,
            contentDescription = "Full image",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(
                    scaleX = scale,
                    scaleY = scale,
                    translationX = offset.x,
                    translationY = offset.y
                )
                .transformable(state)
        )
        Text(
            if (scale > 1.01f) "%.1fx".format(scale) else "Pinch to zoom",
            Modifier
                .align(Alignment.BottomEnd)
                .padding(12.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color.Black.copy(alpha = 0.4f))
                .padding(horizontal = 8.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelSmall,
            color = Color.White
        )
    }
}

@Composable
fun CompareScreen(viewModel: AppViewModel, nav: PixNavigator, resultId: String) {
    val result by viewModel.result(resultId).collectAsStateWithLifecycle()
    var split by remember { mutableFloatStateOf(0.5f) }

    Column(Modifier.fillMaxSize().background(Color.Black)) {
        PixTopBar(
            title = "Compare",
            onBack = { nav.back() },
            subtitle = "Original / edited",
            actions = {
                IconAction(PixSymbols.Close, "Close") { nav.back() }
            }
        )
        val r = result
        if (r == null) {
            Box(Modifier.weight(1f))
        } else {
            val original = r.originalUri ?: r.sourceUri
            if (original == null) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text("No original image was recorded for this result.", color = Color.White)
                }
            } else {
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .pointerInput(Unit) {
                            detectHorizontalDragGestures { change, _ ->
                                split = (change.position.x / size.width).coerceIn(0.02f, 0.98f)
                            }
                        }
                ) {
                    AsyncImage(
                        model = r.uri,
                        contentDescription = "Edited",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(split)
                            .clip(RoundedCornerShape(0.dp))
                    ) {
                        AsyncImage(
                            model = original,
                            contentDescription = "Original",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Box(
                        Modifier
                            .fillMaxHeight()
                            .width(2.dp)
                            .background(Color.White)
                            .graphicsLayer { translationX = split * this.size.width }
                    )
                    Row(
                        Modifier
                            .align(Alignment.BottomCenter)
                            .padding(16.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.Black.copy(alpha = 0.5f))
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text("Drag to reveal the original", color = Color.White, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(18.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SecondaryButton("Viewer", { nav.to(Routes.viewer(r.id)) }, icon = PixSymbols.Photo)
                val shareContext = LocalContext.current
                SecondaryButton("Share", { shareResults(shareContext, listOf(r)) }, icon = PixSymbols.Share)
            }
        }
    }
}
