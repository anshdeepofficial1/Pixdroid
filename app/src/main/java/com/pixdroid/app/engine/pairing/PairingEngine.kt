package com.pixdroid.app.engine.pairing

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import com.pixdroid.app.core.storage.ImageIO
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

@Serializable
data class PhotoRect(val x: Int, val y: Int, val width: Int, val height: Int)

@Serializable
data class PairPanel(
    val index: Int,
    val sourceId: String,
    val sourceUri: String,
    val sourceWidth: Int,
    val sourceHeight: Int,
    val photoRect: PhotoRect,
    val panelRect: PhotoRect
)

@Serializable
data class PairingManifest(
    val orientation: String,
    val canvasWidth: Int,
    val canvasHeight: Int,
    val scale: Float,
    val paddingArgb: Long,
    val panelCount: Int,
    val panels: List<PairPanel>
)

data class PairSource(
    val id: String,
    val uri: String,
    val width: Int,
    val height: Int
)

data class PairPlan(
    val sourceA: PairSource,
    val sourceB: PairSource?,
    val orientation: String,
    val panelWidth: Int,
    val panelHeight: Int,
    val canvasWidth: Int,
    val canvasHeight: Int,
    val scale: Float,
    val paddingArgb: Long
)

data class BuiltPair(
    val plan: PairPlan,
    val manifest: PairingManifest,
    val file: File
)

/**
 * Deterministic pairing planner.
 *
 * Compatibility is based on orientation + aspect-ratio proximity. Each image keeps
 * its full frame; the two frames are centred in equal panels and the leftover area
 * is filled with the configured padding colour. Nothing is cropped or stretched.
 */
class PairingEngine(private val imageIO: ImageIO) {

    private val json = Json { prettyPrint = false }

    fun plan(
        sources: List<PairSource>,
        enabled: Boolean,
        orientationPreference: String,
        compatibility: String,
        paddingArgb: Long,
        maxCanvasPixels: Long = 24_000_000L
    ): List<PairPlan> = PairPlanner.plan(
        sources = sources,
        enabled = enabled,
        orientationPreference = orientationPreference,
        compatibility = compatibility,
        paddingArgb = paddingArgb,
        maxCanvasPixels = maxCanvasPixels
    )

    /**
     * Renders a pair to a lossless PNG in the private cache. Only two images are
     * decoded at a time. [scale] is applied before compositing so memory stays
     * bounded on mid-range devices; original panel coordinates remain recorded.
     */
    suspend fun build(plan: PairPlan, taskId: String): BuiltPair = withContext(Dispatchers.IO) {
        val dir = File(imageIO.tempDir(), "pairs").apply { mkdirs() }
        val file = File(dir, "pair_$taskId.png")

        if (plan.sourceB == null) {
            // Nothing to compose; stream the source directly for upload later.
            return@withContext BuiltPair(
                plan,
                PairingManifest("NONE", plan.canvasWidth, plan.canvasHeight, 1f, plan.paddingArgb, 1, emptyList()),
                file
            )
        }

        val budget = Runtime.getRuntime().maxMemory() / 5
        val perImage = (budget / 2).coerceAtMost(80L * 1024 * 1024).coerceAtLeast(16L * 1024 * 1024)
        val a = decode(plan.sourceA.uri, plan, perImage)
        val b = decode(plan.sourceB.uri, plan, perImage)
        try {
            val canvas = Bitmap.createBitmap(plan.canvasWidth, plan.canvasHeight, Bitmap.Config.ARGB_8888)
            val c = Canvas(canvas)
            c.drawColor(plan.paddingArgb.toInt())

            val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
            val panels = mutableListOf<PairPanel>()

            fun place(bitmap: Bitmap, source: PairSource, index: Int, panelLeft: Int, panelTop: Int): PairPanel {
                val availableW = plan.panelWidth
                val availableH = plan.panelHeight
                val ratio = min(availableW.toFloat() / bitmap.width, availableH.toFloat() / bitmap.height)
                val drawW = (bitmap.width * ratio).roundToInt().coerceAtLeast(1)
                val drawH = (bitmap.height * ratio).roundToInt().coerceAtLeast(1)
                val dx = panelLeft + (availableW - drawW) / 2
                val dy = panelTop + (availableH - drawH) / 2
                c.drawBitmap(bitmap, null, android.graphics.Rect(dx, dy, dx + drawW, dy + drawH), paint)
                return PairPanel(
                    index = index,
                    sourceId = source.id,
                    sourceUri = source.uri,
                    sourceWidth = source.width,
                    sourceHeight = source.height,
                    photoRect = PhotoRect(dx, dy, drawW, drawH),
                    panelRect = PhotoRect(panelLeft, panelTop, availableW, availableH)
                )
            }

            if (plan.orientation == "HORIZONTAL") {
                panels += place(a, plan.sourceA, 0, 0, 0)
                b?.let { panels += place(it, plan.sourceB, 1, plan.panelWidth, 0) }
            } else {
                panels += place(a, plan.sourceA, 0, 0, 0)
                b?.let { panels += place(it, plan.sourceB, 1, 0, plan.panelHeight) }
            }

            imageIO.writeBitmap(canvas, file, Bitmap.CompressFormat.PNG, 100)
            canvas.recycle()

            val manifest = PairingManifest(
                orientation = plan.orientation,
                canvasWidth = plan.canvasWidth,
                canvasHeight = plan.canvasHeight,
                scale = plan.scale,
                paddingArgb = plan.paddingArgb,
                panelCount = panels.size,
                panels = panels
            )
            BuiltPair(plan, manifest, file)
        } finally {
            if (!a.isRecycled) a.recycle()
            if (b != null && !b.isRecycled) b.recycle()
        }
    }

    private fun decode(uriString: String, plan: PairPlan, budgetBytes: Long): Bitmap {
        val uri = Uri.parse(uriString)
        val targetW = max(1, (plan.panelWidth * 1.0f).roundToInt())
        val targetH = max(1, (plan.panelHeight * 1.0f).roundToInt())
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        imageIO.openStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
        var sample = 1
        var w = options.outWidth.coerceAtLeast(1).toLong()
        var h = options.outHeight.coerceAtLeast(1).toLong()
        // Ensure the decoded allocation (4 bytes/px) stays under the per-image budget.
        while (w / sample * (h / sample) * 4 > budgetBytes && sample < 32) sample *= 2
        // Also avoid decoding dramatically larger than the panel unless detail requires it.
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val bitmap = imageIO.openStream(uri)?.use { BitmapFactory.decodeStream(it, null, decodeOpts) }
            ?: throw IllegalArgumentException("Could not decode source image for pairing.")
        val rotated = imageIO.applyExifRotation(uri, bitmap)
        // If the decoded bitmap is far larger than its panel, scale it down in one pass.
        val maxW = max(targetW * 2, 1)
        val maxH = max(targetH * 2, 1)
        if (rotated.width > maxW * 2 || rotated.height > maxH * 2) {
            val ratio = min(maxW.toFloat() / rotated.width, maxH.toFloat() / rotated.height)
            val scaled = Bitmap.createScaledBitmap(
                rotated,
                max(1, (rotated.width * ratio).roundToInt()),
                max(1, (rotated.height * ratio).roundToInt()),
                true
            )
            if (scaled !== rotated) rotated.recycle()
            return scaled
        }
        return rotated
    }

    suspend fun split(
        edited: Bitmap,
        manifest: PairingManifest,
        outputDir: File,
        format: Bitmap.CompressFormat,
        quality: Int = 100
    ): List<SplitPanel> = withContext(Dispatchers.IO) {
        val sx = edited.width.toFloat() / manifest.canvasWidth
        val sy = edited.height.toFloat() / manifest.canvasHeight
        outputDir.mkdirs()
        manifest.panels.map { panel ->
            val base = panel.photoRect
            val x = (base.x * sx).roundToInt().coerceIn(0, edited.width - 1)
            val y = (base.y * sy).roundToInt().coerceIn(0, edited.height - 1)
            val w = (base.width * sx).roundToInt().coerceIn(1, edited.width - x)
            val h = (base.height * sy).roundToInt().coerceIn(1, edited.height - y)
            val cropped = Bitmap.createBitmap(edited, x, y, w, h)
            val file = File(outputDir, "panel_${panel.index}.${if (format == Bitmap.CompressFormat.PNG) "png" else "jpg"}")
            imageIO.writeBitmap(cropped, file, format, quality)
            cropped.recycle()
            SplitPanel(panel.index, panel.sourceId, panel.sourceUri, file, w, h)
        }
    }

    /** Decode only one output region at a time instead of allocating a full 4K canvas. */
    @Suppress("DEPRECATION")
    suspend fun splitFile(
        edited: File,
        manifest: PairingManifest,
        outputDir: File,
        format: Bitmap.CompressFormat,
        quality: Int = 100
    ): List<SplitPanel> = withContext(Dispatchers.IO) {
        val decoder = android.graphics.BitmapRegionDecoder.newInstance(edited.absolutePath, false)
            ?: throw IllegalArgumentException("Unreadable paired image")
        try {
            val sx = decoder.width.toFloat() / manifest.canvasWidth
            val sy = decoder.height.toFloat() / manifest.canvasHeight
            outputDir.mkdirs()
            manifest.panels.map { panel ->
                val base = panel.photoRect
                val x = (base.x * sx).roundToInt().coerceIn(0, decoder.width - 1)
                val y = (base.y * sy).roundToInt().coerceIn(0, decoder.height - 1)
                val right = ((base.x + base.width) * sx).roundToInt().coerceIn(x + 1, decoder.width)
                val bottom = ((base.y + base.height) * sy).roundToInt().coerceIn(y + 1, decoder.height)
                val region = decoder.decodeRegion(android.graphics.Rect(x, y, right, bottom), BitmapFactory.Options())
                    ?: throw IllegalArgumentException("Unreadable image panel")
                val file = File(outputDir, "panel_${panel.index}.${if (format == Bitmap.CompressFormat.PNG) "png" else "jpg"}")
                try { imageIO.writeBitmap(region, file, format, quality) } finally { region.recycle() }
                SplitPanel(panel.index, panel.sourceId, panel.sourceUri, file, right - x, bottom - y)
            }
        } finally { decoder.recycle() }
    }

    fun manifestJson(manifest: PairingManifest): String =
        json.encodeToString(PairingManifest.serializer(), manifest)

    fun parseManifest(raw: String): PairingManifest =
        json.decodeFromString(PairingManifest.serializer(), raw)
}

data class SplitPanel(
    val index: Int,
    val sourceId: String,
    val sourceUri: String,
    val file: File,
    val width: Int,
    val height: Int
)

internal fun Int.coerceInLong(min: Int, max: Int): Int = this.coerceIn(min, max)
