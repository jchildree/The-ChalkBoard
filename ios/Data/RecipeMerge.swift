import Foundation

enum RecipeMerge {
    static func winner(local: RecipeDto?, server: RecipeDto) -> RecipeDto {
        guard let local else { return server }
        return server.updatedTs > local.updatedTs ? server : local
    }

    static func serverHasCaughtUp(local: RecipeDto, server: RecipeDto?) -> Bool {
        guard let server else { return false }
        return server.updatedTs >= local.updatedTs
    }
}
