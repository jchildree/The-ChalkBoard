import Foundation
import GRDB

final class HealthLogsSyncRepository {
    private let db: AppDatabase
    private let api: ApiClient

    init(db: AppDatabase, api: ApiClient) {
        self.db = db
        self.api = api
    }

    func enqueueWalk(_ id: String) throws {
        try db.dbQueue.write { dbc in
            try WalkPendingMutation(walkId: id).save(dbc)
        }
    }

    func enqueueWeight(_ id: String) throws {
        try db.dbQueue.write { dbc in
            try WeightPendingMutation(weightId: id).save(dbc)
        }
    }

    func sync() async throws -> Int {
        let (state, pendingWalkIds, pendingWeightIds) = try await db.dbQueue.read {
            dbc -> (HealthLogsSyncState, [String], [String]) in
            let s = try HealthLogsSyncState.fetchOne(dbc)
                ?? HealthLogsSyncState(id: HealthLogsSyncState.singletonId, cursorWalks: 0, cursorWeights: 0)
            let wIds = try WalkPendingMutation.fetchAll(dbc).map(\.walkId)
            let wtIds = try WeightPendingMutation.fetchAll(dbc).map(\.weightId)
            return (s, wIds, wtIds)
        }

        let (walkDtos, weightDtos): ([WalkDto], [WeightDto]) = try await db.dbQueue.read { dbc in
            let w = try pendingWalkIds.compactMap { try WalkEntry.fetchOne(dbc, key: $0)?.toDto() }
            let wt = try pendingWeightIds.compactMap { try WeightEntry.fetchOne(dbc, key: $0)?.toDto() }
            return (w, wt)
        }

        let request = HealthLogsSyncRequest(
            sinceWalks: state.cursorWalks,
            sinceWeights: state.cursorWeights,
            walks: walkDtos,
            weights: weightDtos
        )
        let response = try await api.syncHealthLogs(request)

        try await db.dbQueue.write { dbc in
            for dto in response.walks {
                let local = try WalkEntry.fetchOne(dbc, key: dto.id)
                if dto.updatedTs > (local?.updatedTs ?? -1) {
                    try WalkEntry(dto: dto).save(dbc)
                }
            }
            for dto in response.weights {
                let local = try WeightEntry.fetchOne(dbc, key: dto.id)
                if dto.updatedTs > (local?.updatedTs ?? -1) {
                    try WeightEntry(dto: dto).save(dbc)
                }
            }
            try HealthLogsSyncState(
                id: HealthLogsSyncState.singletonId,
                cursorWalks: response.cursorWalks,
                cursorWeights: response.cursorWeights
            ).save(dbc)
            try WalkPendingMutation.deleteAll(dbc)
            try WeightPendingMutation.deleteAll(dbc)
        }

        return response.walks.count + response.weights.count
    }
}

extension HealthLogsSyncRepository: Syncable {
    var name: String { "health" }
}

extension ApiClient {
    func syncHealthLogs(_ req: HealthLogsSyncRequest) async throws -> HealthLogsSyncResponse {
        try await send("v1/health/logs/sync", method: "POST", body: req, as: HealthLogsSyncResponse.self)
    }

    func postSteps(_ req: HealthStepsRequest) async throws -> HealthStepsResponse {
        try await send("v1/health/steps", method: "POST", body: req, as: HealthStepsResponse.self)
    }
}
