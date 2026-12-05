import Foundation

/// Runs a Flutter project's integration tests on Denizen: a device of its own inside this
/// process (so `denizen device` and its apps are left alone), then `flutter test -d <it>
/// --reporter json`, whose stdout lines go to `onLine`. Test apps start with
/// DENIZEN_BACKGROUND=1: their windows show without taking focus from what the user is doing.
public final class TestRunner: @unchecked Sendable {
    public static let port: UInt16 = 5597
    public static let hostName = "Denizen-test.local"

    public let project: URL
    /// build/denizen-test in the project: the run's log and failure screenshots.
    public let outDir: URL
    let device: DenizenDevice
    private var serial: String?
    private let lock = NSLock()
    private var process: Process?
    private var stopped = false

    public init(project: URL, paths: DenizenPaths = DenizenPaths()) {
        self.project = project
        outDir = project.appendingPathComponent("build/denizen-test")
        device = DenizenDevice(paths: paths, folder: "device-test")
    }

    public var log: URL { outDir.appendingPathComponent("flutter-test.log") }

    /// The test files: those named (files or folders), else integration_test/*_test.dart.
    public static func testFiles(_ named: [String], in project: URL) -> [String] {
        let fm = FileManager.default
        let roots = named.isEmpty ? ["integration_test"] : named
        var out: [String] = []
        for r in roots {
            let url = r.hasPrefix("/") ? URL(fileURLWithPath: r) : project.appendingPathComponent(r)
            var isDir: ObjCBool = false
            guard fm.fileExists(atPath: url.path, isDirectory: &isDir) else { continue }
            if isDir.boolValue {
                let names = (try? fm.subpathsOfDirectory(atPath: url.path)) ?? []
                out += names.filter { $0.hasSuffix("_test.dart") }.sorted().map { url.appendingPathComponent($0).standardizedFileURL.path }
            } else {
                out.append(url.standardizedFileURL.path)
            }
        }
        return out
    }

    /// Starts the device and waits until adb lists it. Throws if adb or the port isn't there.
    public func startDevice() throws {
        if serial != nil { return }
        // adb would happily list another run's device under the same name, and this run
        // would drive it without noticing: refuse instead.
        if Self.listening(port: Self.port) {
            throw DeviceError("another `denizen test` is running (port \(Self.port) is taken); close its window or stop it first")
        }
        setenv("DENIZEN_BACKGROUND", "1", 1)
        setenv("DENIZEN_KEEP_FRAMES", "1", 1)  // for screenshot(name:)
        guard let adb = Self.adb() else {
            throw DeviceError("adb not found: install Android platform-tools or set ANDROID_HOME")
        }
        let start = Process()
        start.executableURL = adb
        start.arguments = ["start-server"]
        start.standardOutput = FileHandle.nullDevice
        start.standardError = FileHandle.nullDevice
        try start.run()
        start.waitUntilExit()

        let failed = Box<Error?>(nil)
        let device = self.device
        Thread.detachNewThread {
            do { try device.serve(port: Self.port, hostName: Self.hostName) } catch { failed.value = error }
        }
        // The device connects adb to itself every 2 s; wait for adb to list it.
        for _ in 0..<50 {
            if let error = failed.value {
                throw DeviceError("could not start the test device on port \(Self.port): \(error) (is another `denizen test` running?)")
            }
            if let list = AdbHost.request("host:devices"),
               let line = list.split(separator: "\n").first(where: { $0.hasSuffix(":\(Self.port)\tdevice") }) {
                serial = String(line.split(separator: "\t")[0])
                return
            }
            usleep(200_000)
        }
        throw DeviceError("adb never listed the test device on port \(Self.port)")
    }

    /// Runs `flutter test` over the files, calling onLine for each stdout line; returns its exit code.
    public func run(files: [String], flutterArgs: [String], onLine: @escaping @Sendable (String) -> Void) throws -> Int32 {
        try startDevice()
        guard let serial else { throw DeviceError("no test device") }
        guard let sdk = FlutterSDK.locate() else { throw DeviceError("no Flutter SDK found: put `flutter` on your PATH or set FLUTTER_ROOT") }
        // Every run starts from a fresh install: no app data left by an earlier (or stopped) run.
        try? FileManager.default.removeItem(at: device.root.appendingPathComponent("packages"))
        try FileManager.default.createDirectory(at: device.root.appendingPathComponent("packages"), withIntermediateDirectories: true)
        let shots = outDir.appendingPathComponent("screenshots")
        try? FileManager.default.removeItem(at: shots)
        try FileManager.default.createDirectory(at: shots, withIntermediateDirectories: true)
        FileManager.default.createFile(atPath: log.path, contents: nil)
        let logHandle = try FileHandle(forWritingTo: log)
        defer { try? logHandle.close() }

        let p = Process()
        p.executableURL = sdk.root.appendingPathComponent("bin/flutter")
        p.arguments = ["test"] + files + ["-d", serial, "--reporter", "json"] + flutterArgs
        p.currentDirectoryURL = project
        let out = Pipe()
        p.standardOutput = out
        p.standardError = logHandle
        lock.lock()
        if stopped { lock.unlock(); return 130 }
        process = p
        lock.unlock()
        try p.run()

        var pending = Data()
        let h = out.fileHandleForReading
        while true {
            let chunk = h.availableData
            if chunk.isEmpty { break }
            logHandle.write(chunk)
            pending.append(chunk)
            while let nl = pending.firstIndex(of: 0x0a) {
                let line = String(decoding: pending[pending.startIndex..<nl], as: UTF8.self)
                pending.removeSubrange(pending.startIndex...nl)
                onLine(line)
            }
        }
        p.waitUntilExit()
        lock.lock()
        process = nil
        lock.unlock()
        device.stopAll()
        return p.terminationStatus
    }

    /// The app's screen just before a failure was reported, saved for that test: flutter_test
    /// clears the screen before it prints the failure, so this is a frame from half a second
    /// earlier. nil if no app is running.
    public func screenshot(name: String) -> URL? {
        let safe = name.map { $0.isLetter || $0.isNumber ? $0 : "-" }.prefix(80)
        let url = outDir.appendingPathComponent("screenshots/\(String(safe)).png")
        return device.screenshot(to: url, before: 500) ? url : nil
    }

    /// Stops the run: flutter first (so it doesn't report the app's death as a failure), then the apps.
    public func stop() {
        lock.lock()
        stopped = true
        let p = process
        lock.unlock()
        if let p, p.isRunning {
            p.interrupt()
            for _ in 0..<60 where p.isRunning { usleep(50_000) }
            if p.isRunning { p.terminate() }
        }
        device.stopAll()
    }

    /// A stopped runner can run again (Rerun failed).
    public func reset() {
        lock.lock()
        stopped = false
        lock.unlock()
    }

    /// Takes the device off adb's list when the run is over.
    public func disconnect() {
        device.stopAll()
        if let serial { _ = AdbHost.request("host:disconnect:\(serial)") }
    }

    static func listening(port: UInt16) -> Bool {
        let fd = socket(AF_INET, SOCK_STREAM, 0)
        guard fd >= 0 else { return false }
        defer { close(fd) }
        var addr = sockaddr_in()
        addr.sin_family = sa_family_t(AF_INET)
        addr.sin_port = port.bigEndian
        addr.sin_addr.s_addr = inet_addr("127.0.0.1")
        return withUnsafePointer(to: &addr) {
            $0.withMemoryRebound(to: sockaddr.self, capacity: 1) { connect(fd, $0, socklen_t(MemoryLayout<sockaddr_in>.size)) == 0 }
        }
    }

    static func adb(environment: [String: String] = ProcessInfo.processInfo.environment) -> URL? {
        let fm = FileManager.default
        var candidates: [String] = []
        for key in ["ANDROID_HOME", "ANDROID_SDK_ROOT"] {
            if let v = environment[key], !v.isEmpty { candidates.append("\(v)/platform-tools/adb") }
        }
        candidates.append(fm.homeDirectoryForCurrentUser.appendingPathComponent("Library/Android/sdk/platform-tools/adb").path)
        candidates += (environment["PATH"] ?? "").split(separator: ":").map { "\($0)/adb" }
        return candidates.first(where: fm.isExecutableFile(atPath:)).map(URL.init(fileURLWithPath:))
    }

    /// Whether `denizen test` shows its window: on, unless --no-window, DENIZEN_TEST_WINDOW=0
    /// (in the environment or the project's .env), or CI is set. --window wins over all of them.
    public static func showWindow(args: [String], project: URL,
                                  environment: [String: String] = ProcessInfo.processInfo.environment) -> Bool {
        if args.contains("--window") { return true }
        if args.contains("--no-window") { return false }
        func off(_ v: String?) -> Bool? {
            guard let v = v?.trimmingCharacters(in: .whitespaces).lowercased(), !v.isEmpty else { return nil }
            return ["0", "false", "no", "off"].contains(v)
        }
        if let o = off(environment["DENIZEN_TEST_WINDOW"]) { return !o }
        if let o = off(dotEnv(project)["DENIZEN_TEST_WINDOW"]) { return !o }
        if let ci = environment["CI"], !ci.isEmpty, ci != "0", ci.lowercased() != "false" { return false }
        return true
    }

    /// KEY=value lines of the project's .env (only DENIZEN_ keys are read from it).
    static func dotEnv(_ project: URL) -> [String: String] {
        guard let text = try? String(contentsOf: project.appendingPathComponent(".env"), encoding: .utf8) else { return [:] }
        var out: [String: String] = [:]
        for raw in text.split(separator: "\n") {
            var line = raw.trimmingCharacters(in: .whitespaces)
            if line.hasPrefix("export ") { line = String(line.dropFirst(7)) }
            guard line.hasPrefix("DENIZEN_"), let eq = line.firstIndex(of: "=") else { continue }
            let key = String(line[..<eq]).trimmingCharacters(in: .whitespaces)
            var value = String(line[line.index(after: eq)...]).trimmingCharacters(in: .whitespaces)
            if value.count >= 2, let f = value.first, f == "\"" || f == "'", value.last == f { value = String(value.dropFirst().dropLast()) }
            out[key] = value
        }
        return out
    }
}

final class Box<T>: @unchecked Sendable {
    var value: T
    init(_ value: T) { self.value = value }
}
