import Foundation

/// Where Denizen keeps runtimes (one per engine revision) and apps.
public struct DenizenPaths {
    public let root: URL

    public init(root: URL? = nil) {
        if let root {
            self.root = root
        } else {
            self.root = DenizenPaths.defaultRoot
        }
    }

    /// ~/Library/Application Support/Denizen. Data from before the rename
    /// (the apk-on-mac folder) is moved here once, and a link is left at the
    /// old path so apps installed before `denizen upgrade` still find it.
    /// DENIZEN_HOME moves it (testing a release without touching the apps you use).
    static let defaultRoot: URL = {
        let fm = FileManager.default
        if let dir = ProcessInfo.processInfo.environment["DENIZEN_HOME"], !dir.isEmpty {
            return URL(fileURLWithPath: dir)
        }
        let support = fm.homeDirectoryForCurrentUser.appendingPathComponent("Library/Application Support")
        let root = support.appendingPathComponent("Denizen")
        let old = support.appendingPathComponent("apk-on-mac")
        let oldIsLink = (try? fm.destinationOfSymbolicLink(atPath: old.path)) != nil
        if !oldIsLink, fm.fileExists(atPath: old.path), !fm.fileExists(atPath: root.path) {
            do {
                try fm.moveItem(at: old, to: root)
                try fm.createSymbolicLink(at: old, withDestinationURL: root)
            } catch {
                FileHandle.standardError.write(Data("[denizen] could not move \(old.path) to \(root.path): \(error)\n".utf8))
            }
        }
        return root
    }()

    public func runtime(revision: String) -> URL { root.appendingPathComponent("runtime/\(revision)") }

    /// App folders (APK copy, unpacked bundle, data). DENIZEN_APPS_DIR moves them,
    /// so tests never touch the data of apps you actually use.
    public func app(id: String) -> URL {
        if let dir = ProcessInfo.processInfo.environment["DENIZEN_APPS_DIR"], !dir.isEmpty {
            return URL(fileURLWithPath: dir).appendingPathComponent(id)
        }
        return root.appendingPathComponent("apps/\(id)")
    }

    /// The first engine revision from `candidates` that has a staged runtime.
    public func installedRuntime(for candidates: [String]) -> (revision: String, dir: URL)? {
        for rev in candidates {
            let dir = runtime(revision: rev)
            if FileManager.default.isExecutableFile(atPath: dir.appendingPathComponent("denizen-host").path) {
                return (rev, dir)
            }
        }
        return nil
    }

    /// A staged release runtime whose Dart VM has the same snapshot version as the app (its
    /// snapshot hash is a string in the engine binary). The app's own engine revision may differ:
    /// Flutter patch releases often change the engine but not the Dart VM, and an AOT snapshot
    /// loads on any VM with the same hash. Engine-side differences between the two revisions
    /// can still matter, so callers say when they used this.
    public func runtime(matchingSnapshot hash: String) -> (revision: String, dir: URL)? {
        guard !hash.isEmpty, let needle = hash.data(using: .ascii) else { return nil }
        let base = root.appendingPathComponent("runtime")
        let revs = ((try? FileManager.default.contentsOfDirectory(atPath: base.path)) ?? [])
            .filter { $0.count == 40 }.sorted()
        for rev in revs {
            let dir = base.appendingPathComponent(rev)
            let bin = dir.appendingPathComponent("FlutterEmbedder.framework/Versions/A/FlutterEmbedder")
            guard FileManager.default.isExecutableFile(atPath: dir.appendingPathComponent("denizen-host").path),
                  let data = try? Data(contentsOf: bin, options: .alwaysMapped),
                  data.range(of: needle) != nil else { continue }
            return (rev, dir)
        }
        return nil
    }

    /// The exact runtime for a release APK, else one with the same Dart snapshot version.
    public func releaseRuntime(for probe: ApkProbe) -> (revision: String, dir: URL, exact: Bool)? {
        if let r = installedRuntime(for: probe.engineRevisions) { return (r.revision, r.dir, true) }
        if let hash = probe.snapshot?.versionHash, let r = runtime(matchingSnapshot: hash) { return (r.revision, r.dir, false) }
        return nil
    }
}

/// Name, package and version from the APK's manifest, via aapt2 when the
/// Android SDK is installed. Falls back to the file name.
public struct ApkIdentity: Equatable {
    public let package: String
    public let label: String
    public let versionName: String?
    public var versionCode: String? = nil
    /// The permissions the manifest asks for (android.permission.RECORD_AUDIO, ...).
    public var permissions: [String] = []

    public static func read(apk path: String) -> ApkIdentity {
        if let aapt = findAapt2(), let out = try? Zip.run(aapt, ["dump", "badging", path]) {
            return parseBadging(out, fallback: path)
        }
        let stem = URL(fileURLWithPath: path).deletingPathExtension().lastPathComponent
        return ApkIdentity(package: stem, label: stem, versionName: nil)
    }

    static func parseBadging(_ text: String, fallback path: String) -> ApkIdentity {
        func attr(_ line: Substring, _ key: String) -> String? {
            guard let r = line.range(of: "\(key)='") else { return nil }
            let rest = line[r.upperBound...]
            guard let end = rest.firstIndex(of: "'") else { return nil }
            return String(rest[..<end])
        }
        var pkg: String?, version: String?, code: String?, label: String?
        var permissions: [String] = []
        for line in text.split(separator: "\n") {
            if line.hasPrefix("package:") {
                pkg = attr(line, "name")
                version = attr(line, "versionName")
                code = attr(line, "versionCode")
            } else if line.hasPrefix("application-label:") {
                label = line.split(separator: "'", omittingEmptySubsequences: false).dropFirst().first.map(String.init)
            } else if line.hasPrefix("uses-permission:") || line.hasPrefix("uses-permission-sdk-23:"),
                      let name = attr(line, "name"), !permissions.contains(name) {
                permissions.append(name)
            }
        }
        let stem = URL(fileURLWithPath: path).deletingPathExtension().lastPathComponent
        return ApkIdentity(package: pkg ?? stem, label: label ?? pkg ?? stem, versionName: version, versionCode: code,
                           permissions: permissions)
    }

    static func findAapt2() -> String? {
        let sdk = ProcessInfo.processInfo.environment["ANDROID_HOME"]
            ?? FileManager.default.homeDirectoryForCurrentUser.appendingPathComponent("Library/Android/sdk").path
        let bt = URL(fileURLWithPath: sdk).appendingPathComponent("build-tools")
        let versions = (try? FileManager.default.contentsOfDirectory(atPath: bt.path)) ?? []
        for v in versions.sorted(by: { $0.compare($1, options: .numeric) == .orderedDescending }) {
            let p = bt.appendingPathComponent(v).appendingPathComponent("aapt2").path
            if FileManager.default.isExecutableFile(atPath: p) { return p }
        }
        return nil
    }
}

/// Unpacks what lane F needs from an APK: the snapshot and flutter_assets.
public struct FlutterAppBundle {
    public let dir: URL
    public var libapp: URL { dir.appendingPathComponent("bundle/lib/\(ApkProbe.preferredABI)/libapp.so") }
    public var assets: URL { dir.appendingPathComponent("bundle/assets/flutter_assets") }
    public var data: URL { dir.appendingPathComponent("data") }
    /// A debug build: Dart source compiled to kernel for the JIT VM, no libapp.so.
    public var kernel: URL { assets.appendingPathComponent("kernel_blob.bin") }
    public var isDebug: Bool { FileManager.default.fileExists(atPath: kernel.path) }
    var stamp: URL { dir.appendingPathComponent("bundle/.source") }
    var impellerMarker: URL { dir.appendingPathComponent("bundle/.impeller") }

    /// Whether this app's shaders all have Metal versions, so it can run on
    /// Impeller. Decided at unpack time by ShaderFix.
    public var impellerReady: Bool {
        (try? String(contentsOf: impellerMarker, encoding: .utf8)) == "1"
    }

    /// Extracts only when the APK changed (size + mtime), so relaunch is free.
    /// With `engineRevision`, also recompiles framework shaders for Impeller.
    public static func prepare(apk path: String, into dir: URL, engineRevision: String? = nil) throws -> FlutterAppBundle {
        let b = FlutterAppBundle(dir: dir)
        let attrs = try FileManager.default.attributesOfItem(atPath: path)
        let key = "\(path)|\(attrs[.size] ?? 0)|\((attrs[.modificationDate] as? Date)?.timeIntervalSince1970 ?? 0)"
        if (try? String(contentsOf: b.stamp, encoding: .utf8)) == key,
           FileManager.default.fileExists(atPath: b.libapp.path) || b.isDebug,
           engineRevision == nil || FileManager.default.fileExists(atPath: b.impellerMarker.path) {
            return b
        }
        let bundle = dir.appendingPathComponent("bundle")
        try? FileManager.default.removeItem(at: bundle)
        try Zip.extract(path, entries: ["lib/\(ApkProbe.preferredABI)/libapp.so", "assets/flutter_assets/*"], to: bundle)
        guard FileManager.default.fileExists(atPath: b.libapp.path) || b.isDebug else {
            throw RunError.notFlutter
        }
        try FileManager.default.createDirectory(at: b.data, withIntermediateDirectories: true)
        if let rev = engineRevision {
            let fix = ShaderFix.apply(assets: b.assets, sdk: ShaderFix.findSDK(engineRevision: rev))
            try (fix.impellerReady ? "1" : "0").write(to: b.impellerMarker, atomically: true, encoding: .utf8)
            if !fix.uncovered.isEmpty {
                FileHandle.standardError.write(Data("[denizen] staying on Skia: no Metal shaders for \(fix.uncovered.joined(separator: ", "))\n".utf8))
            }
        }
        try key.write(to: b.stamp, atomically: true, encoding: .utf8)
        return b
    }
}

public enum RunError: Error, CustomStringConvertible {
    case notFlutter
    case noRuntime([String])
    /// Denizen knows it can't run this app yet; the reason is for the person installing it.
    case unsupported(String)

    public var description: String {
        switch self {
        case let .unsupported(reason):
            reason + " To try it anyway, add --force."
        case .notFlutter:
            "this APK has no arm64 libapp.so, so it isn't a Flutter app"
        case let .noRuntime(revs):
            "this app was built with a Flutter version Denizen has no runtime for yet (engine \(revs.map { String($0.prefix(10)) }.joined(separator: " or "))). "
                + "Build one in the background (about an hour): denizen runtime build <app.apk>"
        }
    }
}
