import SwiftUI

struct ChalkButton: View {
    let title: String
    var loading: Bool = false
    var enabled: Bool = true
    let action: () -> Void

    init(_ title: String, loading: Bool = false, enabled: Bool = true, action: @escaping () -> Void) {
        self.title = title
        self.loading = loading
        self.enabled = enabled
        self.action = action
    }

    var body: some View {
        Button(action: action) {
            Group {
                if loading {
                    ProgressView().tint(.white)
                } else {
                    Text(title).font(ChalkText.labelLarge).foregroundColor(.white)
                }
            }
            .frame(maxWidth: .infinity, minHeight: 56)
            .background(background)
            .clipShape(RoundedRectangle(cornerRadius: ChalkShape.cornerPill))
        }
        .disabled(!enabled || loading)
    }

    private var background: some View {
        Group {
            if enabled {
                LinearGradient(
                    colors: [Chalk.purpleLight, Chalk.purple],
                    startPoint: .topLeading,
                    endPoint: .bottomTrailing
                )
            } else {
                Chalk.border
            }
        }
    }
}

struct ChalkSecondaryButton: View {
    let title: String
    var enabled: Bool = true
    let action: () -> Void

    init(_ title: String, enabled: Bool = true, action: @escaping () -> Void) {
        self.title = title
        self.enabled = enabled
        self.action = action
    }

    var body: some View {
        Button(action: action) {
            Text(title)
                .font(ChalkText.bodyLarge)
                .foregroundColor(Chalk.purpleText)
                .frame(maxWidth: .infinity, minHeight: 52)
                .overlay(
                    RoundedRectangle(cornerRadius: ChalkShape.cornerLarge)
                        .stroke(Chalk.purpleText.opacity(0.5), lineWidth: 1.5)
                )
        }
        .disabled(!enabled)
    }
}

#Preview {
    VStack(spacing: 16) {
        ChalkButton("Primary") {}
        ChalkButton("Loading", loading: true) {}
        ChalkButton("Disabled", enabled: false) {}
        ChalkSecondaryButton("Secondary") {}
    }
    .padding()
}
