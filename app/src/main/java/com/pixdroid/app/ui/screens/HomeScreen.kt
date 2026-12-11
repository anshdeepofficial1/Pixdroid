package com.pixdroid.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.pixdroid.app.core.designsystem.PixColors
import com.pixdroid.app.core.model.CreateMode
import com.pixdroid.app.core.model.label
import com.pixdroid.app.core.model.subtitle
import com.pixdroid.app.ui.AppViewModel
import com.pixdroid.app.ui.PixNavigator
import com.pixdroid.app.ui.common.shortPrompt
import com.pixdroid.app.ui.components.EmptyState
import com.pixdroid.app.ui.components.GradientOrb
import com.pixdroid.app.ui.components.IconAction
import com.pixdroid.app.ui.components.Pill
import com.pixdroid.app.ui.components.PixCard
import com.pixdroid.app.ui.components.PrimaryButton
import com.pixdroid.app.ui.components.SecondaryButton
import com.pixdroid.app.ui.components.SectionHeader
import com.pixdroid.app.ui.components.StageBar
import com.pixdroid.app.ui.components.ThumbnailPlaceholder
import com.pixdroid.app.ui.components.clickableNoRipple
import com.pixdroid.app.ui.icons.PixIcon
import com.pixdroid.app.ui.icons.PixSymbols
import com.pixdroid.app.ui.navigation.Routes

@Composable
fun HomeScreen(viewModel: AppViewModel, nav: PixNavigator) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val queue by viewModel.queue.collectAsStateWithLifecycle()
    val credits by viewModel.credits.collectAsStateWithLifecycle()
    val results by viewModel.results.collectAsStateWithLifecycle()
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val batches by viewModel.batches.collectAsStateWithLifecycle()
    val stats by viewModel.stats.collectAsStateWithLifecycle()

    LazyColumn(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Welcome back", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        profile?.displayName?.takeIf { it.isNotBlank() } ?: "Creator",
                        style = MaterialTheme.typography.displaySmall
                    )
                }
                Box(
                    Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .clickableNoRipple { nav.to(Routes.PROFILE) },
                    contentAlignment = Alignment.Center
                ) {
                    val avatar = profile?.avatarUri
                    if (!avatar.isNullOrBlank()) {
                        AsyncImage(model = avatar, contentDescription = "Profile", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    } else {
                        PixIcon(PixSymbols.Person, "Profile", size = 24.dp, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                }
            }
        }

        item { HeroCard(nav) }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CreditsChip(
                    credits = credits.credits,
                    loading = credits.loading,
                    hasKey = viewModel.hasApiKey(),
                    modifier = Modifier.weight(1f),
                    onClick = {
                        if (!viewModel.hasApiKey()) nav.to(Routes.API_CONFIG) else viewModel.refreshCredits()
                    }
                )
                MiniStat(
                    icon = PixSymbols.Photos,
                    value = "${stats?.lifetimeGenerated ?: results.size.toLong()}",
                    label = "images",
                    modifier = Modifier.weight(0.62f)
                )
            }
        }

        if (queue.running || queue.queued > 0) {
            item {
                ActiveQueueCard(
                    active = queue.active,
                    queued = queue.queued,
                    paused = queue.paused,
                    stage = queue.stage,
                    onPause = { if (queue.paused) viewModel.resumeQueue() else viewModel.pauseQueue() },
                    onOpen = { nav.to(Routes.QUEUE) }
                )
            }
        }

        item {
            SectionHeader(
                "Create", subtitle = "Pick a workflow",
                action = {
                    Text(
                        "All modes",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.clickableNoRipple { nav.tab(Routes.CREATE) }
                    )
                }
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ModeCard(CreateMode.SINGLE, Modifier.weight(1f)) { nav.to(Routes.SINGLE) }
                ModeCard(CreateMode.BATCH, Modifier.weight(1f)) { nav.to(Routes.BATCH) }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ModeCard(CreateMode.REFERENCE, Modifier.weight(1f)) { nav.to(Routes.REFERENCE) }
                ModeCard(CreateMode.ENHANCE, Modifier.weight(1f)) { nav.to(Routes.ENHANCE) }
            }
        }

        if (batches.isNotEmpty()) {
            item {
                SectionHeader(
                    "Batches", action = {
                        Text("History", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.clickableNoRipple { nav.to(Routes.QUEUE) })
                    }
                )
            }
            items(batches.take(3), key = { it.id }) { batch ->
                PixCard(onClick = { nav.to(Routes.batchDetail(batch.id)) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(42.dp).clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            PixIcon(PixSymbols.Layers, null, size = 20.dp, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(batch.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${batch.completedImages}/${batch.totalImages} images · ${batch.taskCount} tasks",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Pill(batch.status.lowercase().replaceFirstChar { it.uppercase() })
                    }
                }
            }
        }

        item {
            SectionHeader(
                "Recent", subtitle = if (results.isEmpty()) "Nothing yet" else "${results.size} saved to Pictures/Pixdroid",
                action = {
                    if (results.isNotEmpty()) Text("Gallery", style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.clickableNoRipple { nav.tab(Routes.RESULTS) })
                }
            )
        }
        if (results.isEmpty()) {
            item {
                EmptyState(
                    icon = PixSymbols.Photo,
                    title = "Your canvas is empty",
                    message = "Every edit lands here automatically, organised by date.",
                    action = { PrimaryButton("Start creating", { nav.to(Routes.SINGLE) }, icon = PixSymbols.AutoAwesome) }
                )
            }
        } else {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(results.take(12), key = { it.id }) { result ->
                        Column(
                            Modifier.width(148.dp).clickableNoRipple { nav.to(Routes.viewer(result.id)) }
                        ) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(0.86f)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            ) {
                                AsyncImage(
                                    model = result.uri,
                                    contentDescription = result.fileName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                shortPrompt(result.prompt.ifBlank { result.fileName }, 34),
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroCard(nav: PixNavigator) {
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(30.dp))
            .background(
                Brush.linearGradient(
                    listOf(
                        MaterialTheme.colorScheme.primary,
                        MaterialTheme.colorScheme.tertiary,
                        PixColors.VioletDeep
                    )
                )
            )
    ) {
        GradientOrb(Modifier.align(Alignment.TopEnd).padding(top = 8.dp), size = 210)
        Column(Modifier.padding(24.dp)) {
            Pill(
                "VModel v-editor",
                container = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.18f),
                content = androidx.compose.ui.graphics.Color.White
            )
            Spacer(Modifier.height(16.dp))
            Text(
                "Reimagine any\nphotograph.",
                style = MaterialTheme.typography.displaySmall,
                color = androidx.compose.ui.graphics.Color.White
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "Smart Pairing edits two photos in a single task, without losing either frame.",
                style = MaterialTheme.typography.bodyMedium,
                color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.85f)
            )
            Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SecondaryButton(
                    "New edit",
                    { nav.to(Routes.SINGLE) },
                    icon = PixSymbols.Add
                )
                SecondaryButton(
                    "Batch",
                    { nav.to(Routes.BATCH) },
                    icon = PixSymbols.Layers
                )
            }
        }
    }
}

@Composable
private fun CreditsChip(
    credits: Double?,
    loading: Boolean,
    hasKey: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickableNoRipple(onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(36.dp).clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            PixIcon(PixSymbols.Credit, null, tint = MaterialTheme.colorScheme.primary, size = 19.dp, filled = true)
        }
        Spacer(Modifier.width(10.dp))
        Column {
            Text(
                when {
                    !hasKey -> "Add API key"
                    loading -> "Checking…"
                    credits != null -> "%.2f".format(credits)
                    else -> "Tap to refresh"
                },
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1
            )
            Text("VModel credits", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun MiniStat(icon: String, value: String, label: String, modifier: Modifier = Modifier) {
    Row(
        modifier.clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(value, style = MaterialTheme.typography.titleMedium)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.weight(1f))
        PixIcon(icon, null, size = 18.dp, tint = MaterialTheme.colorScheme.tertiary)
    }
}

@Composable
private fun ActiveQueueCard(
    active: Int,
    queued: Int,
    paused: Boolean,
    stage: String,
    onPause: () -> Unit,
    onOpen: () -> Unit
) {
    PixCard(container = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    if (paused) "Queue paused" else "Creating now",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    "$stage · $active active · $queued queued",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconAction(if (paused) PixSymbols.Play else PixSymbols.Pause, if (paused) "Resume" else "Pause", onPause)
            IconAction(PixSymbols.ChevronRight, "Open queue", onOpen)
        }
        Spacer(Modifier.height(10.dp))
        StageBar(progress = if (queued + active == 0) 0f else active.toFloat() / (active + queued))
    }
}

@Composable
private fun ModeCard(mode: CreateMode, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(
        modifier
            .clip(RoundedCornerShape(22.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .clickableNoRipple(onClick)
            .padding(16.dp)
    ) {
        Box(
            Modifier.size(38.dp).clip(RoundedCornerShape(13.dp))
                .background(MaterialTheme.colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center
        ) {
            PixIcon(
                when (mode) {
                    CreateMode.SINGLE -> PixSymbols.Photo
                    CreateMode.BATCH -> PixSymbols.Layers
                    CreateMode.REFERENCE -> PixSymbols.Compare
                    CreateMode.ENHANCE -> PixSymbols.HighQuality
                },
                null, size = 19.dp, tint = MaterialTheme.colorScheme.onSecondaryContainer
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(mode.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(2.dp))
        Text(mode.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}


