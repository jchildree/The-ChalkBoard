import SwiftUI

struct AuthFlow: View {
    @ObservedObject var model: AuthViewModel

    var body: some View {
        NavigationStack {
            LoginView(model: model)
        }
    }
}

private struct Field: View {
    let title: String
    @Binding var text: String
    var secure = false

    var body: some View {
        Group {
            if secure {
                SecureField(title, text: $text)
            } else {
                TextField(title, text: $text)
            }
        }
        .textInputAutocapitalization(.never)
        .autocorrectionDisabled()
        .padding(12)
        .background(Chalk.inputBg)
        .clipShape(RoundedRectangle(cornerRadius: ChalkShape.cornerMedium))
        .overlay(
            RoundedRectangle(cornerRadius: ChalkShape.cornerMedium)
                .stroke(Chalk.inputBorder, lineWidth: 1)
        )
    }
}

private struct PrimaryButton: View {
    let title: String
    let loading: Bool
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            if loading {
                ProgressView().tint(.white)
            } else {
                Text(title).font(ChalkText.label).foregroundColor(.white)
            }
        }
        .frame(maxWidth: .infinity, minHeight: 56)
        .background(Chalk.purple)
        .clipShape(RoundedRectangle(cornerRadius: ChalkShape.cornerLarge))
        .disabled(loading)
    }
}

struct LoginView: View {
    @ObservedObject var model: AuthViewModel
    @State private var email = ""
    @State private var password = ""

    var body: some View {
        VStack(spacing: 14) {
            Text("The Chalkboard").font(ChalkText.display).foregroundColor(Chalk.purple)
            Field(title: "Email", text: $email)
            Field(title: "Password", text: $password, secure: true)
            if let error = model.errorMessage {
                Text(error).font(ChalkText.label).foregroundColor(Chalk.error)
            }
            PrimaryButton(title: "Log in", loading: model.loading) {
                Task { await model.login(email: email, password: password) }
            }
            NavigationLink("Create a household") { SignupView(model: model) }
                .foregroundColor(Chalk.purpleText)
            NavigationLink("Have an invite code?") { AcceptInviteView(model: model) }
                .foregroundColor(Chalk.purpleText)
        }
        .padding(20)
    }
}

struct SignupView: View {
    @ObservedObject var model: AuthViewModel
    @State private var household = ""
    @State private var displayName = ""
    @State private var email = ""
    @State private var password = ""

    var body: some View {
        VStack(spacing: 14) {
            Field(title: "Household name", text: $household)
            Field(title: "Your name", text: $displayName)
            Field(title: "Email", text: $email)
            Field(title: "Password", text: $password, secure: true)
            if let error = model.errorMessage {
                Text(error).font(ChalkText.label).foregroundColor(Chalk.error)
            }
            PrimaryButton(title: "Create household", loading: model.loading) {
                Task { await model.signup(household: household, email: email, displayName: displayName, password: password) }
            }
        }
        .padding(20)
        .navigationTitle("Sign up")
    }
}

struct AcceptInviteView: View {
    @ObservedObject var model: AuthViewModel
    @State private var code = ""
    @State private var displayName = ""
    @State private var email = ""
    @State private var password = ""

    var body: some View {
        VStack(spacing: 14) {
            Field(title: "Invite code", text: $code)
            Field(title: "Your name", text: $displayName)
            Field(title: "Email", text: $email)
            Field(title: "Password", text: $password, secure: true)
            if let error = model.errorMessage {
                Text(error).font(ChalkText.label).foregroundColor(Chalk.error)
            }
            PrimaryButton(title: "Join household", loading: model.loading) {
                Task { await model.acceptInvite(code: code, email: email, displayName: displayName, password: password) }
            }
        }
        .padding(20)
        .navigationTitle("Accept invite")
    }
}
