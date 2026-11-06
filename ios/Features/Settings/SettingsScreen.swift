import SwiftUI

struct SettingsScreen: View {
    let onBack: () -> Void
    @ObservedObject var vm: SettingsViewModel

    var body: some View {
        ScreenScaffold(title: "Settings") {
            VStack(alignment: .leading, spacing: 14) {
                Button("< Back", action: onBack)
                    .font(ChalkText.labelLarge)
                    .foregroundColor(Chalk.purple)
                    .frame(minHeight: 44)

                sectionLabel("CHALKBOARD PLUS")
                plusCard

                sectionLabel("PREFERENCES")
                prefsCard

                sectionLabel("PRIVACY")
                privacyCard
            }
            .padding(.horizontal, 18)
            .padding(.vertical, 12)
        }
        .task { await vm.load() }
    }

    private var plusCard: some View {
        ChalkCard {
            VStack(alignment: .leading, spacing: 6) {
                Text(vm.entitlement.isActive ? "Plus is active" : "Free plan")
                    .font(.system(.headline, design: .rounded).bold())
                Text(vm.entitlement.isActive
                    ? "Thanks for supporting the family board."
                    : "Unlock price memory, richer tips, and more.")
                    .font(.caption)
                    .foregroundStyle(.secondary)
                if !vm.entitlement.isActive {
                    Button(vm.subscribing ? "Working..." : "Subscribe") {
                        vm.subscribe()
                    }
                    .disabled(vm.subscribing)
                    .frame(minHeight: 44)
                }
            }
        }
    }

    private var prefsCard: some View {
        ChalkCard {
            HStack(spacing: 12) {
                VStack(alignment: .leading, spacing: 2) {
                    Text("Chalky tips")
                        .font(.system(.body, design: .rounded).bold())
                    Text("Show the tip card on the home screen.")
                        .font(.caption)
                        .foregroundStyle(.secondary)
                }
                Spacer()
                Toggle("", isOn: Binding(
                    get: { vm.tipsEnabled },
                    set: { vm.setTipsEnabled($0) }
                ))
                .labelsHidden()
                .frame(minHeight: 44)
            }
        }
    }

    private var privacyCard: some View {
        ChalkCard {
            Text("Your household data stays isolated to your family. Nothing is shared across households.")
                .font(.caption)
                .foregroundStyle(.secondary)
        }
    }

    private func sectionLabel(_ text: String) -> some View {
        Text(text)
            .font(.caption.weight(.black))
            .kerning(1)
    }
}
