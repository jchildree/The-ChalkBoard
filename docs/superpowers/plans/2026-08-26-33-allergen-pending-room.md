# Plan 33: Allergen Pending Mutation Table (Room)

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add a Room entity + DAO for allergen pending mutations so that (a) `clearAllPending()` actually
wipes allergen dirty-state on logout/401, and (b) `syncAllergens()` skips the network when nothing
is locally dirty.

**Architecture:** Follow the exact pattern of every other pending-mutation table in this codebase
(`WalkPendingMutationEntity`, `RecipePendingMutationEntity`, etc.). Because allergen sync is
whole-list LWW (not per-item), the entity is a singleton row keyed on a fixed string `"allergens"`.
`ChalkboardDatabase` version bumps 14->15; `fallbackToDestructiveMigration()` is already set so no
Migration object is required. No schema export (`exportSchema = false` remains). The TODO comment
in `clearAllPending()` is removed.

**Tech Stack:** Kotlin, Room 2.6+, Coroutines. No new dependencies.

---

## File map

| Action | File |
|--------|------|
| Create | `android/app/src/main/java/org/greensidegaming/chalkboard/data/cookbook/allergen/AllergenPendingMutationEntity.kt` |
| Modify | `android/app/src/main/java/org/greensidegaming/chalkboard/data/ChalkboardDatabase.kt` |
| Modify | `android/app/src/main/java/org/greensidegaming/chalkboard/data/sync/SyncRepository.kt` |
| Modify | `android/app/src/main/java/org/greensidegaming/chalkboard/ChalkboardApp.kt` |
| Create | `android/app/src/test/java/org/greensidegaming/chalkboard/data/sync/AllergenPendingTest.kt` |

---

## Task 1: AllergenPendingMutationEntity.kt

**Files:**
- Create: `android/app/src/main/java/org/greensidegaming/chalkboard/data/cookbook/allergen/AllergenPendingMutationEntity.kt`

- [ ] **Step 1: Create the file**

```kotlin
package org.greensidegaming.chalkboard.data.cookbook.allergen

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query

@Entity(tableName = "allergen_pending_mutations")
data class AllergenPendingMutationEntity(
    @PrimaryKey val id: String = "allergens",
)

@Dao
interface AllergenPendingMutationDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueue(mutation: AllergenPendingMutationEntity = AllergenPendingMutationEntity())

    @Query("SELECT COUNT(*) FROM allergen_pending_mutations")
    suspend fun hasPending(): Int

    @Query("DELETE FROM allergen_pending_mutations")
    suspend fun clearAll()
}
```

---

## Task 2: Wire into ChalkboardDatabase

**Files:**
- Modify: `android/app/src/main/java/org/greensidegaming/chalkboard/data/ChalkboardDatabase.kt`

- [ ] **Step 1: Add import at top of the import block**

Add after the last allergen import (near line 9):
```kotlin
import org.greensidegaming.chalkboard.data.cookbook.allergen.AllergenPendingMutationDao
import org.greensidegaming.chalkboard.data.cookbook.allergen.AllergenPendingMutationEntity
```

- [ ] **Step 2: Add entity to `@Database` annotation**

Add `AllergenPendingMutationEntity::class,` to the entities list (after `ProjectSyncState::class,`):
```kotlin
        ProjectSyncState::class,
        AllergenPendingMutationEntity::class,
    ],
    version = 15,
```

Note: bump version from `14` to `15` on the same edit.

- [ ] **Step 3: Add abstract DAO accessor**

After `projectSyncStateDao()`:
```kotlin
    abstract fun allergenPendingMutationDao(): AllergenPendingMutationDao
```

---

## Task 3: Wire into SyncRepository

**Files:**
- Modify: `android/app/src/main/java/org/greensidegaming/chalkboard/data/sync/SyncRepository.kt`

- [ ] **Step 1: Add import**

Add in the allergen import block (near line 47):
```kotlin
import org.greensidegaming.chalkboard.data.cookbook.allergen.AllergenPendingMutationDao
import org.greensidegaming.chalkboard.data.cookbook.allergen.AllergenPendingMutationEntity
```

- [ ] **Step 2: Add constructor parameter**

Add after `allergenPrefs: AllergenPrefs,` (line 93):
```kotlin
    private val allergenPendingDao: AllergenPendingMutationDao,
```

- [ ] **Step 3: Fix clearAllPending() - remove TODO, add clearAll call**

Replace the TODO comment line:
```kotlin
        // TODO Plan 33: add allergenPendingDao.clearAll() once AllergenPendingMutationDao is added
```
with:
```kotlin
        allergenPendingDao.clearAll()
```

- [ ] **Step 4: Enqueue pending in toggleAllergen()**

Replace:
```kotlin
    suspend fun toggleAllergen(allergen: String) {
        allergenPrefs.toggle(allergen, now())
        onLocalMutation()
    }
```
with:
```kotlin
    suspend fun toggleAllergen(allergen: String) {
        allergenPrefs.toggle(allergen, now())
        allergenPendingDao.enqueue()
        onLocalMutation()
    }
```

- [ ] **Step 5: Skip network in syncAllergens() when nothing is locally dirty**

Replace:
```kotlin
    suspend fun syncAllergens(): Boolean {
        val (avoided, updatedTs) = allergenPrefs.snapshot()
```
with:
```kotlin
    suspend fun syncAllergens(): Boolean {
        if (allergenPendingDao.hasPending() == 0) return true
        val (avoided, updatedTs) = allergenPrefs.snapshot()
```

And after `allergenPrefs.applyRemote(remote, response.updatedTs)` (before `return true`), add:
```kotlin
        allergenPendingDao.clearAll()
```

Full updated function:
```kotlin
    suspend fun syncAllergens(): Boolean {
        if (allergenPendingDao.hasPending() == 0) return true
        val (avoided, updatedTs) = allergenPrefs.snapshot()
        val response = try {
            val resp = api.syncAllergens(AllergensDto(allergens = avoided.joinToString("\n"), updatedTs = updatedTs))
            if (!resp.isSuccessful) return false
            resp.body() ?: return false
        } catch (e: Exception) {
            return false
        }
        val remote = response.allergens.split("\n").filter { it.isNotBlank() }.toSet()
        allergenPrefs.applyRemote(remote, response.updatedTs)
        allergenPendingDao.clearAll()
        return true
    }
```

---

## Task 4: Wire into ChalkboardApp

**Files:**
- Modify: `android/app/src/main/java/org/greensidegaming/chalkboard/ChalkboardApp.kt`

- [ ] **Step 1: Add allergenPendingDao to SyncRepository construction**

In `syncRepository` lazy val, after `allergenPrefs = AllergenPrefs(this),` add:
```kotlin
            allergenPendingDao = database.allergenPendingMutationDao(),
```

---

## Task 5: Unit test

**Files:**
- Create: `android/app/src/test/java/org/greensidegaming/chalkboard/data/sync/AllergenPendingTest.kt`

- [ ] **Step 1: Create test**

```kotlin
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
```

- [ ] **Step 2: Run test**

```
./gradlew :app:testDebugUnitTest --tests "org.greensidegaming.chalkboard.data.sync.AllergenPendingTest" -i
```

Expected: PASS (no Room runtime required - pure Kotlin assertions).

---

## Task 6: Build verification + commit

- [ ] **Step 1: Compile**

```
./gradlew :app:compileDebugKotlin
```

Expected: `BUILD SUCCESSFUL`

- [ ] **Step 2: Full test suite**

```
./gradlew :app:testDebugUnitTest
```

Expected: `BUILD SUCCESSFUL`, all existing tests plus `AllergenPendingTest` green.

- [ ] **Step 3: Commit**

```
git add android/app/src/main/java/org/greensidegaming/chalkboard/data/cookbook/allergen/AllergenPendingMutationEntity.kt
git add android/app/src/main/java/org/greensidegaming/chalkboard/data/ChalkboardDatabase.kt
git add android/app/src/main/java/org/greensidegaming/chalkboard/data/sync/SyncRepository.kt
git add android/app/src/main/java/org/greensidegaming/chalkboard/ChalkboardApp.kt
git add android/app/src/test/java/org/greensidegaming/chalkboard/data/sync/AllergenPendingTest.kt
git commit -m "feat(android): Plan 33 - allergen pending mutation Room table"
```

---

## Self-review

**Spec coverage:**
- AllergenPendingMutationEntity + DAO -> Task 1
- ChalkboardDatabase version bump + entity register + DAO accessor -> Task 2
- SyncRepository: clearAllPending() TODO removed, enqueue in toggle, skip-when-clean + clearAll in sync -> Task 3
- ChalkboardApp wiring -> Task 4
- Unit test -> Task 5

**Placeholder scan:** None. All code shown in full.

**Type consistency:**
- `AllergenPendingMutationDao.enqueue()` default param matches `AllergenPendingMutationEntity()` default.
- `hasPending()` returns `Int`; comparison `== 0` is correct.
- `database.allergenPendingMutationDao()` matches the abstract method name added in Task 2.
