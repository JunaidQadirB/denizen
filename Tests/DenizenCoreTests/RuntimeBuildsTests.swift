@testable import DenizenCore
import Foundation
import Testing

struct RuntimeBuildsTests {
    let tmp: URL = {
        let u = FileManager.default.temporaryDirectory.appendingPathComponent("rb-\(UUID().uuidString)")
        try? FileManager.default.createDirectory(at: u, withIntermediateDirectories: true)
        return u
    }()

    func makeExecutable(_ url: URL, _ body: String = "#!/bin/sh\n") throws {
        try FileManager.default.createDirectory(at: url.deletingLastPathComponent(), withIntermediateDirectories: true)
        try body.write(to: url, atomically: true, encoding: .utf8)
        try FileManager.default.setAttributes([.posixPermissions: 0o755], ofItemAtPath: url.path)
    }

    @Test func findsTheBuildScriptAboveTheBinary() throws {
        let script = tmp.appendingPathComponent("engine/build-for.sh")
        try makeExecutable(script)
        let exe = tmp.appendingPathComponent(".build/arm64-apple-macosx/release/denizen")
        try makeExecutable(exe)
        #expect(RuntimeBuilds.buildScript(executable: exe)?.standardizedFileURL.path == script.standardizedFileURL.path)
        #expect(RuntimeBuilds.buildScript(executable: URL(fileURLWithPath: "/usr/bin/true")) == nil)
    }

    @Test func aBuildInProgressIsReportedAndBlocksAnother() throws {
        let root = tmp.appendingPathComponent("engine-root")
        #expect(RuntimeBuilds.current(engineRoot: root) == nil)
        let lock = root.appendingPathComponent(".denizen-build-lock")
        try FileManager.default.createDirectory(at: lock, withIntermediateDirectories: true)
        try "pid 1, revisions abc".write(to: lock.appendingPathComponent("info"), atomically: true, encoding: .utf8)
        #expect(RuntimeBuilds.current(engineRoot: root) == "pid 1, revisions abc")
        let script = tmp.appendingPathComponent("build-for.sh")
        try makeExecutable(script)
        #expect(throws: RuntimeBuilds.BuildError.self) { try RuntimeBuilds.start(revisions: ["abc"], script: script, engineRoot: root) }
    }

    @Test func startRunsTheScriptDetachedWithTheRevisions() throws {
        let root = tmp.appendingPathComponent("engine-root")
        let marker = tmp.appendingPathComponent("ran")
        let script = tmp.appendingPathComponent("build-for.sh")
        try makeExecutable(script, "#!/bin/sh\necho \"$@ $DENIZEN_ENGINE_ROOT\" > '\(marker.path)'\n")
        let log = try RuntimeBuilds.start(revisions: ["aaaaaaaaaaaa1", "bbb"], script: script, engineRoot: root)
        let deadline = Date().addingTimeInterval(5)
        while !FileManager.default.fileExists(atPath: marker.path), Date() < deadline { usleep(20000) }
        #expect((try? String(contentsOf: marker, encoding: .utf8)) == "--modes release aaaaaaaaaaaa1 bbb \(root.path)\n")
        #expect(log.lastPathComponent == "runtime-aaaaaaaaaa.log")
        #expect(throws: RuntimeBuilds.BuildError.self) { try RuntimeBuilds.start(revisions: [], script: script, engineRoot: root) }
        // The modes asked for reach the script first.
        try FileManager.default.removeItem(at: marker)
        _ = try RuntimeBuilds.start(revisions: ["ccc"], modes: [.release, .debug], script: script, engineRoot: root)
        let deadline2 = Date().addingTimeInterval(5)
        while (try? String(contentsOf: marker, encoding: .utf8))?.hasSuffix("\n") != true, Date() < deadline2 { usleep(20000) }
        #expect((try? String(contentsOf: marker, encoding: .utf8)) == "--modes release,debug ccc \(root.path)\n")
    }

    @Test func noRuntimeMessageSaysHowToBuildOne() {
        let text = "\(RunError.noRuntime(["c416acfeb8126e097f758c664aaa3da929e27da0"]))"
        #expect(text.contains("c416acfeb8"))
        #expect(text.contains("denizen runtime build"))
    }
}
