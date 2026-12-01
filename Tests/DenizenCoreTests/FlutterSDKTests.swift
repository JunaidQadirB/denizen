@testable import DenizenCore
import Foundation
import Testing

struct FlutterSDKTests {
    let rev = "89c39edfdfae2949f6806e4a315c0c08522238b7"

    /// A minimal SDK tree: bin/flutter, bin/internal/engine.version, the version cache.
    func makeSDK(version: String?) throws -> URL {
        let root = FileManager.default.temporaryDirectory.appendingPathComponent("sdk-\(UUID().uuidString)")
        let bin = root.appendingPathComponent("bin")
        try FileManager.default.createDirectory(at: bin.appendingPathComponent("internal"), withIntermediateDirectories: true)
        try FileManager.default.createDirectory(at: bin.appendingPathComponent("cache"), withIntermediateDirectories: true)
        try "\(rev)\n".write(to: bin.appendingPathComponent("internal/engine.version"), atomically: true, encoding: .utf8)
        FileManager.default.createFile(atPath: bin.appendingPathComponent("flutter").path, contents: Data("#!/bin/sh\n".utf8),
                                       attributes: [.posixPermissions: 0o755])
        if let version {
            try #"{"frameworkVersion": "\#(version)", "engineRevision": "\#(rev)"}"#
                .write(to: bin.appendingPathComponent("cache/flutter.version.json"), atomically: true, encoding: .utf8)
        }
        return root
    }

    @Test func readsEngineAndVersion() throws {
        let root = try makeSDK(version: "3.47.9")
        defer { try? FileManager.default.removeItem(at: root) }
        let sdk = try #require(FlutterSDK(root: root))
        #expect(sdk.engineRevision == rev)
        #expect(sdk.version == "3.47.9")
        #expect(sdk.name == "Flutter 3.47.9 (engine 89c39edfdf)")
    }

    @Test func findsTheSDKThroughPATHSymlink() throws {
        let root = try makeSDK(version: nil)
        let shims = FileManager.default.temporaryDirectory.appendingPathComponent("shims-\(UUID().uuidString)")
        defer { try? FileManager.default.removeItem(at: root); try? FileManager.default.removeItem(at: shims) }
        try FileManager.default.createDirectory(at: shims, withIntermediateDirectories: true)
        try FileManager.default.createSymbolicLink(at: shims.appendingPathComponent("flutter"),
                                                   withDestinationURL: root.appendingPathComponent("bin/flutter"))
        let sdk = try #require(FlutterSDK.locate(environment: ["PATH": "/nonexistent:\(shims.path)"]))
        #expect(sdk.root.resolvingSymlinksInPath().path == root.resolvingSymlinksInPath().path)
        #expect(sdk.version == nil)
        // FLUTTER_ROOT wins over PATH; a root without engine.version is skipped.
        #expect(FlutterSDK.locate(environment: ["FLUTTER_ROOT": "/nonexistent", "PATH": shims.path]) != nil)
        #expect(FlutterSDK.locate(environment: ["PATH": "/nonexistent"]) == nil)
    }

    @Test func missingModesFollowStagedRuntimes() throws {
        let home = FileManager.default.temporaryDirectory.appendingPathComponent("dz-\(UUID().uuidString)")
        let root = try makeSDK(version: "3.47.9")
        defer { try? FileManager.default.removeItem(at: home); try? FileManager.default.removeItem(at: root) }
        let paths = DenizenPaths(root: home)
        let sdk = try #require(FlutterSDK(root: root))
        #expect(sdk.missingModes(paths: paths) == [.release, .debug])
        let host = home.appendingPathComponent("runtime/\(rev)-debug/denizen-host")
        try FileManager.default.createDirectory(at: host.deletingLastPathComponent(), withIntermediateDirectories: true)
        FileManager.default.createFile(atPath: host.path, contents: Data(), attributes: [.posixPermissions: 0o755])
        #expect(sdk.missingModes(paths: paths) == [.release])
    }
}
