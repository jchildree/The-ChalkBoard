import Foundation

struct SignupRequest: Encodable {
    let householdName: String
    let email: String
    let displayName: String
    let password: String
}

struct LoginRequest: Encodable {
    let email: String
    let password: String
}

struct CreateInviteRequest: Encodable {
    let email: String?
    let role: String?
}

struct AcceptInviteRequest: Encodable {
    let code: String
    let email: String
    let displayName: String
    let password: String
}

struct AuthResponse: Decodable {
    let token: String
    let userId: String
    let householdId: String
}

struct InviteResponse: Decodable {
    let id: String
    let code: String
}

struct ErrorResponse: Decodable {
    let error: String
}
