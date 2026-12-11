package com.pixdroid.app.engine.pairing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PairingPlanTest {

    private fun source(id: String, width: Int, height: Int) =
        PairSource(id = id, uri = "content://$id", width = width, height = height)

    @Test
    fun `compatible landscape images are paired into one task`() {
        val plans = PairPlanner.plan(
            sources = listOf(source("a", 4000, 3000), source("b", 4032, 3024)),
            enabled = true,
            orientationPreference = "AUTO",
            compatibility = "RELATIVE",
            paddingArgb = 0xFFFFFFFF
        )
        assertEquals(1, plans.size)
        assertNotNull(plans[0].sourceB)
        assertEquals("VERTICAL", plans[0].orientation)
        assertEquals(plans[0].panelHeight * 2, plans[0].canvasHeight)
    }

    @Test
    fun `odd image is kept as an individual task`() {
        val plans = PairPlanner.plan(
            sources = listOf(source("a", 4000, 3000), source("b", 4032, 3024), source("odd", 3000, 4000)),
            enabled = true,
            orientationPreference = "AUTO",
            compatibility = "RELATIVE",
            paddingArgb = 0xFFFFFFFF
        )
        assertEquals(2, plans.size)
        val single = plans.first { it.sourceB == null }
        assertEquals("odd", single.sourceA.id)
        assertEquals(1, plans.count { it.sourceB == null })
        assertEquals(3, plans.flatMap { listOfNotNull(it.sourceA.id, it.sourceB?.id) }.size)
    }

    @Test
    fun `every source is represented exactly once`() {
        val sources = (0 until 25).map { source("s$it", 2000 + it * 3, 1500) }
        val plans = PairPlanner.plan(
            sources, enabled = true, orientationPreference = "AUTO",
            compatibility = "RELATIVE", paddingArgb = 0L
        )
        val ids = plans.flatMap { listOfNotNull(it.sourceA.id, it.sourceB?.id) }
        assertEquals(sources.map { it.id }.toSet(), ids.toSet())
        assertEquals(sources.size, ids.size)
    }

    @Test
    fun `strict compatibility refuses a large aspect difference`() {
        val a = source("a", 4000, 3000)   // 1.333
        val b = source("b", 4000, 2700)   // 1.481
        val relative = PairPlanner.plan(
            listOf(a, b), enabled = true, orientationPreference = "AUTO",
            compatibility = "RELATIVE", paddingArgb = 0L
        )
        val strict = PairPlanner.plan(
            listOf(a, b), enabled = true, orientationPreference = "AUTO",
            compatibility = "STRICT", paddingArgb = 0L
        )
        assertEquals(1, relative.size)
        assertEquals(2, strict.size)
        assertTrue(strict.all { it.sourceB == null })
    }

    @Test
    fun `portrait images stack vertically by default`() {
        val plans = PairPlanner.plan(
            listOf(source("a", 3000, 4000), source("b", 3024, 4032)),
            enabled = true, orientationPreference = "AUTO",
            compatibility = "RELATIVE", paddingArgb = 0L
        )
        assertEquals("HORIZONTAL", plans.single().orientation)
        assertEquals(plans.single().panelWidth * 2, plans.single().canvasWidth)
    }

    @Test
    fun `orientation preference is respected for all pairs`() {
        val plans = PairPlanner.plan(
            listOf(source("a", 4000, 3000), source("b", 4032, 3024)),
            enabled = true, orientationPreference = "VERTICAL",
            compatibility = "RELATIVE", paddingArgb = 0L
        )
        assertEquals("VERTICAL", plans.single().orientation)
    }

    @Test
    fun `pairing disabled yields one plan per source`() {
        val sources = listOf(source("a", 4000, 3000), source("b", 4032, 3024))
        val plans = PairPlanner.plan(
            sources, enabled = false, orientationPreference = "AUTO",
            compatibility = "RELATIVE", paddingArgb = 0L
        )
        assertEquals(2, plans.size)
        assertTrue(plans.all { it.sourceB == null })
    }

    @Test
    fun `canvas is downscaled when it exceeds the pixel budget`() {
        val plans = PairPlanner.plan(
            listOf(source("a", 8000, 6000), source("b", 8000, 6000)),
            enabled = true, orientationPreference = "AUTO",
            compatibility = "RELATIVE", paddingArgb = 0L,
            maxCanvasPixels = 24_000_000L
        )
        val plan = plans.single()
        assertTrue(plan.scale < 1f)
        assertTrue(plan.canvasWidth.toLong() * plan.canvasHeight <= 24_000_000L)
        assertNotNull(plan.sourceB)
    }
}

