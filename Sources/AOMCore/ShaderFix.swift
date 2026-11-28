import Foundation

/// Impeller on macOS needs Metal versions of an app's runtime shaders, and
/// an Android build ships only SkSL, GLES and Vulkan. The Flutter framework's
/// own shaders (ink sparkle, stretch overscroll) are identical in every app
/// built with the same Flutter, so we recompile them from the SDK's sources
/// with every backend, Metal included. Impeller is enabled only when every
/// shader in the app was covered; otherwise the app keeps Skia.
public enum ShaderFix {
    /// Asset file name -> framework source, relative to the SDK.
    static let frameworkShaders: [String: String] = [
        "ink_sparkle.frag": "packages/flutter/lib/src/material/shaders/ink_sparkle.frag",
        "stretch_effect.frag": "packages/flutter/lib/src/widgets/shaders/stretch_effect.frag",
    ]

    public struct Result: Equatable {
        public let impellerReady: Bool
        public let recompiled: [String]
        public let uncovered: [String]
    }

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

    /// Recompiles the framework shaders in `assets/shaders` in place.
    public static func apply(assets: URL, sdk: URL?) -> Result {
        let shaderDir = assets.appendingPathComponent("shaders")
        let files = ((try? FileManager.default.contentsOfDirectory(atPath: shaderDir.path)) ?? [])
            .filter { $0.hasSuffix(".frag") }.sorted()
        if files.isEmpty { return Result(impellerReady: true, recompiled: [], uncovered: []) }
        guard let sdk else { return Result(impellerReady: false, recompiled: [], uncovered: files) }

        let compiler = impellerc(in: sdk)
        let shaderLib = compiler.deletingLastPathComponent().appendingPathComponent("shader_lib")
        var recompiled: [String] = [], uncovered: [String] = []
        for f in files {
            guard let rel = frameworkShaders[f] else { uncovered.append(f); continue }
            let src = sdk.appendingPathComponent(rel)
            let out = shaderDir.appendingPathComponent(f)
            let tmp = shaderDir.appendingPathComponent("\(f).aom-tmp")
            do {
                try Zip.run(compiler.path, [
                    "--sksl", "--runtime-stage-gles", "--runtime-stage-gles3", "--runtime-stage-vulkan",
                    "--runtime-stage-metal", "--iplr",
                    "--sl=\(tmp.path)", "--spirv=\(tmp.path).spirv",
                    "--input=\(src.path)", "--input-type=frag",
                    "--include=\(src.deletingLastPathComponent().path)", "--include=\(shaderLib.path)",
                ])
                try? FileManager.default.removeItem(at: URL(fileURLWithPath: tmp.path + ".spirv"))
                _ = try FileManager.default.replaceItemAt(out, withItemAt: tmp)
                recompiled.append(f)
            } catch {
                try? FileManager.default.removeItem(at: tmp)
                uncovered.append(f)
            }
        }
        return Result(impellerReady: uncovered.isEmpty, recompiled: recompiled, uncovered: uncovered)
    }
}
