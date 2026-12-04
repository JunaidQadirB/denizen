import Foundation

/// Engine runtimes: one per Flutter engine revision, staged under
/// ~/Library/Application Support/Denizen/runtime/<rev>. An APK runs only on the runtime
/// for the engine it was built with; `start` builds a missing one in the background with
/// engine/build-for.sh (about an hour; needs the engine checkout and depot_tools).
public enum RuntimeBuilds {
    /// Release runs installed apps' AOT code; debug runs `flutter run -d denizen` (JIT, VM service).
    public enum Mode: String, CaseIterable {
        case release, debug

        /// The runtime directory name for an engine revision in this mode.
        public func runtimeName(_ revision: String) -> String { self == .debug ? revision + "-debug" : revision }
    }

    /// Revisions with a runnable runtime, newest first.
    public static func staged(paths: DenizenPaths = DenizenPaths()) -> [String] {
        let dir = paths.root.appendingPathComponent("runtime")
        let fm = FileManager.default
        let revs = ((try? fm.contentsOfDirectory(atPath: dir.path)) ?? []).filter {
            fm.isExecutableFile(atPath: dir.appendingPathComponent("\($0)/denizen-host").path)
        }
        func modified(_ rev: String) -> Date {
            ((try? fm.attributesOfItem(atPath: dir.appendingPathComponent("\(rev)/denizen-host").path))?[.modificationDate] as? Date)
                ?? .distantPast
        }
        return revs.sorted { modified($0) > modified($1) }
    }

    /// The engine checkout build-for.sh uses.
    public static var engineRoot: URL {
        URL(fileURLWithPath: ProcessInfo.processInfo.environment["DENIZEN_ENGINE_ROOT"] ?? "/Volumes/denizen-src/flutter")
    }

    /// What the running engine build says about itself (its lock), or nil when none runs.
    public static func current(engineRoot: URL = engineRoot) -> String? {
        let lock = engineRoot.appendingPathComponent(".denizen-build-lock")
        guard FileManager.default.fileExists(atPath: lock.path) else { return nil }
        return (try? String(contentsOf: lock.appendingPathComponent("info"), encoding: .utf8))?
            .trimmingCharacters(in: .whitespacesAndNewlines) ?? "an engine build"
    }

    /// engine/build-for.sh in the Denizen source tree: from DENIZEN_SOURCE, or found by
    /// walking up from the denizen binary (.build/release/denizen sits inside the tree).
    public static func buildScript(executable: URL) -> URL? {
        let fm = FileManager.default
        var roots: [URL] = []
        if let src = ProcessInfo.processInfo.environment["DENIZEN_SOURCE"], !src.isEmpty {
            roots.append(URL(fileURLWithPath: src))
        }
        var dir = executable.resolvingSymlinksInPath().deletingLastPathComponent()
        for _ in 0..<5 {
            roots.append(dir)
            dir = dir.deletingLastPathComponent()
        }
        return roots.map { $0.appendingPathComponent("engine/build-for.sh") }.first { fm.isExecutableFile(atPath: $0.path) }
    }

    public static func log(for revisions: [String]) -> URL {
        FileManager.default.homeDirectoryForCurrentUser
            .appendingPathComponent("Library/Logs/Denizen/runtime-\(String((revisions.first ?? "unknown").prefix(10))).log")
    }

    public enum BuildError: Error, CustomStringConvertible {
        case noScript
        case busy(String)
        case noRevisions

        public var description: String {
            switch self {
            case .noScript:
                "building runtimes needs the Denizen source tree (engine/build-for.sh); run this denizen from it or set DENIZEN_SOURCE"
            case let .busy(info): "an engine build is already running (\(info)); try again when it finishes"
            case .noRevisions: "no engine revision to build: this APK doesn't name one"
            }
        }
    }

    /// Starts build-for.sh detached, so it outlives this process; returns its log.
    @discardableResult
    public static func start(revisions: [String], modes: [Mode] = [.release], script: URL,
                             engineRoot: URL = engineRoot) throws -> URL {
        guard !revisions.isEmpty else { throw BuildError.noRevisions }
        if let info = current(engineRoot: engineRoot) { throw BuildError.busy(info) }
        let log = log(for: revisions)
        try FileManager.default.createDirectory(at: log.deletingLastPathComponent(), withIntermediateDirectories: true)
        let p = Process()
        p.executableURL = URL(fileURLWithPath: "/bin/sh")
        // nohup + background: the build keeps going when the terminal or app that asked closes.
        p.arguments = ["-c", "nohup \"$0\" \"$@\" > \"$DENIZEN_BUILD_LOG\" 2>&1 < /dev/null &", script.path, "--modes", (modes.isEmpty ? [.release] : modes).map(\.rawValue).joined(separator: ",")] + revisions
        var env = ProcessInfo.processInfo.environment
        env["DENIZEN_BUILD_LOG"] = log.path
        env["DENIZEN_ENGINE_ROOT"] = engineRoot.path
        p.environment = env
        try p.run()
        p.waitUntilExit()
        return log
    }
}
