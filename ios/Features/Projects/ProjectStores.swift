import Foundation
import GRDB

// MARK: - Project

struct Project: Codable, FetchableRecord, PersistableRecord {
    static let databaseTableName = "projects"
    var id: String
    var name: String
    var budgetSpentCents: Int64
    var budgetTotalCents: Int64
    var kind: String
    var startDate: String?
    var endDate: String?
    var updatedTs: Int64
    var deleted: Bool
    var rowVersion: Int64
}

// MARK: - ProjectStep

struct ProjectStep: Codable, FetchableRecord, PersistableRecord {
    static let databaseTableName = "project_steps"
    var id: String
    var projectId: String
    var name: String
    var note: String
    var done: Bool
    var orderIdx: Int64
    var updatedTs: Int64
    var deleted: Bool
    var rowVersion: Int64
}

// MARK: - ProjectSupplyItem

struct ProjectSupplyItem: Codable, FetchableRecord, PersistableRecord {
    static let databaseTableName = "project_supply_items"
    var id: String
    var projectId: String
    var name: String
    var quantity: Int64
    var groceryItemId: String?
    var updatedTs: Int64
    var deleted: Bool
    var rowVersion: Int64
}

// MARK: - Sync support

struct ProjectPendingMutation: Codable, FetchableRecord, PersistableRecord {
    static let databaseTableName = "project_pending_mutations"
    var entityType: String
    var entityId: String
}

struct ProjectSyncState: Codable, FetchableRecord, PersistableRecord {
    static let databaseTableName = "project_sync_state"
    static let singletonId = 0
    var id: Int
    var cursor: Int64
}

// MARK: - DTO conversions

extension Project {
    init(dto: ProjectDto) {
        id = dto.id
        name = dto.name
        budgetSpentCents = dto.budgetSpentCents
        budgetTotalCents = dto.budgetTotalCents
        kind = dto.kind
        startDate = dto.startDate
        endDate = dto.endDate
        updatedTs = dto.updatedTs
        deleted = dto.deleted
        rowVersion = dto.rowVersion
    }

    func toDto() -> ProjectDto {
        ProjectDto(
            id: id,
            name: name,
            budgetSpentCents: budgetSpentCents,
            budgetTotalCents: budgetTotalCents,
            kind: kind,
            startDate: startDate,
            endDate: endDate,
            updatedTs: updatedTs,
            deleted: deleted,
            rowVersion: rowVersion
        )
    }
}

extension ProjectStep {
    init(dto: ProjectStepDto) {
        id = dto.id
        projectId = dto.projectId
        name = dto.name
        note = dto.note
        done = dto.done
        orderIdx = dto.orderIdx
        updatedTs = dto.updatedTs
        deleted = dto.deleted
        rowVersion = dto.rowVersion
    }

    func toDto() -> ProjectStepDto {
        ProjectStepDto(
            id: id,
            projectId: projectId,
            name: name,
            note: note,
            done: done,
            orderIdx: orderIdx,
            updatedTs: updatedTs,
            deleted: deleted,
            rowVersion: rowVersion
        )
    }
}

extension ProjectSupplyItem {
    init(dto: ProjectSupplyItemDto) {
        id = dto.id
        projectId = dto.projectId
        name = dto.name
        quantity = dto.quantity
        groceryItemId = dto.groceryItemId
        updatedTs = dto.updatedTs
        deleted = dto.deleted
        rowVersion = dto.rowVersion
    }

    func toDto() -> ProjectSupplyItemDto {
        ProjectSupplyItemDto(
            id: id,
            projectId: projectId,
            name: name,
            quantity: quantity,
            groceryItemId: groceryItemId,
            updatedTs: updatedTs,
            deleted: deleted,
            rowVersion: rowVersion
        )
    }
}
