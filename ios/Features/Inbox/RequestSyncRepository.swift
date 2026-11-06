import Foundation
import GRDB

final class RequestSyncRepository {
    private let db: AppDatabase
    private let api: ApiClient

    init(db: AppDatabase, api: ApiClient) {
        self.db = db
        self.api = api
    }

    func enqueue(_ request: Request) throws {
        try db.dbQueue.write { dbc in
            try request.save(dbc)
            try RequestPendingMutation(id: request.id).save(dbc)
        }
    }

    func requests() throws -> [Request] {
        try db.dbQueue.read { dbc in
            try Request.fetchAll(dbc)
        }
    }

    func sync() async throws -> Int {
        let (cursor, pendingIds) = try await db.dbQueue.read { dbc -> (Int64, [String]) in
            let state = try RequestSyncState.fetchOne(dbc) ?? RequestSyncState(id: 0, cursor: 0)
            let ids = try RequestPendingMutation.fetchAll(dbc).map(\.id)
            return (state.cursor, ids)
        }

        let mutations: [RequestDto] = try await db.dbQueue.read { dbc in
            try pendingIds.compactMap { try Request.fetchOne(dbc, key: $0)?.toDto() }
        }

        let response = try await api.syncRequests(RequestSyncRequest(since: cursor, mutations: mutations))

        try await db.dbQueue.write { dbc in
            for dto in response.requests {
                let local = try Request.fetchOne(dbc, key: dto.id)
                if dto.updatedTs > (local?.updatedTs ?? -1) {
                    try Request(dto: dto).save(dbc)
                }
            }
            try RequestSyncState(id: RequestSyncState.singletonId, cursor: response.cursor).save(dbc)
            for id in pendingIds {
                try RequestPendingMutation.deleteOne(dbc, key: id)
            }
        }

        return response.requests.count
    }
}

extension RequestSyncRepository: Syncable {
    var name: String { "requests" }
}

extension ApiClient {
    func syncRequests(_ req: RequestSyncRequest) async throws -> RequestSyncResponse {
        try await send("v1/requests/sync", method: "POST", body: req, as: RequestSyncResponse.self)
    }
}
