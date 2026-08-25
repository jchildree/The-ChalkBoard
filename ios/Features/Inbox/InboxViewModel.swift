import Foundation
import GRDB

@MainActor
final class InboxViewModel: ObservableObject {
    @Published var pantryItems: [PantryItem] = []
    @Published var papers: [Paper] = []
    @Published var requests: [Request] = []
    @Published var ocrDraft: [OcrLineItem] = []
    @Published var scanning = false
    @Published var error: String?

    private let db: AppDatabase
    private let sync: RequestSyncRepository
    private let api: ApiClient
    private let items: ItemsStore
    private var observations: [AnyObject] = []

    init(db: AppDatabase, sync: RequestSyncRepository, api: ApiClient, items: ItemsStore) {
        self.db = db
        self.sync = sync
        self.api = api
        self.items = items
        startObserving()
    }

    private func startObserving() {
        let pantryObs = ValueObservation.tracking { db in
            try PantryItem.fetchAll(db)
        }
        let paperObs = ValueObservation.tracking { db in
            try Paper.fetchAll(db)
        }
        let requestObs = ValueObservation.tracking { db in
            try Request.filter(Column("deleted") == false).fetchAll(db)
        }

        observations.append(
            pantryObs.start(in: db.dbQueue, onError: { _ in }) { [weak self] items in
                self?.pantryItems = items
            }
        )
        observations.append(
            paperObs.start(in: db.dbQueue, onError: { _ in }) { [weak self] items in
                self?.papers = items
            }
        )
        observations.append(
            requestObs.start(in: db.dbQueue, onError: { _ in }) { [weak self] items in
                self?.requests = items
            }
        )
    }

    func addPantry(name: String, category: String, quantity: String) {
        let item = PantryItem(
            id: UUID().uuidString,
            name: name,
            category: category,
            quantity: quantity,
            updatedAt: now()
        )
        save { try item.save($0) }
    }

    func scanReceipt(imageData: Data, mediaType: String) async {
        scanning = true
        defer { scanning = false }
        do {
            let b64 = imageData.base64EncodedString()
            let response = try await api.scanReceipt(OcrRequest(imageBase64: b64, mediaType: mediaType))
            ocrDraft = response.items.map { $0.toDomain() }
        } catch {
            self.error = error.localizedDescription
        }
    }

    func restockFromDraft() {
        let draft = ocrDraft
        let ts = now()
        do {
            let current = try db.dbQueue.read { dbc in try PantryItem.fetchAll(dbc) }
            let updated = restockPantry(current: current, draft: draft, ts: ts, idGen: { UUID().uuidString })
            try db.dbQueue.write { dbc in
                for item in updated { try item.save(dbc) }
            }
            ocrDraft = []
        } catch {
            self.error = error.localizedDescription
        }
    }

    func addPaper(title: String, kind: String) {
        let paper = Paper(
            id: UUID().uuidString,
            kind: kind,
            status: "PENDING",
            title: title,
            capturedAt: now()
        )
        save { try paper.save($0) }
    }

    func addRequest(text: String, requestedBy: String) {
        let req = Request(
            id: UUID().uuidString,
            text: text,
            requestedBy: requestedBy,
            status: "PENDING",
            createdAt: now(),
            updatedTs: now(),
            deleted: false,
            rowVersion: 0
        )
        do {
            try sync.enqueue(req)
        } catch {
            self.error = error.localizedDescription
        }
    }

    func approveRequest(_ request: Request) {
        let groceryItem = GroceryItem(
            id: UUID().uuidString,
            name: request.text,
            checked: false,
            quantity: "1",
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
        } catch {
            self.error = error.localizedDescription
        }
        setRequestStatus(request, status: "APPROVED")
    }

    func declineRequest(_ request: Request) {
        setRequestStatus(request, status: "DECLINED")
    }

    private func setRequestStatus(_ request: Request, status: String) {
        var updated = request
        updated.status = status
        updated.updatedTs = now()
        do {
            try sync.enqueue(updated)
        } catch {
            self.error = error.localizedDescription
        }
    }

    private func save(_ block: (GRDB.Database) throws -> Void) {
        do {
            try db.dbQueue.write(block)
        } catch {
            self.error = error.localizedDescription
        }
    }

    private func now() -> Int64 {
        Int64(Date().timeIntervalSince1970 * 1000)
    }
}
