package org.greensidegaming.chalkboard.ui.projects

import org.greensidegaming.chalkboard.data.projects.ProjectSupplyItem
import org.greensidegaming.chalkboard.data.sync.projectSupplySpentCents
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProjectMoneyTest {
    @Test
    fun parseCentsHandlesDollarsAndBlank() {
        assertEquals(1250, parseCents("12.5"))
        assertEquals(1205, parseCents("12.05"))
        assertEquals(1200, parseCents("12"))
        assertEquals(50, parseCents(".5"))
        assertNull(parseCents(""))
        assertNull(parseCents("."))
    }

    @Test
    fun moneyInputKeepsOneDotAndTwoDecimals() {
        assertEquals("12.34", moneyInput("$12.345"))
        assertEquals("1.23", moneyInput("1.2.3"))
        assertEquals("1000", moneyInput("1,000"))
    }

    @Test
    fun budgetSummaryHidesWhenUnset() {
        assertEquals("", budgetSummary("budget", 0, 0))
        assertEquals(" - spent $4.00", budgetSummary("budget", 400, 0))
        assertEquals(" - trip budget $4.00 of $10.00", budgetSummary("trip budget", 400, 1000))
    }

    @Test
    fun spentIsPriceTimesQuantityForLiveItems() {
        fun item(price: Int?, qty: Int, deleted: Boolean = false) =
            ProjectSupplyItem("id", "p", "x", qty, priceCents = price, updatedTs = 0, deleted = deleted, rowVersion = 0)
        assertEquals(700, projectSupplySpentCents(listOf(item(200, 3), item(100, 1), item(null, 5), item(999, 1, deleted = true))))
    }
}
