import Foundation

enum RecipeMerge {
    static func winner(local: RecipeDto?, server: RecipeDto) -> RecipeDto {
        guard let local else { return server }
        var winner = server.updatedTs > local.updatedTs ? server : local
        // Content is last-write-wins, but the row version only moves forward, so
        // a local edit the server has acknowledged picks up the server's version
        // (the same rule as Android's ItemMerge).
        winner.rowVersion = max(local.rowVersion, server.rowVersion)
        return winner
    }

    static func serverHasCaughtUp(local: RecipeDto, server: RecipeDto?) -> Bool {
        guard let server else { return false }
        return server.updatedTs >= local.updatedTs
    }
}
