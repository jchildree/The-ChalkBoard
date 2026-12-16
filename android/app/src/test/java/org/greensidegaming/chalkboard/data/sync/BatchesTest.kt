package org.greensidegaming.chalkboard.data.sync

import org.junit.Assert.assertEquals
import org.junit.Test

class BatchesTest {
    @Test
    fun splitsByCountAndBytesKeepingOrder() {
        val byCount = batches((1..1201).toList()) { 10 }
        assertEquals(listOf(500, 500, 201), byCount.map { it.size })
        assertEquals((1..1201).toList(), byCount.flatten())

        assertEquals(listOf(2, 2, 1), batches((1..5).toList()) { 400_000 }.map { it.size })
        // Too big to share a request, but still sent.
        assertEquals(listOf(1, 1), batches(listOf(1, 2)) { 2_000_000 }.map { it.size })
        assertEquals(listOf(emptyList<Int>()), batches(emptyList<Int>()) { 10 })
    }
}
