import Foundation
import GRDB

extension ApiClient {
    func syncRecipes(_ req: RecipeSyncRequest) async throws -> RecipeSyncResponse {
        try await send("v1/recipes/sync", method: "POST", body: req, as: RecipeSyncResponse.self)
    }
}

final class RecipeSyncRepository {
    private let db: AppDatabase
    private let api: ApiClient

    init(db: AppDatabase, api: ApiClient) {
        self.db = db
        self.api = api
    }

    func enqueue(_ recipe: RecipeDto) throws {
        try db.dbQueue.write { dbc in
            try Recipe(dto: recipe).save(dbc)
            try RecipePendingMutation(recipeId: recipe.id).save(dbc)
        }
    }

    func recipes() throws -> [RecipeDto] {
        try db.dbQueue.read { dbc in
            try Recipe.fetchAll(dbc).map { $0.toDto() }
        }
    }

    @discardableResult
    func sync() async throws -> Int {
        let (since, mutations) = try await db.dbQueue.read { dbc -> (Int64, [RecipeDto]) in
            let cursor = try RecipeSyncState.fetchOne(dbc)?.cursor ?? 0
            let pendingIds = try RecipePendingMutation.fetchAll(dbc).map(\.recipeId)
            let muts = try pendingIds.compactMap { try Recipe.fetchOne(dbc, key: $0)?.toDto() }
            return (cursor, muts)
        }

        let response = try await api.syncRecipes(RecipeSyncRequest(since: since, mutations: mutations))

        try await db.dbQueue.write { dbc in
            for serverDto in response.recipes {
                let local = try Recipe.fetchOne(dbc, key: serverDto.id)?.toDto()
                let winner = RecipeMerge.winner(local: local, server: serverDto)
                try Recipe(dto: winner).save(dbc)

                if RecipeMerge.serverHasCaughtUp(local: local ?? serverDto, server: serverDto) {
                    try RecipePendingMutation.deleteOne(dbc, key: serverDto.id)
                }
            }
            try RecipeSyncState(id: RecipeSyncState.singletonId, cursor: response.cursor).save(dbc)
        }
        return response.recipes.count
    }
}
