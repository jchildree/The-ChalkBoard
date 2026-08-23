import Foundation

struct ProjectDto: Codable {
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

struct ProjectStepDto: Codable {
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

struct ProjectSupplyItemDto: Codable {
    var id: String
    var projectId: String
    var name: String
    var quantity: Int64
    var groceryItemId: String?
    var updatedTs: Int64
    var deleted: Bool
    var rowVersion: Int64
}

struct ProjectSyncRequest: Codable {
    var since: Int64
    var projects: [ProjectDto]
    var steps: [ProjectStepDto]
    var supplies: [ProjectSupplyItemDto]
}

struct ProjectSyncResponse: Codable {
    var cursor: Int64
    var projects: [ProjectDto]
    var steps: [ProjectStepDto]
    var supplies: [ProjectSupplyItemDto]
}
