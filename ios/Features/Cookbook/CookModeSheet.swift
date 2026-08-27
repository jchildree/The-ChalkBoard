import SwiftUI

struct CookModeSheet: View {
    @Environment(\.dismiss) private var dismiss
    let steps: [String]
    @State private var index = 0

    var body: some View {
        VStack(spacing: 24) {
            Text("Step \(index + 1) of \(max(steps.count, 1))")
                .font(ChalkText.labelLarge)
                .foregroundColor(Chalk.purpleText)

            Text(steps.isEmpty ? "No steps." : steps[index])
                .font(ChalkText.titleLarge)
                .multilineTextAlignment(.center)
                .frame(maxWidth: .infinity, maxHeight: .infinity)

            HStack(spacing: 16) {
                ChalkSecondaryButton("Prev", enabled: index > 0) {
                    if index > 0 { index -= 1 }
                }
                ChalkButton("Next", enabled: index < steps.count - 1) {
                    if index < steps.count - 1 { index += 1 }
                }
            }
        }
        .padding(24)
        .overlay(alignment: .topTrailing) {
            Button("Done") { dismiss() }.padding()
        }
    }
}
