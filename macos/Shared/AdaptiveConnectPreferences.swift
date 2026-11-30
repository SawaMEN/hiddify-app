import Foundation

struct AdaptiveConnectPreferences: Codable, Sendable {
    var enabled = false
    var recordHistory: Bool?
    var selector = ""
    var probeURL = ""

    static let policyJSON = #"{"version":1,"enabled":true,"failureThreshold":2,"recoveryThreshold":3,"cooldownSeconds":30,"maxAgeSeconds":90,"failback":false}"#

    var isValid: Bool {
        guard !selector.isEmpty, selector.utf8.count <= 256,
              selector == selector.trimmingCharacters(in: .whitespacesAndNewlines),
              probeURL.utf8.count <= 2048,
              let url = URLComponents(string: probeURL) else { return false }
        return url.scheme == "https" && url.host?.isEmpty == false &&
            url.user == nil && url.password == nil && url.fragment == nil &&
            (url.port == nil || url.port == 443)
    }

    static func load() throws -> Self {
        let stored: String
        do { stored = try ProfileVault.adaptiveConnectPreferences() }
        catch ProfileVaultError.missingItem { return Self() }
        return try JSONDecoder().decode(Self.self, from: Data(stored.utf8))
    }

    func save() throws {
        let stored = String(decoding: try JSONEncoder().encode(self), as: UTF8.self)
        try ProfileVault.saveAdaptiveConnectPreferences(stored)
    }
}
