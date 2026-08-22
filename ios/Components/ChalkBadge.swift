import SwiftUI

struct ChalkBadge: View {
    let text: String
    var container: Color = Chalk.purpleWash
    var content: Color = Chalk.purpleText

    init(_ text: String, container: Color = Chalk.purpleWash, content: Color = Chalk.purpleText) {
        self.text = text
        self.container = container
        self.content = content
    }

    var body: some View {
        Text(text)
            .font(ChalkText.labelSmall)
            .foregroundColor(content)
            .padding(.horizontal, 12)
            .padding(.vertical, 4)
            .background(container)
            .clipShape(Capsule())
    }
}

#Preview {
    HStack {
        ChalkBadge("Default")
        ChalkBadge("Warn", container: Chalk.errorWash, content: Chalk.error)
    }
    .padding()
}
