import Foundation
import GRDB

private let LIST_CAP = 15

private let eventTimeFormatter: DateFormatter = {
    let f = DateFormatter()
    f.dateFormat = "HH:mm"
    return f
}()

func assembleContext(db: AppDatabase) async throws -> String {
    // The async read runs its closure off this task, so the closure builds
    // and returns its own list rather than mutating one captured from here.
    let lines: [String] = try await db.dbQueue.read { dbc in
        var lines: [String] = []

        // Pantry
        let pantry = try PantryItem.fetchAll(dbc)
        if !pantry.isEmpty {
            let capped = pantry.prefix(LIST_CAP)
            var parts = capped.map { "\($0.name) x\($0.quantity)" }
            let overflow = pantry.count - capped.count
            if overflow > 0 { parts.append("+\(overflow) more") }
            lines.append("Pantry: \(parts.joined(separator: ", "))")
        }

        // Groceries
        let groceries = try GroceryItem
            .filter(Column("checked") == false)
            .filter(Column("deleted") == false)
            .fetchAll(dbc)
        if !groceries.isEmpty {
            let capped = groceries.prefix(LIST_CAP)
            var parts = capped.map { $0.name }
            let overflow = groceries.count - capped.count
            if overflow > 0 { parts.append("+\(overflow) more") }
            lines.append("Groceries to buy: \(parts.joined(separator: ", "))")
        }

        // Open tasks
        let tasks = try TaskItem.filter(Column("done") == false).fetchAll(dbc)
        if !tasks.isEmpty {
            let capped = tasks.prefix(LIST_CAP)
            var parts = capped.map { $0.title }
            let overflow = tasks.count - capped.count
            if overflow > 0 { parts.append("+\(overflow) more") }
            lines.append("Open tasks: \(parts.joined(separator: ", "))")
        }

        // Today's events
        let cal = Calendar.current
        let todayStart = cal.startOfDay(for: Date())
        let tomorrowStart = cal.date(byAdding: .day, value: 1, to: todayStart)!
        let todayStartMs = Int64(todayStart.timeIntervalSince1970 * 1000)
        let tomorrowStartMs = Int64(tomorrowStart.timeIntervalSince1970 * 1000)

        let todayEvents = try CalendarEvent
            .filter(Column("deleted") == false)
            .filter(Column("startsAt") >= todayStartMs)
            .filter(Column("startsAt") < tomorrowStartMs)
            .fetchAll(dbc)
        if !todayEvents.isEmpty {
            let capped = todayEvents.prefix(LIST_CAP)
            var parts = capped.map { ev -> String in
                let date = Date(timeIntervalSince1970: TimeInterval(ev.startsAt) / 1000)
                return "\(eventTimeFormatter.string(from: date)) \(ev.title) (\(ev.kind))"
            }
            let overflow = todayEvents.count - capped.count
            if overflow > 0 { parts.append("+\(overflow) more") }
            lines.append("Today's events: \(parts.joined(separator: ", "))")
        }

        // Tonight's dinner
        if let pin = try? DinnerPin.fetchOne(dbc, key: DinnerPin.singleRow),
           let recipe = try? Recipe.fetchOne(dbc, key: pin.recipeId) {
            lines.append("Tonight's dinner: \(recipe.title)")
        }

        // Projects
        let projects = try Project.filter(Column("deleted") == false).fetchAll(dbc)
        if !projects.isEmpty {
            let allSteps = try ProjectStep
                .filter(Column("deleted") == false)
                .filter(Column("done") == false)
                .fetchAll(dbc)
            let allSupplies = try ProjectSupplyItem
                .filter(Column("deleted") == false)
                .fetchAll(dbc)

            lines.append("Projects & trips:")
            for project in projects {
                var header = "- \(project.name) (\(project.kind))"
                if project.kind == "vacation" {
                    if let start = project.startDate, let end = project.endDate {
                        header += ", \(start) - \(end)"
                    }
                }
                lines.append(header)

                let steps = allSteps.filter { $0.projectId == project.id }
                if !steps.isEmpty {
                    let capped = steps.prefix(LIST_CAP)
                    var parts = capped.map { $0.name }
                    let overflow = steps.count - capped.count
                    if overflow > 0 { parts.append("+\(overflow) more") }
                    lines.append("    steps left: \(parts.joined(separator: ", "))")
                }

                let supplies = allSupplies.filter { $0.projectId == project.id }
                if !supplies.isEmpty {
                    let capped = supplies.prefix(LIST_CAP)
                    var parts = capped.map { $0.name }
                    let overflow = supplies.count - capped.count
                    if overflow > 0 { parts.append("+\(overflow) more") }
                    lines.append("    supplies: \(parts.joined(separator: ", "))")
                }
            }
        }

        return lines
    }

    return lines.joined(separator: "\n")
}
