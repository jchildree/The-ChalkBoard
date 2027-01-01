package org.greensidegaming.chalkboard.data.mealplan

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DinnerDishTest {
    @Test
    fun skipsDessertsDrinksAndSidesButKeepsBreakfastAndUntagged() {
        listOf("Desserts", "Cookies & bars", "Breads", "Beverages", "Sauces & dressings", "Sides")
            .forEach { assertFalse(it, isDinnerDish(it)) }
        listOf("Main", "Soups & stews", "Lunches", "Breakfast", "Mediterranean", "Italian", "")
            .forEach { assertTrue(it, isDinnerDish(it)) }
    }
}
