package org.greensidegaming.chalkboard.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TossTest {
    private fun pieces(height: Float) = toss(1000f, height, 100f, 3, 0.5f, 2f)

    @Test
    fun staysPutWhenThePageGrowsTaller() {
        val short = pieces(1000f)
        assertEquals(short, pieces(2000f).take(short.size))
    }

    @Test
    fun variesSizeAndTiltWithinLimits() {
        val pieces = pieces(2000f)
        assertTrue(pieces.all { it.scale in 0.5f..2f && it.turn in -35f..35f && it.kind in 0..2 })
        assertTrue(pieces.any { it.scale < 0.7f } && pieces.any { it.scale > 1.5f })
    }
}
