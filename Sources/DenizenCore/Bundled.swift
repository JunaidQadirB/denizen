import Foundation

/// A Denizen release (the tarball the Homebrew formula installs) carries its runtimes in
/// `share/denizen` beside `bin/denizen`: `runtimes.tar` holding `runtime/<rev>` and
/// `runtime/<rev>-debug`, `art` and `substitutes`, and a `RELEASE` file naming the release. They
/// go into the support folder, where installed apps point, the first time that release runs.
/// They travel as one archive because Homebrew rewrites the install name of every Mach-O file
/// it finds in a formula (and fails on the Flutter engine, which has no header room).
/// A build from the checkout has no `share/denizen` and stages nothing.
public enum Bundled {
    /// `share/denizen` of the release that holds `executable`, or nil (a checkout build).
    public static func payload(near executable: URL) -> URL? {
        let dir = executable.resolvingSymlinksInPath()
            .deletingLastPathComponent().deletingLastPathComponent()
            .appendingPathComponent("share/denizen")
        return FileManager.default.fileExists(atPath: dir.appendingPathComponent("RELEASE").path) ? dir : nil
    }

    /// Copies the payload into `root` unless `root` already has this release. Returns what was
    /// copied, empty when nothing was.
    @discardableResult
    public static func stage(from payload: URL, into root: URL) throws -> [String] {
        let fm = FileManager.default
        let release = try String(contentsOf: payload.appendingPathComponent("RELEASE"), encoding: .utf8)
            .trimmingCharacters(in: .whitespacesAndNewlines)
        let stamp = root.appendingPathComponent(".release")
        let staged = (try? String(contentsOf: stamp, encoding: .utf8))?.trimmingCharacters(in: .whitespacesAndNewlines)
        if staged == release { return [] }

        var copied: [String] = []
        try fm.createDirectory(at: root, withIntermediateDirectories: true)
        var payload = payload
        let archive = payload.appendingPathComponent("runtimes.tar")
        let unpacked = root.appendingPathComponent(".release-\(getpid())")
        defer { try? fm.removeItem(at: unpacked) }
        if fm.fileExists(atPath: archive.path) {
            try? fm.removeItem(at: unpacked)
            try fm.createDirectory(at: unpacked, withIntermediateDirectories: true)
            let tar = Process()
            tar.executableURL = URL(fileURLWithPath: "/usr/bin/tar")
            tar.arguments = ["-xf", archive.path, "-C", unpacked.path]
            try tar.run()
            tar.waitUntilExit()
            guard tar.terminationStatus == 0 else { throw BundledError.unpack(archive.path) }
            payload = unpacked
        }
        // Each runtime and substitute is replaced on its own, so runtimes this release doesn't
        // carry (built on this Mac with `denizen runtime build`) stay.
        for group in ["runtime", "substitutes"] {
            let src = payload.appendingPathComponent(group)
            guard let items = try? fm.contentsOfDirectory(atPath: src.path) else { continue }
            let dst = root.appendingPathComponent(group)
            try fm.createDirectory(at: dst, withIntermediateDirectories: true)
            for item in items.sorted() where !item.hasPrefix(".") {
                try replace(dst.appendingPathComponent(item), with: src.appendingPathComponent(item))
                copied.append("\(group)/\(item)")
            }
        }
        let art = payload.appendingPathComponent("art")
        if fm.fileExists(atPath: art.path) {
            try replace(root.appendingPathComponent("art"), with: art)
            copied.append("art")
        }
        try (release + "\n").write(to: stamp, atomically: true, encoding: .utf8)
        return copied
    }

    public enum BundledError: Error, CustomStringConvertible {
        case unpack(String)
        public var description: String {
            switch self { case .unpack(let path): "could not unpack \(path)" }
        }
    }

    /// Copies beside the old one first, so a failed copy leaves the old one in place.
    static func replace(_ dst: URL, with src: URL) throws {
        let fm = FileManager.default
        let tmp = dst.deletingLastPathComponent().appendingPathComponent(".\(dst.lastPathComponent).new-\(getpid())")
        try? fm.removeItem(at: tmp)
        try fm.copyItem(at: src, to: tmp)
        try? fm.removeItem(at: dst)
        try fm.moveItem(at: tmp, to: dst)
    }
}
