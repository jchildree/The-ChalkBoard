import Foundation

func restockPantry(
    current: [PantryItem],
    draft: [OcrLineItem],
    ts: Int64,
    idGen: () -> String
) -> [PantryItem] {
    var byName: [String: PantryItem] = Dictionary(
        uniqueKeysWithValues: current.map { ($0.name.lowercased(), $0) }
    )
    for item in draft {
        let key = item.name.lowercased()
        if var existing = byName[key] {
            existing.quantity = item.quantity
            existing.updatedAt = ts
            byName[key] = existing
        } else {
            byName[key] = PantryItem(
                id: idGen(),
                name: item.name,
                category: "",
                quantity: item.quantity,
                updatedAt: ts
            )
        }
    }
    return Array(byName.values)
}
