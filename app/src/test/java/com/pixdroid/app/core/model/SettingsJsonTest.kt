package com.pixdroid.app.core.model

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsJsonTest {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }

    @Test
    fun `settings round trip preserves every section`() {
        val original = AppSettings(
            onboardingComplete = true,
            appearance = AppearanceSettings(
                theme = ThemeMode.AMOLED.name,
                dynamicColor = false,
                accentArgb = 0xFF2E6F5E,
                density = Density.COMPACT.name,
                fontScale = 1.15f
            ),
            generation = GenerationSettings(steps = 9, format = OutputFormat.JPG.name, jpegQuality = 88),
            batch = BatchSettings(
                smartPairing = false,
                maxTasks = 5,
                maxUploads = 3,
                pairingOrientation = PairOrientation.VERTICAL.name
            ),
            network = NetworkSettings(pollIntervalMs = 2500, retryLimit = 4),
            privacy = PrivacySettings(appLock = true, biometric = true)
        )

        val raw = json.encodeToString(AppSettings.serializer(), original)
        val restored = json.decodeFromString(AppSettings.serializer(), raw)

        assertEquals(original, restored)
        assertEquals(9, restored.generation.steps)
        assertEquals(5, restored.batch.maxTasks)
        assertTrue(restored.privacy.appLock)
    }

    @Test
    fun `exported preferences never contain credential fields`() {
        val raw = json.encodeToString(AppSettings.serializer(), AppSettings.DEFAULTS)
        listOf("apiKey", "api_key", "token", "pin", "password", "secret").forEach { needle ->
            assertFalse("Export must not contain $needle", raw.contains(needle, ignoreCase = true))
        }
    }

    @Test
    fun `unknown keys are ignored for forward compatibility`() {
        val raw = """
            {
              "version": 2,
              "onboardingComplete": true,
              "futureSection": { "enabled": true },
              "generation": { "steps": 7, "unknownField": 1 }
            }
        """.trimIndent()
        val parsed = json.decodeFromString(AppSettings.serializer(), raw)
        assertTrue(parsed.onboardingComplete)
        assertEquals(7, parsed.generation.steps)
        assertEquals("default", parsed.generation.aspect)
    }

    @Test
    fun `generation config snapshots reference identity switches`() {
        val settings = AppSettings.DEFAULTS.copy(
            generation = GenerationSettings(sameFace = false, samePose = false),
            reference = ReferenceSettings(sameFace = true, samePose = true)
        )
        val reference = GenerationConfig.from(settings, CreateMode.REFERENCE)
        val single = GenerationConfig.from(settings, CreateMode.SINGLE)
        assertTrue(reference.sameFace)
        assertTrue(reference.samePose)
        assertFalse(single.sameFace)
    }
}
