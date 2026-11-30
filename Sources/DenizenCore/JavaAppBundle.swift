import Foundation

/// Lane J: Java/Kotlin APKs run on ART through the denizen-art launcher
/// (lanej/launcher). Installing makes `~/Applications/<Label>.app` whose
/// executable is a two-line script that execs denizen-art on our copy of the APK,
/// so a running app is one process: ART, our framework and the app.
public enum JavaAppBundle {
    /// The ART runtime tree from art/build-macos.sh + lanej/build-j2.sh
    /// (bin/denizen-art, lib/art, lib/java/dex/art). DENIZEN_ART_ROOT overrides it.
    public static func runtimeRoot(paths: DenizenPaths = DenizenPaths()) -> URL {
        if let dir = ProcessInfo.processInfo.environment["DENIZEN_ART_ROOT"], !dir.isEmpty {
            return URL(fileURLWithPath: dir)
        }
        return paths.root.appendingPathComponent("art")
    }

    public static func launcher(paths: DenizenPaths = DenizenPaths()) throws -> URL {
        let exe = runtimeRoot(paths: paths).appendingPathComponent("bin/denizen-art")
        guard FileManager.default.isExecutableFile(atPath: exe.path) else {
            throw JavaLaneError.noRuntime(exe.path)
        }
        return exe
    }

    public static func install(apk: String, paths: DenizenPaths = DenizenPaths(),
                               applications: URL) throws -> MacAppBundle {
        let fm = FileManager.default
        let exe = try launcher(paths: paths)
        let id = ApkIdentity.read(apk: apk)
        let appDir = paths.app(id: id.package)
        try fm.createDirectory(at: appDir, withIntermediateDirectories: true)
        let apkCopy = appDir.appendingPathComponent("app.apk")
        if URL(fileURLWithPath: apk).standardizedFileURL != apkCopy.standardizedFileURL {
            try? fm.removeItem(at: apkCopy)
            try fm.copyItem(at: URL(fileURLWithPath: apk), to: apkCopy)
        }
        compileAheadOfTime(apk: apkCopy, paths: paths)

        try fm.createDirectory(at: applications, withIntermediateDirectories: true)
        let finalURL = applications.appendingPathComponent("\(MacAppBundle.safeName(id.label)).app")
        let appURL = try MacAppBundle.staging(for: finalURL)
        let contents = appURL.appendingPathComponent("Contents")
        let macos = contents.appendingPathComponent("MacOS")
        let resources = contents.appendingPathComponent("Resources")
        try fm.createDirectory(at: macos, withIntermediateDirectories: true)
        try fm.createDirectory(at: resources, withIntermediateDirectories: true)

        let exeName = MacAppBundle.safeName(id.label).replacingOccurrences(of: " ", with: "")
        let bundleExe = macos.appendingPathComponent(exeName)
        let appsDir = appDir.deletingLastPathComponent().path
        // A Mach-O stub (bin/denizen-app-stub) reading Resources/denizen-launch: app search
        // (Raycast, Alfred) can skip a bundle whose executable is a script. Older runtimes
        // without the stub get the script.
        let stub = runtimeRoot(paths: paths).appendingPathComponent("bin/denizen-app-stub")
        if fm.isExecutableFile(atPath: stub.path) {
            try fm.copyItem(at: stub, to: bundleExe)
            try "\(exe.path)\n\(apkCopy.path)\n\(appsDir)\n"
                .write(to: resources.appendingPathComponent("denizen-launch"), atomically: true, encoding: .utf8)
        } else {
            try launchScript(launcher: exe.path, apk: apkCopy.path, appsDir: appsDir)
                .write(to: bundleExe, atomically: true, encoding: .utf8)
        }
        try fm.setAttributes([.posixPermissions: 0o755], ofItemAtPath: bundleExe.path)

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
            "NSHumanReadableCopyright": MacAppBundle.credit,
            "DenizenLane": "J",
        ]
        plist.merge(privacyUsage(permissions: id.permissions)) { _, new in new }
        let icns = resources.appendingPathComponent("AppIcon.icns")
        if try MacAppBundle.writeIcon(apk: apkCopy.path, to: icns)
            || renderIcon(launcher: exe, apk: apkCopy, appsDir: appsDir, to: icns) {
            plist["CFBundleIconFile"] = "AppIcon"
        }
        let plistData = try PropertyListSerialization.data(fromPropertyList: plist, format: .xml, options: 0)
        try plistData.write(to: contents.appendingPathComponent("Info.plist"))
        try Zip.run("/usr/bin/codesign", ["--force", "--sign", "-", appURL.path])
        return MacAppBundle(appURL: try MacAppBundle.commit(staging: appURL, to: finalURL))
    }

    /// Info.plist usage descriptions for the Android permissions that map to a macOS privacy
    /// prompt. macOS refuses microphone access to an app whose Info.plist has no
    /// NSMicrophoneUsageDescription, so an app asking for RECORD_AUDIO gets one.
    static func privacyUsage(permissions: [String]) -> [String: String] {
        var usage: [String: String] = [:]
        if permissions.contains("android.permission.RECORD_AUDIO") {
            usage["NSMicrophoneUsageDescription"] = "This Android app records audio with your microphone."
        }
        return usage
    }

    /// An icon with no PNG in the APK (a vector or adaptive icon): denizen-art draws it with
    /// the app's own resources (DENIZEN_RENDER_ICON), shaped as a Mac app icon, then sips
    /// makes the .icns. False if the runtime can't (an older one) or the icon doesn't draw.
    static func renderIcon(launcher: URL, apk: URL, appsDir: String, to icns: URL) -> Bool {
        let png = FileManager.default.temporaryDirectory.appendingPathComponent("denizen-icon-\(UUID().uuidString).png")
        defer { try? FileManager.default.removeItem(at: png) }
        guard renderIconPNG(launcher: launcher, apk: apk, appsDir: appsDir, to: png) else { return false }
        IconBadge.apply(toPNG: png)
        _ = try? Zip.run("/usr/bin/sips", ["-s", "format", "icns", png.path, "--out", icns.path])
        return FileManager.default.fileExists(atPath: icns.path)
    }

    /// The rendered icon as a 512px PNG (sips writes .icns from 512px, not the 1024px render).
    static func renderIconPNG(launcher: URL, apk: URL, appsDir: String, to png: URL) -> Bool {
        let p = Process()
        p.executableURL = launcher
        p.arguments = [apk.path]
        var env = ProcessInfo.processInfo.environment
        env["DENIZEN_RENDER_ICON"] = png.path
        env["DENIZEN_HEADLESS"] = "1"
        env["DENIZEN_APPS_DIR"] = appsDir
        p.environment = env
        p.standardOutput = FileHandle.nullDevice
        p.standardError = FileHandle.nullDevice
        do {
            try p.run()
            p.waitUntilExit()
            guard FileManager.default.fileExists(atPath: png.path) else { return false }
            try Zip.run("/usr/bin/sips", ["-z", "512", "512", png.path])
        } catch {
            return false
        }
        return FileManager.default.fileExists(atPath: png.path)
    }

    /// Verifies and quickens the APK's dex once (bin/denizen-compile, next to denizen-art), so
    /// launches skip verification. The app still runs without it, so a failure is
    /// reported and the install goes on.
    static func compileAheadOfTime(apk: URL, paths: DenizenPaths) {
        let tool = runtimeRoot(paths: paths).appendingPathComponent("bin/denizen-compile")
        guard FileManager.default.isExecutableFile(atPath: tool.path) else { return }
        do {
            _ = try Zip.run(tool.path, [apk.path])
        } catch {
            FileHandle.standardError.write(Data("denizen: ahead-of-time compile skipped: \(error)\n".utf8))
        }
    }

    /// The bundle's executable. `exec` keeps it one process (the script's pid
    /// becomes denizen-art's).
    static func launchScript(launcher: String, apk: String, appsDir: String) -> String {
        """
        #!/bin/sh
        # Denizen lane J: run this app's APK on ART.
        DENIZEN_APPS_DIR=\(shellQuote(appsDir)) exec \(shellQuote(launcher)) \(shellQuote(apk))

        """
    }

    static func shellQuote(_ s: String) -> String {
        "'" + s.replacingOccurrences(of: "'", with: "'\\''") + "'"
    }
}

public enum JavaLaneError: Error, CustomStringConvertible {
    case noRuntime(String)

    public var description: String {
        switch self {
        case let .noRuntime(path):
            "no ART runtime at \(path); build it with art/build-macos.sh and lanej/build-j2.sh --install"
        }
    }
}
