import Foundation
import GRDB

final class ProjectSyncRepository {
    private let db: AppDatabase
    private let api: ApiClient

    init(db: AppDatabase, api: ApiClient) {
        self.db = db
        self.api = api
    }

    func enqueueMutation(type entityType: String, id entityId: String) throws {
        try db.dbQueue.write { dbc in
            try ProjectPendingMutation(entityType: entityType, entityId: entityId).save(dbc)
        }
    }

    func sync() async throws -> Int {
        let (cursor, pending) = try await db.dbQueue.read { dbc -> (Int64, [ProjectPendingMutation]) in
            let state = try ProjectSyncState.fetchOne(dbc) ?? ProjectSyncState(id: 0, cursor: 0)
            let mutations = try ProjectPendingMutation.fetchAll(dbc)
            return (state.cursor, mutations)
        }

        let projectIds = pending.filter { $0.entityType == "project" }.map(\.entityId)
        let stepIds = pending.filter { $0.entityType == "step" }.map(\.entityId)
        let supplyIds = pending.filter { $0.entityType == "supply" }.map(\.entityId)

        let (projects, steps, supplies): ([ProjectDto], [ProjectStepDto], [ProjectSupplyItemDto]) =
            try await db.dbQueue.read { dbc in
                let p = try projectIds.compactMap { try Project.fetchOne(dbc, key: $0)?.toDto() }
                let s = try stepIds.compactMap { try ProjectStep.fetchOne(dbc, key: $0)?.toDto() }
                let u = try supplyIds.compactMap { try ProjectSupplyItem.fetchOne(dbc, key: $0)?.toDto() }
                return (p, s, u)
            }

        let request = ProjectSyncRequest(since: cursor, projects: projects, steps: steps, supplies: supplies)
        let response = try await api.syncProjects(request)

        try await db.dbQueue.write { dbc in
            for dto in response.projects {
                let local = try Project.fetchOne(dbc, key: dto.id)
                if dto.updatedTs > (local?.updatedTs ?? -1) {
                    try Project(dto: dto).save(dbc)
                }
            }
            for dto in response.steps {
                let local = try ProjectStep.fetchOne(dbc, key: dto.id)
                if dto.updatedTs > (local?.updatedTs ?? -1) {
                    try ProjectStep(dto: dto).save(dbc)
                }
            }
            for dto in response.supplies {
                let local = try ProjectSupplyItem.fetchOne(dbc, key: dto.id)
                if dto.updatedTs > (local?.updatedTs ?? -1) {
                    try ProjectSupplyItem(dto: dto).save(dbc)
                }
            }
            try ProjectSyncState(id: ProjectSyncState.singletonId, cursor: response.cursor).save(dbc)
            try ProjectPendingMutation.deleteAll(dbc)
        }

        return response.projects.count + response.steps.count + response.supplies.count
    }
}

extension ProjectSyncRepository: Syncable {
    var name: String { "projects" }
}

extension ApiClient {
    func syncProjects(_ req: ProjectSyncRequest) async throws -> ProjectSyncResponse {
        try await send("v1/projects/sync", method: "POST", body: req, as: ProjectSyncResponse.self)
    }
}
