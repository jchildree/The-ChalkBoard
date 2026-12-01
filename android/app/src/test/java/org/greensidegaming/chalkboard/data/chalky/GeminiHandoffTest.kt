package org.greensidegaming.chalkboard.data.chalky

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GeminiHandoffTest {
    @Test
    fun promptCarriesSnapshotThenQuestion() {
        val p = buildGeminiPrompt("  Pantry: rice x2  ", "  What can I cook?  ")
        assertTrue(p.contains("Pantry: rice x2"))
        assertTrue(p.endsWith("Question: What can I cook?"))
        assertTrue(p.indexOf("Pantry") < p.indexOf("Question:"))
    }

    @Test
    fun geminiPackageIsTheConsumerApp() {
        assertEquals("com.google.android.apps.bard", GEMINI_PACKAGE)
    }
}
