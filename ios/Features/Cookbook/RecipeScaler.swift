import Foundation

func scaleParsed(_ parsed: ParsedRecipeDto, factor: Double) -> ParsedRecipeDto {
    guard factor > 0 else { return parsed }
    var scaled = parsed
    scaled.ingredients = parsed.ingredients.map {
        var i = $0; i.quantity = $0.quantity * factor; return i
    }
    scaled.cookware = parsed.cookware.map {
        var c = $0; c.quantity = $0.quantity * factor; return c
    }
    return scaled
}
