import Foundation
import GRDB

extension ApiClient {
    func syncMealPlan(_ req: MealPlanSyncRequest) async throws -> MealPlanSyncResponse {
        try await send("v1/meal-plan/sync", method: "POST", body: req, as: MealPlanSyncResponse.self)
    }

    func mealPlanShoppingList(_ req: MealPlanShoppingListRequest) async throws -> AggregateResponse {
        try await send("v1/meal-plan/shopping-list", method: "POST", body: req, as: AggregateResponse.self)
    }
}

final class MealPlanRepository {
    private let db: AppDatabase
    private let api: ApiClient

    init(db: AppDatabase, api: ApiClient) {
        self.db = db
        self.api = api
    }

    func entries() throws -> [MealPlanEntry] {
        try db.dbQueue.read { dbc in
            try MealPlanEntry.filter(Column("deleted") == false).fetchAll(dbc)
        }
    }

    func save(_ entry: MealPlanEntry) throws {
        try db.dbQueue.write { dbc in
            try entry.save(dbc)
        }
    }

    func delete(id: String) throws {
        try db.dbQueue.write { dbc in
            _ = try MealPlanEntry.deleteOne(dbc, key: id)
        }
    }

    func sync() async throws {
        let (cursor, pending) = try await db.dbQueue.read { dbc -> (Int64, [MealPlanEntryDto]) in
            let c = try MealPlanSyncState.fetchOne(dbc, key: MealPlanSyncState.singletonId)?.cursor ?? 0
            let all = try MealPlanEntry.fetchAll(dbc)
            let muts = all.filter { $0.rowVersion == 0 }.map { $0.toDto() }
            return (c, muts)
        }

        let response = try await api.syncMealPlan(MealPlanSyncRequest(since: cursor, mutations: pending))

        try await db.dbQueue.write { dbc in
            for dto in response.entries {
                try MealPlanEntry(dto: dto).save(dbc)
            }
            try MealPlanSyncState(id: MealPlanSyncState.singletonId, cursor: response.cursor).save(dbc)
        }
    }

    func shoppingList(startDate: String, endDate: String) async throws -> AggregateResponse {
        try await api.mealPlanShoppingList(
            MealPlanShoppingListRequest(startDate: startDate, endDate: endDate)
        )
    }
}

private extension MealPlanEntry {
    init(dto: MealPlanEntryDto) {
        self.init(
            id: dto.id,
            recipeId: dto.recipeId,
            plannedDate: dto.plannedDate,
            mealType: dto.mealType,
            servings: dto.servings,
            updatedTs: dto.updatedTs,
            deleted: dto.deleted,
            rowVersion: dto.rowVersion
        )
    }

    func toDto() -> MealPlanEntryDto {
        MealPlanEntryDto(
            id: id,
            recipeId: recipeId,
            plannedDate: plannedDate,
            mealType: mealType,
            servings: servings,
            updatedTs: updatedTs,
            deleted: deleted,
            rowVersion: rowVersion
        )
    }
}
