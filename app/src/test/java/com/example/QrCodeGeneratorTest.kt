package com.example

import com.example.data.share.QrCodeGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QrCodeGeneratorTest {

    @Test
    fun encodeShortUrlProducesValidVersion1Or2MatrixWithFinders() {
        val matrix = QrCodeGenerator.encodeMatrix("https://is.gd/onetrack")
        assertNotNull(matrix)
        val m = matrix!!
        assertEquals(m.size, m[0].size)
        // Version 2 is 25x25 for 22-byte payload
        assertEquals(25, m.size)

        // Verify top-left, top-right, bottom-left finder centers & borders
        assertTrue(m[0][0])
        assertTrue(m[3][3])
        assertFalse(m[1][1])
        assertTrue(m[0][m.size - 1])
        assertTrue(m[3][m.size - 4])
        assertTrue(m[m.size - 1][0])
        assertTrue(m[m.size - 4][3])

        // Verify dark module at (size - 8, 8)
        assertTrue(m[m.size - 8][8])
    }

    @Test
    fun encodeGitHubPagesUrlProducesValidLargerMatrix() {
        val url = "https://augustepg.github.io/OneTrack/?store=repuestos-caracas-ab12cd"
        val matrix = QrCodeGenerator.encodeMatrix(url)
        assertNotNull(matrix)
        val m = matrix!!
        assertEquals(m.size, m[0].size)
        // Must be a valid QR size (17 + 4 * v)
        assertTrue((m.size - 17) % 4 == 0)
        assertTrue(m.size in 21..57)
        // Timing pattern alternates
        assertTrue(m[6][8])
        assertFalse(m[6][9])
        assertTrue(m[6][10])
    }

    @Test
    fun encodeBlankOrOversizedReturnsNull() {
        assertNull(QrCodeGenerator.encodeMatrix("   "))
        assertNull(QrCodeGenerator.encodeMatrix("a".repeat(300)))
    }
}
