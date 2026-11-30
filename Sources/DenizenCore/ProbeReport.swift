import Foundation

public enum ProbeReport {
    public static func text(_ p: ApkProbe) -> String {
        var lines: [String] = []
        let laneName = p.lane == .flutter ? "F (Flutter: Dart snapshot on our macOS engine)" : "J (Java/Kotlin: ART with our framework; classic views and AppCompat, Compose for verified apps)"
        lines.append("apk:      \(p.apkPath)")
        lines.append("lane:     \(laneName)")
        lines.append("abis:     \(p.abis.joined(separator: ", "))")
        lines.append("dex:      \(p.dexCount) file(s)")
        if let s = p.snapshot {
            lines.append("snapshot: \(s.versionHash) \(s.kind?.description ?? "kind \(s.kindRaw)") \(s.length) bytes")
            lines.append("          os=\(s.targetOS ?? "?") arch=\(s.targetArch ?? "?") compressed-pointers=\(s.compressedPointers)")
            lines.append("features: \(s.features.joined(separator: " "))")
        }
        if !p.engineRevisions.isEmpty {
            lines.append("engine:   \(p.engineRevisions.joined(separator: ", ")) (candidate revisions in libflutter.so)")
        }
        let arm64 = p.nativeLibs.filter { $0.abi == ApkProbe.preferredABI }
        lines.append("native (\(ApkProbe.preferredABI), \(arm64.count)):")
        for lib in arm64 {
            lines.append("  \(lib.name.padding(toLength: 40, withPad: " ", startingAt: 0)) \(lib.size / 1024) KB  [\(NativeLibPolicy.classify(lib.name).rawValue)]")
        }
        if !p.channels.isEmpty {
            lines.append("channels (\(p.channels.count)):")
            lines += p.channels.map { "  \($0)" }
        }
        if !p.dartPackages.isEmpty {
            lines.append("dart packages (\(p.dartPackages.count)): \(p.dartPackages.joined(separator: " "))")
        }
        if p.usesCompose { lines.append("ui:       Jetpack Compose") }
        if let reason = p.unsupportedReason { lines.append("status:   not supported yet. \(reason)") }
        return lines.joined(separator: "\n")
    }

    public static func json(_ p: ApkProbe) -> String {
        let id = ApkIdentity.read(apk: p.apkPath)
        var obj: [String: Any] = [
            "apk": p.apkPath,
            "package": id.package,
            "label": id.label,
            "versionName": id.versionName ?? NSNull(),
            "lane": p.lane.rawValue,
            "abis": p.abis,
            "dexCount": p.dexCount,
            "engineRevisions": p.engineRevisions,
            "channels": p.channels,
            "dartPackages": p.dartPackages,
            "usesCompose": p.usesCompose,
            "unsupportedReason": p.unsupportedReason ?? NSNull(),
            "nativeLibs": p.nativeLibs.map { ["abi": $0.abi, "name": $0.name, "size": $0.size, "policy": NativeLibPolicy.classify($0.name).rawValue] },
        ]
        if let s = p.snapshot {
            obj["snapshot"] = [
                "symbol": s.symbol, "versionHash": s.versionHash, "kind": s.kindRaw,
                "length": s.length, "features": s.features,
                "os": s.targetOS as Any, "arch": s.targetArch as Any,
                "compressedPointers": s.compressedPointers,
            ]
        }
        let data = (try? JSONSerialization.data(withJSONObject: obj, options: [.prettyPrinted, .sortedKeys])) ?? Data()
        return String(decoding: data, as: UTF8.self)
    }
}

/// How each Android native library gets satisfied on macOS.
public enum NativeLibPolicy: String {
    /// Replaced by our engine; never loaded.
    case engine
    /// The Dart snapshot itself.
    case snapshot
    /// A macOS build of the same library stands in for it.
    case substitute
    /// Needs the ELF loader + bionic shim (not built yet).
    case elf

    static let substitutes: [String] = [
        "libtensorflowlite", "libllama", "libggml", "libmtmd", "libsqlite", "libsqlcipher",
    ]

    public static func classify(_ name: String) -> NativeLibPolicy {
        switch name {
        case "libflutter.so": return .engine
        case "libapp.so": return .snapshot
        case "libdartjni.so": return .substitute
        default:
            return substitutes.contains { name.hasPrefix($0) } ? .substitute : .elf
        }
    }
}
