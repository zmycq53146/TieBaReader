package com.tiebareader.app.core.design

import org.junit.Assert.assertEquals
import org.junit.Test

class FormatTest {
    @Test
    fun formatBytesKeepsSmallValues() {
        assertEquals("0 B", formatBytes(0))
        assertEquals("512 B", formatBytes(512))
    }

    @Test
    fun formatBytesUsesLargestUnit() {
        assertEquals("1 KB", formatBytes(1024))
        assertEquals("1.5 KB", formatBytes(1536))
        assertEquals("1 MB", formatBytes(1024L * 1024))
        assertEquals("42.1 MB", formatBytes((42.1 * 1024 * 1024).toLong()))
        assertEquals("1 GB", formatBytes(1024L * 1024 * 1024))
    }
}
