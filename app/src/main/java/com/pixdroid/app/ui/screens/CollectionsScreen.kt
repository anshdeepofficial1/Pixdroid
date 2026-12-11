package com.pixdroid.app.ui.screens

import android.content.Intent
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.pixdroid.app.core.data.db.CollectionEntity
import com.pixdroid.app.core.data.db.ResultEntity
import com.pixdroid.app.core.storage.ZipExportReport
import com.pixdroid.app.ui.AppViewModel
import com.pixdroid.app.ui.PixNavigator
import com.pixdroid.app.ui.common.PixTopBar
import com.pixdroid.app.ui.common.formatBytes
import com.pixdroid.app.ui.common.shortPrompt
import com.pixdroid.app.ui.components.EmptyState
import com.pixdroid.app.ui.components.IconAction
import com.pixdroid.app.ui.components.InfoNote
import com.pixdroid.app.ui.components.PixCard
import com.pixdroid.app.ui.components.PrimaryButton
import com.pixdroid.app.ui.components.SecondaryButton
import com.pixdroid.app.ui.components.StageBar
import com.pixdroid.app.ui.components.SwitchRow
import com.pixdroid.app.ui.components.clickableNoRipple
import com.pixdroid.app.ui.icons.PixIcon
import com.pixdroid.app.ui.icons.PixSymbols
import com.pixdroid.app.ui.navigation.Routes
import kotlinx.coroutines.launch

@Composable
fun CollectionsScreen(viewModel: AppViewModel, nav: PixNavigator) {
    val collections by viewModel.collections.collectAsStateWithLifecycle()
    var creating by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }

    Column(Modifier.fillMaxSize()) {
        PixTopBar(
            "Collections",
            onBack = { nav.back() },
            subtitle = "Group results without moving files",
            actions = {
                IconAction(PixSymbols.Add, "New collection") { creating = true }
            }
        )
        if (collections.isEmpty()) {
            EmptyState(
                icon = PixSymbols.Folder,
                title = "No collections yet",
                message = "Collections are lightweight groups. Images stay where they were saved.",
                action = { PrimaryButton("New collection", { creating = true }, icon = PixSymbols.Add) }
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(18.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(collections.size, key = { collections[it].id }) { index ->
                    val collection = collections[index]
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                            .clickableNoRipple { nav.to(Routes.collection(collection.id)) }
                            .padding(18.dp)
                    ) {
                        Box(
                            Modifier.size(44.dp).clip(RoundedCornerShape(15.dp))
                                .background(MaterialTheme.colorScheme.secondaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            PixIcon(PixSymbols.Folder, null, size = 22.dp, tint = MaterialTheme.colorScheme.onSecondaryContainer, filled = true)
                        }
                        Spacer(Modifier.height(14.dp))
                        Text(collection.name, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(3.dp))
                        Text("Tap to open", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }

    if (creating) {
        AlertDialog(
            onDismissRequest = { creating = false },
            title = { Text("New collection") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.createCollection(name)
                    name = ""
                    creating = false
                }, enabled = name.isNotBlank()) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { creating = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun CollectionDetailScreen(viewModel: AppViewModel, nav: PixNavigator, collectionId: String) {
    val collections by viewModel.collections.collectAsStateWithLifecycle()
    val collection = collections.firstOrNull { it.id == collectionId }
    val items by viewModel.collectionResults(collectionId).collectAsStateWithLifecycle()
    val allResults by viewModel.results.collectAsStateWithLifecycle()
    var adding by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        PixTopBar(
            collection?.name ?: "Collection",
            onBack = { nav.back() },
            subtitle = "${items.size} images",
            actions = {
                IconAction(PixSymbols.Add, "Add images") { adding = true }
                IconAction(PixSymbols.Delete, "Delete collection") { confirmDelete = true }
            }
        )
        if (items.isEmpty()) {
            EmptyState(
                icon = PixSymbols.Folder,
                title = "Empty collection",
                message = "Add results from the gallery. Files are not duplicated.",
                action = { PrimaryButton("Add images", { adding = true }, icon = PixSymbols.Add) }
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                contentPadding = PaddingValues(18.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(items.size, key = { items[it].id }) { index ->
                    val result = items[index]
                    Box(
                        Modifier.fillMaxWidth().aspectRatio(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .clickableNoRipple { nav.to(Routes.viewer(result.id)) }
                    ) {
                        AsyncImage(
                            model = result.uri,
                            contentDescription = result.fileName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            Modifier.align(Alignment.TopEnd).padding(4.dp).size(24.dp).clip(androidx.compose.foundation.shape.CircleShape)
                                .background(Color.Black.copy(alpha = 0.45f))
                                .clickableNoRipple { viewModel.removeFromCollection(collectionId, result.id) },
                            contentAlignment = Alignment.Center
                        ) {
                            PixIcon(PixSymbols.Close, "Remove from collection", size = 14.dp, tint = Color.White)
                        }
                    }
                }
            }
        }
    }

    if (adding) {
        AlertDialog(
            onDismissRequest = { adding = false },
            title = { Text("Add results") },
            text = {
                if (allResults.isEmpty()) {
                    Text("No results yet.")
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(4),
                        modifier = Modifier.height(330.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(allResults.size) { index ->
                            val result = allResults[index]
                            val selected = items.any { it.id == result.id }
                            Box(
                                Modifier.aspectRatio(1f).clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                    .clickableNoRipple {
                                        if (selected) viewModel.removeFromCollection(collectionId, result.id)
                                        else viewModel.addToCollection(collectionId, listOf(result.id))
                                    }
                            ) {
                                AsyncImage(
                                    model = result.uri,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                if (selected) {
                                    Box(
                                        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        PixIcon(PixSymbols.Check, null, size = 20.dp, tint = Color.White)
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { adding = false }) { Text("Done") } }
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete collection?") },
            text = { Text("Only the grouping is removed. Images remain in Pictures/Pixdroid.") },
            confirmButton = {
                TextButton(onClick = {
                    collection?.let { viewModel.deleteCollection(it) }
                    confirmDelete = false
                    nav.back()
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun ExportScreen(viewModel: AppViewModel, nav: PixNavigator) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val results by viewModel.results.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var compression by remember { mutableFloatStateOf(settings.exports.zipCompression.toFloat()) }
    var metadata by remember { mutableStateOf(settings.exports.exportMetadata) }
    var progress by remember { mutableStateOf(0f) }
    var running by remember { mutableStateOf(false) }
    var report by remember { mutableStateOf<ZipExportReport?>(null) }
    val limit = settings.exports.zipLimit.coerceIn(1, 500)
    val selected = results.take(limit)

    Column(Modifier.fillMaxSize()) {
        PixTopBar("Export ZIP", onBack = { nav.back() }, subtitle = "Up to $limit images per archive")
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp)
        ) {
            PixCard {
                Text("${selected.size} images selected", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    selected.sumOf { it.sizeBytes }.let { "About ${formatBytes(it)} of images" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                com.pixdroid.app.ui.components.SliderRow(
                    title = "Compression level",
                    value = compression,
                    onValueChange = { compression = it },
                    valueLabel = "${compression.toInt()} / 9",
                    subtitle = "0 stores files; 9 is smallest",
                    range = 0f..9f,
                    steps = 8
                )
                SwitchRow(
                    "Include metadata file",
                    metadata,
                    { metadata = it },
                    subtitle = "Adds pixdroid-export.json with prompts and dimensions",
                    icon = PixSymbols.Description
                )
            }
            Spacer(Modifier.height(12.dp))
            InfoNote("The archive is written to ${settings.storage.exportsFolder} and appears in your Downloads through MediaStore.")
            Spacer(Modifier.height(12.dp))
            if (running) {
                StageBar(progress)
                Spacer(Modifier.height(8.dp))
                Text("Packing images... ${(progress * 100).toInt()}%", style = MaterialTheme.typography.bodySmall)
            }
            report?.let { r ->
                Spacer(Modifier.height(12.dp))
                PixCard {
                    Text("Archive ready", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    Text(r.name, style = MaterialTheme.typography.bodyMedium)
                    Text("${r.included} images - ${formatBytes(r.bytes)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (r.skipped.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        Text("${r.skipped.size} files could not be read and were skipped.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SecondaryButton("Share ZIP", {
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "application/zip"
                                putExtra(Intent.EXTRA_STREAM, r.uri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(intent, "Share archive"))
                        }, icon = PixSymbols.Share)
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        }
        Box(Modifier.padding(18.dp)) {
            PrimaryButton(
                label = if (selected.isEmpty()) "No images to export" else "Create archive",
                onClick = {
                    running = true
                    progress = 0f
                    scope.launch {
                        report = viewModel.exportZip(
                            results = selected,
                            limit = limit,
                            compression = compression.toInt(),
                            metadata = metadata,
                            onProgress = { done, total ->
                                progress = if (total == 0) 0f else done.toFloat() / total
                            }
                        )
                        running = false
                        progress = 1f
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                icon = PixSymbols.Zip,
                enabled = selected.isNotEmpty() && !running,
                loading = running
            )
        }
    }
}
