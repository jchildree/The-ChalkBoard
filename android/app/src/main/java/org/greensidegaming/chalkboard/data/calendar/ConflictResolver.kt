package org.greensidegaming.chalkboard.data.calendar

// Framework-free; decoupled from the Room CalendarEvent entity on purpose.
// Times are epoch millis. priority: 0 = normal, 1 = high.
data class ScheduledEvent(
    val id: String,
    val startsAt: Long,
    val endsAt: Long,
    val priority: Int,
    val autoShifted: Boolean = false,
)

// Cascade: overlapping lower-priority events are queued sequentially after the
// added event, in ascending (startsAt, id) order, each starting no earlier than
// the previous victim ends. This clears every high-vs-low overlap and avoids
// re-stacking two shifted events on the same slot. Deterministic and terminating
// because events only ever move later in time.
fun resolveConflicts(existing: List<ScheduledEvent>, added: ScheduledEvent): List<ScheduledEvent> {
    val work = existing.toMutableList()
    var cursor = added.endsAt

    val victims = work
        .filter { it.priority < added.priority && overlaps(added, it) }
        .sortedWith(compareBy({ it.startsAt }, { it.id }))

    for (victim in victims) {
        val start = maxOf(cursor, victim.startsAt)
        val duration = victim.endsAt - victim.startsAt
        val shifted = victim.copy(
            startsAt = start,
            endsAt = start + duration,
            autoShifted = true,
        )
        val index = work.indexOfFirst { it.id == victim.id }
        work[index] = shifted
        cursor = shifted.endsAt
    }

    val result = ArrayList<ScheduledEvent>(work.size + 1)
    result.addAll(work)
    result.add(added)
    return result
}

private fun overlaps(a: ScheduledEvent, b: ScheduledEvent): Boolean =
    a.startsAt < b.endsAt && b.startsAt < a.endsAt
