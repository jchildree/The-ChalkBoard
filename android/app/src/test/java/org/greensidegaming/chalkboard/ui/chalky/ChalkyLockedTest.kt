package org.greensidegaming.chalkboard.ui.chalky

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChalkyLockedTest {
    @Test
    fun notPlusLocksChat() {
        assertTrue(chalkyLocked(403))
    }

    @Test
    fun missingRouteFallsBackToGemini() {
        assertTrue(chalkyLocked(404))
    }

    @Test
    fun otherResponsesKeepChatOpen() {
        for (code in listOf(200, 400, 401, 429, 500, 502, 503)) {
            assertFalse("code $code", chalkyLocked(code))
        }
    }
}
