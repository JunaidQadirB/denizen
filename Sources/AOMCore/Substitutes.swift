import Foundation

/// Native-library substitution: an Android `.so` the app opens by bare name
/// is answered by a macOS build of the same library, placed under the
/// Android name in a directory on `DYLD_LIBRARY_PATH`. No ELF loading, no
/// emulation; symbols resolve by name.
public enum Substitutes {
    public struct Rule: Sendable {
        /// The Android file name the Dart code passes to DynamicLibrary.open.
        public let androidName: String
        /// Where a macOS build can be found, first match wins. Globs allowed
        /// in the last path component's parent (`*` = any version dir).
        public let macCandidates: [String]
    }

    public static let rules: [Rule] = [
        // package:jni (jnigen plugins): libdartjni built for macOS on aomjni,
        // the fake JVM (jni/build.sh).
        Rule(androidName: "libdartjni.so", macCandidates: [
            "~/Library/Application Support/apk-on-mac/substitutes/libdartjni-*.dylib",
        ]),
        Rule(androidName: "libtensorflowlite_jni.so", macCandidates: [
            "~/Library/Application Support/apk-on-mac/substitutes/libtensorflowlite_c-mac.dylib",
            "~/.pub-cache/hosted/pub.dev/tflite_flutter-*/macos/libtensorflowlite_c-mac.dylib",
        ]),
    ]

    /// Links substitutes for the libs this APK ships into `dir`. Returns the
    /// Android names that were satisfied.
    @discardableResult
    public static func stage(for libs: [String], into dir: URL) throws -> [String] {
        let fm = FileManager.default
        try fm.createDirectory(at: dir, withIntermediateDirectories: true)
        var staged: [String] = []
        for rule in rules where libs.contains(rule.androidName) {
            guard let src = rule.macCandidates.lazy.compactMap(resolve).first else { continue }
            let dst = dir.appendingPathComponent(rule.androidName)
            try? fm.removeItem(at: dst)
            try fm.createSymbolicLink(at: dst, withDestinationURL: URL(fileURLWithPath: src))
            staged.append(rule.androidName)
        }
        return staged
    }

    /// Expands `~` and a single `*` path component, newest match last-sorted.
    static func resolve(_ pattern: String) -> String? {
        let fm = FileManager.default
        let expanded = (pattern as NSString).expandingTildeInPath
        guard expanded.contains("*") else { return fm.fileExists(atPath: expanded) ? expanded : nil }
        let parts = expanded.split(separator: "/", omittingEmptySubsequences: false).map(String.init)
        guard let star = parts.firstIndex(where: { $0.contains("*") }) else { return nil }
        let parent = parts[..<star].joined(separator: "/")
        let prefix = parts[star].components(separatedBy: "*").first ?? ""
        let rest = parts[(star + 1)...].joined(separator: "/")
        let entries = ((try? fm.contentsOfDirectory(atPath: parent)) ?? [])
            .filter { $0.hasPrefix(prefix) }
            .sorted { $0.compare($1, options: .numeric) == .orderedDescending }
        for e in entries {
            let p = rest.isEmpty ? "\(parent)/\(e)" : "\(parent)/\(e)/\(rest)"
            if fm.fileExists(atPath: p) { return p }
        }
        return nil
    }
}
