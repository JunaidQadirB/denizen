import Foundation

/// What `denizen --version` says. Denizen is only ever built from its own checkout, so besides
/// the number it names when this binary was built and which commit the checkout is on, and
/// says so when the checkout has moved on since the build.
public enum DenizenVersion {
    public static let number = "0.1.0"

    /// e.g. "denizen 0.1.0 · built 2026-12-05 12:40 · source 2e9eaa1 (master)".
    public static func line(executable: URL = Bundle.main.executableURL ?? URL(fileURLWithPath: CommandLine.arguments[0])) -> String {
        let exe = executable.resolvingSymlinksInPath()
        var parts = ["denizen \(number)"]
        let built = (try? exe.resourceValues(forKeys: [.contentModificationDateKey]))?.contentModificationDate
        if let built { parts.append("built \(stamp(built))") }
        // A release (Homebrew) names the commit it was cut from; walking up from its folder
        // would find some other repository (Homebrew's own).
        if let payload = Bundled.payload(near: exe) {
            let release = (try? String(contentsOf: payload.appendingPathComponent("RELEASE"), encoding: .utf8)) ?? ""
            let fields = release.split(whereSeparator: \.isWhitespace)
            parts.append(fields.count > 1 ? "release \(fields[1])" : "release")
        } else if let head = sourceHead(near: exe) {
            var source = "source \(head.commit.prefix(7))"
            if let branch = head.branch { source += " (\(branch))" }
            if let built, let moved = head.moved, moved > built.addingTimeInterval(1) {
                source += ", newer than this build: swift build -c release"
            }
            parts.append(source)
        }
        return parts.joined(separator: " · ")
    }

    public struct Head: Equatable {
        public var commit: String
        public var branch: String?
        /// When the checkout last moved to a commit (the ref file's change time).
        public var moved: Date?
    }

    /// The commit checked out in the repository that holds `executable` (it lives in its
    /// `.build`), read straight from `.git` without running git. nil outside a checkout.
    public static func sourceHead(near executable: URL) -> Head? {
        var dir = executable.deletingLastPathComponent()
        while dir.path != "/" {
            let git = dir.appendingPathComponent(".git")
            if FileManager.default.fileExists(atPath: git.appendingPathComponent("HEAD").path) {
                return head(gitDir: git)
            }
            dir = dir.deletingLastPathComponent()
        }
        return nil
    }

    public static func head(gitDir git: URL) -> Head? {
        let headFile = git.appendingPathComponent("HEAD")
        guard let raw = try? String(contentsOf: headFile, encoding: .utf8) else { return nil }
        let head = raw.trimmingCharacters(in: .whitespacesAndNewlines)
        guard head.hasPrefix("ref: ") else {
            // Detached: HEAD holds the commit itself.
            return isCommit(head) ? Head(commit: head, branch: nil, moved: modified(headFile)) : nil
        }
        let ref = String(head.dropFirst(5))
        let branch = ref.hasPrefix("refs/heads/") ? String(ref.dropFirst(11)) : ref
        let refFile = git.appendingPathComponent(ref)
        if let c = try? String(contentsOf: refFile, encoding: .utf8) {
            let commit = c.trimmingCharacters(in: .whitespacesAndNewlines)
            if isCommit(commit) { return Head(commit: commit, branch: branch, moved: modified(refFile)) }
        }
        // After `git gc` the branch may only be in packed-refs: "<sha> refs/heads/master".
        let packedFile = git.appendingPathComponent("packed-refs")
        guard let packed = try? String(contentsOf: packedFile, encoding: .utf8) else { return nil }
        for l in packed.split(separator: "\n") {
            let f = l.split(separator: " ", maxSplits: 1)
            if f.count == 2, f[1] == ref, isCommit(String(f[0])) {
                return Head(commit: String(f[0]), branch: branch, moved: modified(packedFile))
            }
        }
        return nil
    }

    static func isCommit(_ s: String) -> Bool {
        s.count >= 40 && s.allSatisfy(\.isHexDigit)
    }

    static func modified(_ url: URL) -> Date? {
        (try? url.resourceValues(forKeys: [.contentModificationDateKey]))?.contentModificationDate
    }

    static func stamp(_ d: Date) -> String {
        let f = DateFormatter()
        f.locale = Locale(identifier: "en_US_POSIX")
        f.dateFormat = "yyyy-MM-dd HH:mm"
        return f.string(from: d)
    }
}
