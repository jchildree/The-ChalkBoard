package org.greensidegaming.chalkboard.data.cookbook

import org.junit.Assert.assertEquals
import org.junit.Test

class StepTextTest {
    private val step = listOf(
        ParsedStepPartDto("text", "Add "),
        ParsedStepPartDto("ingredient", "flour", 2.0, "cups"),
        ParsedStepPartDto("text", ", "),
        ParsedStepPartDto("ingredient", "salt", 1.0),
        ParsedStepPartDto("text", " and stir "),
        ParsedStepPartDto("timer", "", 5.0, "minutes"),
        ParsedStepPartDto("text", "."),
    )

    @Test
    fun `amounts show in the step`() {
        assertEquals("Add 2 cups flour, salt and stir 5 minutes.", renderStep(step, 1.0))
    }

    @Test
    fun `amounts scale with servings but timers do not`() {
        assertEquals("Add 3 cups flour, salt and stir 5 minutes.", renderStep(step, 1.5))
    }
}
