import Foundation

// CalendarEvent carries no recipe link; range mode falls back to the pinned dinner
// when the range is non-empty. Mirrors Android ShoppingRepository.recipeIdsInRange.
func recipeIdsInRange(
    events: [ShoppingCalendarEvent],
    pinnedRecipeId: String?,
    start: Int64,
    end: Int64
) -> [String] {
    guard start <= end else { return [] }
    let hasEvents = events.contains { !$0.deleted && $0.startsAt < end && $0.endsAt > start }
    guard hasEvents, let pinned = pinnedRecipeId else { return [] }
    return [pinned]
}

struct ShoppingCalendarEvent {
    var startsAt: Int64
    var endsAt: Int64
    var deleted: Bool
}
