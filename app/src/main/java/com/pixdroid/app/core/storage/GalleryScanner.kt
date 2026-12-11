package com.pixdroid.app.core.storage

import android.content.Context
import android.provider.MediaStore
import com.pixdroid.app.core.data.db.ResultEntity
import com.pixdroid.app.core.data.db.ResultDao
import com.pixdroid.app.core.model.CreateMode
import com.pixdroid.app.core.model.TaskStatus
import com.pixdroid.app.core.model.ValidationStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID

/**
 * Rebuilds the gallery database index from images already written to
 * Pictures/Pixdroid. It never deletes user photographs.
 */
class GalleryScanner(private val context: Context, private val resultDao: ResultDao) {

    suspend fun rebuild(resultsFolder: String, enhancedFolder: String): ScanReport = withContext(Dispatchers.IO) {
        val found = mutableListOf<MediaRow>()
        found += queryFolder(resultsFolder)
        found += queryFolder(enhancedFolder)
        var added = 0
        var existing = 0
        found.forEach { row ->
            val known = resultDao.findByUri(row.uri.toString())
            if (known != null) {
                existing++
            } else {
                val isEnhanced = row.relativePath.contains("Enhanced", ignoreCase = true)
                resultDao.insert(
                    ResultEntity(
                        id = "recovered_" + UUID.randomUUID(),
                        uri = row.uri.toString(),
                        folderPath = row.relativePath,
                        fileName = row.name,
                        mimeType = row.mime,
                        width = row.width,
                        height = row.height,
                        sizeBytes = row.size,
                        prompt = "",
                        mode = if (isEnhanced) CreateMode.ENHANCE.name else CreateMode.SINGLE.name,
                        isEnhanced = isEnhanced,
                        validation = ValidationStatus.NOT_APPLICABLE.name,
                        createdAt = row.dateAdded * 1000L
                    )
                )
                added++
            }
        }
        ScanReport(added, existing, found.size)
    }

    private fun queryFolder(folder: String): List<MediaRow> {
        val collection = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val projection = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DISPLAY_NAME,
            MediaStore.Images.Media.MIME_TYPE,
            MediaStore.Images.Media.WIDTH,
            MediaStore.Images.Media.HEIGHT,
            MediaStore.Images.Media.SIZE,
            MediaStore.Images.Media.DATE_ADDED,
            MediaStore.Images.Media.RELATIVE_PATH
        )
        val path = folder.trimEnd('/') + "/"
        val out = mutableListOf<MediaRow>()
        runCatching {
            context.contentResolver.query(
                collection,
                projection,
                "${MediaStore.Images.Media.RELATIVE_PATH} LIKE ?",
                arrayOf("$path%"),
                "${MediaStore.Images.Media.DATE_ADDED} DESC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.MIME_TYPE)
                val wCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.WIDTH)
                val hCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.HEIGHT)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.SIZE)
                val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_ADDED)
                val pathCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.RELATIVE_PATH)
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    out += MediaRow(
                        uri = android.content.ContentUris.withAppendedId(collection, id),
                        name = cursor.getString(nameCol) ?: "Pixdroid_$id.png",
                        mime = cursor.getString(mimeCol) ?: "image/png",
                        width = cursor.getInt(wCol),
                        height = cursor.getInt(hCol),
                        size = cursor.getLong(sizeCol),
                        dateAdded = cursor.getLong(dateCol),
                        relativePath = cursor.getString(pathCol) ?: path
                    )
                }
            }
        }
        return out
    }

    private data class MediaRow(
        val uri: android.net.Uri,
        val name: String,
        val mime: String,
        val width: Int,
        val height: Int,
        val size: Long,
        val dateAdded: Long,
        val relativePath: String
    )
}

data class ScanReport(val added: Int, val existing: Int, val found: Int)
