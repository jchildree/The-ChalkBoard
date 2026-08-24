import Foundation

struct ChalkyMessageDto: Codable {
    var role: String
    var text: String
}

struct ChalkyChatRequest: Codable {
    var context: String
    var messages: [ChalkyMessageDto]
}

struct ChalkyChatResponse: Codable {
    var reply: String
}
