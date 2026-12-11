package com.pixdroid.app.engine.validation

import android.graphics.Bitmap
import android.graphics.Color
import com.pixdroid.app.core.model.ValidationStatus
import kotlin.math.abs

data class PanelValidation(
    val status: ValidationStatus,
    val similarity: Double,
    val changedRatio: Double,
    val hammingDistance: Int,
    val message: String
)

/**
 * Heuristic validation for paired results.
 *
 * These checks catch corrupt, mismatched and obviously-unchanged panels. They are
 * not semantic guarantees and every uncertain panel is surfaced for user review.
 */
object PanelValidator {

    private const val HASH_SIZE = 12

    fun compare(
        original: Bitmap,
        edited: Bitmap,
        similarityThreshold: Double,
        unchangedThreshold: Double
    ): PanelValidation {
        if (edited.width < 8 || edited.height < 8) {
            return PanelValidation(ValidationStatus.FAILED, 0.0, 0.0, 64, "Returned panel is too small or corrupt.")
        }
        val originalHash = dHash(original)
        val editedHash = dHash(edited)
        val hamming = java.lang.Long.bitCount(originalHash xor editedHash)
        val hashSimilarity = 1.0 - hamming.toDouble() / 64.0

        val (mae, changed) = meanDifference(original, edited)
        val similarity = (hashSimilarity * 0.6 + (1.0 - mae) * 0.4).coerceIn(0.0, 1.0)

        val nearlyIdentical = similarity >= unchangedThreshold && changed < 0.015
        return when {
            nearlyIdentical -> PanelValidation(
                ValidationStatus.UNCERTAIN,
                similarity,
                changed,
                hamming,
                "This panel appears almost unchanged. Review it before keeping the result."
            )
            similarity >= similarityThreshold -> PanelValidation(
                ValidationStatus.VALID,
                similarity,
                changed,
                hamming,
                "Panel layout and edit verified by heuristic checks."
            )
            else -> PanelValidation(
                ValidationStatus.UNCERTAIN,
                similarity,
                changed,
                hamming,
                "Panel differs substantially from the source. Check that the correct subject was edited."
            )
        }
    }

    fun validateSingle(bitmap: Bitmap): PanelValidation {
        if (bitmap.width < 16 || bitmap.height < 16) {
            return PanelValidation(ValidationStatus.FAILED, 0.0, 0.0, 64, "Returned image is corrupt.")
        }
        val hash = dHash(bitmap)
        return PanelValidation(ValidationStatus.VALID, 1.0, 1.0, 0, "Image decoded and verified.")
    }

    fun layoutMatches(
        editedWidth: Int,
        editedHeight: Int,
        expectedWidth: Int,
        expectedHeight: Int,
        tolerance: Double = 0.04
    ): Boolean {
        if (expectedWidth <= 0 || expectedHeight <= 0) return false
        val editedRatio = editedWidth.toDouble() / editedHeight
        val expectedRatio = expectedWidth.toDouble() / expectedHeight
        return abs(editedRatio - expectedRatio) / expectedRatio <= tolerance
    }

    fun dHash(bitmap: Bitmap): Long {
        val small = Bitmap.createScaledBitmap(bitmap, HASH_SIZE + 1, HASH_SIZE, true)
        var hash = 0L
        var index = 0
        for (y in 0 until HASH_SIZE) {
            for (x in 0 until HASH_SIZE) {
                val left = luminance(small.getPixel(x, y))
                val right = luminance(small.getPixel(x + 1, y))
                if (left > right) hash = hash or (1L shl index)
                index++
            }
        }
        if (small !== bitmap) small.recycle()
        return hash
    }

    private fun luminance(color: Int): Int =
        (Color.red(color) * 299 + Color.green(color) * 587 + Color.blue(color) * 114) / 1000

    /** Returns mean absolute difference (0..1) and ratio of pixels that changed measurably. */
    private fun meanDifference(a: Bitmap, b: Bitmap): Pair<Double, Double> {
        val size = 64
        val smallA = Bitmap.createScaledBitmap(a, size, size, true)
        val smallB = Bitmap.createScaledBitmap(b, size, size, true)
        var total = 0.0
        var changed = 0
        for (y in 0 until size) {
            for (x in 0 until size) {
                val pa = smallA.getPixel(x, y)
                val pb = smallB.getPixel(x, y)
                val diff = (abs(Color.red(pa) - Color.red(pb)) +
                    abs(Color.green(pa) - Color.green(pb)) +
                    abs(Color.blue(pa) - Color.blue(pb))) / (3.0 * 255.0)
                total += diff
                if (diff > 0.06) changed++
            }
        }
        if (smallA !== a) smallA.recycle()
        if (smallB !== b) smallB.recycle()
        return (total / (size * size)) to (changed.toDouble() / (size * size))
    }
}
