import Foundation
import Testing
@testable import DenizenCore

@Suite struct BundledTests {
    let fm = FileManager.default

    func tempDir(_ name: String) throws -> URL {
        let dir = fm.temporaryDirectory.appendingPathComponent("dzbundle-\(UUID().uuidString)/\(name)")
        try fm.createDirectory(at: dir, withIntermediateDirectories: true)
        return dir
    }

    func write(_ text: String, _ url: URL) throws {
        try fm.createDirectory(at: url.deletingLastPathComponent(), withIntermediateDirectories: true)
        try text.write(to: url, atomically: true, encoding: .utf8)
    }

    /// prefix/bin/denizen and prefix/share/denizen/{RELEASE, runtime/abc/denizen-host, art/bin/denizen-art, substitutes/libx.dylib}
    func release(_ version: String) throws -> (exe: URL, payload: URL) {
        let prefix = try tempDir("prefix")
        let exe = prefix.appendingPathComponent("bin/denizen")
        try write("binary", exe)
        let payload = prefix.appendingPathComponent("share/denizen")
        try write(version, payload.appendingPathComponent("RELEASE"))
        try write("host \(version)", payload.appendingPathComponent("runtime/abc/denizen-host"))
        try write("art \(version)", payload.appendingPathComponent("art/bin/denizen-art"))
        try write("lib \(version)", payload.appendingPathComponent("substitutes/libx.dylib"))
        return (exe, payload)
    }

    @Test func findsThePayloadThroughASymlink() throws {
        let r = try release("0.1.0")
        let link = try tempDir("bin").appendingPathComponent("denizen")
        try fm.createSymbolicLink(at: link, withDestinationURL: r.exe)
        #expect(Bundled.payload(near: link)?.resolvingSymlinksInPath() == r.payload.resolvingSymlinksInPath())
    }

    @Test func aCheckoutBuildHasNoPayload() throws {
        let exe = try tempDir(".build/release").appendingPathComponent("denizen")
        try write("binary", exe)
        #expect(Bundled.payload(near: exe) == nil)
    }

    @Test func stagesOnceThenAgainForANewRelease() throws {
        let root = try tempDir("support")
        let first = try release("0.1.0")
        let copied = try Bundled.stage(from: first.payload, into: root)
        #expect(copied == ["runtime/abc", "substitutes/libx.dylib", "art"])
        #expect(try String(contentsOf: root.appendingPathComponent("runtime/abc/denizen-host"), encoding: .utf8) == "host 0.1.0")
        #expect(try Bundled.stage(from: first.payload, into: root).isEmpty)

        let second = try release("0.2.0")
        #expect(try Bundled.stage(from: second.payload, into: root).count == 3)
        #expect(try String(contentsOf: root.appendingPathComponent("art/bin/denizen-art"), encoding: .utf8) == "art 0.2.0")
    }

    /// The real release form: everything in share/denizen/runtimes.tar.
    @Test func unpacksTheArchive() throws {
        let r = try release("0.1.0")
        let tar = Process()
        tar.executableURL = URL(fileURLWithPath: "/usr/bin/tar")
        tar.arguments = ["-cf", "runtimes.tar", "runtime", "art", "substitutes"]
        tar.currentDirectoryURL = r.payload
        try tar.run()
        tar.waitUntilExit()
        for dir in ["runtime", "art", "substitutes"] { try fm.removeItem(at: r.payload.appendingPathComponent(dir)) }

        let root = try tempDir("support")
        #expect(try Bundled.stage(from: r.payload, into: root) == ["runtime/abc", "substitutes/libx.dylib", "art"])
        #expect(try String(contentsOf: root.appendingPathComponent("art/bin/denizen-art"), encoding: .utf8) == "art 0.1.0")
        let left = try fm.contentsOfDirectory(atPath: root.path).filter { $0.hasPrefix(".release-") }
        #expect(left.isEmpty)
    }

    @Test func keepsRuntimesTheReleaseDoesNotCarry() throws {
        let root = try tempDir("support")
        let own = root.appendingPathComponent("runtime/built-here/denizen-host")
        try write("built on this Mac", own)
        try Bundled.stage(from: try release("0.1.0").payload, into: root)
        #expect(fm.fileExists(atPath: own.path))
    }
}
