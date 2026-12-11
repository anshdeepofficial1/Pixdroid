package com.pixdroid.app.core.storage

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class SavedImage(
    val uri: Uri,
    val displayName: String,
    val relativePath: String,
    val sizeBytes: Long,
    val width: Int,
    val height: Int
)

/**
 * Publishes generated files to shared storage through MediaStore using the
 * IS_PENDING handshake, so a half-written file can never appear in the gallery.
 */
class MediaStoreSaver(private val context: Context) {

    private val resolver get() = context.contentResolver

    suspend fun save(
        source: File,
        folder: String,
        displayName: String,
        mimeType: String,
        width: Int,
        height: Int,
        dateFolders: Boolean
    ): SavedImage = withContext(Dispatchers.IO) {
        val relative = buildRelativePath(folder, dateFolders)
        val finalName = uniqueName(relative, displayName)
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, finalName)
            put(MediaStore.Images.Media.MIME_TYPE, mimeType)
            put(MediaStore.Images.Media.RELATIVE_PATH, relative)
            put(MediaStore.Images.Media.IS_PENDING, 1)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.DATE_TAKEN, System.currentTimeMillis())
            }
        }
        val collection = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val uri = resolver.insert(collection, values)
            ?: throw StorageException("Could not create a gallery entry. Check free storage.")

        try {
            val output = resolver.openOutputStream(uri)
                ?: throw StorageException("Could not open the destination file.")
            source.inputStream().use { input ->
                output.use { out -> input.copyTo(out, 128 * 1024) }
            }
            val done = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
            resolver.update(uri, done, null, null)
            SavedImage(uri, finalName, relative, source.length(), width, height)
        } catch (t: Throwable) {
            runCatching { resolver.delete(uri, null, null) }
            if (t is StorageException) throw t
            throw StorageException("Saving the image failed: ${t.message ?: "unknown error"}")
        }
    }

    suspend fun save(
        bytes: ByteArray,
        folder: String,
        displayName: String,
        mimeType: String,
        width: Int,
        height: Int,
        dateFolders: Boolean
    ): SavedImage = withContext(Dispatchers.IO) {
        val temp = File(context.cacheDir, "publish_" + System.nanoTime())
        temp.outputStream().use { it.write(bytes) }
        try {
            save(temp, folder, displayName, mimeType, width, height, dateFolders)
        } finally {
            temp.delete()
        }
    }

    fun delete(uri: Uri): Boolean = runCatching {
        resolver.delete(uri, null, null) > 0
    }.getOrDefault(false)

    fun exists(uri: Uri): Boolean = runCatching {
        resolver.openInputStream(uri)?.use { true } ?: false
    }.getOrDefault(false)

    private fun buildRelativePath(folder: String, dateFolders: Boolean): String {
        val trimmed = folder.trimEnd('/')
        return if (dateFolders) {
            val day = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            "$trimmed/$day/"
        } else "$trimmed/"
    }

    private fun uniqueName(relativePath: String, desired: String): String {
        val dot = desired.lastIndexOf('.')
        val base = if (dot > 0) desired.substring(0, dot) else desired
        val ext = if (dot > 0) desired.substring(dot) else ""
        val projection = arrayOf(MediaStore.Images.Media.DISPLAY_NAME)
        val selection = "${MediaStore.Images.Media.RELATIVE_PATH} = ? AND ${MediaStore.Images.Media.DISPLAY_NAME} = ?"
        var candidate = desired
        var index = 1
        while (index < 1000) {
            val exists = runCatching {
                resolver.query(
                    MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY),
                    projection,
                    selection,
                    arrayOf(relativePath, candidate),
                    null
                )?.use { it.count > 0 } ?: false
            }.getOrDefault(false)
            if (!exists) return candidate
            index++
            candidate = "${base}_$index$ext"
        }
        return "${base}_${System.currentTimeMillis()}$ext"
    }
}

class StorageException(override val message: String) : Exception(message)
