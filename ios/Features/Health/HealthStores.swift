import Foundation
import GRDB

// MARK: - WeightEntry

struct WeightEntry: Codable, FetchableRecord, PersistableRecord {
    static let databaseTableName = "weight_entries"
    var id: String
    var weightLbs: Double
    var loggedAt: Int64
    var updatedTs: Int64
    var deleted: Bool
    var rowVersion: Int64
}

// MARK: - WalkEntry

struct WalkEntry: Codable, FetchableRecord, PersistableRecord {
    static let databaseTableName = "walk_entries"
    var id: String
    var day: String
    var miles: Double
    var loggedAt: Int64
    var updatedTs: Int64
    var deleted: Bool
    var rowVersion: Int64
}

// MARK: - Sync support

struct WalkPendingMutation: Codable, FetchableRecord, PersistableRecord {
    static let databaseTableName = "walk_pending_mutations"
    var walkId: String
}

struct WeightPendingMutation: Codable, FetchableRecord, PersistableRecord {
    static let databaseTableName = "weight_pending_mutations"
    var weightId: String
}

struct HealthLogsSyncState: Codable, FetchableRecord, PersistableRecord {
    static let databaseTableName = "health_logs_sync_state"
    static let singletonId = 0
    var id: Int
    var cursorWalks: Int64
    var cursorWeights: Int64
}

// MARK: - DTO conversions

extension WalkEntry {
    init(dto: WalkDto) {
        id = dto.id
        day = dto.day
        miles = dto.miles
        loggedAt = dto.loggedAt
        updatedTs = dto.updatedTs
        deleted = dto.deleted
        rowVersion = dto.rowVersion
    }

    func toDto() -> WalkDto {
        WalkDto(id: id, day: day, miles: miles, loggedAt: loggedAt,
                updatedTs: updatedTs, deleted: deleted, rowVersion: rowVersion)
    }
}

extension WeightEntry {
    init(dto: WeightDto) {
        id = dto.id
        weightLbs = dto.weightLbs
        loggedAt = dto.loggedAt
        updatedTs = dto.updatedTs
        deleted = dto.deleted
        rowVersion = dto.rowVersion
    }

    func toDto() -> WeightDto {
        WeightDto(id: id, weightLbs: weightLbs, loggedAt: loggedAt,
                  updatedTs: updatedTs, deleted: deleted, rowVersion: rowVersion)
    }
}
