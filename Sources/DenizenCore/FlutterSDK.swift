import Foundation

/// The developer's Flutter SDK: which engine its builds use, so Denizen can have the
/// matching runtimes (release for installed APKs, debug for `flutter run -d denizen`)
/// ready before the first run.
public struct FlutterSDK {
    public let root: URL
    /// The engine revision `flutter build` and `flutter run` put into apps.
    public let engineRevision: String
    /// "3.50.0", when the SDK's version cache says so.
    public let version: String?

    /// The SDK at FLUTTER_ROOT, else the one `flutter` on PATH belongs to.
    public static func locate(environment: [String: String] = ProcessInfo.processInfo.environment) -> FlutterSDK? {
        let fm = FileManager.default
        var roots: [URL] = []
        if let r = environment["FLUTTER_ROOT"], !r.isEmpty { roots.append(URL(fileURLWithPath: r)) }
        for dir in (environment["PATH"] ?? "").split(separator: ":") {
            let flutter = URL(fileURLWithPath: String(dir)).appendingPathComponent("flutter")
            if fm.isExecutableFile(atPath: flutter.path) {
                // bin/flutter (often reached through a symlink) -> the SDK root.
                roots.append(flutter.resolvingSymlinksInPath().deletingLastPathComponent().deletingLastPathComponent())
            }
        }
        return roots.lazy.compactMap { FlutterSDK(root: $0) }.first
    }

    public init?(root: URL) {
        let file = root.appendingPathComponent("bin/internal/engine.version")
        guard let text = try? String(contentsOf: file, encoding: .utf8) else { return nil }
        let rev = text.trimmingCharacters(in: .whitespacesAndNewlines)
        guard rev.count == 40, rev.allSatisfy(\.isHexDigit) else { return nil }
        self.root = root
        engineRevision = rev
        let json = root.appendingPathComponent("bin/cache/flutter.version.json")
        if let data = try? Data(contentsOf: json),
           let obj = try? JSONSerialization.jsonObject(with: data) as? [String: Any] {
            version = (obj["frameworkVersion"] ?? obj["flutterVersion"]) as? String
        } else {
            version = nil
        }
    }

    public var name: String { "Flutter \(version ?? "?") (engine \(engineRevision.prefix(10)))" }

    /// Runtime modes this SDK's engine has no staged runtime for.
    public func missingModes(paths: DenizenPaths = DenizenPaths()) -> [RuntimeBuilds.Mode] {
        RuntimeBuilds.Mode.allCases.filter { paths.installedRuntime(for: [$0.runtimeName(engineRevision)]) == nil }
    }
}
