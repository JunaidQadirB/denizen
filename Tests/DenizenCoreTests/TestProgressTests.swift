@testable import DenizenCore
import Foundation
import Testing

/// Event streams shaped like `flutter test integration_test/... -d denizen --reporter json`
/// (taken from a real run and trimmed).
struct TestProgressTests {
    let a = "/p/integration_test/a_test.dart"
    let b = "/p/integration_test/b_test.dart"

    func lines(suite: Int, path: String, base: Int, tests: [(String, String)]) -> [String] {
        var out = [
            #"{"suite":{"id":\#(suite),"platform":"vm","path":"\#(path)"},"type":"suite","time":0}"#,
            #"{"test":{"id":\#(base),"name":"loading \#(path)","suiteID":\#(suite),"groupIDs":[]},"type":"testStart","time":0}"#,
            "Running Gradle task 'assembleDebug'...                             23.0s",
            #"{"testID":\#(base),"result":"success","skipped":false,"hidden":true,"type":"testDone","time":1}"#,
            #"{"group":{"id":\#(base + 1),"suiteID":\#(suite),"parentID":null,"name":"","testCount":\#(tests.count)},"type":"group","time":1}"#,
            #"{"test":{"id":\#(base + 2),"name":"(setUpAll)","suiteID":\#(suite),"groupIDs":[\#(base + 1)]},"type":"testStart","time":1}"#,
            #"{"testID":\#(base + 2),"result":"success","skipped":false,"hidden":true,"type":"testDone","time":1}"#,
        ]
        for (i, (name, result)) in tests.enumerated() {
            let id = base + 3 + i
            out.append(#"{"test":{"id":\#(id),"name":"\#(name)","suiteID":\#(suite),"groupIDs":[\#(base + 1)]},"type":"testStart","time":2}"#)
            if result != "success" {
                out.append(#"{"testID":\#(id),"error":"Expected: exactly one matching candidate\n  Actual: Found 0","stackTrace":"","isFailure":true,"type":"error","time":3}"#)
            }
            out.append(#"{"testID":\#(id),"result":"\#(result)","skipped":false,"hidden":false,"type":"testDone","time":3}"#)
        }
        return out
    }

    @Test func followsFilesAndTests() {
        var p = TestProgress(files: [a, b])
        var notes: [TestProgress.Note] = []
        let start = [#"{"protocolVersion":"0.1.1","type":"start","time":0}"#, #"{"count":2,"time":2,"type":"allSuites"}"#]
        for l in start { notes += p.apply(line: l) }

        let first = lines(suite: 0, path: a, base: 1, tests: [("Home works", "success"), ("Back works", "success")])
        notes += p.apply(line: first[0])
        notes += p.apply(line: first[1])
        #expect(p.files[0].state == .building)
        #expect(p.currentFile == 0)
        notes += p.apply(line: first[2])
        #expect(p.files[0].step == "Running Gradle task 'assembleDebug'...")
        for l in first.dropFirst(3) { notes += p.apply(line: l) }
        #expect(p.files[0].state == .passed)
        #expect(p.files[0].passed == 2)
        #expect(p.files[0].testCount == 2)

        let second = lines(suite: 1, path: b, base: 20, tests: [("85% alert", "failure"), ("split", "success")])
        for l in second { notes += p.apply(line: l) }
        notes += p.apply(line: #"{"success":false,"type":"done","time":9}"#)

        #expect(p.files[1].state == .failed)
        #expect(p.passed == 3 && p.failed == 1)
        #expect(p.filesDone == 2)
        #expect(p.success == false)
        #expect(p.failures.count == 1)
        #expect(p.failures[0].test == "85% alert")
        #expect(p.failures[0].file == b)
        #expect(p.failures[0].message.contains("Found 0"))
        #expect(notes.contains(.testFailed(failure: 0)))
        #expect(notes.last == .finished)
        #expect(notes.filter { if case .testPassed = $0 { true } else { false } }.count == 3)
    }

    @Test func aFileThatDoesNotBuildFails() {
        var p = TestProgress(files: [a])
        _ = p.apply(line: #"{"suite":{"id":0,"platform":"vm","path":"\#(a)"},"type":"suite","time":0}"#)
        _ = p.apply(line: #"{"test":{"id":1,"name":"loading \#(a)","suiteID":0,"groupIDs":[]},"type":"testStart","time":0}"#)
        _ = p.apply(line: #"{"testID":1,"error":"Gradle task assembleDebug failed with exit code 1","stackTrace":"","isFailure":false,"type":"error","time":5}"#)
        _ = p.apply(line: #"{"testID":1,"result":"error","skipped":false,"hidden":false,"type":"testDone","time":5}"#)
        _ = p.apply(line: #"{"success":false,"type":"done","time":6}"#)
        #expect(p.files[0].state == .failed)
        #expect(p.failures.count == 1)
        #expect(p.failures[0].test == "a_test.dart (build)")
        #expect(p.success == false)
    }

    @Test func stoppedRunEnds() {
        var p = TestProgress(files: [a, b])
        _ = p.apply(line: #"{"suite":{"id":0,"platform":"vm","path":"\#(a)"},"type":"suite","time":0}"#)
        _ = p.apply(line: #"{"test":{"id":1,"name":"loading \#(a)","suiteID":0,"groupIDs":[]},"type":"testStart","time":0}"#)
        p.end()
        #expect(p.success == false)
        #expect(p.files[0].state == .failed)
        #expect(p.files[1].state == .waiting)
    }

    @Test func timeLeftFromLastRun() {
        let t0 = Date(timeIntervalSince1970: 1000)
        var p = TestProgress(files: [a, b])
        _ = p.apply(line: #"{"suite":{"id":0,"platform":"vm","path":"\#(a)"},"type":"suite","time":0}"#, now: t0)
        _ = p.apply(line: #"{"test":{"id":1,"name":"loading \#(a)","suiteID":0,"groupIDs":[]},"type":"testStart","time":0}"#, now: t0)
        #expect(p.remaining(lastDurations: [:], now: t0) == nil)
        // a took 60 s last time and has run 20 s; b took 90 s.
        let left = p.remaining(lastDurations: [a: 60, b: 90], now: t0.addingTimeInterval(20))
        #expect(left == 130)
        // b never ran: it counts as the average of what is known.
        #expect(p.remaining(lastDurations: [a: 60], now: t0.addingTimeInterval(20)) == 100)
    }
}

struct TestProgressDetailTests {
    let a = "/p/integration_test/a_test.dart"

    func run(_ lines: [String]) -> (TestProgress, [TestProgress.Note]) {
        var p = TestProgress(files: [a])
        var notes: [TestProgress.Note] = []
        for l in lines { notes += p.apply(line: l) }
        return (p, notes)
    }

    var printed: [String] {
        let msgs = [
            "══╡ EXCEPTION CAUGHT BY FLUTTER TEST FRAMEWORK ╞═══════",
            "The following TestFailure was thrown running a test:",
            "Expected: exactly one matching candidate",
            "  Actual: _TextWidgetFinder:<Found 0 widgets with text \\\"Bank → Emergency Fund\\\": []>",
            "",
            "When the exception was thrown, this was the stack:",
            "#4      main.<anonymous closure> (file:///p/integration_test/a_test.dart:366:5)",
            "This was caught by the test expectation on the following line:",
            "  file:///p/integration_test/a_test.dart line 366",
            "The test description was:",
            "  a goal name completes",
            "════════════════════════════════",
        ]
        return msgs.map { #"{"testID":5,"messageType":"print","message":"\#($0)","type":"print","time":4}"# }
    }

    var lines: [String] {
        [
            #"{"suite":{"id":0,"platform":"vm","path":"\#(a)"},"type":"suite","time":0}"#,
            #"{"test":{"id":1,"name":"loading \#(a)","suiteID":0,"groupIDs":[]},"type":"testStart","time":0}"#,
            #"{"testID":1,"result":"success","skipped":false,"hidden":true,"type":"testDone","time":1}"#,
            #"{"group":{"id":2,"suiteID":0,"parentID":null,"name":"","testCount":2},"type":"group","time":1}"#,
            #"{"test":{"id":4,"name":"first","suiteID":0,"groupIDs":[2]},"type":"testStart","time":2}"#,
            #"{"testID":4,"result":"success","skipped":false,"hidden":false,"type":"testDone","time":3}"#,
            #"{"test":{"id":5,"name":"a goal name completes","suiteID":0,"groupIDs":[2]},"type":"testStart","time":3}"#,
        ] + printed + [
            #"{"testID":5,"error":"Test failed. See exception logs above.\nThe test description was: a goal name completes","stackTrace":"","isFailure":false,"type":"error","time":5}"#,
            #"{"testID":5,"result":"error","skipped":false,"hidden":false,"type":"testDone","time":5}"#,
            #"{"test":{"id":6,"name":"(tearDownAll)","suiteID":0,"groupIDs":[2]},"type":"testStart","time":5}"#,
            #"{"testID":6,"result":"success","skipped":false,"hidden":true,"type":"testDone","time":5}"#,
            #"{"success":false,"type":"done","time":6}"#,
        ]
    }

    @Test func failureMessageIsThePrintedException() {
        let (p, _) = run(lines)
        #expect(p.failures.count == 1)
        let m = p.failures[0].message
        #expect(m.hasPrefix("Expected: exactly one matching candidate"))
        #expect(m.contains("Found 0 widgets"))
        #expect(m.contains("at a_test.dart line 366"))
        #expect(!m.contains("#4"))
        #expect(!m.contains("See exception logs"))
        #expect(p.failure(forTest: 5) == 0)
    }

    @Test func eachFileListsItsTests() {
        let (p, notes) = run(lines)
        #expect(p.files[0].tests.map(\.name) == ["first", "a goal name completes"])
        #expect(p.files[0].tests.map(\.state) == [.passed, .failed])
        #expect(p.files[0].tests[1].failure == 0)
        // tearDownAll after the last test must not reopen the file.
        #expect(notes.filter { $0 == .fileFinished(index: 0) }.count == 1)
        #expect(p.fraction == 1)
    }

    @Test func failureStartsAtTheExceptionPrint() {
        #expect(TestProgress.failureStarts(printed[0]) == 5)
        #expect(TestProgress.failureStarts(printed[2]) == nil)
        #expect(TestProgress.failureStarts(#"{"testID":12,"error":"x","type":"error"}"#) == 12)
    }
}
