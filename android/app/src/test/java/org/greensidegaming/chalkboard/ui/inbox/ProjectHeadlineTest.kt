package org.greensidegaming.chalkboard.ui.inbox

import org.junit.Assert.assertEquals
import org.junit.Test

class ProjectHeadlineTest {
    @Test
    fun headline() {
        assertEquals("Plan a project or trip", projectHeadline(emptyList()))
        assertEquals("Patio", projectHeadline(listOf("Patio")))
        assertEquals("Patio, Beach", projectHeadline(listOf("Patio", "Beach")))
        assertEquals("Patio, Beach +2 more", projectHeadline(listOf("Patio", "Beach", "Shed", "Deck")))
    }
}
