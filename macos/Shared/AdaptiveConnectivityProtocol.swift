import Foundation

struct AdaptiveConnectivityRequest: Codable, Sendable {
    private static let prefix = Data("VETROFF_CONNECTIVITY_V1\n".utf8)

    let host: String
    let resolverIP: String
    let resolverName: String
    let consent: Bool

    init(host: String, resolverIP: String, resolverName: String, consent: Bool) {
        self.host = host.trimmingCharacters(in: .whitespacesAndNewlines)
        self.resolverIP = resolverIP.trimmingCharacters(in: .whitespacesAndNewlines)
        self.resolverName = resolverName.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        self.consent = consent
    }

    var isValid: Bool {
        consent && [host, resolverIP, resolverName].allSatisfy { (1...253).contains($0.utf8.count) }
    }

    func encode() throws -> Data {
        Self.prefix + (try JSONEncoder().encode(self))
    }

    static func decode(_ data: Data) -> Self? {
        guard data.count <= 4096, data.starts(with: prefix),
              let request = try? JSONDecoder().decode(Self.self, from: Data(data.dropFirst(prefix.count))),
              request.isValid else { return nil }
        return request
    }
}

struct AdaptiveConnectivityReport: Decodable, Sendable {
    let version: Int
    let kind: String
    let scope: String
    let complete: Bool

    static func decode(_ data: Data) -> Self? {
        guard data.count <= 65536, let report = try? JSONDecoder().decode(Self.self, from: data),
              report.version == 1, report.kind == "connectivity",
              report.scope == "client-tunnel" else { return nil }
        return report
    }
}
