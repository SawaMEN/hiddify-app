import Foundation
import XCTest
@testable import VetrOFF

final class AdaptiveHistoryProtocolTests: XCTestCase {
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
