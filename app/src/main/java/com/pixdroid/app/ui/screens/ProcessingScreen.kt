package com.pixdroid.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pixdroid.app.core.data.db.BatchEntity
import com.pixdroid.app.core.data.db.TaskEntity
import com.pixdroid.app.core.data.db.TaskEventEntity
import com.pixdroid.app.core.model.TaskStatus
import com.pixdroid.app.core.model.isActive
import com.pixdroid.app.core.model.isTerminal
import com.pixdroid.app.ui.AppViewModel
import com.pixdroid.app.ui.PixNavigator
import com.pixdroid.app.ui.common.PixTopBar
import com.pixdroid.app.ui.common.formatDateTime
import com.pixdroid.app.ui.common.formatTime
import com.pixdroid.app.ui.common.humanStatus
import com.pixdroid.app.ui.common.shortPrompt
import com.pixdroid.app.ui.components.EmptyState
import com.pixdroid.app.ui.components.IconAction
import com.pixdroid.app.ui.components.InfoNote
import com.pixdroid.app.ui.components.Pill
import com.pixdroid.app.ui.components.PixCard
import com.pixdroid.app.ui.components.PrimaryButton
import com.pixdroid.app.ui.components.SecondaryButton
import com.pixdroid.app.ui.components.StageBar
import com.pixdroid.app.ui.components.clickableNoRipple
import com.pixdroid.app.ui.icons.PixIcon
import com.pixdroid.app.ui.icons.PixSymbols
import com.pixdroid.app.ui.navigation.Routes

@Composable
fun ProcessingScreen(viewModel: AppViewModel, nav: PixNavigator) {
    val queue by viewModel.queue.collectAsStateWithLifecycle()
    val activeTasks by viewModel.activeTasks.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()

    Column(Modifier.fillMaxSize()) {
        PixTopBar(
            "Processing",
            onBack = { nav.back() },
            subtitle = if (queue.paused) "Paused" else "Live queue",
            actions = {
                IconAction(if (queue.paused) PixSymbols.Play else PixSymbols.Pause,
                    if (queue.paused) "Resume" else "Pause") {
                    if (queue.paused) viewModel.resumeQueue() else viewModel.pauseQueue()
                }
                IconAction(PixSymbols.Queue, "Full queue") { nav.to(Routes.QUEUE) }
            }
        )
        Column(Modifier.weight(1f)) {
            if (activeTasks.isEmpty()) {
                EmptyState(
                    icon = PixSymbols.Queue,
                    title = "Nothing processing",
                    message = "Queued and active edits appear here with their real provider stage.",
                    action = { PrimaryButton("Create", { nav.tab(Routes.CREATE) }, icon = PixSymbols.AutoAwesome) }
                )
            } else {
                PixCard(Modifier.padding(horizontal = 18.dp)) {
                    Text(
                        "${activeTasks.size} active · ${queue.queued} queued",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(queue.stage, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(10.dp))
                    StageBar(if (queue.queued == 0) 1f else activeTasks.size.toFloat() / (activeTasks.size + queue.queued))
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SecondaryButton(if (queue.paused) "Resume" else "Pause", {
                            if (queue.paused) viewModel.resumeQueue() else viewModel.pauseQueue()
                        }, icon = if (queue.paused) PixSymbols.Play else PixSymbols.Pause)
                        SecondaryButton("Stop all", { viewModel.stopAll() }, icon = PixSymbols.Stop)
                    }
                }
                Spacer(Modifier.height(10.dp))
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(activeTasks, key = { it.id }) { task ->
                        TaskRow(task, onRetry = { viewModel.retryTask(task.id, false) })
                    }
                    item {
                        Spacer(Modifier.height(8.dp))
                        InfoNote(
                            "Pausing stops new submissions. Remote VModel tasks that were already submitted keep running and may still be charged.",
                            icon = PixSymbols.Info
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TaskRow(task: TaskEntity, onRetry: (() -> Unit)? = null) {
    val status = TaskStatus.valueOf(task.status)
    val tint = when {
        task.status == TaskStatus.FAILED.name -> MaterialTheme.colorScheme.error
        task.status == TaskStatus.NEEDS_REVIEW.name -> MaterialTheme.colorScheme.tertiary
        task.needsReview -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.primary
    }
    Row(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(40.dp).clip(RoundedCornerShape(13.dp)).background(tint.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            PixIcon(
                when (status) {
                    TaskStatus.COMPLETED -> PixSymbols.CheckCircle
                    TaskStatus.FAILED -> PixSymbols.Error
                    TaskStatus.NEEDS_REVIEW -> PixSymbols.Warning
                    TaskStatus.AWAITING_RETRY -> PixSymbols.Retry
                    TaskStatus.PAIRING -> PixSymbols.Merge
                    else -> PixSymbols.AutoAwesome
                },
                null, size = 19.dp, tint = tint, filled = true
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                shortPrompt(task.userPrompt.ifBlank { "Enhancement" }, 52),
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                "${task.stageLabel}${if (task.panelCount > 1) " · paired" else ""}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            task.error?.let {
                Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        if (onRetry != null && task.status in setOf(TaskStatus.FAILED.name, TaskStatus.AWAITING_RETRY.name)) {
            IconAction(PixSymbols.Retry, "Retry", onRetry)
        } else {
            Pill(humanStatus(task.status), container = tint.copy(alpha = 0.12f), content = tint)
        }
    }
}

@Composable
fun QueueScreen(viewModel: AppViewModel, nav: PixNavigator) {
    val tasks by viewModel.allTasks.collectAsStateWithLifecycle()
    val queue by viewModel.queue.collectAsStateWithLifecycle()
    val active = tasks.filter { !TaskStatus.valueOf(it.status).isTerminal }
    val finished = tasks.filter { TaskStatus.valueOf(it.status).isTerminal }

    Column(Modifier.fillMaxSize()) {
        PixTopBar(
            "Queue",
            onBack = { nav.back() },
            subtitle = "${active.size} open · ${finished.size} finished",
            actions = {
                IconAction(if (queue.paused) PixSymbols.Play else PixSymbols.Pause,
                    if (queue.paused) "Resume" else "Pause") {
                    if (queue.paused) viewModel.resumeQueue() else viewModel.pauseQueue()
                }
                IconAction(PixSymbols.Delete, "Clear finished") { viewModel.clearFinished() }
            }
        )
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            if (tasks.isEmpty()) {
                item {
                    EmptyState(PixSymbols.Queue, "Queue is empty", "Submit an edit to see live stages here.")
                }
            }
            if (active.isNotEmpty()) {
                item { Text("Active", style = MaterialTheme.typography.titleSmall) }
                items(active, key = { it.id }) { task ->
                    TaskRow(task, onRetry = { viewModel.retryTask(task.id, task.providerTaskId == null) })
                }
                item {
                    SecondaryButton("Stop all", { viewModel.stopAll() }, icon = PixSymbols.Stop)
                }
            }
            if (finished.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(6.dp))
                    Text("Finished", style = MaterialTheme.typography.titleSmall)
                }
                items(finished, key = { it.id }) { task ->
                    TaskRow(task, onRetry = { viewModel.retryTask(task.id, true) })
                }
            }
        }
    }
}

@Composable
fun BatchDetailScreen(viewModel: AppViewModel, nav: PixNavigator, batchId: String) {
    val batch by viewModel.batch(batchId).collectAsStateWithLifecycle()
    val tasks by viewModel.tasksForBatch(batchId).collectAsStateWithLifecycle()
    val b = batch
    val done = tasks.count { it.status == TaskStatus.COMPLETED.name }
    val failed = tasks.count { it.status == TaskStatus.FAILED.name }
    val reviews = tasks.count { it.status == TaskStatus.NEEDS_REVIEW.name }
    val progress = if (tasks.isEmpty()) 0f else (done + failed + reviews).toFloat() / tasks.size

    Column(Modifier.fillMaxSize()) {
        PixTopBar(
            b?.title ?: "Batch",
            onBack = { nav.back() },
            subtitle = b?.let { "${it.totalImages} images · ${it.taskCount} tasks" },
            actions = {
                IconAction(PixSymbols.Stop, "Stop batch") { viewModel.stopBatch(batchId) }
                IconAction(PixSymbols.Queue, "Queue") { nav.to(Routes.QUEUE) }
            }
        )
        Column(Modifier.padding(horizontal = 18.dp)) {
            PixCard {
                Text(b?.commonPrompt.orEmpty(), style = MaterialTheme.typography.bodyMedium, maxLines = 4, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(12.dp))
                StageBar(progress)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MiniValue("Done", "$done")
                    MiniValue("Review", "$reviews")
                    MiniValue("Failed", "$failed")
                    MiniValue("Open", "${tasks.size - done - failed - reviews}")
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SecondaryButton("View results", { nav.tab(Routes.RESULTS) }, icon = PixSymbols.Photo)
                    SecondaryButton("Logs", { nav.to(Routes.LOGS) }, icon = PixSymbols.Description)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            items(tasks, key = { it.id }) { task ->
                TaskRow(task) { viewModel.retryTask(task.id, task.providerTaskId == null) }
            }
            item {
                Spacer(Modifier.height(10.dp))
                if (b != null) {
                    InfoNote("Created ${formatDateTime(b.createdAt)}. Pause and resume affects the whole queue, not just this batch.")
                }
            }
        }
    }
}

@Composable
private fun MiniValue(label: String, value: String) {
    Column {
        Text(value, style = MaterialTheme.typography.titleMedium)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun LogsScreen(viewModel: AppViewModel, nav: PixNavigator) {
    val logs by viewModel.recentEvents().collectAsStateWithLifecycle(initialValue = emptyList<TaskEventEntity>())
    Column(Modifier.fillMaxSize()) {
        PixTopBar("Activity", onBack = { nav.back() }, subtitle = "Stage log for debugging")
        if (logs.isEmpty()) {
            EmptyState(PixSymbols.History, "No activity yet", "Task stages, retries and failures are recorded here.")
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(logs, key = { it.id }) { event ->
                    Row(
                        Modifier.fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                            .padding(10.dp)
                    ) {
                        Box(
                            Modifier.padding(top = 5.dp).size(7.dp).clip(CircleShape).background(
                                when (event.level) {
                                    "ERROR" -> MaterialTheme.colorScheme.error
                                    "WARN" -> MaterialTheme.colorScheme.tertiary
                                    else -> MaterialTheme.colorScheme.primary
                                }
                            )
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(event.message, style = MaterialTheme.typography.bodySmall)
                            Text(
                                "${formatTime(event.timestamp)} · ${event.level}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

