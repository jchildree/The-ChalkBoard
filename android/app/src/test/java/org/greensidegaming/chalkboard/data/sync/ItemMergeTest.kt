package org.greensidegaming.chalkboard.data.sync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ItemMergeTest {

    private fun item(
        id: String = "a",
        name: String = "milk",
        nameTs: Long = 100,
        checked: Boolean = false,
        checkedTs: Long = 100,
        quantity: Int = 1,
        quantityTs: Long = 100,
        deleted: Boolean = false,
        deletedTs: Long = 100,
        rowVersion: Long = 0,
    ) = ItemState(id, name, nameTs, checked, checkedTs, quantity, quantityTs, deleted, deletedTs, rowVersion)

    @Test
    fun nullLocalAdoptsServer() {
        val server = item(name = "eggs")
        assertEquals(server, ItemMerge.merge(null, server))
    }

    @Test
    fun perFieldLwwNewerServerWins() {
        val local = item(name = "milk", nameTs = 100)
        val server = item(name = "oat milk", nameTs = 200)
        val merged = ItemMerge.merge(local, server)
        assertEquals("oat milk", merged.name)
        assertEquals(200, merged.nameTs)
    }

    @Test
    fun perFieldLwwNewerLocalKept() {
        val local = item(name = "milk", nameTs = 300)
        val server = item(name = "oat milk", nameTs = 200)
        val merged = ItemMerge.merge(local, server)
        assertEquals("milk", merged.name)
        assertEquals(300, merged.nameTs)
    }

    @Test
    fun fieldsMergeIndependently() {
        val local = item(name = "milk", nameTs = 300, quantity = 1, quantityTs = 100)
        val server = item(name = "oat milk", nameTs = 200, quantity = 5, quantityTs = 400)
        val merged = ItemMerge.merge(local, server)
        assertEquals("milk", merged.name)
        assertEquals(5, merged.quantity)
        assertEquals(400, merged.quantityTs)
    }

    @Test
    fun checkedTieTrueWins() {
        val local = item(checked = true, checkedTs = 500)
        val server = item(checked = false, checkedTs = 500)
        assertTrue(ItemMerge.merge(local, server).checked)
        assertTrue(ItemMerge.merge(server, local).checked)
    }

    @Test
    fun checkedNewerServerFalseWins() {
        val local = item(checked = true, checkedTs = 100)
        val server = item(checked = false, checkedTs = 200)
        assertFalse(ItemMerge.merge(local, server).checked)
    }

    @Test
    fun localUnsyncedEditNotClobberedByOlderServer() {
        val local = item(name = "whole milk", nameTs = 900)
        val server = item(name = "milk", nameTs = 100, rowVersion = 7)
        val merged = ItemMerge.merge(local, server)
        assertEquals("whole milk", merged.name)
        assertEquals(900, merged.nameTs)
        assertEquals(7, merged.rowVersion)
    }

    @Test
    fun tombstoneFromServerApplied() {
        val local = item(deleted = false, deletedTs = 100)
        val server = item(deleted = true, deletedTs = 200)
        assertTrue(ItemMerge.merge(local, server).deleted)
    }

    @Test
    fun serverHasCaughtUpWhenTimestampsAtOrBehind() {
        val merged = item(nameTs = 100, checkedTs = 100, quantityTs = 100, deletedTs = 100)
        val server = item(nameTs = 100, checkedTs = 100, quantityTs = 100, deletedTs = 100)
        assertTrue(ItemMerge.serverHasCaughtUp(merged, server))
    }

    @Test
    fun serverNotCaughtUpWhenLocalEditAhead() {
        val merged = item(nameTs = 500)
        val server = item(nameTs = 100)
        assertFalse(ItemMerge.serverHasCaughtUp(merged, server))
    }
}
