import Foundation

struct Reminder: Equatable {
    var id: UUID = UUID()
    var text: String
    var icon: String
}

private let lowStockThreshold = 2
private let pantryCapacity = 15
private let reminderVisibleCap = 3

func buildReminders(pantry: [PantryItem], requests: [Request]) -> [Reminder] {
    let lowStock: [Reminder] = pantry
        .compactMap { item -> Reminder? in
            guard let qty = Double(item.quantity), qty < Double(lowStockThreshold) else { return nil }
            return Reminder(text: "\(item.name) is running low", icon: "cart")
        }
        .prefix(pantryCapacity)
        .map { $0 }

    let openRequests: [Reminder] = requests
        .filter { $0.status != "done" && !$0.deleted }
        .map { Reminder(text: $0.text, icon: "envelope") }

    return Array((lowStock + openRequests).prefix(pantryCapacity))
}
