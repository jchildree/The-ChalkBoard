import Foundation

struct RequestDto: Codable {
    var id: String
    var text: String
    var requestedBy: String
    var status: String
    var updatedTs: Int64
    var deleted: Bool
    var rowVersion: Int64
}

struct RequestSyncRequest: Codable {
    var since: Int64
    var mutations: [RequestDto]
}

struct RequestSyncResponse: Codable {
    var cursor: Int64
    var requests: [RequestDto]
}
