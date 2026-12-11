package com.pixdroid.app.engine.pairing

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Pure pairing planner. Kept free of Android types so the compatibility rules,
 * canvas geometry and odd-image handling can be unit tested on the JVM.
 */
object PairPlanner {

    fun plan(
        sources: List<PairSource>,
        enabled: Boolean,
        orientationPreference: String,
        compatibility: String,
        paddingArgb: Long,
        maxCanvasPixels: Long = 24_000_000L
    ): List<PairPlan> {
        if (!enabled) return sources.map { single(it, orientationPreference, paddingArgb, maxCanvasPixels) }

        val tolerance = if (compatibility == "STRICT") 0.03 else 0.14
        val remaining = sources.toMutableList()
        val plans = mutableListOf<PairPlan>()

        while (remaining.isNotEmpty()) {
            val a = remaining.removeAt(0)
            val partner = remaining
                .withIndex()
                .filter { (_, b) -> sameOrientation(a, b) && closeAspect(a, b, tolerance) }
                .minByOrNull { (_, b) -> aspectDistance(a, b) }

            if (partner == null) {
                plans += single(a, orientationPreference, paddingArgb, maxCanvasPixels)
            } else {
                val b = remaining.removeAt(partner.index)
                plans += pair(a, b, orientationPreference, paddingArgb, maxCanvasPixels)
            }
        }
        return plans
    }

    fun sameOrientation(a: PairSource, b: PairSource): Boolean {
        val aPortrait = a.height >= a.width
        val bPortrait = b.height >= b.width
        return aPortrait == bPortrait
    }

    fun closeAspect(a: PairSource, b: PairSource, tolerance: Double): Boolean {
        val arA = aspect(a)
        val arB = aspect(b)
        return abs(arA - arB) / max(arA, arB) <= tolerance
    }

    fun aspect(source: PairSource): Double =
        source.width.toDouble().coerceAtLeast(1.0) / source.height.coerceAtLeast(1).toDouble()

    fun aspectDistance(a: PairSource, b: PairSource): Double = abs(aspect(a) - aspect(b))

    fun chooseOrientation(a: PairSource, preference: String): String {
        if (preference == "HORIZONTAL" || preference == "VERTICAL") return preference
        return if (a.height >= a.width) "HORIZONTAL" else "VERTICAL"
    }

    fun single(
        source: PairSource,
        preference: String,
        paddingArgb: Long,
        maxCanvasPixels: Long = 24_000_000L
    ): PairPlan {
        val scale = fitScale(source.width.toLong() * source.height, maxCanvasPixels)
        val w = max(1, (source.width * scale).roundToInt())
        val h = max(1, (source.height * scale).roundToInt())
        return PairPlan(
            sourceA = source,
            sourceB = null,
            orientation = "NONE",
            panelWidth = w,
            panelHeight = h,
            canvasWidth = w,
            canvasHeight = h,
            scale = scale,
            paddingArgb = paddingArgb
        )
    }

    fun pair(
        a: PairSource,
        b: PairSource,
        preference: String,
        paddingArgb: Long,
        maxCanvasPixels: Long
    ): PairPlan {
        val orientation = chooseOrientation(a, preference)
        val panelW = max(a.width, b.width)
        val panelH = max(a.height, b.height)
        val rawPixels = if (orientation == "HORIZONTAL") {
            panelW.toLong() * 2 * panelH
        } else {
            panelW.toLong() * panelH * 2
        }
        val scale = fitScale(rawPixels, maxCanvasPixels)
        val scaledPanelW = max(1, (panelW * scale).roundToInt())
        val scaledPanelH = max(1, (panelH * scale).roundToInt())
        val canvasW = if (orientation == "HORIZONTAL") scaledPanelW * 2 else scaledPanelW
        val canvasH = if (orientation == "HORIZONTAL") scaledPanelH else scaledPanelH * 2
        return PairPlan(
            sourceA = a,
            sourceB = b,
            orientation = orientation,
            panelWidth = scaledPanelW,
            panelHeight = scaledPanelH,
            canvasWidth = canvasW,
            canvasHeight = canvasH,
            scale = scale,
            paddingArgb = paddingArgb
        )
    }

    fun fitScale(rawPixels: Long, maxPixels: Long): Float {
        if (rawPixels <= maxPixels) return 1f
        return sqrt(maxPixels.toDouble() / rawPixels.toDouble()).toFloat().coerceIn(0.05f, 1f)
    }
}
