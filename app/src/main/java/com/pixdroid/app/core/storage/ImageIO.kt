package com.pixdroid.app.core.storage

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.provider.OpenableColumns
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

data class ImageMeta(
    val uri: Uri,
    val width: Int,
    val height: Int,
    val mimeType: String,
    val displayName: String,
    val sizeBytes: Long,
    val exifRotation: Int
) {
    val extension: String
        get() = when {
            mimeType.contains("jpeg") || mimeType.contains("jpg") -> "jpg"
            mimeType.contains("webp") -> "webp"
            mimeType.contains("heic") || mimeType.contains("heif") -> "heic"
            else -> "png"
        }
}

class ImageIO(private val context: Context) {

    private val resolver: ContentResolver get() = context.contentResolver

    suspend fun inspect(uri: Uri): ImageMeta = withContext(Dispatchers.IO) {
        val mime = resolver.getType(uri) ?: "image/*"
        var name = "image"
        var size = 0L
        runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        name = cursor.getString(0) ?: name
                        size = if (!cursor.isNull(1)) cursor.getLong(1) else 0L
                    }
                }
        }
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
        var width = options.outWidth
        var height = options.outHeight
        var rotation = 0
        runCatching {
            resolver.openInputStream(uri)?.use { stream ->
                val exif = ExifInterface(stream)
                rotation = when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270
                    else -> 0
                }
            }
        }
        if (rotation == 90 || rotation == 270) {
            val tmp = width; width = height; height = tmp
        }
        if (width <= 0 || height <= 0) {
            throw ImageException("This file could not be read as an image.")
        }
        ImageMeta(uri, width, height, options.outMimeType ?: mime, name, size, rotation)
    }

    suspend fun copyToCache(uri: Uri, extension: String): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "sources").apply { mkdirs() }
        val file = File(dir, UUID.randomUUID().toString() + "." + extension)
        resolver.openInputStream(uri)?.use { input ->
            file.outputStream().use { out -> input.copyTo(out, 128 * 1024) }
        } ?: throw ImageException("This file could not be opened.")
        if (file.length() <= 0) {
            file.delete()
            throw ImageException("The selected image is empty.")
        }
        file
    }

    suspend fun prepareUpload(uri: Uri): File = withContext(Dispatchers.IO) {
        val meta = inspect(uri)
        if (meta.mimeType in setOf("image/png", "image/jpeg", "image/webp")) {
            return@withContext copyToCache(uri, meta.extension)
        }
        val dir = File(context.cacheDir, "sources").apply { mkdirs() }
        val file = File(dir, "${UUID.randomUUID()}.png")
        val bitmap = decodeScaled(uri, 4096)
        try {
            file.outputStream().use { stream ->
                if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)) throw ImageException("Unable to prepare this photo for upload.")
            }
            file
        } catch (e: Exception) {
            file.delete()
            throw e
        } finally { bitmap.recycle() }
    }

    /**
     * Decodes a sampler-limited bitmap. [maxDimension] protects mid-range devices
     * from allocating a full-resolution bitmap when only a preview is needed.
     */
    suspend fun decodeScaled(uri: Uri, maxDimension: Int = 2048): Bitmap = withContext(Dispatchers.IO) {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (bounds.outWidth / sample > maxDimension || bounds.outHeight / sample > maxDimension) {
            sample *= 2
        }
        val options = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val bitmap = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
            ?: throw ImageException("This image could not be decoded.")
        val rotation = runCatching {
            resolver.openInputStream(uri)?.use {
                val exif = ExifInterface(it)
                when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270
                    else -> 0
                }
            } ?: 0
        }.getOrDefault(0)
        if (rotation == 0) bitmap else {
            val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
            val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
            if (rotated !== bitmap) bitmap.recycle()
            rotated
        }
    }

    /** Full decode with an optional clamp used by the pairing engine. */
    suspend fun decodeForPairing(uri: Uri, maxPixels: Long): Bitmap = withContext(Dispatchers.IO) {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        var w = bounds.outWidth.toLong()
        var h = bounds.outHeight.toLong()
        while (w / sample * (h / sample) > maxPixels) {
            sample *= 2
            if (sample > 16) break
        }
        val options = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
            ?: throw ImageException("This image could not be decoded.")
        val rotation = runCatching {
            resolver.openInputStream(uri)?.use {
                val exif = ExifInterface(it)
                when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270
                    else -> 0
                }
            } ?: 0
        }.getOrDefault(0)
        if (rotation == 0) decoded else {
            val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
            val rotated = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
            if (rotated !== decoded) decoded.recycle()
            rotated
        }
    }

    fun openStream(uri: Uri): java.io.InputStream? = runCatching { resolver.openInputStream(uri) }.getOrNull()

    /** Rotates according to the EXIF orientation without re-reading image pixels twice. */
    fun applyExifRotation(uri: Uri, bitmap: Bitmap): Bitmap {
        val rotation = runCatching {
            resolver.openInputStream(uri)?.use {
                val exif = ExifInterface(it)
                when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270
                    else -> 0
                }
            } ?: 0
        }.getOrDefault(0)
        if (rotation == 0) return bitmap
        val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
        val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (rotated !== bitmap) bitmap.recycle()
        return rotated
    }

    fun bitmapDimensions(file: File): Pair<Int, Int> {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, options)
        return options.outWidth to options.outHeight
    }

    fun writeBitmap(bitmap: Bitmap, destination: File, format: Bitmap.CompressFormat, quality: Int = 100): File {
        val dir = destination.parentFile
        if (dir != null && !dir.exists()) dir.mkdirs()
        FileOutputStream(destination).use { out ->
            if (!bitmap.compress(format, quality, out)) {
                throw ImageException("Could not encode the image.")
            }
            out.flush()
        }
        return destination
    }

    fun tempDir(): File = File(context.cacheDir, "pixdroid").apply { mkdirs() }

    fun clearTemp() {
        runCatching { File(context.cacheDir, "pixdroid").deleteRecursively() }
        runCatching { File(context.cacheDir, "sources").deleteRecursively() }
        runCatching { File(context.cacheDir, "pairs").deleteRecursively() }
        runCatching { File(context.cacheDir, "downloads").deleteRecursively() }
    }

    fun availableBytes(): Long = context.filesDir.usableSpace

    fun freeMegabytes(): Long = availableBytes() / (1024L * 1024L)

    fun describeSize(bytes: Long): String {
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        return when {
            mb >= 1 -> String.format(java.util.Locale.US, "%.1f MB", mb)
            else -> String.format(java.util.Locale.US, "%.0f KB", kb)
        }
    }
}

class ImageException(override val message: String) : Exception(message)
