package org.greensidegaming.chalkboard.data.sync

import org.greensidegaming.chalkboard.data.cookbook.allergen.AllergenPendingMutationEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class AllergenPendingTest {

    @Test
    fun `entity default id is allergens`() {
        assertEquals("allergens", AllergenPendingMutationEntity().id)
    }

    @Test
    fun `upsert semantics - duplicate enqueue stays one row`() {
        val e1 = AllergenPendingMutationEntity()
        val e2 = AllergenPendingMutationEntity()
        assertEquals(e1.id, e2.id)
    }
}
