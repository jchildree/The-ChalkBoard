import Foundation

struct ChatMessage: Identifiable {
    let id: UUID
    let fromUser: Bool
    let text: String
}
