package org.greensidegaming.chalkboard.ui.cookbook

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecipeImagesTest {
    @Test
    fun classifiesImageUrls() {
        assertTrue(isWebImage("https://nicholaswilde.io/recipes/assets/images/a.webp"))
        assertFalse(isWebImage("http://insecure.example/a.jpg"))
        assertTrue(isDataImage("data:image/jpeg;base64,AAAA"))
        assertFalse(isDataImage("https://x/a.jpg"))
    }

    @Test
    fun readsSourceLinkFromCooklangHeader() {
        val cook = ">> source: https://cooktoria.com/baked-black-bean-taquitos/\n>> serves: 6\n\nBake."
        assertEquals("https://cooktoria.com/baked-black-bean-taquitos/", recipeSourceUrl(cook))
        assertNull(recipeSourceUrl(">> serves: 2\n\nBake."))
    }
}
