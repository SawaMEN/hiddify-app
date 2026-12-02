import Foundation
import XCTest
@testable import VetrOFF

final class AdaptiveHistoryProtocolTests: XCTestCase {
    func testConnectivityMessagesRequireConsentAndCorrectScope() throws {
        let request = AdaptiveConnectivityRequest(host: " owned.example ", resolverIP: "1.1.1.1",
                                                  resolverName: "RESOLVER.EXAMPLE", consent: true)
        let data = try request.encode()
        XCTAssertEqual(AdaptiveConnectivityRequest.decode(data)?.host, "owned.example")
        XCTAssertEqual(AdaptiveConnectivityRequest.decode(data)?.resolverName, "resolver.example")
        XCTAssertNil(AdaptiveHistoryCommand(data: data))
        let refused = AdaptiveConnectivityRequest(host: request.host, resolverIP: request.resolverIP,
                                                  resolverName: request.resolverName, consent: false)
        XCTAssertNil(AdaptiveConnectivityRequest.decode(try refused.encode()))
        let report = #"{"version":1,"kind":"connectivity","scope":"client-tunnel","complete":false}"#
        XCTAssertEqual(AdaptiveConnectivityReport.decode(Data(report.utf8))?.complete, false)
        XCTAssertNil(AdaptiveConnectivityReport.decode(Data(report.replacingOccurrences(
            of: "client-tunnel", with: "client-physical").utf8)))
    }

    func testCommandDecodingRequiresExactMessage() {
        XCTAssertEqual(AdaptiveHistoryCommand(data: AdaptiveHistoryCommand.snapshot.data), .snapshot)
        XCTAssertEqual(AdaptiveHistoryCommand(data: AdaptiveHistoryCommand.clear.data), .clear)
        XCTAssertNil(AdaptiveHistoryCommand(data: AdaptiveHistoryCommand.clear.data + Data([0])))
        XCTAssertNil(AdaptiveHistoryCommand(data: TunnelDiagnosticsProtocol.statusRequest))
    }

    func testSnapshotKeepsOnlyLocalCounters() throws {
        let raw = #"{"version":1,"activeTag":"backup","pool":{"Active":2},"history":{"backup":{"Samples":3,"Passed":2,"Failed":1,"Last":"2026-11-30T04:20:00Z"}}}"#
        let snapshot = try JSONDecoder().decode(AdaptiveHistorySnapshot.self, from: Data(raw.utf8))
        XCTAssertEqual(snapshot.history?["backup"]?.passed, 2)
        XCTAssertEqual(snapshot.history?["backup"]?.failed, 1)
        let encoded = try JSONEncoder().encode(snapshot)
        let json = try XCTUnwrap(JSONSerialization.jsonObject(with: encoded) as? [String: Any])
        let history = try XCTUnwrap(json["history"] as? [String: [String: Int]])
        XCTAssertEqual(history["backup"], ["Passed": 2, "Failed": 1])
        XCTAssertNil(json["pool"])
    }

    func testOlderPreferencesKeepHistoryOff() throws {
        let raw = #"{"enabled":true,"selector":"test","probeURL":"https://example.com/204"}"#
        let preferences = try JSONDecoder().decode(AdaptiveConnectPreferences.self, from: Data(raw.utf8))
        XCTAssertTrue(preferences.enabled)
        XCTAssertNil(preferences.recordHistory)
    }
}
