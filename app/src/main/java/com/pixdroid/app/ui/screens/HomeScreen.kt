package com.pixdroid.app.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.graphicsLayer
import com.pixdroid.app.core.designsystem.LocalPixMotion
import com.pixdroid.app.core.designsystem.PixShapes
import com.pixdroid.app.core.designsystem.ShapeBadge
import com.pixdroid.app.core.designsystem.polygonShape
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
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.delay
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

    LaunchedEffect(viewModel.hasApiKey()) {
        if (viewModel.hasApiKey()) {
            viewModel.refreshCredits()
            while (true) {
                delay(5 * 60 * 1000L)
                viewModel.refreshCredits()
            }
        }
    }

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

        if (!viewModel.hasApiKey()) {
            item { ConnectKeyCard { nav.to(Routes.API_CONFIG) } }
        }

        item { HeroCard(nav) }

        item {
            Row(Modifier.height(androidx.compose.foundation.layout.IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CreditsChip(
                    credits = settings.credits.manualBalance ?: credits.credits,
                    loading = credits.loading,
                    hasKey = viewModel.hasApiKey(),
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    onClick = { if (!viewModel.hasApiKey()) nav.to(Routes.API_CONFIG) else nav.to(Routes.CREDITS) }
                )
                MiniStat(
                    icon = PixSymbols.Photos,
                    value = "${stats?.lifetimeGenerated ?: results.size.toLong()}",
                    label = "images",
                    modifier = Modifier.weight(0.62f).fillMaxHeight()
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
            Row(Modifier.height(androidx.compose.foundation.layout.IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ModeCard(CreateMode.SINGLE, Modifier.weight(1f).fillMaxHeight()) { nav.to(Routes.SINGLE) }
                ModeCard(CreateMode.BATCH, Modifier.weight(1f).fillMaxHeight()) { nav.to(Routes.BATCH) }
            }
        }
        item {
            Row(Modifier.height(androidx.compose.foundation.layout.IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ModeCard(CreateMode.REFERENCE, Modifier.weight(1f).fillMaxHeight()) { nav.to(Routes.REFERENCE) }
                ModeCard(CreateMode.ENHANCE, Modifier.weight(1f).fillMaxHeight()) { nav.to(Routes.ENHANCE) }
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
                        ShapeBadge(PixShapes.Batch, 44.dp, MaterialTheme.colorScheme.secondaryContainer) {
                            PixIcon(PixSymbols.Layers, null, size = 20.dp, tint = MaterialTheme.colorScheme.onSecondaryContainer)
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
                        if (batch.status in setOf("COMPLETED", "FAILED", "CANCELLED", "NEEDS_REVIEW")) {
                            IconAction(PixSymbols.Delete, "Delete batch history") { viewModel.deleteBatchHistory(batch.id) }
                        }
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
private fun ConnectKeyCard(onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(MaterialTheme.colorScheme.tertiaryContainer)
            .clickable(interactionSource = interaction, indication = androidx.compose.material3.ripple(), onClick = onClick)
            .padding(18.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ShapeBadge(
            PixShapes.Key, 52.dp, MaterialTheme.colorScheme.tertiary,
            interaction = interaction
        ) {
            PixIcon(PixSymbols.Key, null, size = 24.dp, tint = MaterialTheme.colorScheme.onTertiary, filled = true)
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text("Connect your VModel key", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onTertiaryContainer)
            Text(
                "Needed before you can edit photos",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.8f)
            )
        }
        PixIcon(PixSymbols.ChevronRight, null, tint = MaterialTheme.colorScheme.onTertiaryContainer)
    }
}

@Composable
private fun HeroCard(nav: PixNavigator) {
    val motion = LocalPixMotion.current.scale
    val spin = rememberInfiniteTransition(label = "heroSpin")
    val angle by spin.animateFloat(
        0f, 360f,
        infiniteRepeatable(tween(durationMillis = 40_000, easing = LinearEasing)),
        label = "angle"
    )
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(32.dp))
            .background(MaterialTheme.colorScheme.primaryContainer)
    ) {
        // Signature: a slowly turning cookie shape behind the headline (still when motion is off).
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .offset(x = 96.dp, y = (-70).dp)
                .size(200.dp)
                .graphicsLayer { rotationZ = angle * motion }
                .clip(polygonShape(PixShapes.Single))
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f))
        )
        Column(Modifier.padding(20.dp)) {
            Text(
                "Reimagine your photos.",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Spacer(Modifier.height(10.dp))
            Text(
                "V-Editor · Single edits or one prompt for an entire batch.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
            )
            Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PrimaryButton("New edit", { nav.to(Routes.SINGLE) }, Modifier.weight(1f), icon = PixSymbols.Add)
                SecondaryButton("Batch", { nav.to(Routes.BATCH) }, Modifier.weight(1f), icon = PixSymbols.Layers)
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
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ShapeBadge(PixShapes.Neutral, 38.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.14f), selected = loading) {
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
        modifier.clip(RoundedCornerShape(24.dp))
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
        if (!paused && active + queued > 0) androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth())
    }
}

@Composable
private fun ModeCard(mode: CreateMode, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val (shape, icon, container, onContainer) = when (mode) {
        CreateMode.SINGLE -> ModeStyle(PixShapes.Single, PixSymbols.Photo, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
        CreateMode.BATCH -> ModeStyle(PixShapes.Batch, PixSymbols.Layers, MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
        CreateMode.REFERENCE -> ModeStyle(PixShapes.Reference, PixSymbols.Compare, MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
        CreateMode.ENHANCE -> ModeStyle(PixShapes.Enhance, PixSymbols.HighQuality, MaterialTheme.colorScheme.surfaceContainerHighest, MaterialTheme.colorScheme.primary)
    }
    Column(
        modifier
            .clip(RoundedCornerShape(28.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .clickable(interactionSource = interaction, indication = androidx.compose.material3.ripple(), onClick = onClick)
            .padding(16.dp)
    ) {
        ShapeBadge(shape, 52.dp, container, interaction = interaction) {
            PixIcon(icon, null, size = 24.dp, tint = onContainer, filled = true)
        }
        Spacer(Modifier.height(14.dp))
        Text(mode.label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(2.dp))
        Text(mode.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

private data class ModeStyle(
    val shape: androidx.graphics.shapes.RoundedPolygon,
    val icon: String,
    val container: androidx.compose.ui.graphics.Color,
    val onContainer: androidx.compose.ui.graphics.Color
)
