import SwiftUI

struct ScreenScaffold<Content: View>: View {
    var title: String? = nil
    var scrollable: Bool = false
    @ViewBuilder let content: () -> Content

    init(title: String? = nil, scrollable: Bool = false, @ViewBuilder content: @escaping () -> Content) {
        self.title = title
        self.scrollable = scrollable
        self.content = content
    }

    var body: some View {
        Group {
            if scrollable {
                ScrollView { column }
            } else {
                column
            }
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .padding(.horizontal, 24)
        .ignoresSafeArea(.keyboard, edges: .bottom)
    }

    private var column: some View {
        VStack(alignment: .center, spacing: 0) {
            if let title {
                Text(title)
                    .font(ChalkText.display)
                    .foregroundColor(Chalk.purple)
                    .padding(.bottom, 24)
            }
            content()
        }
        .frame(maxWidth: .infinity)
    }
}

#Preview {
    ScreenScaffold(title: "Cookbook") {
        ChalkCard { Text("Content").font(ChalkText.bodyLarge) }
    }
}
