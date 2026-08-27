import Foundation

struct WalkWeek {
    let walks: Int
    let totalMiles: Double
}

// Day strings are ISO-8601 "yyyy-MM-dd". today/weekStart are passed in (no clock reads).
func currentStreak(days: [String], today: String) -> Int {
    let walked = Set(days)
    let anchor: String
    if walked.contains(today) {
        anchor = today
    } else if let yesterday = isoDay(today, offsetBy: -1), walked.contains(yesterday) {
        anchor = yesterday
    } else {
        return 0
    }
    var count = 0
    var cursor = anchor
    while walked.contains(cursor) {
        count += 1
        guard let prev = isoDay(cursor, offsetBy: -1) else { break }
        cursor = prev
    }
    return count
}

func weekSummary(days: [String], miles: [Double], weekStart: String) -> WalkWeek {
    guard let weekEnd = isoDay(weekStart, offsetBy: 6) else { return WalkWeek(walks: 0, totalMiles: 0) }
    var walkCount = 0
    var total = 0.0
    let n = min(days.count, miles.count)
    for i in 0..<n {
        let d = days[i]
        if d >= weekStart && d <= weekEnd {
            walkCount += 1
            total += miles[i]
        }
    }
    return WalkWeek(walks: walkCount, totalMiles: total)
}

private let isoFormatter: DateFormatter = {
    let f = DateFormatter()
    f.dateFormat = "yyyy-MM-dd"
    f.timeZone = TimeZone(identifier: "UTC")
    return f
}()

private func isoDay(_ day: String, offsetBy days: Int) -> String? {
    guard let date = isoFormatter.date(from: day) else { return nil }
    let shifted = Calendar.current.date(byAdding: .day, value: days, to: date)!
    return isoFormatter.string(from: shifted)
}
