import Foundation
import GRDB

// MARK: - PantryItem

struct PantryItem: Codable, FetchableRecord, PersistableRecord {
    static let databaseTableName = "pantry_items"
    var id: String
    var name: String
    var category: String
    var quantity: String
    var updatedAt: Int64
}

// MARK: - Paper

struct Paper: Codable, FetchableRecord, PersistableRecord {
    static let databaseTableName = "papers"
    var id: String
    var kind: String
    var status: String
    var title: String
    var capturedAt: Int64
}

// MARK: - Request

struct Request: Codable, FetchableRecord, PersistableRecord {
    static let databaseTableName = "requests"
    var id: String
    var text: String
    var requestedBy: String
    var status: String
    var createdAt: Int64
    var updatedTs: Int64
    var deleted: Bool
    var rowVersion: Int64
}

struct RequestPendingMutation: Codable, FetchableRecord, PersistableRecord {
    static let databaseTableName = "request_pending_mutations"
    var id: String
}

struct RequestSyncState: Codable, FetchableRecord, PersistableRecord {
    static let databaseTableName = "requests_sync_state"
    static let singletonId = 0
    var id: Int
    var cursor: Int64
}

// MARK: - Request conversions

extension Request {
    init(dto: RequestDto) {
        id = dto.id
        text = dto.text
        requestedBy = dto.requestedBy
        status = dto.status
        createdAt = dto.updatedTs
        updatedTs = dto.updatedTs
        deleted = dto.deleted
        rowVersion = dto.rowVersion
    }

    func toDto() -> RequestDto {
        RequestDto(
            id: id,
            text: text,
            requestedBy: requestedBy,
            status: status,
            updatedTs: updatedTs,
            deleted: deleted,
            rowVersion: rowVersion
        )
    }
}