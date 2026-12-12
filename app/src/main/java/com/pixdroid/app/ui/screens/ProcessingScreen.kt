package com.pixdroid.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.request.ImageRequest
import androidx.compose.material3.Surface
import androidx.compose.runtime.key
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.LinearWavyProgressIndicator
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged
import androidx.compose.material3.TextButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import androidx.compose.ui.layout.ContentScale
import com.pixdroid.app.core.data.db.BatchEntity
import com.pixdroid.app.core.data.db.TaskEntity
import com.pixdroid.app.core.data.db.ResultEntity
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
    val allTasks by viewModel.allTasks.collectAsStateWithLifecycle()
    val shownTasks = allTasks.filterIndexed { index, task -> index < 10 || !TaskStatus.valueOf(task.status).isTerminal }

    Column(Modifier.fillMaxSize()) {
        PixTopBar(
            "Processing",
            onBack = { nav.back() },
            subtitle = if (queue.paused) "Paused" else "Live queue",
            actions = {
                if (queue.running || queue.paused) IconAction(if (queue.paused) PixSymbols.Play else PixSymbols.Pause,
                    if (queue.paused) "Resume queue" else "Pause queue") {
                    if (queue.paused) viewModel.resumeQueue() else viewModel.pauseQueue()
                }
                IconAction(PixSymbols.Queue, "Full queue") { nav.to(Routes.QUEUE) }
            }
        )
        Column(Modifier.weight(1f)) {
            if (shownTasks.isEmpty()) {
                EmptyState(
                    icon = PixSymbols.Queue,
                    title = "Nothing processing",
                    message = "Queued and active edits appear here with their real provider stage.",
                    action = { PrimaryButton("Create", { nav.tab(Routes.CREATE) }, icon = PixSymbols.AutoAwesome) }
                )
            } else {
                PixCard(Modifier.padding(horizontal = 18.dp)) {
                    Text(
                        if (queue.running) "${queue.active} active · ${queue.queued} queued" else "Recent processing",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(if (queue.running) "Tasks update below in real time" else "Your latest edits", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(10.dp))
                    Box(Modifier.fillMaxWidth().height(4.dp)) {
                        if (queue.running && !queue.paused) LinearProgressIndicator(Modifier.fillMaxWidth())
                    }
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
                    items(shownTasks, key = { it.id }) { task ->
                        TaskRowLive(task, viewModel, nav, onRetry = { fresh -> viewModel.retryTask(task.id, fresh) })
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
private fun TaskRowLive(task: TaskEntity, viewModel: AppViewModel, nav: PixNavigator, onRetry: ((Boolean) -> Unit)? = null) {
    val flow = remember(task.id, viewModel) { viewModel.taskStages.map { it[task.id] }.distinctUntilChanged() }
    val stage by flow.collectAsStateWithLifecycle(initialValue = null)
    val allResults by viewModel.results.collectAsStateWithLifecycle()
    val ids = remember(task.resultIds) { task.resultIds.orEmpty().split(',').filter { it.isNotBlank() }.toSet() }
    val taskResults = remember(allResults, ids) { allResults.filter { it.id in ids } }
    TaskRow(task, stage, taskResults, { nav.to(Routes.viewer(it.id)) }, onRetry)
}

@Composable
private fun TaskRow(
    task: TaskEntity,
    liveStage: String? = null,
    results: List<ResultEntity> = emptyList(),
    onResult: (ResultEntity) -> Unit = {},
    onRetry: ((Boolean) -> Unit)? = null
) {
    val status = TaskStatus.valueOf(task.status)
    val stage = if (status.isTerminal) task.stageLabel else liveStage ?: task.stageLabel
    val transfer = Regex("(\\d{1,3})%").find(stage)?.groupValues?.get(1)?.toIntOrNull()
    val tint = when (status) {
        TaskStatus.FAILED -> MaterialTheme.colorScheme.error
        TaskStatus.NEEDS_REVIEW -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.primary
    }
    var confirm by remember { mutableStateOf(false) }
    var expanded by remember(task.id) { mutableStateOf(false) }
    var preview by remember(task.id) { mutableStateOf<String?>(null) }
    PixCard(container = MaterialTheme.colorScheme.surfaceContainerLow) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(if (task.panelCount == 2) "Paired edit · 2 images" else "Image edit", style = MaterialTheme.typography.titleSmall)
                Text(shortPrompt(task.userPrompt.ifBlank { "Enhancement" }, 80), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            IconAction(if (expanded) PixSymbols.ExpandLess else PixSymbols.ExpandMore, if (expanded) "Hide processing stages" else "Show processing stages") { expanded = !expanded }
        }
        Spacer(Modifier.height(12.dp))
        if (results.isNotEmpty()) {
            Text("Results", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                results.take(2).forEach { result ->
                    AsyncImage(
                        model = result.uri,
                        contentDescription = "Open ${result.fileName}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(16.dp))
                            .clickable { onResult(result) }
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOfNotNull(task.sourceUri, task.secondarySourceUri).forEachIndexed { index, uri ->
                key(uri, index) {
                    Column(Modifier.weight(1f)) {
                        StableSourcePreview(uri, Modifier.fillMaxWidth().aspectRatio(if (task.panelCount > 1) 0.78f else 1.2f)
                            .clip(RoundedCornerShape(16.dp)).clickable { preview = uri })
                        Text(if (task.panelCount > 1) "Image ${index + 1}" else "Source image", style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Pill(humanStatus(task.status), container = tint.copy(alpha = 0.13f), content = tint)
            Spacer(Modifier.width(8.dp))
            if (status.isActive && status != TaskStatus.AWAITING_RETRY) {
                LoadingIndicator(Modifier.size(24.dp))
                Spacer(Modifier.width(6.dp))
            }
            Text(if (status == TaskStatus.FAILED) "Stopped before completion" else stage, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = tint)
        }
        Spacer(Modifier.height(8.dp))
        Box(Modifier.fillMaxWidth().height(8.dp), contentAlignment = Alignment.Center) {
            when {
                status.isActive && transfer != null && status in setOf(TaskStatus.UPLOADING, TaskStatus.DOWNLOADING) ->
                    LinearWavyProgressIndicator(progress = { transfer.coerceIn(0, 100) / 100f }, modifier = Modifier.fillMaxWidth())
                status.isActive && status != TaskStatus.AWAITING_RETRY ->
                    Unit
                status == TaskStatus.COMPLETED || status == TaskStatus.NEEDS_REVIEW ->
                    LinearProgressIndicator(progress = { 1f }, modifier = Modifier.fillMaxWidth())
                else -> Unit
            }
        }
        if (expanded) {
            Spacer(Modifier.height(12.dp))
            val steps = buildList {
                add(TaskStatus.PREPARING to "Prepare source")
                if (task.panelCount > 1) add(TaskStatus.PAIRING to "Combine independent panels")
                add(TaskStatus.UPLOADING to "Upload source")
                add(TaskStatus.SUBMITTED to "Submit V-Editor")
                add(TaskStatus.PROCESSING to "Model rendering")
                add(TaskStatus.DOWNLOADING to "Download to phone")
                add(TaskStatus.VALIDATING to "Validate image")
                if (task.panelCount > 1) add(TaskStatus.SPLITTING to "Split and validate panels")
                add(TaskStatus.SAVING to "Save to gallery")
            }
            val current = steps.indexOfFirst { it.first == status }
            val complete = status in setOf(TaskStatus.COMPLETED, TaskStatus.NEEDS_REVIEW)
            steps.forEachIndexed { index, (step, label) ->
                val done = complete || (current >= 0 && index < current)
                val selected = step == status
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    PixIcon(if (done) PixSymbols.CheckCircle else if (selected) "radio_button_checked" else "radio_button_unchecked",
                        null, size = 18.dp, tint = if (done || selected) tint else MaterialTheme.colorScheme.outline)
                    Spacer(Modifier.width(10.dp))
                    Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall,
                        color = if (selected) tint else MaterialTheme.colorScheme.onSurfaceVariant)
                    if (selected) Text("Now", style = MaterialTheme.typography.labelSmall, color = tint)
                }
            }
            task.providerTaskId?.let {
                Text("Provider task: $it", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        task.error?.let {
            Spacer(Modifier.height(8.dp))
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            task.errorCode?.let { code -> Text("Error: $code", style = MaterialTheme.typography.labelSmall, color = tint) }
        }
        if (status == TaskStatus.FAILED && task.errorCode in setOf("UPLOAD_404", "UPLOAD_AUTH", "UPLOAD_CONSENT", "TEMP_UPLOAD", "TEMP_LINK")) {
            Spacer(Modifier.height(10.dp))
            InfoNote("Upload stopped before model submission. Return to Create, review your draft and upload permissions, then submit a new request.", icon = PixSymbols.Info)
        } else if (onRetry != null && status == TaskStatus.FAILED) {
            Spacer(Modifier.height(10.dp))
            val fresh = task.providerTaskId == null || task.errorCode == "PROVIDER_FAILED" || task.errorCode == "TASK_404"
            SecondaryButton(if (fresh) "Retry edit" else "Resume existing task", {
                if (fresh) confirm = true else onRetry(false)
            }, Modifier.fillMaxWidth(), icon = PixSymbols.Retry)
        }
    }
    preview?.let { uri ->
        Dialog(onDismissRequest = { preview = null }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
                Column(Modifier.fillMaxSize().padding(16.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Source preview", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                        TextButton(onClick = { preview = null }) { Text("Close") }
                    }
                    StableSourcePreview(uri, Modifier.fillMaxWidth().weight(1f))
                }
            }
        }
    }
    if (confirm) {
        AlertDialog(onDismissRequest = { confirm = false },
            title = { Text("Start a new request?") },
            text = { Text("This may use another VModel credit. Check your provider account first if the previous submission was interrupted.") },
            confirmButton = { TextButton(onClick = { confirm = false; onRetry?.invoke(true) }) { Text("Retry") } },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } })
    }
}

@Composable
private fun StableSourcePreview(uri: String, modifier: Modifier) {
    val context = LocalContext.current
    val request = remember(uri, context) {
        ImageRequest.Builder(context).data(uri).crossfade(false).build()
    }
    AsyncImage(model = request, contentDescription = "Source photograph", contentScale = ContentScale.Fit,
        modifier = modifier.background(MaterialTheme.colorScheme.surfaceContainerHighest))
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
                if (queue.running || queue.paused) IconAction(if (queue.paused) PixSymbols.Play else PixSymbols.Pause,
                    if (queue.paused) "Resume queue" else "Pause queue") {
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
                    TaskRowLive(task, viewModel, nav, onRetry = { fresh -> viewModel.retryTask(task.id, fresh) })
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
                    TaskRowLive(task, viewModel, nav, onRetry = { fresh -> viewModel.retryTask(task.id, fresh) })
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
    val cancelled = tasks.count { it.status == TaskStatus.CANCELLED.name }
    val open = tasks.size - done - failed - reviews - cancelled
    val saved = b?.completedImages ?: 0
    val progress = if (tasks.isEmpty()) 0f else (done + failed + reviews + cancelled).toFloat() / tasks.size

    Column(Modifier.fillMaxSize()) {
        PixTopBar(
            b?.title ?: "Batch",
            onBack = { nav.back() },
            subtitle = b?.let { "${it.totalImages} images · ${it.taskCount} tasks" },
            actions = {
                if (tasks.isNotEmpty() && open > 0) {
                    IconAction(PixSymbols.Stop, "Stop batch") { viewModel.stopBatch(batchId) }
                }
                IconAction(PixSymbols.Queue, "Queue") { nav.to(Routes.QUEUE) }
            }
        )
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f)
        ) {
            item(key = "batch_summary") { PixCard {
                Text(b?.commonPrompt.orEmpty(), style = MaterialTheme.typography.bodyMedium, maxLines = 4, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(12.dp))
                Text(
                    when {
                        tasks.isEmpty() -> "Preparing batch"
                        open > 0 -> "Processing · $saved images saved"
                        failed > 0 || reviews > 0 || cancelled > 0 -> "Finished with issues · $saved images saved"
                        else -> "Finished · $saved images saved"
                    },
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(Modifier.height(8.dp))
                StageBar(progress, color = if (failed > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
                Text(
                    if (tasks.isEmpty()) "Creating tasks…" else "${tasks.size - open} of ${tasks.size} tasks finished",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MiniValue("Done", "$done")
                    MiniValue("Review", "$reviews")
                    MiniValue("Failed", "$failed")
                    MiniValue("Open", "$open")
                    if (cancelled > 0) MiniValue("Stopped", "$cancelled")
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SecondaryButton("View results", { nav.tab(Routes.RESULTS) }, icon = PixSymbols.Photo)
                    SecondaryButton("Logs", { nav.to(Routes.LOGS) }, icon = PixSymbols.Description)
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SecondaryButton("Reuse prompt", {
                        viewModel.preparePrompt(b?.commonPrompt.orEmpty())
                        nav.to(Routes.BATCH)
                    }, icon = PixSymbols.Restore)
                    if (open == 0 && b != null) SecondaryButton("Delete history", {
                        viewModel.deleteBatchHistory(batchId)
                        nav.back()
                    }, icon = PixSymbols.Delete)
                }
            } }
            items(tasks, key = { it.id }) { task ->
                TaskRowLive(task, viewModel, nav) { fresh -> viewModel.retryTask(task.id, fresh) }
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
        PixTopBar("Activity", onBack = { nav.back() }, subtitle = "Stage log for debugging", actions = {
            if (logs.isNotEmpty()) IconAction(PixSymbols.Delete, "Clear activity history") { viewModel.clearActivityHistory() }
        })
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

