import Foundation

struct HealthStepsRequest: Codable {
    var day: String
    var steps: Int
    var activeKcal: Int
    var activeMin: Int
    var updatedAt: Int64
}

struct HealthStepsResponse: Codable {
    var userId: String
    var day: String
    var steps: Int
    var activeKcal: Int
    var activeMin: Int
}

struct WalkDto: Codable {
    var id: String
    var day: String
    var miles: Double
    var loggedAt: Int64
    var updatedTs: Int64
    var deleted: Bool
    var rowVersion: Int64
}

struct WeightDto: Codable {
    var id: String
    var weightLbs: Double
    var loggedAt: Int64
    var updatedTs: Int64
    var deleted: Bool
    var rowVersion: Int64
}

struct HealthLogsSyncRequest: Codable {
    var sinceWalks: Int64
    var sinceWeights: Int64
    var walks: [WalkDto]
    var weights: [WeightDto]
}

struct HealthLogsSyncResponse: Codable {
    var cursorWalks: Int64
    var cursorWeights: Int64
    var walks: [WalkDto]
    var weights: [WeightDto]
}
