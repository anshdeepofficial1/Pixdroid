package com.pixdroid.app.ui.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NavigationCatalogTest {

    @Test
    fun `catalog exposes exactly forty two destinations`() {
        assertEquals(42, AllDestinations.size)
    }

    @Test
    fun `every destination is unique`() {
        assertEquals(AllDestinations.size, AllDestinations.toSet().size)
    }

    @Test
    fun `there are four bottom tabs`() {
        assertEquals(4, BottomTabs.size)
        assertEquals(
            listOf(Routes.HOME, Routes.CREATE, Routes.RESULTS, Routes.SETTINGS),
            BottomTabs.map { it.route }
        )
    }

    @Test
    fun `parameterised routes build valid paths`() {
        assertEquals("results/viewer/abc", Routes.viewer("abc"))
        assertEquals("results/compare/abc", Routes.compare("abc"))
        assertEquals("results/collections/abc", Routes.collection("abc"))
        assertEquals("processing/batch/abc", Routes.batchDetail("abc"))
        assertEquals("create/presets/editor?presetId=", Routes.presetEditor())
        assertTrue(Routes.PRESET_EDITOR.contains("{presetId}"))
    }
}
