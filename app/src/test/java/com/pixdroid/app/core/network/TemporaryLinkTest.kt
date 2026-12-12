package com.pixdroid.app.core.network

import org.junit.Assert.*
import org.junit.Test

class TemporaryLinkTest {
    @Test fun directImageOnly() {
        val url = "https://tmpfiles.org/dl/123.token/id/image.png"
        assertEquals(url, extractTmpFilesLink("""<img src="$url">"""))
        assertNull(extractTmpFilesLink("""<a href="https://other.org/dl/image.png">download</a>"""))
        assertNull(extractTmpFilesLink("""<a href="https://tmpfiles.org/landing">download</a>"""))
    }
}
