package org.greensidegaming.chalkboard.data.health

/**
 * Pure workout generation logic for M8 (Health).
 *
 * No androidx / Room / Compose dependencies - plain Kotlin so it is
 * JVM-unit-testable. Deterministic: no random, no clock.
 */

enum class Equipment { NONE, DUMBBELLS, GYM }

enum class Focus { LOWER_BODY, UPPER_BODY, FULL_BODY }

data class Exercise(val name: String, val sub: String)

/**
 * Deterministic rule table. Each (equipment, focus) pair yields a fixed short
 * list of 3-5 exercises. Higher equipment tiers use heavier / loaded variants.
 */
fun generateWorkout(equipment: Equipment, focus: Focus): List<Exercise> =
    workoutTable.getValue(equipment to focus)

/**
 * Returns a new list with the exercise at [index] replaced by a deterministic
 * alternate for that slot. The alternate chosen is the first candidate for that
 * (equipment, focus, index) slot that is not already present in the workout, if
 * one exists; otherwise the first candidate distinct from the current entry.
 *
 * Out-of-range [index] returns the list unchanged.
 */
fun swapExercise(
    workout: List<Exercise>,
    index: Int,
    equipment: Equipment,
    focus: Focus,
): List<Exercise> {
    if (index < 0 || index >= workout.size) return workout

    val current = workout[index]
    val candidates = alternatesTable[Triple(equipment, focus, index)].orEmpty()

    val notInList = candidates.firstOrNull { cand -> workout.none { it.name == cand.name } }
    val replacement = notInList
        ?: candidates.firstOrNull { it.name != current.name }
        ?: return workout

    return workout.toMutableList().also { it[index] = replacement }
}

private val workoutTable: Map<Pair<Equipment, Focus>, List<Exercise>> = mapOf(
    (Equipment.NONE to Focus.LOWER_BODY) to listOf(
        Exercise("Bodyweight Squat", "3 x 15"),
        Exercise("Walking Lunge", "3 x 12 each leg"),
        Exercise("Glute Bridge", "3 x 15"),
        Exercise("Calf Raise", "3 x 20"),
    ),
    (Equipment.NONE to Focus.UPPER_BODY) to listOf(
        Exercise("Push-Up", "3 x 12"),
        Exercise("Pike Push-Up", "3 x 8"),
        Exercise("Superman Hold", "3 x 30s"),
    ),
    (Equipment.NONE to Focus.FULL_BODY) to listOf(
        Exercise("Burpee", "3 x 10"),
        Exercise("Mountain Climber", "3 x 30s"),
        Exercise("Plank", "3 x 45s"),
        Exercise("Air Squat", "3 x 15"),
    ),
    (Equipment.DUMBBELLS to Focus.LOWER_BODY) to listOf(
        Exercise("Goblet Squat", "4 x 10"),
        Exercise("Dumbbell Romanian Deadlift", "4 x 10"),
        Exercise("Dumbbell Reverse Lunge", "3 x 10 each leg"),
        Exercise("Dumbbell Calf Raise", "3 x 15"),
    ),
    (Equipment.DUMBBELLS to Focus.UPPER_BODY) to listOf(
        Exercise("Dumbbell Bench Press", "4 x 10"),
        Exercise("Dumbbell Row", "4 x 10 each side"),
        Exercise("Dumbbell Shoulder Press", "3 x 10"),
        Exercise("Dumbbell Curl", "3 x 12"),
    ),
    (Equipment.DUMBBELLS to Focus.FULL_BODY) to listOf(
        Exercise("Dumbbell Thruster", "4 x 10"),
        Exercise("Renegade Row", "3 x 8 each side"),
        Exercise("Dumbbell Deadlift", "4 x 10"),
        Exercise("Dumbbell Swing", "3 x 15"),
    ),
    (Equipment.GYM to Focus.LOWER_BODY) to listOf(
        Exercise("Barbell Back Squat", "5 x 5"),
        Exercise("Barbell Deadlift", "5 x 5"),
        Exercise("Leg Press", "4 x 10"),
        Exercise("Seated Calf Raise", "4 x 15"),
    ),
    (Equipment.GYM to Focus.UPPER_BODY) to listOf(
        Exercise("Barbell Bench Press", "5 x 5"),
        Exercise("Lat Pulldown", "4 x 10"),
        Exercise("Overhead Press", "4 x 6"),
        Exercise("Cable Row", "4 x 10"),
        Exercise("Tricep Pushdown", "3 x 12"),
    ),
    (Equipment.GYM to Focus.FULL_BODY) to listOf(
        Exercise("Barbell Clean", "5 x 3"),
        Exercise("Barbell Squat", "5 x 5"),
        Exercise("Pull-Up", "4 x 8"),
        Exercise("Barbell Overhead Press", "4 x 6"),
    ),
)

/**
 * Per-slot alternates used by [swapExercise]. Keyed by (equipment, focus,
 * slot index). Each list holds deterministic replacements for that slot.
 */
private val alternatesTable: Map<Triple<Equipment, Focus, Int>, List<Exercise>> = mapOf(
    // NONE / LOWER_BODY
    Triple(Equipment.NONE, Focus.LOWER_BODY, 0) to listOf(
        Exercise("Squat Jump", "3 x 12"),
        Exercise("Wall Sit", "3 x 45s"),
    ),
    Triple(Equipment.NONE, Focus.LOWER_BODY, 1) to listOf(
        Exercise("Reverse Lunge", "3 x 12 each leg"),
        Exercise("Curtsy Lunge", "3 x 12 each leg"),
    ),
    Triple(Equipment.NONE, Focus.LOWER_BODY, 2) to listOf(
        Exercise("Single-Leg Glute Bridge", "3 x 12 each leg"),
        Exercise("Hip Thrust", "3 x 15"),
    ),
    Triple(Equipment.NONE, Focus.LOWER_BODY, 3) to listOf(
        Exercise("Single-Leg Calf Raise", "3 x 15 each leg"),
        Exercise("Seated Calf Raise", "3 x 20"),
    ),
    // NONE / UPPER_BODY
    Triple(Equipment.NONE, Focus.UPPER_BODY, 0) to listOf(
        Exercise("Diamond Push-Up", "3 x 10"),
        Exercise("Incline Push-Up", "3 x 15"),
    ),
    Triple(Equipment.NONE, Focus.UPPER_BODY, 1) to listOf(
        Exercise("Decline Push-Up", "3 x 8"),
        Exercise("Handstand Hold", "3 x 20s"),
    ),
    Triple(Equipment.NONE, Focus.UPPER_BODY, 2) to listOf(
        Exercise("Reverse Snow Angel", "3 x 15"),
        Exercise("Prone Y Raise", "3 x 15"),
    ),
    // NONE / FULL_BODY
    Triple(Equipment.NONE, Focus.FULL_BODY, 0) to listOf(
        Exercise("Squat Thrust", "3 x 12"),
        Exercise("Tuck Jump", "3 x 10"),
    ),
    Triple(Equipment.NONE, Focus.FULL_BODY, 1) to listOf(
        Exercise("High Knees", "3 x 30s"),
        Exercise("Bear Crawl", "3 x 30s"),
    ),
    Triple(Equipment.NONE, Focus.FULL_BODY, 2) to listOf(
        Exercise("Side Plank", "3 x 30s each side"),
        Exercise("Hollow Hold", "3 x 30s"),
    ),
    Triple(Equipment.NONE, Focus.FULL_BODY, 3) to listOf(
        Exercise("Jump Squat", "3 x 12"),
        Exercise("Pulse Squat", "3 x 20"),
    ),
    // DUMBBELLS / LOWER_BODY
    Triple(Equipment.DUMBBELLS, Focus.LOWER_BODY, 0) to listOf(
        Exercise("Dumbbell Front Squat", "4 x 10"),
        Exercise("Dumbbell Sumo Squat", "4 x 10"),
    ),
    Triple(Equipment.DUMBBELLS, Focus.LOWER_BODY, 1) to listOf(
        Exercise("Dumbbell Stiff-Leg Deadlift", "4 x 10"),
        Exercise("Dumbbell Single-Leg Deadlift", "3 x 10 each leg"),
    ),
    Triple(Equipment.DUMBBELLS, Focus.LOWER_BODY, 2) to listOf(
        Exercise("Dumbbell Step-Up", "3 x 10 each leg"),
        Exercise("Dumbbell Bulgarian Split Squat", "3 x 10 each leg"),
    ),
    Triple(Equipment.DUMBBELLS, Focus.LOWER_BODY, 3) to listOf(
        Exercise("Dumbbell Single-Leg Calf Raise", "3 x 15 each leg"),
        Exercise("Dumbbell Seated Calf Raise", "3 x 20"),
    ),
    // DUMBBELLS / UPPER_BODY
    Triple(Equipment.DUMBBELLS, Focus.UPPER_BODY, 0) to listOf(
        Exercise("Dumbbell Incline Press", "4 x 10"),
        Exercise("Dumbbell Floor Press", "4 x 10"),
    ),
    Triple(Equipment.DUMBBELLS, Focus.UPPER_BODY, 1) to listOf(
        Exercise("Dumbbell Bent-Over Row", "4 x 10"),
        Exercise("Dumbbell Chest-Supported Row", "4 x 10"),
    ),
    Triple(Equipment.DUMBBELLS, Focus.UPPER_BODY, 2) to listOf(
        Exercise("Dumbbell Arnold Press", "3 x 10"),
        Exercise("Dumbbell Lateral Raise", "3 x 12"),
    ),
    Triple(Equipment.DUMBBELLS, Focus.UPPER_BODY, 3) to listOf(
        Exercise("Dumbbell Hammer Curl", "3 x 12"),
        Exercise("Dumbbell Concentration Curl", "3 x 12 each side"),
    ),
    // DUMBBELLS / FULL_BODY
    Triple(Equipment.DUMBBELLS, Focus.FULL_BODY, 0) to listOf(
        Exercise("Dumbbell Squat-to-Press", "4 x 10"),
        Exercise("Dumbbell Push Press", "4 x 8"),
    ),
    Triple(Equipment.DUMBBELLS, Focus.FULL_BODY, 1) to listOf(
        Exercise("Dumbbell Man-Maker", "3 x 6"),
        Exercise("Dumbbell Plank Row", "3 x 8 each side"),
    ),
    Triple(Equipment.DUMBBELLS, Focus.FULL_BODY, 2) to listOf(
        Exercise("Dumbbell Romanian Deadlift", "4 x 10"),
        Exercise("Dumbbell Suitcase Deadlift", "4 x 10"),
    ),
    Triple(Equipment.DUMBBELLS, Focus.FULL_BODY, 3) to listOf(
        Exercise("Dumbbell Snatch", "3 x 8 each side"),
        Exercise("Dumbbell Clean", "3 x 10"),
    ),
    // GYM / LOWER_BODY
    Triple(Equipment.GYM, Focus.LOWER_BODY, 0) to listOf(
        Exercise("Barbell Front Squat", "5 x 5"),
        Exercise("Hack Squat", "4 x 8"),
    ),
    Triple(Equipment.GYM, Focus.LOWER_BODY, 1) to listOf(
        Exercise("Romanian Deadlift", "4 x 8"),
        Exercise("Trap-Bar Deadlift", "5 x 5"),
    ),
    Triple(Equipment.GYM, Focus.LOWER_BODY, 2) to listOf(
        Exercise("Hack Squat Machine", "4 x 10"),
        Exercise("Bulgarian Split Squat", "3 x 10 each leg"),
    ),
    Triple(Equipment.GYM, Focus.LOWER_BODY, 3) to listOf(
        Exercise("Standing Calf Raise", "4 x 15"),
        Exercise("Leg Press Calf Raise", "4 x 15"),
    ),
    // GYM / UPPER_BODY
    Triple(Equipment.GYM, Focus.UPPER_BODY, 0) to listOf(
        Exercise("Incline Barbell Press", "5 x 5"),
        Exercise("Machine Chest Press", "4 x 10"),
    ),
    Triple(Equipment.GYM, Focus.UPPER_BODY, 1) to listOf(
        Exercise("Pull-Up", "4 x 8"),
        Exercise("Assisted Pull-Up", "4 x 10"),
    ),
    Triple(Equipment.GYM, Focus.UPPER_BODY, 2) to listOf(
        Exercise("Seated Machine Press", "4 x 8"),
        Exercise("Arnold Press", "4 x 8"),
    ),
    Triple(Equipment.GYM, Focus.UPPER_BODY, 3) to listOf(
        Exercise("Seated Cable Row", "4 x 10"),
        Exercise("Chest-Supported Row", "4 x 10"),
    ),
    Triple(Equipment.GYM, Focus.UPPER_BODY, 4) to listOf(
        Exercise("Overhead Cable Extension", "3 x 12"),
        Exercise("Skull Crusher", "3 x 12"),
    ),
    // GYM / FULL_BODY
    Triple(Equipment.GYM, Focus.FULL_BODY, 0) to listOf(
        Exercise("Barbell Power Clean", "5 x 3"),
        Exercise("Hang Clean", "5 x 3"),
    ),
    Triple(Equipment.GYM, Focus.FULL_BODY, 1) to listOf(
        Exercise("Barbell Front Squat", "5 x 5"),
        Exercise("Leg Press", "4 x 10"),
    ),
    Triple(Equipment.GYM, Focus.FULL_BODY, 2) to listOf(
        Exercise("Weighted Pull-Up", "4 x 6"),
        Exercise("Lat Pulldown", "4 x 10"),
    ),
    Triple(Equipment.GYM, Focus.FULL_BODY, 3) to listOf(
        Exercise("Push Press", "4 x 6"),
        Exercise("Landmine Press", "4 x 8 each side"),
    ),
)
