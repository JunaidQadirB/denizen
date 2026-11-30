import Foundation

/// Turns a Flutter APK into a real macOS app: `~/Applications/<Label>.app`
/// whose executable is a copy of denizen-host, configured by Resources/denizen.json.
/// The APK and the app's data live in Application Support, so the bundle
/// stays small and reinstalling keeps the data.
public struct MacAppBundle {
    public let appURL: URL

    public static func install(apk: String, paths: DenizenPaths = DenizenPaths(),
                               applications: URL = MacAppBundle.defaultApplications(),
                               force: Bool = false) throws -> MacAppBundle {
        let fm = FileManager.default
        let probe = try ApkProbe(apk: apk, workDir: fm.temporaryDirectory)
        if let reason = probe.unsupportedReason, !force { throw RunError.unsupported(reason) }
        if probe.lane == .java {
            return try JavaAppBundle.install(apk: apk, paths: paths, applications: applications)
        }
        guard probe.lane == .flutter else { throw RunError.notFlutter }
        guard let runtime = paths.installedRuntime(for: probe.engineRevisions) else {
            throw RunError.noRuntime(probe.engineRevisions)
        }
        let id = ApkIdentity.read(apk: apk)
        let appDir = paths.app(id: id.package)
        try fm.createDirectory(at: appDir, withIntermediateDirectories: true)

        // Keep our own copy of the APK so the original can move.
        let apkCopy = appDir.appendingPathComponent("app.apk")
        if URL(fileURLWithPath: apk).standardizedFileURL != apkCopy.standardizedFileURL {
            try? fm.removeItem(at: apkCopy)
            try fm.copyItem(at: URL(fileURLWithPath: apk), to: apkCopy)
        }
        let bundle = try FlutterAppBundle.prepare(apk: apkCopy.path, into: appDir, engineRevision: runtime.revision)
        let native = appDir.appendingPathComponent("native")
        let arm64Libs = probe.nativeLibs.filter { $0.abi == ApkProbe.preferredABI }.map(\.name)
        let staged = try Substitutes.stage(for: arm64Libs, into: native, apk: apkCopy.path)
        Substitutes.patchNativeAssetsManifest(assets: bundle.assets, staged: staged)

        try fm.createDirectory(at: applications, withIntermediateDirectories: true)
        let finalURL = applications.appendingPathComponent("\(safeName(id.label)).app")
        let appURL = try MacAppBundle.staging(for: finalURL)
        let contents = appURL.appendingPathComponent("Contents")
        let macos = contents.appendingPathComponent("MacOS")
        let resources = contents.appendingPathComponent("Resources")
        try fm.createDirectory(at: macos, withIntermediateDirectories: true)
        try fm.createDirectory(at: resources, withIntermediateDirectories: true)

        // Executable: denizen-host, pointed at the shared runtime's framework.
        let exeName = safeName(id.label).replacingOccurrences(of: " ", with: "")
        let exe = macos.appendingPathComponent(exeName)
        try fm.copyItem(at: runtime.dir.appendingPathComponent("denizen-host"), to: exe)
        try Zip.run("/usr/bin/install_name_tool", ["-add_rpath", runtime.dir.path, exe.path])
        try Zip.run("/usr/bin/codesign", ["--force", "--sign", "-", exe.path])

        var config: [String: String] = [
            "aot": bundle.libapp.path,
            "assets": bundle.assets.path,
            "icu": runtime.dir.appendingPathComponent("icudtl.dat").path,
            "data": bundle.data.path,
            "native": native.path,
            "title": id.label,
            "package": id.package,
            "version": id.versionName ?? "",
            "build": id.versionCode ?? "",
        ]
        if bundle.impellerReady { config["impeller"] = "1" }
        let json = try JSONSerialization.data(withJSONObject: config, options: [.prettyPrinted, .sortedKeys])
        try json.write(to: resources.appendingPathComponent("denizen.json"))

        var plist: [String: Any] = [
            "CFBundleExecutable": exeName,
            "CFBundleIdentifier": "denizen.\(id.package)",
            "CFBundleName": id.label,
            "CFBundleDisplayName": id.label,
            "CFBundlePackageType": "APPL",
            "CFBundleShortVersionString": id.versionName ?? "1.0",
            "CFBundleInfoDictionaryVersion": "6.0",
            "LSMinimumSystemVersion": "15.0",
            "NSHighResolutionCapable": true,
            "DenizenSourcePackage": id.package,
            "NSHumanReadableCopyright": MacAppBundle.credit,  // the About panel's last line
            "NSCameraUsageDescription": "\(id.label) wants to use the camera.",
            "NSMicrophoneUsageDescription": "\(id.label) wants to use the microphone.",
            "NSLocationUsageDescription": "\(id.label) wants to know your location.",
            "NSLocationWhenInUseUsageDescription": "\(id.label) wants to know your location.",
            "NSContactsUsageDescription": "\(id.label) wants to read your contacts.",
            "NSPhotoLibraryUsageDescription": "\(id.label) wants to access your photos.",
        ]
        if try writeIcon(apk: apkCopy.path, to: resources.appendingPathComponent("AppIcon.icns")) {
            plist["CFBundleIconFile"] = "AppIcon"
        }
        let plistData = try PropertyListSerialization.data(fromPropertyList: plist, format: .xml, options: 0)
        try plistData.write(to: contents.appendingPathComponent("Info.plist"))
        try Zip.run("/usr/bin/codesign", ["--force", "--sign", "-", appURL.path])
        return MacAppBundle(appURL: try MacAppBundle.commit(staging: appURL, to: finalURL))
    }

    /// A fresh hidden folder beside `final` to build the new bundle in (same volume, so the
    /// swap in commit is one rename).
    static func staging(for final: URL) throws -> URL {
        let fm = FileManager.default
        let dir = final.deletingLastPathComponent().appendingPathComponent(".\(final.lastPathComponent).new")
        try? fm.removeItem(at: dir)
        try fm.createDirectory(at: dir, withIntermediateDirectories: true)
        return dir
    }

    /// Puts the built bundle at `final` in one step: an existing app is swapped, not deleted
    /// and recreated, so Spotlight, Raycast and the Dock keep seeing one app at that path.
    /// Then tells LaunchServices about it.
    static func commit(staging: URL, to final: URL) throws -> URL {
        let fm = FileManager.default
        if fm.fileExists(atPath: final.path) {
            _ = try fm.replaceItemAt(final, withItemAt: staging)
        } else {
            try fm.moveItem(at: staging, to: final)
        }
        _ = try? Zip.run("/System/Library/Frameworks/CoreServices.framework/Frameworks/LaunchServices.framework/Support/lsregister", ["-f", final.path])
        return final
    }

    /// Says where an installed app comes from, so it isn't taken for a native Mac app.
    public static let credit = "Android app · runs on Denizen"

    /// ~/Applications, or DENIZEN_APPLICATIONS_DIR (tests install elsewhere).
    public static func defaultApplications() -> URL {
        if let dir = ProcessInfo.processInfo.environment["DENIZEN_APPLICATIONS_DIR"], !dir.isEmpty {
            return URL(fileURLWithPath: dir)
        }
        return FileManager.default.homeDirectoryForCurrentUser.appendingPathComponent("Applications")
    }

    static func safeName(_ s: String) -> String {
        let bad = CharacterSet(charactersIn: "/:\\")
        let cleaned = s.components(separatedBy: bad).joined(separator: "-").trimmingCharacters(in: .whitespaces)
        return cleaned.isEmpty ? "App" : cleaned
    }

    /// Largest raster launcher icon in the APK, converted to .icns.
    static func writeIcon(apk: String, to icns: URL) throws -> Bool {
        let tmp = FileManager.default.temporaryDirectory.appendingPathComponent("denizen-icon-\(UUID().uuidString).png")
        defer { try? FileManager.default.removeItem(at: tmp) }
        guard try writeIconPNG(apk: apk, to: tmp) else { return false }
        IconBadge.apply(toPNG: tmp)
        try Zip.run("/usr/bin/sips", ["-s", "format", "icns", tmp.path, "--out", icns.path])
        return FileManager.default.fileExists(atPath: icns.path)
    }

    /// The app's icon as a 512px PNG, without installing: the APK's largest raster launcher
    /// icon, else (an icon drawn only as vectors) the lane J runtime's rendering of it.
    public static func iconPNG(apk: String, to png: URL, paths: DenizenPaths = DenizenPaths()) throws -> Bool {
        if try writeIconPNG(apk: apk, to: png) { return true }
        guard let launcher = try? JavaAppBundle.launcher(paths: paths) else { return false }
        let scratch = FileManager.default.temporaryDirectory.appendingPathComponent("denizen-icon-apps-\(UUID().uuidString)")
        defer { try? FileManager.default.removeItem(at: scratch) }
        try FileManager.default.createDirectory(at: scratch, withIntermediateDirectories: true)
        return JavaAppBundle.renderIconPNG(launcher: launcher, apk: URL(fileURLWithPath: apk), appsDir: scratch.path, to: png)
    }

    /// Largest raster launcher icon in the APK as a 512px PNG.
    static func writeIconPNG(apk: String, to out: URL) throws -> Bool {
        let entries = try Zip.list(apk)
        let density = ["xxxhdpi", "xxhdpi", "xhdpi", "hdpi", "mdpi"]
        func rank(_ name: String) -> Int {
            density.firstIndex { name.contains($0) } ?? density.count
        }
        let byName = entries.map(\.name).filter {
            $0.hasPrefix("res/") && $0.hasSuffix(".png") && ($0.contains("ic_launcher") || $0.contains("launcher_icon"))
                && !$0.contains("foreground") && !$0.contains("background") && !$0.contains("monochrome")
        }.sorted { rank($0) < rank($1) }
        guard let best = iconFromResourceTable(apk: apk) ?? byName.first else { return false }
        let tmp = FileManager.default.temporaryDirectory.appendingPathComponent("denizen-icon-\(UUID().uuidString)")
        defer { try? FileManager.default.removeItem(at: tmp) }
        try Zip.extract(apk, entries: [best], to: tmp)
        let png = tmp.appendingPathComponent(best)
        try Zip.run("/usr/bin/sips", ["-z", "512", "512", "-s", "format", "png", png.path, "--out", out.path])
        return FileManager.default.fileExists(atPath: out.path)
    }

    /// Release APKs often obfuscate resource file names (res/BW.xml), and
    /// the launcher icon is usually an adaptive XML. aapt2 maps it back: find
    /// the resource that owns the badging icon file and take its
    /// highest-density PNG.
    static func iconFromResourceTable(apk: String) -> String? {
        guard let aapt = ApkIdentity.findAapt2(),
              let badging = try? Zip.run(aapt, ["dump", "badging", apk]),
              let table = try? Zip.run(aapt, ["dump", "resources", apk]) else { return nil }
        let iconFile = badging.split(separator: "\n")
            .first { $0.hasPrefix("application-icon-") || $0.hasPrefix("application: ") && $0.contains("icon='") }
            .flatMap { line -> String? in
                guard let r = line.range(of: "'res/") else { return nil }
                let rest = line[line.index(after: r.lowerBound)...]
                return rest.firstIndex(of: "'").map { String(rest[..<$0]) }
            }
        return pickIcon(resourceTable: table, iconFile: iconFile)
    }

    static func pickIcon(resourceTable table: String, iconFile: String?) -> String? {
        if let f = iconFile, f.hasSuffix(".png") { return f }
        let density = ["xxxhdpi", "xxhdpi", "xhdpi", "hdpi", "mdpi"]
        var block: [String] = []
        var found: [String]?
        for line in table.split(separator: "\n").map(String.init) {
            if line.trimmingCharacters(in: .whitespaces).hasPrefix("resource ") {
                if let f = iconFile, block.contains(where: { $0.contains(f) }) { found = block; break }
                block = []
            }
            block.append(line)
        }
        if found == nil, let f = iconFile, block.contains(where: { $0.contains(f) }) { found = block }
        guard let lines = found else { return nil }
        for d in density {
            if let l = lines.first(where: { $0.contains("(\(d))") && $0.contains(".png") }),
               let r = l.range(of: "res/") {
                return String(l[r.lowerBound...].prefix { $0 != " " })
            }
        }
        return nil
    }
}
