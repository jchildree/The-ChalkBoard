import SwiftUI

@main
struct ChalkboardApp: App {
    @StateObject private var auth: AuthViewModel

    init() {
        let tokens = KeychainTokenStore()
        let api = ApiClient(tokens: tokens)
        _auth = StateObject(wrappedValue: AuthViewModel(api: api, tokens: tokens))
    }

    var body: some Scene {
        WindowGroup {
            RootView(auth: auth)
        }
    }
}
