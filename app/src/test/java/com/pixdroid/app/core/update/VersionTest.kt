package com.pixdroid.app.core.update

import org.junit.Assert.*
import org.junit.Test

class VersionTest {
    @Test fun versionComparison() {
        assertTrue(isNewer("1.0.10", "1.0.5"))
        assertFalse(isNewer("1.0.5", "1.0.5"))
        assertFalse(isNewer("1.0.4", "1.0.5"))
        assertFalse(isNewer("unknown", "1.0.5"))
    }
}
