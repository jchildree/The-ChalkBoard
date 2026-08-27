import Foundation

@MainActor
final class AuthViewModel: ObservableObject {
    @Published var isLoggedIn: Bool
    @Published var errorMessage: String?
    @Published var loading = false

    private let api: ApiClient
    private let tokens: TokenStoring

    init(api: ApiClient, tokens: TokenStoring) {
        self.api = api
        self.tokens = tokens
        self.isLoggedIn = tokens.session != nil
    }

    func signup(household: String, email: String, displayName: String, password: String) async {
        await run {
            let res = try await self.api.signup(
                SignupRequest(householdName: household, email: email, displayName: displayName, password: password)
            )
            self.store(res)
        }
    }

    func login(email: String, password: String) async {
        await run {
            let res = try await self.api.login(LoginRequest(email: email, password: password))
            self.store(res)
        }
    }

    func acceptInvite(code: String, email: String, displayName: String, password: String) async {
        await run {
            let res = try await self.api.acceptInvite(
                AcceptInviteRequest(code: code, email: email, displayName: displayName, password: password)
            )
            self.store(res)
        }
    }

    func logout() {
        let api = self.api
        Task { try? await api.logout() }
        tokens.clear()
        isLoggedIn = false
    }

    private func store(_ res: AuthResponse) {
        tokens.save(Session(token: res.token, userId: res.userId, householdId: res.householdId))
        isLoggedIn = true
    }

    private func run(_ work: @escaping () async throws -> Void) async {
        loading = true
        errorMessage = nil
        defer { loading = false }
        do {
            try await work()
        } catch let ApiError.http(_, message) {
            errorMessage = message
        } catch {
            errorMessage = "Something went wrong. Try again."
        }
    }
}
