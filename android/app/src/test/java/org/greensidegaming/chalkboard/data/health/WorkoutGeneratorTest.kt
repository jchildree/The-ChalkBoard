package org.greensidegaming.chalkboard.data.health

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkoutGeneratorTest {

    @Test
    fun everyPairYieldsThreeToFiveExercises() {
        for (equipment in Equipment.values()) {
            for (focus in Focus.values()) {
                val workout = generateWorkout(equipment, focus)
                assertTrue(
                    "$equipment/$focus size ${workout.size} out of 3..5",
                    workout.size in 3..5,
                )
            }
        }
    }

    @Test
    fun generateIsDeterministic() {
        assertEquals(
            generateWorkout(Equipment.DUMBBELLS, Focus.UPPER_BODY),
            generateWorkout(Equipment.DUMBBELLS, Focus.UPPER_BODY),
        )
    }

    @Test
    fun gymUpperBodyReturnsFiveExpectedExercises() {
        val workout = generateWorkout(Equipment.GYM, Focus.UPPER_BODY)
        assertEquals(5, workout.size)
        assertEquals("Barbell Bench Press", workout[0].name)
        assertEquals("Tricep Pushdown", workout[4].name)
    }

    @Test
    fun swapReplacesTargetSlotWithDifferentExercise() {
        val workout = generateWorkout(Equipment.NONE, Focus.LOWER_BODY)
        val original = workout[1]

        val swapped = swapExercise(workout, 1, Equipment.NONE, Focus.LOWER_BODY)

        assertEquals(workout.size, swapped.size)
        assertNotEquals(original.name, swapped[1].name)
    }

    @Test
    fun swapLeavesOtherSlotsUntouched() {
        val workout = generateWorkout(Equipment.DUMBBELLS, Focus.FULL_BODY)

        val swapped = swapExercise(workout, 2, Equipment.DUMBBELLS, Focus.FULL_BODY)

        for (i in workout.indices) {
            if (i == 2) continue
            assertEquals(workout[i], swapped[i])
        }
        assertNotEquals(workout[2].name, swapped[2].name)
    }

    @Test
    fun swappedAlternateIsNotAlreadyInList() {
        val workout = generateWorkout(Equipment.GYM, Focus.LOWER_BODY)

        val swapped = swapExercise(workout, 0, Equipment.GYM, Focus.LOWER_BODY)

        val names = workout.map { it.name }
        assertTrue(swapped[0].name !in names)
    }

    @Test
    fun negativeIndexIsNoOp() {
        val workout = generateWorkout(Equipment.NONE, Focus.UPPER_BODY)
        assertEquals(workout, swapExercise(workout, -1, Equipment.NONE, Focus.UPPER_BODY))
    }

    @Test
    fun outOfRangeIndexIsNoOp() {
        val workout = generateWorkout(Equipment.NONE, Focus.UPPER_BODY)
        assertEquals(
            workout,
            swapExercise(workout, workout.size, Equipment.NONE, Focus.UPPER_BODY),
        )
    }
}
