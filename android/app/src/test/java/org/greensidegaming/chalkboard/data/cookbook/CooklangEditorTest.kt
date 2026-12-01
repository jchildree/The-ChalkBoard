package org.greensidegaming.chalkboard.data.cookbook

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import org.greensidegaming.chalkboard.ui.cookbook.CooklangVisualTransformation
import org.greensidegaming.chalkboard.ui.theme.ChalkPurple
import org.greensidegaming.chalkboard.ui.theme.ChalkWarn
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CooklangEditorTest {

    private val transform = CooklangVisualTransformation()

    private fun spansAt(text: String, index: Int): List<Color> {
        val result = transform.filter(AnnotatedString(text))
        return result.text.spanStyles
            .filter { it.start <= index && it.end > index }
            .map { it.item.color }
    }

    @Test
    fun ingredientSpanApplied() {
        val text = "@pasta{80%g} boil it"
        val colors = spansAt(text, 2)
        assertTrue(colors.contains(ChalkPurple))
    }

    @Test
    fun cookwareSpanApplied() {
        val text = "use #frying pan{} on heat"
        val colors = spansAt(text, 5)
        assertTrue(colors.contains(ChalkWarn))
    }

    @Test
    fun plainTextHasNoSpans() {
        val text = "boil water for ten minutes"
        val result = transform.filter(AnnotatedString(text))
        assertTrue(result.text.spanStyles.isEmpty())
    }
}
