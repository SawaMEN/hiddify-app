import Foundation

enum AdaptiveHistoryCommand: String, Sendable {
    case snapshot = "VETROFF_ADAPTIVE_HISTORY_V1"
    case clear = "VETROFF_ADAPTIVE_HISTORY_CLEAR_V1"

    init?(data: Data) {
        guard let value = String(data: data, encoding: .utf8) else { return nil }
        self.init(rawValue: value)
    }

    var data: Data { Data(rawValue.utf8) }
}

struct AdaptiveHistorySnapshot: Codable, Sendable {
    struct Summary: Codable, Sendable {
        let passed: Int
        let failed: Int

        private enum CodingKeys: String, CodingKey {
            case passed = "Passed"
            case failed = "Failed"
        }
    }

    let version: Int
    let activeTag: String
    let history: [String: Summary]?
}
