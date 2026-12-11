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
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items as staggeredItems
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.pixdroid.app.core.data.db.ResultEntity
import com.pixdroid.app.core.model.GalleryLayout
import com.pixdroid.app.core.model.SortOrder
import com.pixdroid.app.ui.AppViewModel
import com.pixdroid.app.ui.PixNavigator
import com.pixdroid.app.ui.common.formatBytes
import com.pixdroid.app.ui.components.Chip
import com.pixdroid.app.ui.components.EmptyState
import com.pixdroid.app.ui.components.IconAction
import com.pixdroid.app.ui.components.PrimaryButton
import com.pixdroid.app.ui.components.clickableNoRipple
import com.pixdroid.app.ui.icons.PixIcon
import com.pixdroid.app.ui.icons.PixSymbols
import com.pixdroid.app.ui.navigation.Routes

private enum class ResultFilter { ALL, FAVORITES, ENHANCED, BATCH }

@Composable
fun ResultsScreen(viewModel: AppViewModel, nav: PixNavigator) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val results by viewModel.results.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(ResultFilter.ALL) }
    var sort by remember { mutableStateOf(SortOrder.valueOf(settings.gallery.sort)) }
    var selection by remember { mutableStateOf<Set<String>>(emptySet()) }
    val selecting = selection.isNotEmpty()

    val filtered = remember(results, query, filter, sort) {
        results
            .filter { r ->
                when (filter) {
                    ResultFilter.ALL -> true
                    ResultFilter.FAVORITES -> r.isFavorite
                    ResultFilter.ENHANCED -> r.isEnhanced
                    ResultFilter.BATCH -> r.mode == "BATCH"
                }
            }
            .filter { r ->
                query.isBlank() || r.prompt.contains(query, true) || r.fileName.contains(query, true)
            }
            .let { list ->
                when (sort) {
                    SortOrder.NEWEST -> list.sortedByDescending { it.createdAt }
                    SortOrder.OLDEST -> list.sortedBy { it.createdAt }
                    SortOrder.NAME -> list.sortedBy { it.fileName.lowercase() }
                }
            }
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 18.dp, end = 10.dp, top = 16.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    if (selecting) "${selection.size} selected" else "Results",
                    style = MaterialTheme.typography.displaySmall
                )
                Text(
                    "${results.size} images in Pictures/Pixdroid",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (selecting) {
                IconAction(PixSymbols.Close, "Clear selection") { selection = emptySet() }
            } else {
                IconAction(
                    if (settings.gallery.layout == GalleryLayout.MASONRY.name) PixSymbols.Grid else PixSymbols.ViewAgenda,
                    "Toggle layout"
                ) {
                    viewModel.updateSettings {
                        it.copy(
                            gallery = it.gallery.copy(
                                layout = if (it.gallery.layout == GalleryLayout.MASONRY.name)
                                    GalleryLayout.GRID.name else GalleryLayout.MASONRY.name
                            )
                        )
                    }
                }
                IconAction(PixSymbols.Folder, "Collections") { nav.to(Routes.COLLECTIONS) }
                IconAction(PixSymbols.Zip, "Export ZIP") { nav.to(Routes.EXPORT) }
            }
        }

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
            placeholder = { Text("Search prompts and file names") },
            leadingIcon = { PixIcon(PixSymbols.Search, null, size = 20.dp) },
            trailingIcon = {
                if (query.isNotEmpty()) IconAction(PixSymbols.Close, "Clear search") { query = "" }
            },
            singleLine = true,
            shape = RoundedCornerShape(18.dp)
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(ResultFilter.values().toList()) { value ->
                Chip(
                    when (value) {
                        ResultFilter.ALL -> "All"
                        ResultFilter.FAVORITES -> "Favourites"
                        ResultFilter.ENHANCED -> "Enhanced"
                        ResultFilter.BATCH -> "Batches"
                    },
                    filter == value,
                    { filter = value }
                )
            }
            item {
                Chip(
                    "Sort: " + when (sort) {
                        SortOrder.NEWEST -> "Newest"
                        SortOrder.OLDEST -> "Oldest"
                        SortOrder.NAME -> "Name"
                    },
                    false,
                    {
                        sort = when (sort) {
                            SortOrder.NEWEST -> SortOrder.OLDEST
                            SortOrder.OLDEST -> SortOrder.NAME
                            SortOrder.NAME -> SortOrder.NEWEST
                        }
                        viewModel.updateSettings { it.copy(gallery = it.gallery.copy(sort = sort.name)) }
                    },
                    icon = PixSymbols.Sort
                )
            }
        }

        if (filtered.isEmpty()) {
            EmptyState(
                icon = PixSymbols.Photo,
                title = if (results.isEmpty()) "No results yet" else "Nothing matches",
                message = if (results.isEmpty()) "Generated images appear here automatically, sorted by date."
                else "Try another search or filter.",
                action = if (results.isEmpty()) {
                    { PrimaryButton("Create something", { nav.tab(Routes.CREATE) }, icon = PixSymbols.AutoAwesome) }
                } else null
            )
        } else if (settings.gallery.layout == GalleryLayout.MASONRY.name) {
            LazyVerticalStaggeredGrid(
                columns = StaggeredGridCells.Fixed(settings.gallery.columns.coerceIn(2, 5)),
                contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 24.dp),
                verticalItemSpacing = 10.dp,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                staggeredItems(filtered, key = { it.id }) { result ->
                    val ratio = if (result.width > 0 && result.height > 0) {
                        (result.width.toFloat() / result.height).coerceIn(0.6f, 1.6f)
                    } else 1f
                    ResultTile(
                        result = result,
                        modifier = Modifier.fillMaxWidth().aspectRatio(ratio),
                        selected = selection.contains(result.id),
                        selecting = selecting,
                        onClick = {
                            if (selecting) {
                                selection = if (selection.contains(result.id)) selection - result.id else selection + result.id
                            } else nav.to(Routes.viewer(result.id))
                        },
                        onLongClick = { selection = selection + result.id },
                        gallery = settings.gallery
                    )
                }
            }
        } else {
            LazyVerticalGridCompat(
                columns = settings.gallery.columns.coerceIn(2, 5),
                modifier = Modifier.weight(1f),
                results = filtered,
                selection = selection,
                selecting = selecting,
                onClick = { result ->
                    if (selecting) {
                        selection = if (selection.contains(result.id)) selection - result.id else selection + result.id
                    } else nav.to(Routes.viewer(result.id))
                },
                onLongClick = { result -> selection = selection + result.id },
                settings = settings.gallery
            )
        }

        if (selecting) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val picked = filtered.filter { selection.contains(it.id) }
                IconAction(PixSymbols.Favorite, "Favourite") {
                    picked.forEach { viewModel.toggleFavorite(it) }
                }
                IconAction(PixSymbols.Share, "Share") {
                    shareResults(context, picked)
                }
                IconAction(PixSymbols.Zip, "Export") { nav.to(Routes.EXPORT) }
                IconAction(PixSymbols.Folder, "Add to collection") { nav.to(Routes.COLLECTIONS) }
                Spacer(Modifier.weight(1f))
                IconAction(PixSymbols.SelectAll, "Select all") { selection = filtered.map { it.id }.toSet() }
            }
        }
    }
}

@Composable
private fun LazyVerticalGridCompat(
    columns: Int,
    modifier: Modifier,
    results: List<ResultEntity>,
    selection: Set<String>,
    selecting: Boolean,
    onClick: (ResultEntity) -> Unit,
    onLongClick: (ResultEntity) -> Unit,
    settings: com.pixdroid.app.core.model.GallerySettings
) {
    androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
        columns = androidx.compose.foundation.lazy.grid.GridCells.Fixed(columns),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
    ) {
        items(results.size, key = { results[it].id }) { index ->
            val result = results[index]
            Box(Modifier.fillMaxWidth().aspectRatio(1f)) {
                ResultTile(
                    result = result,
                    modifier = Modifier.fillMaxSize(),
                    selected = selection.contains(result.id),
                    selecting = selecting,
                    onClick = { onClick(result) },
                    onLongClick = { onLongClick(result) },
                    gallery = settings
                )
            }
        }
    }
}

@Composable
private fun ResultTile(
    result: ResultEntity,
    modifier: Modifier,
    selected: Boolean,
    selecting: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    gallery: com.pixdroid.app.core.model.GallerySettings
) {
    Box(
        modifier
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickableNoRipple(onClick)
            .then(
                if (selected) Modifier.background(MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
                else Modifier
            )
    ) {
        AsyncImage(
            model = result.uri,
            contentDescription = result.fileName,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        if (gallery.showResolution || gallery.showMode) {
            Box(
                Modifier
                    .align(Alignment.BottomStart)
                    .padding(6.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.Black.copy(alpha = 0.5f))
                    .padding(horizontal = 6.dp, vertical = 3.dp)
            ) {
                Text(
                    buildString {
                        if (gallery.showResolution && result.width > 0) append("${result.width}x${result.height}")
                        if (gallery.showMode) {
                            if (isNotEmpty()) append("  ")
                            append(result.mode.lowercase().replaceFirstChar { it.uppercase() })
                        }
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (result.isFavorite) {
            Box(
                Modifier.align(Alignment.TopEnd).padding(6.dp).size(24.dp).clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.45f)),
                contentAlignment = Alignment.Center
            ) {
                PixIcon(PixSymbols.Favorite, "Favourite", size = 14.dp, tint = Color(0xFFFF8FB1), filled = true)
            }
        }
        if (selecting) {
            Box(
                Modifier.align(Alignment.TopStart).padding(6.dp).size(22.dp).clip(CircleShape)
                    .background(
                        if (selected) MaterialTheme.colorScheme.primary
                        else Color.Black.copy(alpha = 0.4f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (selected) PixIcon(PixSymbols.Check, "Selected", size = 14.dp, tint = MaterialTheme.colorScheme.onPrimary)
            }
        }
        if (result.needsReviewMarker()) {
            Box(
                Modifier.align(Alignment.TopStart).padding(6.dp).size(22.dp).clip(CircleShape)
                    .background(MaterialTheme.colorScheme.tertiaryContainer),
                contentAlignment = Alignment.Center
            ) {
                PixIcon(PixSymbols.Warning, "Needs review", size = 13.dp, tint = MaterialTheme.colorScheme.onTertiaryContainer)
            }
        }
    }
}

private fun ResultEntity.needsReviewMarker(): Boolean =
    validation == "UNCERTAIN" || validation == "FAILED"

fun shareResults(context: android.content.Context, results: List<ResultEntity>) {
    if (results.isEmpty()) return
    val uris = ArrayList(results.map { Uri.parse(it.uri) })
    val intent = if (uris.size == 1) {
        Intent(Intent.ACTION_SEND).apply {
            type = results.first().mimeType
            putExtra(Intent.EXTRA_STREAM, uris.first())
        }
    } else {
        Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = "*/*"
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
        }
    }
    intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    context.startActivity(Intent.createChooser(intent, "Share images"))
}
