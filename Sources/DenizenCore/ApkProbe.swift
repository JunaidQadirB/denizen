import Foundation

/// What an APK is made of, as far as running it on macOS is concerned.
public struct ApkProbe {
    public enum Lane: String {
        /// Flutter: run the Dart AOT snapshot in our macOS engine.
        case flutter = "F"
        /// Java/Kotlin: ART plus our framework (lane J, early).
        case java = "J"
    }

    public struct NativeLib: Equatable {
        public let abi: String
        public let name: String
        public let size: Int
    }

    public let apkPath: String
    public let lane: Lane
    public let abis: [String]
    public let nativeLibs: [NativeLib]
    public let dexCount: Int
    /// Present for Flutter APKs with an arm64 libapp.so.
    public let snapshot: DartSnapshotInfo?
    /// Engine revision embedded in libflutter.so (a flutter/flutter commit).
    public let engineRevisions: [String]
    /// Platform channels named in the Dart snapshot.
    public let channels: [String]
    /// Dart packages compiled into the snapshot.
    public let dartPackages: [String]

    /// Built with Jetpack Compose (from the library version files, which R8 keeps).
    public let usesCompose: Bool
    /// Why Denizen can't run this APK yet, in words for the person installing it.
    public let unsupportedReason: String?

    public static let preferredABI = "arm64-v8a"

    public static func usesCompose(entryNames: [String]) -> Bool {
        entryNames.contains { $0.hasPrefix("META-INF/androidx.compose.") }
    }

    /// Compose apps verified to run on Denizen (first screen, input, their main features), so
    /// they install without "Try Anyway" while Compose support as a whole is unfinished.
    public static let verifiedComposeApps: Set<String> = [
        "com.chmouel.noisetimer",  // Noise Timer (F-Droid): noise, sleep timer sheet, volume, About
    ]

    public static func unsupportedReason(lane: Lane, entryNames: [String], package: String? = nil) -> String? {
        guard lane == .java, usesCompose(entryNames: entryNames) else { return nil }
        if let package, verifiedComposeApps.contains(package) { return nil }
        return "This app is built with Jetpack Compose, which Denizen can't run yet. "
            + "Apps built with classic Android views, and Flutter apps, work. Compose support is planned."
    }

    public init(apk path: String, workDir: URL) throws {
        apkPath = path
        let entries = try Zip.list(path)
        let names = entries.map(\.name)
        // A debug build has no libapp.so: its Dart is kernel for the JIT VM.
        let isDebugFlutter = names.contains("assets/flutter_assets/kernel_blob.bin")
        let isFlutter = names.contains("lib/\(ApkProbe.preferredABI)/libapp.so") || isDebugFlutter
        usesCompose = ApkProbe.usesCompose(entryNames: names)
        // Only a Compose app needs its package (to check the verified list): aapt2 is slow-ish.
        let pkg = !isFlutter && ApkProbe.usesCompose(entryNames: names) ? ApkIdentity.read(apk: path).package : nil
        unsupportedReason = ApkProbe.unsupportedReason(lane: isFlutter ? .flutter : .java, entryNames: names, package: pkg)

        dexCount = entries.filter { $0.name.hasPrefix("classes") && $0.name.hasSuffix(".dex") }.count

        var libs: [NativeLib] = []
        for e in entries where e.name.hasPrefix("lib/") && e.name.hasSuffix(".so") {
            let parts = e.name.split(separator: "/")
            guard parts.count == 3 else { continue }
            libs.append(NativeLib(abi: String(parts[1]), name: String(parts[2]), size: e.size))
        }
        nativeLibs = libs
        abis = Array(Set(libs.map(\.abi))).sorted()

        let arm64 = libs.filter { $0.abi == ApkProbe.preferredABI }.map(\.name)
        guard arm64.contains("libapp.so") else {
            lane = isDebugFlutter ? .flutter : .java
            snapshot = nil
            channels = []
            dartPackages = []
            if isDebugFlutter, arm64.contains("libflutter.so") {
                let dir = workDir.appendingPathComponent("probe-\(UUID().uuidString)")
                defer { try? FileManager.default.removeItem(at: dir) }
                let lib = "lib/\(ApkProbe.preferredABI)/libflutter.so"
                try Zip.extract(path, entries: [lib], to: dir)
                let engine = (try? Data(contentsOf: dir.appendingPathComponent(lib))) ?? Data()
                engineRevisions = Array(Set(Strings.extract(from: engine, minLength: 40).filter(ApkProbe.isGitSHA))).sorted()
            } else {
                engineRevisions = []
            }
            return
        }
        lane = .flutter

        let dir = workDir.appendingPathComponent("probe-\(UUID().uuidString)")
        defer { try? FileManager.default.removeItem(at: dir) }
        let wanted = ["lib/\(ApkProbe.preferredABI)/libapp.so", "lib/\(ApkProbe.preferredABI)/libflutter.so"]
        try Zip.extract(path, entries: wanted, to: dir)

        let appData = try Data(contentsOf: dir.appendingPathComponent(wanted[0]))
        snapshot = try DartSnapshotInfo(elf: ELFFile(data: appData))

        let strings = Strings.extract(from: appData, minLength: 8)
        channels = ApkProbe.channelNames(in: strings)
        dartPackages = Array(Set(strings.compactMap(ApkProbe.packageName))).sorted()

        if let engine = try? Data(contentsOf: dir.appendingPathComponent(wanted[1])) {
            engineRevisions = Array(Set(Strings.extract(from: engine, minLength: 40).filter(ApkProbe.isGitSHA))).sorted()
        } else {
            engineRevisions = []
        }
    }

    static func isGitSHA(_ s: String) -> Bool {
        s.count == 40 && s.allSatisfy { $0.isHexDigit && !$0.isUppercase }
    }

    /// "package:url_launcher_android/src/x.dart" → "url_launcher_android"
    static func packageName(_ s: String) -> String? {
        guard s.hasPrefix("package:") else { return nil }
        let rest = s.dropFirst("package:".count)
        let name = rest.prefix { $0.isLetter || $0.isNumber || $0 == "_" }
        return name.isEmpty ? nil : String(name)
    }

    /// Pigeon APIs are collapsed to `dev.flutter.pigeon.<pkg>.<Api>`.
    static func channelNames(in strings: [String]) -> [String] {
        var out = Set<String>()
        for s in strings {
            if s.hasPrefix("dev.flutter.pigeon.") {
                let parts = s.split(separator: ".")
                if parts.count >= 5 { out.insert(parts.prefix(5).joined(separator: ".")) }
            } else if s.hasPrefix("plugins.flutter.io/") || s.hasPrefix("flutter/") {
                if s.allSatisfy({ $0.isLetter || $0.isNumber || "/_.-".contains($0) }) { out.insert(s) }
            }
        }
        return out.sorted()
    }
}

/// `strings(1)` over raw bytes: printable ASCII runs.
enum Strings {
    static func extract(from data: Data, minLength: Int) -> [String] {
        var out: [String] = []
        var run: [UInt8] = []
        run.reserveCapacity(256)
        data.withUnsafeBytes { (buf: UnsafeRawBufferPointer) in
            for b in buf {
                if b >= 0x20 && b < 0x7F {
                    run.append(b)
                } else {
                    if run.count >= minLength, let s = String(bytes: run, encoding: .ascii) { out.append(s) }
                    run.removeAll(keepingCapacity: true)
                }
            }
        }
        if run.count >= minLength, let s = String(bytes: run, encoding: .ascii) { out.append(s) }
        return out
    }
}
