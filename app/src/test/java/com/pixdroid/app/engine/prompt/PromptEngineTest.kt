package com.pixdroid.app.engine.prompt

import com.pixdroid.app.core.model.AdvancedSettings
import com.pixdroid.app.core.model.CreateMode
import com.pixdroid.app.core.model.GenerationConfig
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PromptEngineTest {

    @Test
    fun `single prompt keeps the user text and adds preservation guidance`() {
        val prompt = PromptEngine.singlePrompt(
            "Warm film grade",
            GenerationConfig(sameFace = true, samePose = true, preserveAspect = true),
            CreateMode.SINGLE
        )
        assertTrue(prompt.startsWith("Warm film grade"))
        assertTrue(prompt.contains("facial identity"))
        assertTrue(prompt.contains("pose"))
        assertTrue(prompt.contains("aspect ratio"))
    }

    @Test
    fun `reference prompt explains the second image`() {
        val prompt = PromptEngine.singlePrompt(
            "Match this colour palette",
            GenerationConfig(),
            CreateMode.REFERENCE
        )
        assertTrue(prompt.contains("second image"))
        assertTrue(prompt.contains("reference"))
    }

    @Test
    fun `horizontal pair prompt fills placeholders and names both panels`() {
        val prompt = PromptEngine.pairPrompt(
            "Golden hour",
            "HORIZONTAL",
            GenerationConfig(sameFace = true, samePose = true, preserveComposition = true),
            AdvancedSettings()
        )
        assertTrue(prompt.contains("Golden hour"))
        assertTrue(prompt.contains("LEFT"))
        assertTrue(prompt.contains("RIGHT"))
        assertFalse(prompt.contains("{prompt}"))
        assertFalse(prompt.contains("{faces}"))
        assertTrue(prompt.contains("facial identity"))
        assertTrue(prompt.contains("pose"))
        assertTrue(prompt.contains("composition"))
    }

    @Test
    fun `vertical pair prompt names top and bottom`() {
        val prompt = PromptEngine.pairPrompt(
            "Night neon", "VERTICAL", GenerationConfig(), AdvancedSettings()
        )
        assertTrue(prompt.contains("TOP"))
        assertTrue(prompt.contains("BOTTOM"))
        assertFalse(prompt.contains("{prompt}"))
    }

    @Test
    fun `custom template without panel words is still explicit`() {
        val prompt = PromptEngine.pairPrompt(
            "x", "HORIZONTAL",
            GenerationConfig(),
            AdvancedSettings(horizontalTemplate = "Edit both photos: {prompt}")
        )
        assertTrue(prompt.contains("LEFT and RIGHT"))
    }

    @Test
    fun `enhancement prompt is preservation first`() {
        val prompt = PromptEngine.enhancementPrompt("Sharp portrait")
        assertTrue(prompt.startsWith("Sharp portrait"))
        assertTrue(prompt.contains("Do not change the subject"))
    }
}
