import Foundation

enum Equipment: String, CaseIterable {
    case none = "NONE"
    case dumbbells = "DUMBBELLS"
    case gym = "GYM"
}

enum Focus: String, CaseIterable {
    case lowerBody = "LOWER_BODY"
    case upperBody = "UPPER_BODY"
    case fullBody = "FULL_BODY"
}

struct Exercise: Equatable {
    let name: String
    let sub: String
}

func generateWorkout(equipment: Equipment, focus: Focus) -> [Exercise] {
    workoutTable[WorkoutKey(equipment: equipment, focus: focus)]!
}

func swapExercise(workout: [Exercise], index: Int, equipment: Equipment, focus: Focus) -> [Exercise] {
    guard index >= 0, index < workout.count else { return workout }
    let current = workout[index]
    let candidates = alternatesTable[AlternateKey(equipment: equipment, focus: focus, slot: index)] ?? []
    let replacement = candidates.first { c in workout.none { $0.name == c.name } }
        ?? candidates.first { $0.name != current.name }
    guard let replacement else { return workout }
    var result = workout
    result[index] = replacement
    return result
}

private struct WorkoutKey: Hashable {
    let equipment: Equipment
    let focus: Focus
}

private struct AlternateKey: Hashable {
    let equipment: Equipment
    let focus: Focus
    let slot: Int
}

private extension Array {
    func none(_ predicate: (Element) -> Bool) -> Bool { !contains(where: predicate) }
}

private let workoutTable: [WorkoutKey: [Exercise]] = [
    WorkoutKey(equipment: .none, focus: .lowerBody): [
        Exercise(name: "Bodyweight Squat", sub: "3 x 15"),
        Exercise(name: "Walking Lunge", sub: "3 x 12 each leg"),
        Exercise(name: "Glute Bridge", sub: "3 x 15"),
        Exercise(name: "Calf Raise", sub: "3 x 20"),
    ],
    WorkoutKey(equipment: .none, focus: .upperBody): [
        Exercise(name: "Push-Up", sub: "3 x 12"),
        Exercise(name: "Pike Push-Up", sub: "3 x 8"),
        Exercise(name: "Superman Hold", sub: "3 x 30s"),
    ],
    WorkoutKey(equipment: .none, focus: .fullBody): [
        Exercise(name: "Burpee", sub: "3 x 10"),
        Exercise(name: "Mountain Climber", sub: "3 x 30s"),
        Exercise(name: "Plank", sub: "3 x 45s"),
        Exercise(name: "Air Squat", sub: "3 x 15"),
    ],
    WorkoutKey(equipment: .dumbbells, focus: .lowerBody): [
        Exercise(name: "Goblet Squat", sub: "4 x 10"),
        Exercise(name: "Dumbbell Romanian Deadlift", sub: "4 x 10"),
        Exercise(name: "Dumbbell Reverse Lunge", sub: "3 x 10 each leg"),
        Exercise(name: "Dumbbell Calf Raise", sub: "3 x 15"),
    ],
    WorkoutKey(equipment: .dumbbells, focus: .upperBody): [
        Exercise(name: "Dumbbell Bench Press", sub: "4 x 10"),
        Exercise(name: "Dumbbell Row", sub: "4 x 10 each side"),
        Exercise(name: "Dumbbell Shoulder Press", sub: "3 x 10"),
        Exercise(name: "Dumbbell Curl", sub: "3 x 12"),
    ],
    WorkoutKey(equipment: .dumbbells, focus: .fullBody): [
        Exercise(name: "Dumbbell Thruster", sub: "4 x 10"),
        Exercise(name: "Renegade Row", sub: "3 x 8 each side"),
        Exercise(name: "Dumbbell Deadlift", sub: "4 x 10"),
        Exercise(name: "Dumbbell Swing", sub: "3 x 15"),
    ],
    WorkoutKey(equipment: .gym, focus: .lowerBody): [
        Exercise(name: "Barbell Back Squat", sub: "5 x 5"),
        Exercise(name: "Barbell Deadlift", sub: "5 x 5"),
        Exercise(name: "Leg Press", sub: "4 x 10"),
        Exercise(name: "Seated Calf Raise", sub: "4 x 15"),
    ],
    WorkoutKey(equipment: .gym, focus: .upperBody): [
        Exercise(name: "Barbell Bench Press", sub: "5 x 5"),
        Exercise(name: "Lat Pulldown", sub: "4 x 10"),
        Exercise(name: "Overhead Press", sub: "4 x 6"),
        Exercise(name: "Cable Row", sub: "4 x 10"),
        Exercise(name: "Tricep Pushdown", sub: "3 x 12"),
    ],
    WorkoutKey(equipment: .gym, focus: .fullBody): [
        Exercise(name: "Barbell Clean", sub: "5 x 3"),
        Exercise(name: "Barbell Squat", sub: "5 x 5"),
        Exercise(name: "Pull-Up", sub: "4 x 8"),
        Exercise(name: "Barbell Overhead Press", sub: "4 x 6"),
    ],
]

private let alternatesTable: [AlternateKey: [Exercise]] = [
    // NONE / LOWER_BODY
    AlternateKey(equipment: .none, focus: .lowerBody, slot: 0): [
        Exercise(name: "Squat Jump", sub: "3 x 12"),
        Exercise(name: "Wall Sit", sub: "3 x 45s"),
    ],
    AlternateKey(equipment: .none, focus: .lowerBody, slot: 1): [
        Exercise(name: "Reverse Lunge", sub: "3 x 12 each leg"),
        Exercise(name: "Curtsy Lunge", sub: "3 x 12 each leg"),
    ],
    AlternateKey(equipment: .none, focus: .lowerBody, slot: 2): [
        Exercise(name: "Single-Leg Glute Bridge", sub: "3 x 12 each leg"),
        Exercise(name: "Hip Thrust", sub: "3 x 15"),
    ],
    AlternateKey(equipment: .none, focus: .lowerBody, slot: 3): [
        Exercise(name: "Single-Leg Calf Raise", sub: "3 x 15 each leg"),
        Exercise(name: "Seated Calf Raise", sub: "3 x 20"),
    ],
    // NONE / UPPER_BODY
    AlternateKey(equipment: .none, focus: .upperBody, slot: 0): [
        Exercise(name: "Diamond Push-Up", sub: "3 x 10"),
        Exercise(name: "Incline Push-Up", sub: "3 x 15"),
    ],
    AlternateKey(equipment: .none, focus: .upperBody, slot: 1): [
        Exercise(name: "Decline Push-Up", sub: "3 x 8"),
        Exercise(name: "Handstand Hold", sub: "3 x 20s"),
    ],
    AlternateKey(equipment: .none, focus: .upperBody, slot: 2): [
        Exercise(name: "Reverse Snow Angel", sub: "3 x 15"),
        Exercise(name: "Prone Y Raise", sub: "3 x 15"),
    ],
    // NONE / FULL_BODY
    AlternateKey(equipment: .none, focus: .fullBody, slot: 0): [
        Exercise(name: "Squat Thrust", sub: "3 x 12"),
        Exercise(name: "Tuck Jump", sub: "3 x 10"),
    ],
    AlternateKey(equipment: .none, focus: .fullBody, slot: 1): [
        Exercise(name: "High Knees", sub: "3 x 30s"),
        Exercise(name: "Bear Crawl", sub: "3 x 30s"),
    ],
    AlternateKey(equipment: .none, focus: .fullBody, slot: 2): [
        Exercise(name: "Side Plank", sub: "3 x 30s each side"),
        Exercise(name: "Hollow Hold", sub: "3 x 30s"),
    ],
    AlternateKey(equipment: .none, focus: .fullBody, slot: 3): [
        Exercise(name: "Jump Squat", sub: "3 x 12"),
        Exercise(name: "Pulse Squat", sub: "3 x 20"),
    ],
    // DUMBBELLS / LOWER_BODY
    AlternateKey(equipment: .dumbbells, focus: .lowerBody, slot: 0): [
        Exercise(name: "Dumbbell Front Squat", sub: "4 x 10"),
        Exercise(name: "Dumbbell Sumo Squat", sub: "4 x 10"),
    ],
    AlternateKey(equipment: .dumbbells, focus: .lowerBody, slot: 1): [
        Exercise(name: "Dumbbell Stiff-Leg Deadlift", sub: "4 x 10"),
        Exercise(name: "Dumbbell Single-Leg Deadlift", sub: "3 x 10 each leg"),
    ],
    AlternateKey(equipment: .dumbbells, focus: .lowerBody, slot: 2): [
        Exercise(name: "Dumbbell Step-Up", sub: "3 x 10 each leg"),
        Exercise(name: "Dumbbell Bulgarian Split Squat", sub: "3 x 10 each leg"),
    ],
    AlternateKey(equipment: .dumbbells, focus: .lowerBody, slot: 3): [
        Exercise(name: "Dumbbell Single-Leg Calf Raise", sub: "3 x 15 each leg"),
        Exercise(name: "Dumbbell Seated Calf Raise", sub: "3 x 20"),
    ],
    // DUMBBELLS / UPPER_BODY
    AlternateKey(equipment: .dumbbells, focus: .upperBody, slot: 0): [
        Exercise(name: "Dumbbell Incline Press", sub: "4 x 10"),
        Exercise(name: "Dumbbell Floor Press", sub: "4 x 10"),
    ],
    AlternateKey(equipment: .dumbbells, focus: .upperBody, slot: 1): [
        Exercise(name: "Dumbbell Bent-Over Row", sub: "4 x 10"),
        Exercise(name: "Dumbbell Chest-Supported Row", sub: "4 x 10"),
    ],
    AlternateKey(equipment: .dumbbells, focus: .upperBody, slot: 2): [
        Exercise(name: "Dumbbell Arnold Press", sub: "3 x 10"),
        Exercise(name: "Dumbbell Lateral Raise", sub: "3 x 12"),
    ],
    AlternateKey(equipment: .dumbbells, focus: .upperBody, slot: 3): [
        Exercise(name: "Dumbbell Hammer Curl", sub: "3 x 12"),
        Exercise(name: "Dumbbell Concentration Curl", sub: "3 x 12 each side"),
    ],
    // DUMBBELLS / FULL_BODY
    AlternateKey(equipment: .dumbbells, focus: .fullBody, slot: 0): [
        Exercise(name: "Dumbbell Squat-to-Press", sub: "4 x 10"),
        Exercise(name: "Dumbbell Push Press", sub: "4 x 8"),
    ],
    AlternateKey(equipment: .dumbbells, focus: .fullBody, slot: 1): [
        Exercise(name: "Dumbbell Man-Maker", sub: "3 x 6"),
        Exercise(name: "Dumbbell Plank Row", sub: "3 x 8 each side"),
    ],
    AlternateKey(equipment: .dumbbells, focus: .fullBody, slot: 2): [
        Exercise(name: "Dumbbell Romanian Deadlift", sub: "4 x 10"),
        Exercise(name: "Dumbbell Suitcase Deadlift", sub: "4 x 10"),
    ],
    AlternateKey(equipment: .dumbbells, focus: .fullBody, slot: 3): [
        Exercise(name: "Dumbbell Snatch", sub: "3 x 8 each side"),
        Exercise(name: "Dumbbell Clean", sub: "3 x 10"),
    ],
    // GYM / LOWER_BODY
    AlternateKey(equipment: .gym, focus: .lowerBody, slot: 0): [
        Exercise(name: "Barbell Front Squat", sub: "5 x 5"),
        Exercise(name: "Hack Squat", sub: "4 x 8"),
    ],
    AlternateKey(equipment: .gym, focus: .lowerBody, slot: 1): [
        Exercise(name: "Romanian Deadlift", sub: "4 x 8"),
        Exercise(name: "Trap-Bar Deadlift", sub: "5 x 5"),
    ],
    AlternateKey(equipment: .gym, focus: .lowerBody, slot: 2): [
        Exercise(name: "Hack Squat Machine", sub: "4 x 10"),
        Exercise(name: "Bulgarian Split Squat", sub: "3 x 10 each leg"),
    ],
    AlternateKey(equipment: .gym, focus: .lowerBody, slot: 3): [
        Exercise(name: "Standing Calf Raise", sub: "4 x 15"),
        Exercise(name: "Leg Press Calf Raise", sub: "4 x 15"),
    ],
    // GYM / UPPER_BODY
    AlternateKey(equipment: .gym, focus: .upperBody, slot: 0): [
        Exercise(name: "Incline Barbell Press", sub: "5 x 5"),
        Exercise(name: "Machine Chest Press", sub: "4 x 10"),
    ],
    AlternateKey(equipment: .gym, focus: .upperBody, slot: 1): [
        Exercise(name: "Pull-Up", sub: "4 x 8"),
        Exercise(name: "Assisted Pull-Up", sub: "4 x 10"),
    ],
    AlternateKey(equipment: .gym, focus: .upperBody, slot: 2): [
        Exercise(name: "Seated Machine Press", sub: "4 x 8"),
        Exercise(name: "Arnold Press", sub: "4 x 8"),
    ],
    AlternateKey(equipment: .gym, focus: .upperBody, slot: 3): [
        Exercise(name: "Seated Cable Row", sub: "4 x 10"),
        Exercise(name: "Chest-Supported Row", sub: "4 x 10"),
    ],
    AlternateKey(equipment: .gym, focus: .upperBody, slot: 4): [
        Exercise(name: "Overhead Cable Extension", sub: "3 x 12"),
        Exercise(name: "Skull Crusher", sub: "3 x 12"),
    ],
    // GYM / FULL_BODY
    AlternateKey(equipment: .gym, focus: .fullBody, slot: 0): [
        Exercise(name: "Barbell Power Clean", sub: "5 x 3"),
        Exercise(name: "Hang Clean", sub: "5 x 3"),
    ],
    AlternateKey(equipment: .gym, focus: .fullBody, slot: 1): [
        Exercise(name: "Barbell Front Squat", sub: "5 x 5"),
        Exercise(name: "Leg Press", sub: "4 x 10"),
    ],
    AlternateKey(equipment: .gym, focus: .fullBody, slot: 2): [
        Exercise(name: "Weighted Pull-Up", sub: "4 x 6"),
        Exercise(name: "Lat Pulldown", sub: "4 x 10"),
    ],
    AlternateKey(equipment: .gym, focus: .fullBody, slot: 3): [
        Exercise(name: "Push Press", sub: "4 x 6"),
        Exercise(name: "Landmine Press", sub: "4 x 8 each side"),
    ],
]
