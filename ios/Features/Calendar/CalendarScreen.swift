import SwiftUI

struct CalendarScreen: View {
    @StateObject private var calVM: CalendarViewModel
    @StateObject private var taskVM: TasksViewModel

    init(repo: CalendarSyncRepository, db: AppDatabase) {
        _calVM = StateObject(wrappedValue: CalendarViewModel(repo: repo))
        _taskVM = StateObject(wrappedValue: TasksViewModel(db: db))
    }

    @State private var tab = 0
    @State private var visibleMonth = Calendar.current.dateComponents([.year, .month], from: Date())
    @State private var selectedDay = Calendar.current.startOfDay(for: Date())
    @State private var showForm = false
    @State private var detailId: String? = nil

    var body: some View {
        if let detailEvent = calVM.events.first(where: { $0.id == detailId }) {
            AppointmentDetail(event: detailEvent, onBack: { detailId = nil })
        } else {
            ScrollView {
                VStack(alignment: .leading, spacing: 14) {
                    Text("Calendar")
                        .font(ChalkText.headline)
                        .foregroundColor(Chalk.ink)

                    SegmentedControl(selected: $tab, options: ["Calendar", "Tasks & reminders"])

                    if tab == 1 {
                        TasksSegmentView(viewModel: taskVM)
                    } else {
                        GoogleSyncRow()

                        MonthGridView(
                            visibleMonth: $visibleMonth,
                            selectedDay: $selectedDay,
                            eventDays: Set(calVM.events.map { startOfDay($0.startsAt) })
                        )

                        Button { showForm.toggle() } label: {
                            Text(showForm ? "Close" : "Add event")
                                .font(ChalkText.labelLarge)
                                .foregroundColor(.white)
                                .frame(maxWidth: .infinity)
                                .frame(minHeight: 44)
                        }
                        .background(Chalk.purple)
                        .clipShape(Capsule())

                        if showForm {
                            AddEventForm(day: selectedDay) { title, startsAt, endsAt, priority, kind, isAppt, provider, driver, prep in
                                calVM.addEvent(
                                    title: title, startsAt: startsAt, endsAt: endsAt,
                                    priority: priority, kind: kind, isAppointment: isAppt,
                                    provider: provider, driver: driver, prepNotes: prep
                                )
                                showForm = false
                            }
                        }

                        AgendaView(events: calVM.events, onOpen: { detailId = $0 })
                    }
                }
                .padding(.horizontal, 18)
                .padding(.vertical, 12)
            }
        }
    }
}

// MARK: - Segmented control

private struct SegmentedControl: View {
    @Binding var selected: Int
    let options: [String]

    var body: some View {
        HStack(spacing: 4) {
            ForEach(options.indices, id: \.self) { i in
                let active = i == selected
                Button { selected = i } label: {
                    Text(options[i])
                        .font(ChalkText.labelLarge)
                        .foregroundColor(active ? .white : Chalk.purpleText)
                        .frame(maxWidth: .infinity)
                        .frame(minHeight: 44)
                }
                .background(active ? Chalk.purple : Color.clear)
                .clipShape(Capsule())
            }
        }
        .padding(4)
        .background(Chalk.purpleWash)
        .clipShape(RoundedRectangle(cornerRadius: 22))
    }
}

// MARK: - Google sync placeholder

private struct GoogleSyncRow: View {
    var body: some View {
        HStack(spacing: 12) {
            Circle().fill(Chalk.border).frame(width: 8, height: 8)
            VStack(alignment: .leading, spacing: 2) {
                Text("Connect Google Calendar")
                    .font(ChalkText.bodyMedium)
                    .foregroundColor(Chalk.ink)
                Text("Not connected")
                    .font(ChalkText.labelSmall)
                    .foregroundColor(Chalk.purpleText)
            }
            Spacer()
            Text(">").foregroundColor(Chalk.purple).font(.system(size: 18))
        }
        .frame(minHeight: 44)
        .padding(12)
        .background(Color.white)
        .overlay(RoundedRectangle(cornerRadius: 14).stroke(Chalk.border, lineWidth: 1))
        // ponytail: inert until /v1/google/connect OAuth flow lands.
        .onTapGesture {}
    }
}

// MARK: - Month grid

private struct MonthGridView: View {
    @Binding var visibleMonth: DateComponents
    @Binding var selectedDay: Date
    let eventDays: Set<Date>

    private let cal = Calendar.current

    private var monthStart: Date { cal.date(from: visibleMonth) ?? Date() }

    private var monthLabel: String {
        let fmt = DateFormatter()
        fmt.dateFormat = "MMMM yyyy"
        return fmt.string(from: monthStart)
    }

    private var cells: [Date?] {
        let first = monthStart
        let leading = cal.component(.weekday, from: first) - 1
        let daysInMonth = cal.range(of: .day, in: .month, for: first)!.count
        var result: [Date?] = Array(repeating: nil, count: leading)
        for d in 1...daysInMonth {
            result.append(cal.date(byAdding: .day, value: d - 1, to: first))
        }
        while result.count % 7 != 0 { result.append(nil) }
        return result
    }

    var body: some View {
        VStack(spacing: 8) {
            HStack {
                Button { step(-1) } label: {
                    Text("<").foregroundColor(Chalk.purple).font(.system(size: 18))
                        .frame(width: 44, height: 44)
                }
                Spacer()
                Text(monthLabel).font(ChalkText.bodyMedium).foregroundColor(Chalk.ink)
                Spacer()
                Button { step(1) } label: {
                    Text(">").foregroundColor(Chalk.purple).font(.system(size: 18))
                        .frame(width: 44, height: 44)
                }
            }

            HStack {
                ForEach(["S","M","T","W","T","F","S"], id: \.self) { d in
                    Text(d).font(ChalkText.labelSmall).foregroundColor(Chalk.purpleText)
                        .frame(maxWidth: .infinity)
                }
            }

            let weeks = cells.chunked(into: 7)
            ForEach(weeks.indices, id: \.self) { wi in
                HStack(spacing: 0) {
                    ForEach(0..<7, id: \.self) { di in
                        let day = weeks[wi][di]
                        DayCellView(
                            day: day,
                            selected: day.map { cal.isDate($0, inSameDayAs: selectedDay) } ?? false,
                            hasEvent: day.map { eventDays.contains(cal.startOfDay(for: $0)) } ?? false,
                            onTap: { if let d = day { selectedDay = d } }
                        )
                        .frame(maxWidth: .infinity)
                    }
                }
            }
        }
        .padding(12)
        .background(Color.white)
        .overlay(RoundedRectangle(cornerRadius: 14).stroke(Chalk.border, lineWidth: 1))
    }

    private func step(_ delta: Int) {
        var dc = visibleMonth
        dc.month = (dc.month ?? 1) + delta
        if let normalized = cal.date(from: dc) {
            visibleMonth = cal.dateComponents([.year, .month], from: normalized)
        }
    }
}

private struct DayCellView: View {
    let day: Date?
    let selected: Bool
    let hasEvent: Bool
    let onTap: () -> Void

    var body: some View {
        Button(action: onTap) {
            VStack(spacing: 2) {
                if let d = day {
                    Text("\(Calendar.current.component(.day, from: d))")
                        .font(ChalkText.labelSmall)
                        .foregroundColor(selected ? .white : Chalk.ink)
                    Circle()
                        .fill(hasEvent ? (selected ? Color.white : Chalk.purple) : Color.clear)
                        .frame(width: 5, height: 5)
                }
            }
            .frame(minHeight: 44)
            .background(selected ? Chalk.purple : Color.clear)
            .clipShape(RoundedRectangle(cornerRadius: 10))
            .padding(2)
        }
        .disabled(day == nil)
    }
}

// MARK: - Agenda

private struct AgendaView: View {
    let events: [CalendarEvent]
    let onOpen: (String) -> Void

    private var grouped: [(String, [CalendarEvent])] {
        let cal = Calendar.current
        let today = cal.startOfDay(for: Date())
        let tomorrow = cal.date(byAdding: .day, value: 1, to: today)!
        let sorted = events.sorted { $0.startsAt < $1.startsAt }
        let byDay = Dictionary(grouping: sorted) { e -> Date in
            cal.startOfDay(for: Date(timeIntervalSince1970: Double(e.startsAt) / 1000))
        }
        return byDay.keys.sorted().map { day in
            let header: String
            if cal.isDate(day, inSameDayAs: today) {
                header = "TODAY"
            } else if cal.isDate(day, inSameDayAs: tomorrow) {
                header = "TOMORROW"
            } else {
                let fmt = DateFormatter()
                fmt.dateFormat = "EEE M/d"
                header = fmt.string(from: day).uppercased()
            }
            return (header, byDay[day]!)
        }
    }

    var body: some View {
        if grouped.isEmpty {
            HStack {
                Text("No events yet.")
                    .font(ChalkText.bodyMedium)
                    .foregroundColor(Chalk.purpleText)
                    .padding(16)
                Spacer()
            }
            .background(Color.white)
            .overlay(RoundedRectangle(cornerRadius: 14).stroke(Chalk.border, lineWidth: 1))
        } else {
            VStack(alignment: .leading, spacing: 10) {
                ForEach(grouped, id: \.0) { header, dayEvents in
                    Text(header)
                        .font(ChalkText.labelSmall)
                        .foregroundColor(Chalk.ink)
                    ForEach(dayEvents, id: \.id) { event in
                        EventRowView(event: event, onTap: {
                            if event.isAppointment { onOpen(event.id) }
                        })
                    }
                }
            }
        }
    }
}

private struct EventRowView: View {
    let event: CalendarEvent
    let onTap: () -> Void

    private var accent: Color {
        if event.isAppointment { return Chalk.warn }
        if event.priority >= 1 { return Chalk.purple }
        if event.kind == "meal" { return Chalk.success }
        return Chalk.purpleText
    }

    var body: some View {
        Button(action: onTap) {
            HStack(spacing: 0) {
                RoundedRectangle(cornerRadius: 50)
                    .fill(accent)
                    .frame(width: 5, height: 52)
                    .padding(.vertical, 6)
                VStack(alignment: .leading, spacing: 2) {
                    HStack {
                        Text(event.title)
                            .font(ChalkText.bodyMedium)
                            .foregroundColor(Chalk.ink)
                            .frame(maxWidth: .infinity, alignment: .leading)
                        if event.autoShifted { AutoShiftedPill() }
                    }
                    Text("\(timeLabel(event.startsAt)) - \(timeLabel(event.endsAt))")
                        .font(ChalkText.labelSmall)
                        .foregroundColor(Chalk.purple)
                    if event.isAppointment && !event.provider.isEmpty {
                        Text(event.provider)
                            .font(ChalkText.labelSmall)
                            .foregroundColor(Chalk.purpleText)
                    }
                }
                .padding(12)
            }
            .frame(minHeight: 44)
            .background(Color.white)
            .overlay(RoundedRectangle(cornerRadius: 14).stroke(Chalk.border, lineWidth: 1))
        }
        .buttonStyle(.plain)
    }
}

private struct AutoShiftedPill: View {
    var body: some View {
        Text("AUTO-SHIFTED")
            .font(.system(size: 10, weight: .bold))
            .tracking(1)
            .foregroundColor(.white)
            .padding(.horizontal, 8)
            .padding(.vertical, 3)
            .background(Chalk.warn)
            .clipShape(Capsule())
    }
}

// MARK: - Appointment detail

private struct AppointmentDetail: View {
    let event: CalendarEvent
    let onBack: () -> Void

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 14) {
                Button(action: onBack) {
                    Text("< Back").font(ChalkText.labelLarge).foregroundColor(Chalk.purple)
                }
                VStack(alignment: .leading, spacing: 4) {
                    HStack {
                        Text(event.title)
                            .font(ChalkText.headline)
                            .foregroundColor(Chalk.ink)
                            .frame(maxWidth: .infinity, alignment: .leading)
                        if event.autoShifted { AutoShiftedPill() }
                    }
                    Text("\(dayLabel(event.startsAt)) - \(timeLabel(event.startsAt)) to \(timeLabel(event.endsAt))")
                        .font(ChalkText.labelSmall)
                        .foregroundColor(Chalk.purple)
                }
                DetailField(label: "PROVIDER", value: event.provider)
                DetailField(label: "DRIVER", value: event.driver)
                DetailField(label: "PREP NOTES", value: event.prepNotes)
            }
            .padding(.horizontal, 18)
            .padding(.vertical, 12)
        }
    }
}

private struct DetailField: View {
    let label: String
    let value: String
    var body: some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(label).font(ChalkText.labelSmall).foregroundColor(Chalk.purpleText)
            Text(value.isEmpty ? "-" : value).font(ChalkText.bodyMedium).foregroundColor(Chalk.ink)
        }
    }
}

// MARK: - Add event form

private struct AddEventForm: View {
    let day: Date
    let onAdd: (String, Int64, Int64, Int64, String, Bool, String, String, String) -> Void

    @State private var title = ""
    @State private var startText = "09:00"
    @State private var endText = "10:00"
    @State private var high = false
    @State private var isAppointment = false
    @State private var provider = ""
    @State private var driver = ""
    @State private var prep = ""

    private var startTime: (Int, Int)? { parseHHMM(startText) }
    private var endTime: (Int, Int)? { parseHHMM(endText) }
    private var valid: Bool {
        guard !title.trimmingCharacters(in: .whitespaces).isEmpty,
              let s = startTime, let e = endTime
        else { return false }
        return (e.0 * 60 + e.1) > (s.0 * 60 + s.1)
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            let dc = Calendar.current.dateComponents([.month, .day], from: day)
            Text("New event on \(dc.month ?? 1)/\(dc.day ?? 1)")
                .font(ChalkText.bodyMedium).foregroundColor(Chalk.ink)

            FormField(label: "Title", text: $title)
            HStack(spacing: 10) {
                FormField(label: "Start (HH:MM)", text: $startText).frame(maxWidth: .infinity)
                FormField(label: "End (HH:MM)", text: $endText).frame(maxWidth: .infinity)
            }
            ToggleRow(label: "High priority", checked: $high)
            ToggleRow(label: "Appointment", checked: $isAppointment)
            if isAppointment {
                FormField(label: "Provider", text: $provider)
                FormField(label: "Driver", text: $driver)
                FormField(label: "Prep notes", text: $prep)
            }

            Button {
                guard valid, let s = startTime, let e = endTime else { return }
                let base = Int64(Calendar.current.startOfDay(for: day).timeIntervalSince1970 * 1000)
                let startsAt = base + Int64(s.0 * 60 + s.1) * 60_000
                let endsAt   = base + Int64(e.0 * 60 + e.1) * 60_000
                onAdd(
                    title.trimmingCharacters(in: .whitespaces),
                    startsAt, endsAt,
                    high ? 1 : 0,
                    isAppointment ? "appointment" : "normal",
                    isAppointment,
                    provider.trimmingCharacters(in: .whitespaces),
                    driver.trimmingCharacters(in: .whitespaces),
                    prep.trimmingCharacters(in: .whitespaces)
                )
            } label: {
                Text("Save event")
                    .font(ChalkText.labelLarge)
                    .foregroundColor(valid ? .white : Chalk.purpleText)
                    .frame(maxWidth: .infinity)
                    .frame(minHeight: 44)
            }
            .background(valid ? Chalk.purple : Chalk.purpleWash)
            .clipShape(Capsule())
            .disabled(!valid)
        }
        .padding(14)
        .background(Color.white)
        .overlay(RoundedRectangle(cornerRadius: 14).stroke(Chalk.border, lineWidth: 1))
    }
}

private struct FormField: View {
    let label: String
    @Binding var text: String
    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            Text(label).font(ChalkText.labelSmall).foregroundColor(Chalk.purpleText)
            TextField("", text: $text)
                .font(ChalkText.bodyMedium)
                .foregroundColor(Chalk.ink)
                .frame(minHeight: 44)
                .padding(.horizontal, 12)
                .background(Chalk.inputBg)
                .overlay(RoundedRectangle(cornerRadius: 10).stroke(Chalk.inputBorder, lineWidth: 1))
        }
    }
}

private struct ToggleRow: View {
    let label: String
    @Binding var checked: Bool
    var body: some View {
        Button { checked.toggle() } label: {
            HStack(spacing: 10) {
                RoundedRectangle(cornerRadius: 6)
                    .fill(checked ? Chalk.purple : Chalk.purpleWash)
                    .frame(width: 22, height: 22)
                    .overlay(
                        checked
                            ? Text("x").foregroundColor(.white).font(.system(size: 12, weight: .bold))
                            : nil
                    )
                Text(label).font(ChalkText.bodyMedium).foregroundColor(Chalk.ink)
                Spacer()
            }
            .frame(minHeight: 44)
        }
        .buttonStyle(.plain)
    }
}

// MARK: - Tasks segment

private struct TasksSegmentView: View {
    @ObservedObject var viewModel: TasksViewModel
    @State private var input = ""

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            Text("Personal tasks and automatic reminders from around the house.")
                .font(ChalkText.bodyMedium)
                .foregroundColor(Chalk.purpleText)

            if !viewModel.reminders.isEmpty {
                VStack(alignment: .leading, spacing: 6) {
                    Text("REMINDERS").font(ChalkText.labelSmall).foregroundColor(Chalk.purpleText)
                    ForEach(viewModel.reminders, id: \.self) { r in
                        Text(r)
                            .font(ChalkText.labelSmall)
                            .foregroundColor(Chalk.warn)
                            .padding(.horizontal, 12)
                            .padding(.vertical, 10)
                            .frame(maxWidth: .infinity, alignment: .leading)
                            .background(Chalk.errorWash)
                            .clipShape(RoundedRectangle(cornerRadius: 10))
                    }
                }
            }

            HStack(spacing: 8) {
                TextField("Add a task", text: $input)
                    .font(ChalkText.bodyMedium)
                    .foregroundColor(Chalk.ink)
                    .frame(minHeight: 44)
                    .padding(.horizontal, 12)
                    .background(Chalk.inputBg)
                    .overlay(RoundedRectangle(cornerRadius: 10).stroke(Chalk.inputBorder, lineWidth: 1))
                Button {
                    viewModel.addTask(input)
                    input = ""
                } label: {
                    Text("Add")
                        .font(ChalkText.labelLarge)
                        .foregroundColor(.white)
                        .padding(.horizontal, 20)
                        .frame(minHeight: 44)
                }
                .background(Chalk.purple)
                .clipShape(Capsule())
            }

            VStack(spacing: 8) {
                ForEach(viewModel.tasks, id: \.id) { task in
                    TaskRowView(task: task, onToggle: { viewModel.toggle(task) })
                }
            }
        }
    }
}

private struct TaskRowView: View {
    let task: TaskItem
    let onToggle: () -> Void

    private var tagColor: Color {
        switch task.tag {
        case "URGENT": return Chalk.warn
        case "WARRANTY": return Chalk.error
        case "CHORE": return Chalk.purple
        default: return Chalk.purpleText
        }
    }

    var body: some View {
        Button(action: onToggle) {
            HStack(spacing: 12) {
                RoundedRectangle(cornerRadius: 6)
                    .fill(task.done ? Chalk.purple : Chalk.purpleWash)
                    .frame(width: 22, height: 22)
                    .overlay(
                        task.done
                            ? Text("v").foregroundColor(.white).font(.system(size: 11, weight: .bold))
                            : nil
                    )
                Text(task.title)
                    .font(ChalkText.bodyMedium)
                    .foregroundColor(task.done ? Chalk.purpleText : Chalk.ink)
                    .strikethrough(task.done)
                    .frame(maxWidth: .infinity, alignment: .leading)
                Text(task.tag)
                    .font(.system(size: 10, weight: .black))
                    .foregroundColor(tagColor)
                    .padding(.horizontal, 9)
                    .padding(.vertical, 3)
                    .background(Chalk.purpleWash)
                    .clipShape(RoundedRectangle(cornerRadius: 9))
            }
            .frame(minHeight: 44)
            .padding(12)
            .background(Color.white)
            .overlay(RoundedRectangle(cornerRadius: 14).stroke(Chalk.border, lineWidth: 1))
        }
        .buttonStyle(.plain)
    }
}

// MARK: - Helpers

private func timeLabel(_ epochMs: Int64) -> String {
    let fmt = DateFormatter()
    fmt.dateFormat = "h:mm a"
    return fmt.string(from: Date(timeIntervalSince1970: Double(epochMs) / 1000))
}

private func dayLabel(_ epochMs: Int64) -> String {
    let fmt = DateFormatter()
    fmt.dateFormat = "M/d/yyyy"
    return fmt.string(from: Date(timeIntervalSince1970: Double(epochMs) / 1000))
}

private func startOfDay(_ epochMs: Int64) -> Date {
    Calendar.current.startOfDay(for: Date(timeIntervalSince1970: Double(epochMs) / 1000))
}

private func parseHHMM(_ text: String) -> (Int, Int)? {
    let parts = text.split(separator: ":").map(String.init)
    guard parts.count == 2,
          let h = Int(parts[0]), let m = Int(parts[1]),
          (0...23).contains(h), (0...59).contains(m)
    else { return nil }
    return (h, m)
}

private extension Array {
    func chunked(into size: Int) -> [[Element]] {
        stride(from: 0, to: count, by: size).map {
            Array(self[$0..<Swift.min($0 + size, count)])
        }
    }
}
