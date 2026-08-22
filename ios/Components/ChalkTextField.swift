import SwiftUI

struct ChalkTextField: View {
    let label: String
    @Binding var text: String
    var secure: Bool = false
    var keyboard: UIKeyboardType = .default

    init(_ label: String, text: Binding<String>, secure: Bool = false, keyboard: UIKeyboardType = .default) {
        self.label = label
        self._text = text
        self.secure = secure
        self.keyboard = keyboard
    }

    var body: some View {
        Group {
            if secure {
                SecureField(label, text: $text)
            } else {
                TextField(label, text: $text)
            }
        }
        .font(ChalkText.bodyLarge)
        .keyboardType(keyboard)
        .textInputAutocapitalization(.never)
        .autocorrectionDisabled()
        .padding(12)
        .frame(minHeight: ChalkShape.minTapTarget)
        .background(Chalk.inputBg)
        .clipShape(RoundedRectangle(cornerRadius: ChalkShape.cornerMedium))
        .overlay(
            RoundedRectangle(cornerRadius: ChalkShape.cornerMedium)
                .stroke(Chalk.inputBorder, lineWidth: 1)
        )
    }
}

#Preview {
    struct Wrapper: View {
        @State var text = ""
        var body: some View {
            VStack(spacing: 16) {
                ChalkTextField("Email", text: $text, keyboard: .emailAddress)
                ChalkTextField("Password", text: $text, secure: true)
            }
            .padding()
        }
    }
    return Wrapper()
}
