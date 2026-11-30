import Foundation

/// A per-user LaunchAgent that keeps `denizen device` running, so Denizen is always in
/// `flutter devices` the way a started emulator is. Logs go to ~/Library/Logs/Denizen/device.log.
public enum DeviceAgent {
    public static let label = "dev.denizen.device"

    static var plistURL: URL {
        FileManager.default.homeDirectoryForCurrentUser.appendingPathComponent("Library/LaunchAgents/\(label).plist")
    }

    public static func install(denizenExecutable exe: URL) throws -> URL {
        let logs = FileManager.default.homeDirectoryForCurrentUser.appendingPathComponent("Library/Logs/Denizen")
        try FileManager.default.createDirectory(at: logs, withIntermediateDirectories: true)
        try FileManager.default.createDirectory(at: plistURL.deletingLastPathComponent(), withIntermediateDirectories: true)
        let log = logs.appendingPathComponent("device.log").path
        // launchd's PATH is minimal: pass the caller's, so the device finds adb and aapt2.
        let env = ProcessInfo.processInfo.environment
        var vars = ["PATH": env["PATH"] ?? "/usr/bin:/bin"]
        for k in ["ANDROID_HOME", "ANDROID_SDK_ROOT", "FLUTTER_ROOT"] { if let v = env[k] { vars[k] = v } }
        let plist: [String: Any] = [
            "Label": label,
            "ProgramArguments": [exe.path, "device"],
            "RunAtLoad": true,
            "KeepAlive": true,
            "ProcessType": "Interactive",  // it opens app windows
            "StandardOutPath": log,
            "StandardErrorPath": log,
            "EnvironmentVariables": vars,
        ]
        let data = try PropertyListSerialization.data(fromPropertyList: plist, format: .xml, options: 0)
        _ = try? launchctl(["bootout", "gui/\(getuid())/\(label)"])
        try data.write(to: plistURL)
        try launchctl(["bootstrap", "gui/\(getuid())", plistURL.path])
        return plistURL
    }

    public static func uninstall() throws {
        _ = try? launchctl(["bootout", "gui/\(getuid())/\(label)"])
        try? FileManager.default.removeItem(at: plistURL)
    }

    @discardableResult
    static func launchctl(_ args: [String]) throws -> Int32 {
        let p = Process()
        p.executableURL = URL(fileURLWithPath: "/bin/launchctl")
        p.arguments = args
        p.standardOutput = FileHandle.nullDevice
        p.standardError = FileHandle.nullDevice
        try p.run()
        p.waitUntilExit()
        guard p.terminationStatus == 0 else { throw DeviceError("launchctl \(args.joined(separator: " ")) failed (\(p.terminationStatus))") }
        return p.terminationStatus
    }
}
