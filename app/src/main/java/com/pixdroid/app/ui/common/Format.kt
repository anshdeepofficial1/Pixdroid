package com.pixdroid.app.ui.common

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun formatBytes(bytes: Long): String {
    if (bytes <= 0) return "0 B"
    val units = listOf("B", "KB", "MB", "GB", "TB")
    var value = bytes.toDouble()
    var index = 0
    while (value >= 1024 && index < units.lastIndex) {
        value /= 1024
        index++
    }
    return if (index == 0) "${bytes} ${units[index]}"
    else String.format(Locale.US, "%.1f %s", value, units[index])
}

fun formatDate(millis: Long): String =
    SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date(millis))

fun formatDateTime(millis: Long): String =
    SimpleDateFormat("d MMM yyyy - HH:mm", Locale.getDefault()).format(Date(millis))

fun formatTime(millis: Long): String =
    SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(millis))

fun humanStatus(status: String): String = when (status) {
    "QUEUED" -> "Queued"
    "PREPARING" -> "Preparing"
    "PAIRING" -> "Pairing"
    "UPLOADING" -> "Uploading"
    "SUBMITTED" -> "Submitted"
    "PROCESSING" -> "Processing"
    "DOWNLOADING" -> "Downloading"
    "VALIDATING" -> "Validating"
    "SPLITTING" -> "Splitting"
    "SAVING" -> "Saving"
    "COMPLETED" -> "Completed"
    "PAUSED" -> "Paused"
    "FAILED" -> "Failed"
    "CANCELLED" -> "Cancelled"
    "AWAITING_RETRY" -> "Retrying"
    "NEEDS_REVIEW" -> "Needs review"
    else -> status.lowercase().replaceFirstChar { it.uppercase() }
}

fun shortPrompt(prompt: String, max: Int = 60): String {
    val clean = prompt.replace("\n", " ").trim()
    return if (clean.length <= max) clean else clean.take(max).trimEnd() + "..."
}
