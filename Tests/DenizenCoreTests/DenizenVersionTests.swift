import Foundation
import Testing
@testable import DenizenCore

@Suite struct DenizenVersionTests {
    let sha = "2e9eaa1" + String(repeating: "0", count: 33)

    func gitDir(head: String, files: [String: String] = [:]) throws -> URL {
        let git = FileManager.default.temporaryDirectory
            .appendingPathComponent("dzver-\(UUID().uuidString)/.git")
        try FileManager.default.createDirectory(at: git.appendingPathComponent("refs/heads"),
                                                withIntermediateDirectories: true)
        try head.write(to: git.appendingPathComponent("HEAD"), atomically: true, encoding: .utf8)
        for (path, text) in files {
            try text.write(to: git.appendingPathComponent(path), atomically: true, encoding: .utf8)
        }
        return git
    }

    @Test func readsTheBranchCommit() throws {
        let git = try gitDir(head: "ref: refs/heads/master\n", files: ["refs/heads/master": sha + "\n"])
        let h = try #require(DenizenVersion.head(gitDir: git))
        #expect(h.commit == sha)
        #expect(h.branch == "master")
    }

    @Test func readsPackedRefs() throws {
        let git = try gitDir(head: "ref: refs/heads/master\n",
                             files: ["packed-refs": "# pack-refs with: peeled\n\(sha) refs/heads/master\n"])
        #expect(DenizenVersion.head(gitDir: git)?.commit == sha)
    }

    @Test func readsADetachedHead() throws {
        let git = try gitDir(head: sha + "\n")
        let h = try #require(DenizenVersion.head(gitDir: git))
        #expect(h.commit == sha)
        #expect(h.branch == nil)
    }

    @Test func findsTheCheckoutAboveTheBinary() throws {
        let git = try gitDir(head: "ref: refs/heads/master\n", files: ["refs/heads/master": sha])
        let exe = git.deletingLastPathComponent().appendingPathComponent(".build/release/denizen")
        #expect(DenizenVersion.sourceHead(near: exe)?.commit == sha)
        #expect(DenizenVersion.line(executable: exe).hasPrefix("denizen \(DenizenVersion.number)"))
    }

    /// A Homebrew release sits inside Homebrew's own git repository: it names its release commit.
    @Test func aReleaseNamesItsCommitNotTheRepositoryAroundIt() throws {
        let git = try gitDir(head: "ref: refs/heads/main\n", files: ["refs/heads/main": sha])
        let prefix = git.deletingLastPathComponent().appendingPathComponent("Cellar/denizen/0.1.0")
        let exe = prefix.appendingPathComponent("bin/denizen")
        try FileManager.default.createDirectory(at: exe.deletingLastPathComponent(), withIntermediateDirectories: true)
        try "binary".write(to: exe, atomically: true, encoding: .utf8)
        let payload = prefix.appendingPathComponent("share/denizen")
        try FileManager.default.createDirectory(at: payload, withIntermediateDirectories: true)
        try "0.1.0 b316933\n".write(to: payload.appendingPathComponent("RELEASE"), atomically: true, encoding: .utf8)
        let line = DenizenVersion.line(executable: exe)
        #expect(line.hasSuffix("release b316933"))
        #expect(!line.contains("source"))
    }
}
