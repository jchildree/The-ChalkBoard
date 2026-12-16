package org.greensidegaming.chalkboard.data

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

// Checks the chain is complete, not that each step's SQL is right: that needs a device.
class MigrationChainTest {
    @Test
    fun everyVersionSinceTheFirstMigrationHasAStep() {
        val steps = ChalkboardDatabase.MIGRATIONS.map { it.startVersion to it.endVersion }.sortedBy { it.first }
        assertEquals((17 until DB_VERSION).map { it to it + 1 }, steps)
    }

    @Test
    fun currentSchemaIsCommitted() {
        val schema = File("schemas/${ChalkboardDatabase::class.java.name}/$DB_VERSION.json")
        assertTrue("build and commit ${schema.path}", schema.isFile)
    }
}
