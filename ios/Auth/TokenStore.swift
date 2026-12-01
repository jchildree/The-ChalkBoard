import Foundation
import Security

struct Session: Equatable {
    let token: String
    let userId: String
    let householdId: String
}

protocol TokenStoring: TokenProviding {
    var session: Session? { get }
    func save(_ session: Session)
    func clear()
}

final class KeychainTokenStore: TokenStoring {
    private let service = "org.greensidegaming.chalkboard.auth"

    var token: String? { session?.token }

    var session: Session? {
        guard let token = read("token"),
              let userId = read("user_id"),
              let householdId = read("household_id") else { return nil }
        return Session(token: token, userId: userId, householdId: householdId)
    }

    func save(_ session: Session) {
        write("token", session.token)
        write("user_id", session.userId)
        write("household_id", session.householdId)
    }

    func clear() {
        for key in ["token", "user_id", "household_id"] {
            SecItemDelete(query(key) as CFDictionary)
        }
    }

    private func query(_ key: String) -> [String: Any] {
        [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: service,
            kSecAttrAccount as String: key,
        ]
    }

    private func write(_ key: String, _ value: String) {
        SecItemDelete(query(key) as CFDictionary)
        var attributes = query(key)
        attributes[kSecValueData as String] = Data(value.utf8)
        SecItemAdd(attributes as CFDictionary, nil)
    }

    private func read(_ key: String) -> String? {
        var attributes = query(key)
        attributes[kSecReturnData as String] = true
        attributes[kSecMatchLimit as String] = kSecMatchLimitOne
        var result: AnyObject?
        guard SecItemCopyMatching(attributes as CFDictionary, &result) == errSecSuccess,
              let data = result as? Data else { return nil }
        return String(data: data, encoding: .utf8)
    }
}

final class InMemoryTokenStore: TokenStoring {
    private(set) var session: Session?
    var token: String? { session?.token }
    func save(_ session: Session) { self.session = session }
    func clear() { session = nil }
}
