import Foundation

extension RecipeDto {
    var ingredientLines: [String] { RecipeDto.splitLines(ingredients) }
    var stepLines: [String] { RecipeDto.splitLines(steps) }
    var allergenList: [String] {
        allergens.split(separator: ",").map { $0.trimmingCharacters(in: .whitespaces) }.filter { !$0.isEmpty }
    }

    static func splitLines(_ s: String) -> [String] {
        s.split(whereSeparator: \.isNewline).map { $0.trimmingCharacters(in: .whitespaces) }.filter { !$0.isEmpty }
    }

    static func join(_ lines: [String]) -> String { lines.joined(separator: "\n") }
}
