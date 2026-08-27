import SwiftUI

struct ChalkCard<Content: View>: View {
    @ViewBuilder let content: () -> Content

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            content()
        }
        .padding(16)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(Chalk.surface)
        .clipShape(RoundedRectangle(cornerRadius: ChalkShape.cornerMedium))
        .overlay(
            RoundedRectangle(cornerRadius: ChalkShape.cornerMedium)
                .stroke(Chalk.border, lineWidth: 1)
        )
        .shadow(color: Chalk.ink.opacity(0.08), radius: 6, x: 0, y: 3)
    }
}

#Preview {
    ChalkCard {
        Text("Card title").font(ChalkText.titleMedium)
        Text("Body copy").font(ChalkText.bodyMedium)
    }
    .padding()
}
