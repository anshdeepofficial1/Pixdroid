package com.pixdroid.app.core.storage

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import com.pixdroid.app.core.data.db.ResultEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.coroutines.coroutineContext

data class ZipExportReport(
    val uri: Uri,
    val name: String,
    val included: Int,
    val skipped: List<String>,
    val bytes: Long
)

/** Streams a ZIP of up to [limit] results into shared Downloads storage. */
class ZipExporter(private val context: Context) {

    suspend fun export(
        results: List<ResultEntity>,
        folder: String,
        compression: Int,
        includeMetadata: Boolean,
        limit: Int,
        onProgress: (done: Int, total: Int) -> Unit
    ): ZipExportReport = withContext(Dispatchers.IO) {
        if (results.isEmpty()) throw StorageException("There are no images to export.")
        val usable = results.take(limit)
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val name = "Pixdroid_Export_$stamp.zip"
        val relative = folder.trimEnd('/') + "/"
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, name)
            put(MediaStore.Downloads.MIME_TYPE, "application/zip")
            put(MediaStore.Downloads.RELATIVE_PATH, relative)
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val uri = context.contentResolver.insert(collection, values)
            ?: throw StorageException("Could not create the ZIP export.")

        var included = 0
        val skipped = mutableListOf<String>()
        try {
            context.contentResolver.openOutputStream(uri)?.use { raw ->
                val zip = ZipOutputStream(raw)
                zip.setLevel(compression.coerceIn(0, 9))
                usable.forEachIndexed { index, result ->
                    coroutineContext.ensureActive()
                    onProgress(index, usable.size)
                    try {
                        val input = context.contentResolver.openInputStream(Uri.parse(result.uri))
                        if (input == null) {
                            skipped += result.fileName
                            return@forEachIndexed
                        }
                        val entryName = uniqueEntry(result.fileName, index, included)
                        zip.putNextEntry(ZipEntry(entryName))
                        input.use { it.copyTo(zip, 128 * 1024) }
                        zip.closeEntry()
                        included++
                    } catch (t: Throwable) {
                        if (t is kotlinx.coroutines.CancellationException) throw t
                        skipped += result.fileName
                    }
                }
                if (includeMetadata) {
                    zip.putNextEntry(ZipEntry("pixdroid-export.json"))
                    zip.write(metadata(usable).toByteArray(Charsets.UTF_8))
                    zip.closeEntry()
                }
                zip.finish()
                zip.flush()
            } ?: throw StorageException("Could not open the ZIP destination.")
            val done = ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }
            context.contentResolver.update(uri, done, null, null)
            onProgress(usable.size, usable.size)
            ZipExportReport(uri, name, included, skipped, querySize(uri))
        } catch (t: Throwable) {
            runCatching { context.contentResolver.delete(uri, null, null) }
            if (t is StorageException) throw t
            if (t is kotlinx.coroutines.CancellationException) throw t
            throw StorageException("ZIP export failed: ${t.message ?: "unknown error"}")
        }
    }

    private fun uniqueEntry(name: String, index: Int, included: Int): String {
        val dot = name.lastIndexOf('.')
        val base = if (dot > 0) name.substring(0, dot) else name
        val ext = if (dot > 0) name.substring(dot) else ""
        return "Pixdroid/${"%04d".format(index + 1)}_$base$ext"
    }

    private fun metadata(results: List<ResultEntity>): String {
        val arr = JSONArray()
        results.forEach { r ->
            arr.put(JSONObject().apply {
                put("fileName", r.fileName)
                put("width", r.width)
                put("height", r.height)
                put("sizeBytes", r.sizeBytes)
                put("prompt", r.prompt)
                put("mode", r.mode)
                put("createdAt", r.createdAt)
                put("providerTaskId", r.providerTaskId ?: "")
            })
        }
        return JSONObject()
            .put("app", "Pixdroid")
            .put("exportedAt", System.currentTimeMillis())
            .put("count", results.size)
            .put("images", arr)
            .toString(2)
    }

    private fun querySize(uri: Uri): Long = runCatching {
        context.contentResolver.query(uri, arrayOf(MediaStore.Downloads.SIZE), null, null, null)
            ?.use { if (it.moveToFirst()) it.getLong(0) else 0L } ?: 0L
    }.getOrDefault(0L)
}
