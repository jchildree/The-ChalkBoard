import Foundation

@MainActor final class ChalkyViewModel: ObservableObject {
    @Published var messages: [ChatMessage] = [
        ChatMessage(id: UUID(), fromUser: false, text: "Hi, I'm Chalky. Ask me anything about your household.")
    ]
    @Published var sending: Bool = false
    @Published var draft: String = ""

    private let api: ApiClient
    private let db: AppDatabase
    private let dinnerPinStore: DinnerPinStore

    init(api: ApiClient, db: AppDatabase, dinnerPinStore: DinnerPinStore) {
        self.api = api
        self.db = db
        self.dinnerPinStore = dinnerPinStore
    }

    func send() async {
        guard !draft.trimmingCharacters(in: .whitespaces).isEmpty && !sending else { return }

        let userText = draft
        messages.append(ChatMessage(id: UUID(), fromUser: true, text: userText))
        sending = true
        draft = ""

        do {
            let context = try await assembleContext(db: db, dinnerPinStore: dinnerPinStore)
            let history = messages.map { ChalkyMessageDto(role: $0.fromUser ? "user" : "assistant", text: $0.text) }
            let response = try await api.chalkyChat(ChalkyChatRequest(context: context, messages: history))
            messages.append(ChatMessage(id: UUID(), fromUser: false, text: response.reply))
        } catch {
            messages.append(ChatMessage(id: UUID(), fromUser: false, text: "Sorry, I couldn't connect. Please try again."))
        }

        sending = false
    }
}
