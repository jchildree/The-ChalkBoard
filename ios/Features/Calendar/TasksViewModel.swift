import Foundation
import GRDB

@MainActor
final class TasksViewModel: ObservableObject {
    @Published private(set) var tasks: [TaskItem] = []
    @Published private(set) var reminders: [String] = []

    private let db: AppDatabase
    private var observations: [AnyObject] = []

    private static let lowStockThreshold = 1

    private static let seedTasks: [TaskItem] = [
        TaskItem(id: "seed-milk",       title: "Buy fresh milk",              done: false, tag: "URGENT",   updatedTs: 4),
        TaskItem(id: "seed-dishwasher", title: "Noah: empty the dishwasher",  done: false, tag: "CHORE",    updatedTs: 3),
        TaskItem(id: "seed-warranty",   title: "Claim warranty: robot vacuum", done: false, tag: "WARRANTY", updatedTs: 2),
        TaskItem(id: "seed-laundry",    title: "Fold laundry",                done: false, tag: "TODAY",    updatedTs: 1),
    ]

    init(db: AppDatabase) {
        self.db = db
        seed()
        startObserving()
    }

    func addTask(_ input: String) {
        let trimmed = input.trimmingCharacters(in: .whitespaces)
        guard !trimmed.isEmpty else { return }
        let item = TaskItem(
            id: UUID().uuidString, title: trimmed,
            done: false, tag: "TODAY",
            updatedTs: now()
        )
        try? db.dbQueue.write { try item.save($0) }
    }

    func toggle(_ item: TaskItem) {
        var updated = item
        updated.done.toggle()
        updated.updatedTs = now()
        try? db.dbQueue.write { try updated.save($0) }
    }

    private func startObserving() {
        let taskObs = ValueObservation.tracking { dbc in
            try TaskItem.order(Column("updatedTs").desc).fetchAll(dbc)
        }
        observations.append(
            taskObs.start(in: db.dbQueue, onError: { _ in }) { [weak self] items in
                self?.tasks = items
            }
        )

        let pantryObs = ValueObservation.tracking { dbc in
            try PantryItem.fetchAll(dbc)
        }
        observations.append(
            pantryObs.start(in: db.dbQueue, onError: { _ in }) { [weak self] items in
                guard let self else { return }
                self.reminders = items
                    .filter { (Int($0.quantity) ?? 0) <= Self.lowStockThreshold }
                    .map { "\($0.name) is low - add to grocery" }
            }
        )
    }

    private func seed() {
        let count = (try? db.dbQueue.read { try TaskItem.fetchCount($0) }) ?? 0
        guard count == 0 else { return }
        try? db.dbQueue.write { dbc in
            for t in Self.seedTasks { try t.save(dbc) }
        }
    }

    private func now() -> Int64 { Int64(Date().timeIntervalSince1970 * 1000) }
}
