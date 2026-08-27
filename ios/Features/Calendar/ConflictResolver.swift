import Foundation

struct ScheduledEvent {
    let id: String
    let startsAt: Int64
    let endsAt: Int64
    let priority: Int64
    var autoShifted: Bool = false
}

// Cascade: overlapping lower-priority events are queued sequentially after the
// added event. Deterministic and terminating because events only ever move later.
func resolveConflicts(existing: [ScheduledEvent], added: ScheduledEvent) -> [ScheduledEvent] {
    var work = existing
    var cursor = added.endsAt

    let victims = work
        .filter { $0.priority < added.priority && overlaps(added, $0) }
        .sorted { $0.startsAt == $1.startsAt ? $0.id < $1.id : $0.startsAt < $1.startsAt }

    for victim in victims {
        let start = max(cursor, victim.startsAt)
        let duration = victim.endsAt - victim.startsAt
        let shifted = ScheduledEvent(
            id: victim.id,
            startsAt: start,
            endsAt: start + duration,
            priority: victim.priority,
            autoShifted: true
        )
        if let idx = work.firstIndex(where: { $0.id == victim.id }) {
            work[idx] = shifted
        }
        cursor = shifted.endsAt
    }

    var result = work
    result.append(added)
    return result
}

private func overlaps(_ a: ScheduledEvent, _ b: ScheduledEvent) -> Bool {
    a.startsAt < b.endsAt && b.startsAt < a.endsAt
}
