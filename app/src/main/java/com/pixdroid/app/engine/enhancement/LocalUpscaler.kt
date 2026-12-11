package com.pixdroid.app.engine.enhancement

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.pixdroid.app.core.storage.ImageIO
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.coroutines.coroutineContext

data class LocalEnhanceResult(
    val file: File,
    val width: Int,
    val height: Int,
    val requestedFactor: Int,
    val effectiveFactor: Float,
    val sharpened: Boolean,
    val note: String
)

/**
 * On-device upscaler. This deliberately is NOT presented as AI enhancement:
 * it performs high-quality resampling plus a light unsharp pass, and both the
 * UI and the result metadata say so.
 */
class LocalUpscaler(private val imageIO: ImageIO) {

    companion object {
        const val MAX_OUTPUT_PIXELS = 36_000_000L
        const val MAX_OUTPUT_DIMENSION = 8192
        const val MAX_SHARPEN_PIXELS = 9_000_000L
    }

    suspend fun upscale(
        uri: Uri,
        requestedFactor: Int,
        format: String,
        quality: Int,
        onProgress: (String) -> Unit = {}
    ): LocalEnhanceResult = withContext(Dispatchers.Default) {
        val meta = imageIO.inspect(uri)
        onProgress("Reading source")
        val desiredScale = requestedFactor.coerceIn(1, 4).toFloat()
        val desiredPixels = meta.width.toLong() * meta.height * requestedFactor * requestedFactor
        var scale = desiredScale
        if (desiredPixels > MAX_OUTPUT_PIXELS) {
            scale = sqrt(MAX_OUTPUT_PIXELS.toDouble() / (meta.width.toDouble() * meta.height)).toFloat()
        }
        scale = min(scale, MAX_OUTPUT_DIMENSION.toFloat() / max(meta.width, meta.height))
        scale = scale.coerceIn(0.1f, requestedFactor.toFloat())

        onProgress("Decoding source")
        val source = imageIO.decodeScaled(uri, maxDimension = 4096)
        try {
            val targetW = (source.width * scale).roundToInt().coerceAtLeast(1)
            val targetH = (source.height * scale).roundToInt().coerceAtLeast(1)
            onProgress("Resampling to ${targetW}�${targetH}")
            var result = Bitmap.createScaledBitmap(source, targetW, targetH, true)

            var sharpened = false
            if (scale > 1.0f && result.width.toLong() * result.height <= MAX_SHARPEN_PIXELS) {
                onProgress("Restoring edge detail")
                val sharp = sharpen(result)
                if (sharp !== result) {
                    result.recycle()
                    result = sharp
                    sharpened = true
                }
            }

            coroutineContext.ensureActive()
            onProgress("Encoding")
            val ext = if (format == "JPG") "jpg" else "png"
            val out = File(imageIO.tempDir(), "enhanced_${System.nanoTime()}.$ext")
            val compress = if (format == "JPG") Bitmap.CompressFormat.JPEG else Bitmap.CompressFormat.PNG
            imageIO.writeBitmap(result, out, compress, quality)
            val w = result.width
            val h = result.height
            result.recycle()

            val effective = (w.toFloat() / meta.width)
            val note = buildString {
                append("Local upscale x")
                append(String.format(java.util.Locale.US, "%.2f", effective))
                append(". Pixels are interpolated on-device")
                if (sharpened) append(" with light sharpening")
                append("; this is not AI-generated detail.")
                if (effective + 0.02f < requestedFactor) {
                    append(" Requested �$requestedFactor was limited by the ${MAX_OUTPUT_PIXELS / 1_000_000} MP safety cap.")
                }
            }
            LocalEnhanceResult(out, w, h, requestedFactor, effective, sharpened, note)
        } finally {
            if (!source.isRecycled) source.recycle()
        }
    }

    /** 3x3 unsharp kernel applied in strips to keep peak memory bounded. */
    private fun sharpen(bitmap: Bitmap): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        val out = IntArray(w * h)
        val strength = 0.22f
        for (y in 1 until h - 1) {
            val row = y * w
            for (x in 1 until w - 1) {
                val i = row + x
                val c = pixels[i]
                val l = pixels[i - 1]
                val r = pixels[i + 1]
                val u = pixels[i - w]
                val d = pixels[i + w]
                val ar = android.graphics.Color.red(c)
                val ag = android.graphics.Color.green(c)
                val ab = android.graphics.Color.blue(c)
                val center = ar * 4 - android.graphics.Color.red(l) - android.graphics.Color.red(r) -
                    android.graphics.Color.red(u) - android.graphics.Color.red(d)
                val nr = (ar + (center * strength).toInt()).coerceIn(0, 255)
                val ng = (ag + ((ag * 4 - android.graphics.Color.green(l) - android.graphics.Color.green(r) -
                    android.graphics.Color.green(u) - android.graphics.Color.green(d)) * strength).toInt()).coerceIn(0, 255)
                val nb = (ab + ((ab * 4 - android.graphics.Color.blue(l) - android.graphics.Color.blue(r) -
                    android.graphics.Color.blue(u) - android.graphics.Color.blue(d)) * strength).toInt()).coerceIn(0, 255)
                out[i] = android.graphics.Color.argb(android.graphics.Color.alpha(c), nr, ng, nb)
            }
        }
        // Copy edge rows/columns unchanged.
        for (x in 0 until w) { out[x] = pixels[x]; out[(h - 1) * w + x] = pixels[(h - 1) * w + x] }
        for (y in 0 until h) { out[y * w] = pixels[y * w]; out[y * w + w - 1] = pixels[y * w + w - 1] }
        val result = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        result.setPixels(out, 0, w, 0, 0, w, h)
        return result
    }

    fun estimate(meta: Pair<Int, Int>, factor: Int): Pair<Int, Int> {
        val (w, h) = meta
        if (w <= 0 || h <= 0) return 0 to 0
        val pixels = w.toLong() * h * factor * factor
        val scale = if (pixels > MAX_OUTPUT_PIXELS) {
            sqrt(MAX_OUTPUT_PIXELS.toDouble() / (w.toDouble() * h))
        } else factor.toDouble()
        val dimScale = minOf(scale, MAX_OUTPUT_DIMENSION.toDouble() / max(w, h))
        return (w * dimScale).roundToInt() to (h * dimScale).roundToInt()
    }
}
