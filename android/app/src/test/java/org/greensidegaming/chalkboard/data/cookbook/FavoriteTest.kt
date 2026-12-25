package org.greensidegaming.chalkboard.data.cookbook

import org.junit.Assert.assertEquals
import org.junit.Test

class FavoriteTest {
    private fun row(id: String, favorite: Boolean, ts: Long, pending: Boolean = false) = Favorite(id, favorite, ts, pending)

    @Test
    fun serverRowsWinUnlessThePhoneHasANewerChange() {
        val local = listOf(row("older", true, 100), row("newer", false, 300, pending = true), row("sent", true, 200, pending = true))
        val remote = listOf(
            FavoriteDto("older", false, 150),
            FavoriteDto("newer", true, 200),
            FavoriteDto("sent", true, 200),
            FavoriteDto("unknown", true, 10),
        )
        assertEquals(
            listOf(row("older", false, 150), row("sent", true, 200), row("unknown", true, 10)),
            serverWins(local, remote),
        )
    }
}
