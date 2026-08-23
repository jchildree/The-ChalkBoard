import Foundation
import GRDB

@MainActor
final class ProjectsViewModel: ObservableObject {
    @Published var projects: [Project] = []
    @Published var selectedProjectId: String? = nil
    @Published var steps: [ProjectStep] = []
    @Published var supplies: [ProjectSupplyItem] = []
    @Published var error: String?

    private let db: AppDatabase
    private let sync: ProjectSyncRepository
    private let items: ItemsStore
    private var observations: [AnyObject] = []

    init(db: AppDatabase, sync: ProjectSyncRepository, items: ItemsStore) {
        self.db = db
        self.sync = sync
        self.items = items
        startObserving()
        seedIfNeeded()
    }

    var selectedProject: Project? {
        projects.first { $0.id == selectedProjectId }
    }

    var doneSteps: Int { steps.filter(\.done).count }
    var totalSteps: Int { steps.count }

    var progress: Float {
        totalSteps == 0 ? 0 : Float(doneSteps) / Float(totalSteps)
    }

    var progressText: String {
        "\(doneSteps) of \(totalSteps) steps done"
    }

    var budgetText: String {
        guard let p = selectedProject else { return "" }
        return "\(dollars(p.budgetSpentCents)) spent of \(dollars(p.budgetTotalCents))"
    }

    func selectProject(id: String) {
        selectedProjectId = id
        reloadStepsAndSupplies()
    }

    func createProject(name: String, kind: String, startDate: String? = nil, endDate: String? = nil) {
        let project = Project(
            id: UUID().uuidString,
            name: name,
            budgetSpentCents: 0,
            budgetTotalCents: 0,
            kind: kind,
            startDate: startDate,
            endDate: endDate,
            updatedTs: now(),
            deleted: false,
            rowVersion: 0
        )
        do {
            try db.dbQueue.write { dbc in try project.save(dbc) }
            try sync.enqueueMutation(type: "project", id: project.id)
            selectedProjectId = project.id
        } catch {
            self.error = error.localizedDescription
        }
    }

    func toggleStep(_ step: ProjectStep) {
        var updated = step
        updated.done = !step.done
        updated.updatedTs = now()
        do {
            try db.dbQueue.write { dbc in try updated.save(dbc) }
            try sync.enqueueMutation(type: "step", id: step.id)
        } catch {
            self.error = error.localizedDescription
        }
    }

    func addStep(name: String) {
        guard let projectId = selectedProjectId else { return }
        let step = ProjectStep(
            id: UUID().uuidString,
            projectId: projectId,
            name: name,
            note: "",
            done: false,
            orderIdx: Int64(steps.count),
            updatedTs: now(),
            deleted: false,
            rowVersion: 0
        )
        do {
            try db.dbQueue.write { dbc in try step.save(dbc) }
            try sync.enqueueMutation(type: "step", id: step.id)
        } catch {
            self.error = error.localizedDescription
        }
    }

    func addSupply(name: String, quantity: Int64 = 1) {
        guard let projectId = selectedProjectId else { return }
        let supply = ProjectSupplyItem(
            id: UUID().uuidString,
            projectId: projectId,
            name: name,
            quantity: quantity,
            groceryItemId: nil,
            updatedTs: now(),
            deleted: false,
            rowVersion: 0
        )
        do {
            try db.dbQueue.write { dbc in try supply.save(dbc) }
            try sync.enqueueMutation(type: "supply", id: supply.id)
        } catch {
            self.error = error.localizedDescription
        }
    }

    func pushSupplyToGrocery(_ supply: ProjectSupplyItem) {
        let groceryItem = GroceryItem(
            id: UUID().uuidString,
            name: supply.name,
            checked: false,
            quantity: "\(supply.quantity)",
            category: "",
            nameTs: now(),
            checkedTs: now(),
            quantityTs: now(),
            categoryTs: now(),
            updatedTs: now(),
            deleted: false,
            rowVersion: 0
        )
        do {
            try items.addItem(groceryItem)
            var updated = supply
            updated.groceryItemId = groceryItem.id
            updated.updatedTs = now()
            try db.dbQueue.write { dbc in try updated.save(dbc) }
            try sync.enqueueMutation(type: "supply", id: supply.id)
        } catch {
            self.error = error.localizedDescription
        }
    }

    private func startObserving() {
        let projectObs = ValueObservation.tracking { db in
            try Project.filter(Column("deleted") == false).fetchAll(db)
        }
        observations.append(
            projectObs.start(in: db.dbQueue, onError: { _ in }) { [weak self] rows in
                guard let self else { return }
                self.projects = rows
                if self.selectedProjectId == nil, let first = rows.first {
                    self.selectedProjectId = first.id
                    self.reloadStepsAndSupplies()
                }
            }
        )

        let stepObs = ValueObservation.tracking { [weak self] db -> [ProjectStep] in
            guard let id = self?.selectedProjectId else { return [] }
            return try ProjectStep
                .filter(Column("projectId") == id && Column("deleted") == false)
                .order(Column("orderIdx"))
                .fetchAll(db)
        }
        observations.append(
            stepObs.start(in: db.dbQueue, onError: { _ in }) { [weak self] rows in
                self?.steps = rows
            }
        )

        let supplyObs = ValueObservation.tracking { [weak self] db -> [ProjectSupplyItem] in
            guard let id = self?.selectedProjectId else { return [] }
            return try ProjectSupplyItem
                .filter(Column("projectId") == id && Column("deleted") == false)
                .fetchAll(db)
        }
        observations.append(
            supplyObs.start(in: db.dbQueue, onError: { _ in }) { [weak self] rows in
                self?.supplies = rows
            }
        )
    }

    private func reloadStepsAndSupplies() {
        guard let projectId = selectedProjectId else {
            steps = []
            supplies = []
            return
        }
        do {
            steps = try db.dbQueue.read { dbc in
                try ProjectStep
                    .filter(Column("projectId") == projectId && Column("deleted") == false)
                    .order(Column("orderIdx"))
                    .fetchAll(dbc)
            }
            supplies = try db.dbQueue.read { dbc in
                try ProjectSupplyItem
                    .filter(Column("projectId") == projectId && Column("deleted") == false)
                    .fetchAll(dbc)
            }
        } catch {
            self.error = error.localizedDescription
        }
    }

    private func seedIfNeeded() {
        do {
            let count = try db.dbQueue.read { dbc in try Project.fetchCount(dbc) }
            guard count == 0 else { return }
            let ts = now()
            let p1 = Project(id: UUID().uuidString, name: "My Project", budgetSpentCents: 0,
                             budgetTotalCents: 0, kind: "project", startDate: nil, endDate: nil,
                             updatedTs: ts, deleted: false, rowVersion: 0)
            let p2 = Project(id: UUID().uuidString, name: "Family Vacation", budgetSpentCents: 0,
                             budgetTotalCents: 0, kind: "vacation", startDate: nil, endDate: nil,
                             updatedTs: ts, deleted: false, rowVersion: 0)
            try db.dbQueue.write { dbc in
                try p1.save(dbc)
                try p2.save(dbc)
            }
        } catch {
            self.error = error.localizedDescription
        }
    }

    private func now() -> Int64 {
        Int64(Date().timeIntervalSince1970 * 1000)
    }
}
