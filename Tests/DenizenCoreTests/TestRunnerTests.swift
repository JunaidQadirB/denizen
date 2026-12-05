@testable import DenizenCore
import Foundation
import Testing

struct TestRunnerTests {
    func project(dotEnv: String? = nil, tests: [String] = []) throws -> URL {
        let root = FileManager.default.temporaryDirectory.appendingPathComponent("proj-\(UUID().uuidString)")
        try FileManager.default.createDirectory(at: root.appendingPathComponent("integration_test/helpers"), withIntermediateDirectories: true)
        if let dotEnv { try dotEnv.write(to: root.appendingPathComponent(".env"), atomically: true, encoding: .utf8) }
        for t in tests { FileManager.default.createFile(atPath: root.appendingPathComponent(t).path, contents: Data()) }
        return root
    }

    @Test func windowIsOnByDefault() throws {
        let p = try project()
        defer { try? FileManager.default.removeItem(at: p) }
        #expect(TestRunner.showWindow(args: [], project: p, environment: [:]))
        #expect(!TestRunner.showWindow(args: ["--no-window"], project: p, environment: [:]))
        #expect(!TestRunner.showWindow(args: [], project: p, environment: ["DENIZEN_TEST_WINDOW": "0"]))
        #expect(!TestRunner.showWindow(args: [], project: p, environment: ["CI": "true"]))
        #expect(TestRunner.showWindow(args: ["--window"], project: p, environment: ["CI": "true"]))
        #expect(TestRunner.showWindow(args: [], project: p, environment: ["CI": "true", "DENIZEN_TEST_WINDOW": "1"]))
    }

    @Test func dotEnvTurnsItOff() throws {
        let p = try project(dotEnv: "API_KEY=secret\nexport DENIZEN_TEST_WINDOW=\"off\"\n")
        defer { try? FileManager.default.removeItem(at: p) }
        #expect(!TestRunner.showWindow(args: [], project: p, environment: [:]))
        #expect(TestRunner.dotEnv(p) == ["DENIZEN_TEST_WINDOW": "off"])  // only DENIZEN_ keys are read
        // The environment wins over .env.
        #expect(TestRunner.showWindow(args: [], project: p, environment: ["DENIZEN_TEST_WINDOW": "1"]))
    }

    @Test func findsTestFiles() throws {
        let p = try project(tests: ["integration_test/b_test.dart", "integration_test/a_test.dart",
                                    "integration_test/helpers/util.dart", "integration_test/README.md"])
        defer { try? FileManager.default.removeItem(at: p) }
        let all = TestRunner.testFiles([], in: p).map { ($0 as NSString).lastPathComponent }
        #expect(all == ["a_test.dart", "b_test.dart"])
        let one = TestRunner.testFiles(["integration_test/b_test.dart"], in: p)
        #expect(one.count == 1 && one[0].hasSuffix("/integration_test/b_test.dart"))
        #expect(TestRunner.testFiles(["nope_test.dart"], in: p).isEmpty)
    }
}
