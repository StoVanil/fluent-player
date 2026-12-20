package io.github.zennmn.fluentplayer.core.ncm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QrCodeMatrixTest {
    @Test
    fun encode_neteaseLoginUrlProducesValidFinderPatterns() {
        val url = "https://music.163.com/login?codekey=12345678-1234-1234-1234-123456789abc"
        val matrix = QrCodeMatrix.encode(url)
        assertTrue(matrix.size >= 33)
        assertEquals(matrix.size * matrix.size, matrix.modules.size)
        // Top-left finder corners should be dark, ring inside white, center dark
        assertTrue(matrix.get(0, 0))
        assertTrue(matrix.get(6, 0))
        assertTrue(matrix.get(0, 6))
        assertFalse(matrix.get(1, 1))
        assertTrue(matrix.get(3, 3))
        // Top-right and bottom-left finder centers
        assertTrue(matrix.get(matrix.size - 4, 3))
        assertTrue(matrix.get(3, matrix.size - 4))
    }
}
