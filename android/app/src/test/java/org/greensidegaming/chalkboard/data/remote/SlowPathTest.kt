package org.greensidegaming.chalkboard.data.remote

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SlowPathTest {
    @Test
    fun aiAndExportCallsWaitLonger() {
        assertTrue(isSlowPath("/v1/inbox/ocr"))
        assertTrue(isSlowPath("/v1/chalky/chat"))
        // A server behind a path prefix.
        assertTrue(isSlowPath("/api/v1/recipes/import"))
    }

    @Test
    fun ordinaryCallsKeepTheShortTimeout() {
        assertFalse(isSlowPath("/v1/sync"))
        assertFalse(isSlowPath("/v1/recipes/sync"))
    }
}
