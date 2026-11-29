import Foundation

/// Impeller on macOS needs Metal versions of an app's runtime shaders, and
/// an Android build ships only SkSL, GLES and Vulkan.
///
/// For every shader in the APK we look for its source (Flutter SDK, or the
/// package in the pub cache) and *prove* it is the same source: compiled with
/// the Android build's exact flags it must reproduce the APK's file byte for
/// byte. Only then is it recompiled with a Metal stage added. If any shader
/// can't be matched, the app keeps Skia, which needs no Metal shaders.
public enum ShaderFix {
    public struct Result: Equatable {
        public let impellerReady: Bool
        public let recompiled: [String]
        public let uncovered: [String]
    }

    static let androidStages = ["--sksl", "--runtime-stage-gles", "--runtime-stage-gles3", "--runtime-stage-vulkan"]

    /// A Flutter SDK whose engine matches `engineRevision`, if one is installed.
    public static func findSDK(engineRevision: String) -> URL? {
        var candidates: [String] = []
        if let root = ProcessInfo.processInfo.environment["FLUTTER_ROOT"] { candidates.append(root) }
        candidates.append(FileManager.default.homeDirectoryForCurrentUser.appendingPathComponent("flutter-sdk").path)
        candidates.append(FileManager.default.homeDirectoryForCurrentUser.appendingPathComponent("flutter").path)
        for c in candidates {
            let url = URL(fileURLWithPath: c)
            let version = (try? String(contentsOf: url.appendingPathComponent("bin/internal/engine.version"), encoding: .utf8))?
                .trimmingCharacters(in: .whitespacesAndNewlines)
            if version == engineRevision, FileManager.default.isExecutableFile(atPath: impellerc(in: url).path) {
                return url
            }
        }
        return nil
    }

    static func impellerc(in sdk: URL) -> URL {
        sdk.appendingPathComponent("bin/cache/artifacts/engine/darwin-x64/impellerc")
    }

    /// Possible sources for an asset path relative to flutter_assets.
    static func candidates(for asset: String, sdk: URL) -> [URL] {
        let fm = FileManager.default
        let file = (asset as NSString).lastPathComponent
        var out: [URL] = []
        let parts = asset.split(separator: "/").map(String.init)
        if parts.first == "packages", parts.count >= 3 {
            // packages/<pkg>/<path inside lib> : SDK package, then pub cache.
            let pkg = parts[1]
            let inner = parts[2...].joined(separator: "/")
            out.append(sdk.appendingPathComponent("packages/\(pkg)/lib/\(inner)"))
            let pub = URL(fileURLWithPath: ProcessInfo.processInfo.environment["PUB_CACHE"] ??
                FileManager.default.homeDirectoryForCurrentUser.appendingPathComponent(".pub-cache").path)
                .appendingPathComponent("hosted/pub.dev")
            let versions = ((try? fm.contentsOfDirectory(atPath: pub.path)) ?? []).filter { $0.hasPrefix("\(pkg)-") }
                .sorted { $0.compare($1, options: .numeric) == .orderedDescending }
            out += versions.map { pub.appendingPathComponent("\($0)/lib/\(inner)") }
        } else {
            // Framework shaders bundled at shaders/<file>.
            for dir in ["packages/flutter/lib/src/material/shaders", "packages/flutter/lib/src/widgets/shaders"] {
                out.append(sdk.appendingPathComponent("\(dir)/\(file)"))
            }
        }
        return out.filter { fm.fileExists(atPath: $0.path) }
    }

    static func compile(_ src: URL, stages: [String], to out: URL, sdk: URL) throws {
        let compiler = impellerc(in: sdk)
        let shaderLib = compiler.deletingLastPathComponent().appendingPathComponent("shader_lib")
        try Zip.run(compiler.path, stages + [
            "--iplr", "--sl=\(out.path)", "--spirv=\(out.path).spirv",
            "--input=\(src.path)", "--input-type=frag",
            "--include=\(src.deletingLastPathComponent().path)", "--include=\(shaderLib.path)",
        ])
        try? FileManager.default.removeItem(at: URL(fileURLWithPath: out.path + ".spirv"))
    }

    /// Recompiles every provable shader under `assets` in place.
    public static func apply(assets: URL, sdk: URL?) -> Result {
        let fm = FileManager.default
        var shaders: [String] = []
        if let e = fm.enumerator(atPath: assets.path) {
            for case let rel as String in e where rel.hasSuffix(".frag") { shaders.append(rel) }
        }
        shaders.sort()
        if shaders.isEmpty { return Result(impellerReady: true, recompiled: [], uncovered: []) }
        guard let sdk else { return Result(impellerReady: false, recompiled: [], uncovered: shaders) }

        let tmp = fm.temporaryDirectory.appendingPathComponent("denizen-shaders-\(UUID().uuidString)")
        try? fm.createDirectory(at: tmp, withIntermediateDirectories: true)
        defer { try? fm.removeItem(at: tmp) }

        var recompiled: [String] = [], uncovered: [String] = []
        for rel in shaders {
            let target = assets.appendingPathComponent(rel)
            guard let original = try? Data(contentsOf: target) else { uncovered.append(rel); continue }
            var done = false
            for (i, src) in candidates(for: rel, sdk: sdk).enumerated() {
                let probe = tmp.appendingPathComponent("probe-\(i).frag")
                guard (try? compile(src, stages: androidStages, to: probe, sdk: sdk)) != nil,
                      (try? Data(contentsOf: probe)) == original else { continue }
                let full = tmp.appendingPathComponent("full-\(i).frag")
                guard (try? compile(src, stages: androidStages + ["--runtime-stage-metal"], to: full, sdk: sdk)) != nil,
                      (try? fm.replaceItemAt(target, withItemAt: full)) != nil else { continue }
                recompiled.append(rel)
                done = true
                break
            }
            if !done { uncovered.append(rel) }
        }
        return Result(impellerReady: uncovered.isEmpty, recompiled: recompiled, uncovered: uncovered)
    }
}
