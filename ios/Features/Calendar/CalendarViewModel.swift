import Foundation
import Combine

@MainActor
final class CalendarViewModel: ObservableObject {
    @Published private(set) var events: [CalendarEvent] = []

    private let repo: CalendarSyncRepository
    private var streamTask: Task<Void, Never>?

    init(repo: CalendarSyncRepository) {
        self.repo = repo
        streamTask = Task { [weak self] in
            guard let self else { return }
            for await snapshot in repo.observeEvents() {
                self.events = snapshot
            }
        }
    }

    deinit { streamTask?.cancel() }

    func addEvent(
        title: String, startsAt: Int64, endsAt: Int64, priority: Int64,
        kind: String, isAppointment: Bool, provider: String, driver: String,
        prepNotes: String
    ) {
        Task {
            guard let addedId = try? repo.create(
                title: title, startsAt: startsAt, endsAt: endsAt,
                priority: priority, kind: kind, isAppointment: isAppointment,
                provider: provider, driver: driver, prepNotes: prepNotes
            ) else { return }

            let added = ScheduledEvent(
                id: addedId, startsAt: startsAt, endsAt: endsAt, priority: priority
            )
            let before = events.map {
                ScheduledEvent(id: $0.id, startsAt: $0.startsAt, endsAt: $0.endsAt,
                               priority: $0.priority, autoShifted: $0.autoShifted)
            }
            let resolved = resolveConflicts(existing: before, added: added)
            let byId = Dictionary(uniqueKeysWithValues: events.map { ($0.id, $0) })

            for scheduled in resolved {
                guard scheduled.id != addedId,
                      let original = byId[scheduled.id],
                      scheduled.startsAt != original.startsAt
                       || scheduled.endsAt != original.endsAt
                       || scheduled.autoShifted != original.autoShifted
                else { continue }
                var updated = original
                updated.startsAt = scheduled.startsAt
                updated.endsAt = scheduled.endsAt
                updated.autoShifted = scheduled.autoShifted
                try? repo.update(updated)
            }
        }
    }
}
