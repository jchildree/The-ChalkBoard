package org.greensidegaming.chalkboard.data.auth

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionOwnerTest {
    @Test
    fun sameAccountKeepsLocalData() {
        assertFalse(isDifferentOwner("u1", "h1", "u1", "h1"))
    }

    @Test
    fun freshPhoneHasNothingToWipe() {
        assertFalse(isDifferentOwner(null, null, "u1", "h1"))
    }

    @Test
    fun otherUserOrHouseholdWipes() {
        assertTrue(isDifferentOwner("u1", "h1", "u2", "h1"))
        assertTrue(isDifferentOwner("u1", "h1", "u1", "h2"))
    }
}
