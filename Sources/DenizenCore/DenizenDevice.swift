import Foundation

/// Denizen as an Android device for adb and `flutter run`: what an emulator's adbd and
/// system would answer, done on the Mac. `adb install` unpacks the APK as Denizen does,
/// `am start` runs it (a debug APK on the debug runtime, with the Dart VM service on, so
/// hot reload and DevTools work through `adb forward`), and the app's output is logcat.
///
/// Device paths map under `root/fs` (/data/local/tmp, /sdcard); installed packages live
/// in `root/packages/<package>` with their data, kept across reinstalls as on Android.
public final class DenizenDevice: @unchecked Sendable {
    /// Just past adb's emulator scan (5555-5585): inside it, a restarted adb server would
    /// find us itself and list us as emulator-<port-1> instead of Denizen.local:<port>.
    public static let defaultPort: UInt16 = 5595
    public let root: URL
    let paths: DenizenPaths
    let logcat = Logcat()
    private let lock = NSLock()
    private var running: [String: Process] = [:]
    /// Every app process started, also those being stopped (for stopAll).
    private var launched: [Process] = []
    private var foreground: String?

    /// `folder` keeps a second device (the one `denizen test` runs) apart from the everyday
    /// one: its own installed packages and app data.
    public init(paths: DenizenPaths = DenizenPaths(), folder: String = "device") {
        self.paths = paths
        root = paths.root.appendingPathComponent(folder)
        for d in ["fs/data/local/tmp", "fs/sdcard", "packages"] {
            try? FileManager.default.createDirectory(at: root.appendingPathComponent(d), withIntermediateDirectories: true)
        }
    }

    static let properties: [String: String] = [
        "ro.product.model": "Denizen",
        "ro.product.name": "denizen",
        "ro.product.device": "denizen",
        "ro.product.brand": "denizen",
        "ro.product.manufacturer": "Denizen",
        "ro.product.cpu.abi": "arm64-v8a",
        "ro.product.cpu.abilist": "arm64-v8a",
        "ro.product.cpu.abilist64": "arm64-v8a",
        "ro.build.version.sdk": "34",
        "ro.build.version.release": "14",
        "ro.build.version.codename": "REL",
        "ro.build.type": "userdebug",
        "ro.build.characteristics": "default",
        "ro.build.fingerprint": "denizen/denizen/denizen:14/DENIZEN/1:userdebug/dev-keys",
        "ro.debuggable": "1",
        "ro.secure": "0",
        "ro.hardware": "denizen",
        "ro.serialno": "denizen",
        "sys.boot_completed": "1",
        "init.svc.bootanim": "stopped",
        "persist.sys.locale": [Locale.current.language.languageCode?.identifier, Locale.current.region?.identifier]
            .compactMap { $0 }.joined(separator: "-"),
    ]

    /// adb's view of us: `adb devices -l` shows "model:Denizen", so `flutter run -d denizen` finds it.
    public var banner: String {
        let p = Self.properties
        return "device::ro.product.name=\(p["ro.product.name"]!);ro.product.model=\(p["ro.product.model"]!);"
            + "ro.product.device=\(p["ro.product.device"]!);features="
    }

    /// Serves adb on localhost until the process ends.
    public func serve(port: UInt16 = DenizenDevice.defaultPort, hostName name: String = DenizenDevice.hostName) throws -> Never {
        // adb names a TCP device after the host it connected to, so connect through a
        // local-only mDNS name: `adb devices` then lists "Denizen.local:5595", not "127.0.0.1:5595".
        let hostName = LocalHostName(name)
        let serial = "\(hostName?.name ?? "127.0.0.1"):\(port)"
        logcat.add("I", "denizen", 1, "Denizen device ready as \(serial)")
        // Say up front when the developer's SDK has no runtime yet, rather than at first run.
        if let sdk = FlutterSDK.locate() {
            let missing = sdk.missingModes(paths: paths)
            let note = missing.isEmpty
                ? "\(sdk.name): debug and release runtimes ready"
                : "\(sdk.name) has no \(missing.map(\.rawValue).joined(separator: " or ")) runtime yet; run: denizen runtime sdk --build"
            FileHandle.standardError.write(Data("[denizen] \(note)\n".utf8))
        }
        // The port is outside adb's emulator scan (5555-5585), so adb only knows us by that
        // name. Keep a running adb server connected, also after `adb kill-server`; never
        // start one ourselves.
        Thread.detachNewThread {
            withExtendedLifetime(hostName) {
                while true {
                    if let list = AdbHost.request("host:devices"), !list.contains(serial + "\t") {
                        _ = AdbHost.request("host:connect:\(serial)")
                    }
                    sleep(2)
                }
            }
        }
        try AdbTransport.serve(port: port, banner: banner) { [self] service, stream in
            handle(service, stream)
        }
    }

    /// The serial adb shows for us (plus ":<port>").
    public static let hostName = "Denizen.local"


    // MARK: - services

    func handle(_ service: String, _ stream: AdbStream) {
        if service.hasPrefix("shell:") || service.hasPrefix("exec:") {
            let cmd = String(service.drop(while: { $0 != ":" }).dropFirst())
            shell(cmd, out: stream)
        } else if service == "sync:" {
            sync(stream)
        } else if service.hasPrefix("tcp:") {
            let parts = service.split(separator: ":")
            if parts.count >= 2, let port = UInt16(parts[1]) { tcp(port: port, stream) }
        } else if service.hasPrefix("reboot") || service == "root:" || service == "unroot:" {
            stream.write("adbd is already running as root\n")
        }
        // Anything else (jdwp, framebuffer, ...) closes the stream: unsupported, as adb reports.
    }

    // MARK: - shell

    /// Runs a shell line: commands separated by ; or &&, each with an optional > redirect.
    func shell(_ line: String, out: AdbStream) {
        for command in splitCommands(line) {
            var words = Self.tokenize(command)
            var redirect: String?
            if let i = words.firstIndex(of: ">"), i + 1 < words.count {
                redirect = words[i + 1]
                words.removeSubrange(i...)
            }
            guard !words.isEmpty else { continue }
            if let file = redirect {
                var buffer = Data()
                run(words, stream: out) { buffer.append($0) }
                try? buffer.write(to: map(file))
            } else {
                run(words, stream: out) { out.write($0) }
            }
        }
    }

    private func splitCommands(_ line: String) -> [String] {
        line.replacingOccurrences(of: "&&", with: ";").split(separator: ";").map(String.init)
    }

    /// Splits like sh: quotes group words and are removed.
    static func tokenize(_ s: String) -> [String] {
        var words: [String] = []
        var cur = ""
        var inWord = false
        var quote: Character?
        for c in s {
            if let q = quote {
                if c == q { quote = nil } else { cur.append(c) }
            } else if c == "'" || c == "\"" {
                quote = c
                inWord = true
            } else if c == " " || c == "\t" || c == "\n" {
                if inWord { words.append(cur); cur = ""; inWord = false }
            } else {
                cur.append(c)
                inWord = true
            }
        }
        if inWord { words.append(cur) }
        return words
    }

    /// A device path on the Mac.
    func map(_ path: String) -> URL {
        let p = path.hasPrefix("/") ? path : "/data/local/tmp/" + path
        return root.appendingPathComponent("fs").appendingPathComponent(String(p.dropFirst()))
    }

    private func run(_ w: [String], stream: AdbStream, emit: (Data) -> Void) {
        func say(_ s: String) { emit(Data(s.utf8)) }
        switch w[0] {
        case "getprop":
            if w.count > 1 {
                say((Self.properties[w[1]] ?? "") + "\n")
            } else {
                say(Self.properties.sorted { $0.key < $1.key }.map { "[\($0.key)]: [\($0.value)]\n" }.joined())
            }
        case "echo":
            var rest = Array(w.dropFirst())
            let newline = rest.first != "-n"
            if !newline { rest.removeFirst() }
            say(rest.joined(separator: " ") + (newline ? "\n" : ""))
        case "cat":
            for f in w.dropFirst() {
                if let d = try? Data(contentsOf: map(f)) { emit(d) } else { say("cat: \(f): No such file or directory\n") }
            }
        case "rm":
            for f in w.dropFirst() where !f.hasPrefix("-") { try? FileManager.default.removeItem(at: map(f)) }
        case "mkdir":
            for f in w.dropFirst() where !f.hasPrefix("-") {
                try? FileManager.default.createDirectory(at: map(f), withIntermediateDirectories: true)
            }
        case "ls":
            for f in w.dropFirst() where !f.hasPrefix("-") {
                let names = (try? FileManager.default.contentsOfDirectory(atPath: map(f).path)) ?? []
                say(names.sorted().map { $0 + "\n" }.joined())
            }
        case "pm":
            pm(Array(w.dropFirst()), stream: stream, say: say)
        case "cmd" where w.count > 1 && w[1] == "package":
            pm(Array(w.dropFirst(2)), stream: stream, say: say)
        case "am":
            am(Array(w.dropFirst()), say: say)
        case "pidof":
            let pids = w.dropFirst().compactMap { pid(of: $0) }.map(String.init)
            if !pids.isEmpty { say(pids.joined(separator: " ") + "\n") }
        case "logcat":
            logcatCommand(Array(w.dropFirst()), stream: stream, emit: emit)
        case "dumpsys":
            say("")
        case "screencap":
            // "screencap -p <file>", or the PNG on stdout ("adb exec-out screencap -p").
            let file = w.dropFirst().last(where: { !$0.hasPrefix("-") })
            let target = file.map(map) ?? root.appendingPathComponent("fs/data/local/tmp/.screencap-\(UUID().uuidString).png")
            if let png = screencap(to: target) {
                if file == nil { emit(png); try? FileManager.default.removeItem(at: target) }
            } else {
                say("screencap: no app on screen\n")
            }
        case "exec" where w.count > 1:
            // `adb logcat` sends "export ANDROID_LOG_TAGS=...; exec logcat ...".
            run(Array(w.dropFirst()), stream: stream, emit: emit)
        case "true", "sync", "setprop", "settings", "input", "wm", "export":
            break
        default:
            say("/system/bin/sh: \(w[0]): not found\n")
        }
    }

    // MARK: - packages

    func packageDir(_ pkg: String) -> URL { root.appendingPathComponent("packages/\(pkg)") }

    func installedPackages() -> [String] {
        let dir = root.appendingPathComponent("packages")
        return ((try? FileManager.default.contentsOfDirectory(atPath: dir.path)) ?? [])
            .filter { FileManager.default.fileExists(atPath: packageDir($0).appendingPathComponent("base.apk").path) }
            .sorted()
    }

    /// pm's arguments without its options, dropping each option's value too (`--user current`,
    /// `-S 12345`); a lone "-" (stdin) stays.
    static func pmOperands(_ args: some Sequence<String>) -> [String] {
        let valued: Set = ["-S", "--user", "-i", "-p", "--install-location", "--abi", "--originating-uri",
                           "--referrer", "--install-reason", "--pkg", "--apex", "--staged-ready-timeout"]
        var out: [String] = [], skip = false
        for w in args {
            if skip { skip = false; continue }
            if valued.contains(w) { skip = true; continue }
            if w.hasPrefix("-") && w != "-" { continue }
            out.append(w)
        }
        return out
    }

    func sessionDir(_ id: String) -> URL { root.appendingPathComponent("fs/data/local/tmp/.install-sessions/\(id)") }

    /// Session installs, as Android Studio and `adb install-multiple` do them:
    /// install-create, install-write (the APK as a path, or streamed on stdin with -S), install-commit.
    private func pmSession(_ verb: String, _ a: [String], stream: AdbStream, say: (String) -> Void) {
        let ops = Self.pmOperands(a.dropFirst())
        switch verb {
        case "install-create":
            let id = String(Int.random(in: 100_000_000...999_999_999))
            try? FileManager.default.createDirectory(at: sessionDir(id), withIntermediateDirectories: true)
            say("Success: created install session [\(id)]\n")
        case "install-write":
            guard ops.count >= 2, FileManager.default.fileExists(atPath: sessionDir(ops[0]).path) else {
                return say("Failure [INSTALL_FAILED_INTERNAL_ERROR: no such session]\n")
            }
            var name = ops[1]
            if !name.hasSuffix(".apk") { name += ".apk" }
            let dest = sessionDir(ops[0]).appendingPathComponent(name)
            let source = ops.count > 2 ? ops[2] : "-"
            if source == "-" {
                guard let i = a.firstIndex(of: "-S"), i + 1 < a.count, let size = Int(a[i + 1]),
                      let data = stream.read(exactly: size) else {
                    return say("Failure [INSTALL_FAILED_INTERNAL_ERROR: no APK data on stdin]\n")
                }
                guard (try? data.write(to: dest)) != nil else { return say("Failure [INSTALL_FAILED_INSUFFICIENT_STORAGE]\n") }
                say("Success: streamed \(size) bytes\n")
            } else {
                try? FileManager.default.removeItem(at: dest)
                guard (try? FileManager.default.copyItem(at: map(source), to: dest)) != nil else {
                    return say("Failure [INSTALL_FAILED_INVALID_APK: \(source) not found]\n")
                }
                say("Success\n")
            }
        case "install-commit":
            guard let id = ops.first else { return say("Failure [INSTALL_FAILED_INTERNAL_ERROR: no session]\n") }
            let dir = sessionDir(id)
            defer { try? FileManager.default.removeItem(at: dir) }
            let apks = ((try? FileManager.default.contentsOfDirectory(atPath: dir.path)) ?? []).filter { $0.hasSuffix(".apk") }.sorted()
            // Only the base APK is installed; split APKs (config splits, dynamic features) aren't yet.
            guard let base = apks.first(where: { $0.contains("base") }) ?? (apks.count == 1 ? apks.first : nil) else {
                return say("Failure [INSTALL_FAILED_INVALID_APK: \(apks.isEmpty ? "no APK written" : "no base APK among \(apks)")]\n")
            }
            do {
                let pkg = try install(apk: dir.appendingPathComponent(base))
                logcat.add("I", "PackageManager", 1, "installed \(pkg)")
                say("Success\n")
            } catch {
                say("Failure [INSTALL_FAILED_INVALID_APK: \(error)]\n")
            }
        default:  // install-abandon, install-destroy
            if let id = ops.first { try? FileManager.default.removeItem(at: sessionDir(id)) }
            say("Success\n")
        }
    }

    private func pm(_ a: [String], stream: AdbStream, say: (String) -> Void) {
        guard let verb = a.first else { return say("usage: pm [list|path|install|uninstall]\n") }
        if ["install-create", "install-write", "install-commit", "install-abandon", "install-destroy"].contains(verb) {
            return pmSession(verb, a, stream: stream, say: say)
        }
        let rest = Self.pmOperands(a.dropFirst())
        switch verb {
        case "list":
            let filter = rest.dropFirst().first  // after "packages"
            for p in installedPackages() where filter == nil || p.contains(filter!) { say("package:\(p)\n") }
        case "path":
            if let p = rest.first, installedPackages().contains(p) { say("package:/data/app/\(p)/base.apk\n") }
        case "install":
            guard let file = rest.last else { return say("Failure [INSTALL_FAILED_INVALID_APK]\n") }
            do {
                let pkg = try install(apk: map(file))
                logcat.add("I", "PackageManager", 1, "installed \(pkg)")
                say("Success\n")
            } catch {
                say("Failure [INSTALL_FAILED_INVALID_APK: \(error)]\n")
            }
        case "uninstall":
            guard let p = rest.first, installedPackages().contains(p) else { return say("Failure [DELETE_FAILED_INTERNAL_ERROR]\n") }
            stop(p)
            try? FileManager.default.removeItem(at: packageDir(p))
            say("Success\n")
        case "clear":
            if let p = rest.first { stop(p); try? FileManager.default.removeItem(at: packageDir(p).appendingPathComponent("data")) }
            say("Success\n")
        default:
            say("Unknown command: \(verb)\n")
        }
    }

    /// Unpacks an APK as an installed package; a running copy stops, as Android kills it.
    public func install(apk: URL) throws -> String {
        let id = ApkIdentity.read(apk: apk.path)
        let dir = packageDir(id.package)
        stop(id.package)
        try FileManager.default.createDirectory(at: dir, withIntermediateDirectories: true)
        let base = dir.appendingPathComponent("base.apk")
        try? FileManager.default.removeItem(at: base)
        try FileManager.default.copyItem(at: apk, to: base)
        let probe = try ApkProbe(apk: base.path, workDir: FileManager.default.temporaryDirectory)
        if probe.lane == .flutter {
            // Release builds get the Impeller shader fix, as `denizen run` does; debug runs on Skia.
            let release = paths.installedRuntime(for: probe.engineRevisions)
            let bundle = try FlutterAppBundle.prepare(apk: base.path, into: dir, engineRevision: nil)
            if !bundle.isDebug, let rt = release {
                _ = try FlutterAppBundle.prepare(apk: base.path, into: dir, engineRevision: rt.revision)
            }
        } else if probe.lane != .java {
            throw RunError.notFlutter
        }
        let meta: [String: Any] = [
            "package": id.package, "label": id.label, "versionName": id.versionName ?? "",
            "versionCode": id.versionCode ?? "", "lane": probe.lane.rawValue, "engines": probe.engineRevisions,
            "nativeLibs": probe.nativeLibs.filter { $0.abi == ApkProbe.preferredABI }.map(\.name),
        ]
        try JSONSerialization.data(withJSONObject: meta).write(to: dir.appendingPathComponent("denizen-package.json"))
        return id.package
    }

    // MARK: - activities

    private func am(_ a: [String], say: (String) -> Void) {
        guard let verb = a.first else { return say("usage: am [start|force-stop]\n") }
        switch verb {
        case "start", "start-activity":
            var extras: [String: String] = [:]
            var component: String?
            var i = 1
            while i < a.count {
                let w = a[i]
                switch w {
                case "--ez", "--es", "--ei", "--el", "--ef":
                    if i + 2 < a.count { extras[a[i + 1]] = a[i + 2] }
                    i += 3
                case "-a", "-c", "-f", "-d", "-t", "--user", "-e":
                    i += 2
                case "-n":
                    if i + 1 < a.count { component = a[i + 1] }
                    i += 2
                default:
                    if !w.hasPrefix("-") { component = w }
                    i += 1
                }
            }
            guard let comp = component, let pkg = comp.split(separator: "/").first.map(String.init) else {
                return say("Error: no component given\n")
            }
            say("Starting: Intent { cmp=\(comp) }\n")
            do {
                try launch(pkg, extras: extras)
            } catch {
                say("Error: \(error)\n")
                logcat.add("E", "ActivityManager", 1, "flutter: could not start \(pkg): \(error)")
            }
        case "force-stop", "kill":
            if let p = a.dropFirst().last { stop(p) }
        default:
            say("Unknown command: \(verb)\n")
        }
    }

    /// The frontmost (last started) app's next frame as PNG, via its host's control FIFO.
    func screencap(to url: URL, command: String = "snap") -> Data? {
        lock.lock()
        let pkg = foreground
        lock.unlock()
        guard let pkg, pid(of: pkg) != nil else { return nil }
        try? FileManager.default.removeItem(at: url)
        try? FileManager.default.createDirectory(at: url.deletingLastPathComponent(), withIntermediateDirectories: true)
        let fd = open(controlFIFO(pkg).path, O_WRONLY | O_NONBLOCK)
        guard fd >= 0 else { return nil }
        _ = writeAll(fd, Data("\(command) \(url.path)\n".utf8))
        Darwin.close(fd)
        for _ in 0..<60 {
            if let d = try? Data(contentsOf: url) { return d }
            usleep(50_000)
        }
        return nil
    }

    func controlFIFO(_ pkg: String) -> URL { packageDir(pkg).appendingPathComponent("control.fifo") }

    func pid(of pkg: String) -> Int32? {
        lock.lock()
        defer { lock.unlock() }
        guard let p = running[pkg], p.isRunning else { return nil }
        return p.processIdentifier
    }

    /// The app on screen as a PNG file, or false if none is running. With `before`, the screen
    /// as it was that many milliseconds ago (apps started with DENIZEN_KEEP_FRAMES=1).
    public func screenshot(to url: URL, before ms: Int? = nil) -> Bool {
        screencap(to: url, command: ms.map { "before \($0)" } ?? "snap") != nil
    }

    /// Ends every app this device started and waits until they are gone, including one that a
    /// `force-stop` is already stopping (that stop may not finish before this process exits).
    public func stopAll() {
        lock.lock()
        running.removeAll()
        let all = launched.filter(\.isRunning)
        launched = all
        lock.unlock()
        all.forEach { $0.terminate() }
        for _ in 0..<40 where all.contains(where: \.isRunning) { usleep(50_000) }
        for p in all where p.isRunning { kill(p.processIdentifier, SIGKILL) }
    }

    public func stop(_ pkg: String) {
        lock.lock()
        let p = running.removeValue(forKey: pkg)
        lock.unlock()
        guard let p, p.isRunning else { return }
        p.terminate()
        for _ in 0..<40 where p.isRunning { usleep(50_000) }
        if p.isRunning { kill(p.processIdentifier, SIGKILL) }
    }

    /// An app's engine has no runtime in this mode: start building it (when this denizen
    /// runs from its source tree and no build is going) and say what happens next. The text
    /// reaches the developer as `flutter run`'s launch error.
    static func buildMissingRuntime(engines: [String], mode: RuntimeBuilds.Mode) -> String {
        let engine = engines.first.map { String($0.prefix(10)) } ?? "?"
        let what = "no \(mode.rawValue) runtime for engine \(engine)"
        guard !engines.isEmpty else { return what }
        if let info = RuntimeBuilds.current() {
            return "\(what); an engine build is running (\(info)). Run again when it finishes"
        }
        let exe = URL(fileURLWithPath: Bundle.main.executablePath ?? CommandLine.arguments[0])
        guard let script = RuntimeBuilds.buildScript(executable: exe) else {
            return "\(what); build it from the Denizen source tree: denizen runtime build \(engines[0])"
        }
        do {
            let log = try RuntimeBuilds.start(revisions: engines, modes: [mode], script: script)
            return "\(what); building it now in the background (about an hour). Run again when it's done. Progress: tail -f \(log.path)"
        } catch {
            return "\(what); couldn't start building it: \(error)"
        }
    }

    /// Android's FlutterActivity turns these intent extras into engine switches.
    static func engineSwitches(_ extras: [String: String]) -> [String] {
        let flags = [
            "trace-startup", "start-paused", "disable-service-auth-codes", "disable-vm-service-publication",
            "use-test-fonts", "enable-dart-profiling", "enable-software-rendering", "skia-deterministic-rendering",
            "trace-skia", "trace-systrace", "endless-trace-buffer", "verbose-logging", "dump-skp-on-shader-compilation",
            "cache-sksl", "purge-persistent-cache", "enable-checked-mode",
        ]
        var out = flags.filter { extras[$0] == "true" }.map { "--\($0)" }
        if let s = extras["trace-skia-allowlist"] { out.append("--trace-skia-allowlist=\(s)") }
        if let s = extras["trace-allowlist"] { out.append("--trace-allowlist=\(s)") }
        if let s = extras["dart-flags"] { out.append("--dart-flags=\(s)") }
        out.append("--vm-service-port=\(extras["vm-service-port"] ?? "0")")
        return out
    }

    func launch(_ pkg: String, extras: [String: String]) throws {
        let dir = packageDir(pkg)
        guard let data = try? Data(contentsOf: dir.appendingPathComponent("denizen-package.json")),
              let meta = try JSONSerialization.jsonObject(with: data) as? [String: Any] else {
            throw DeviceError("\(pkg) is not installed")
        }
        stop(pkg)
        let apk = dir.appendingPathComponent("base.apk")
        let label = meta["label"] as? String ?? pkg
        var argv: [String]
        if meta["lane"] as? String == ApkProbe.Lane.java.rawValue {
            argv = [try JavaAppBundle.launcher(paths: paths).path, apk.path]
        } else {
            let engines = meta["engines"] as? [String] ?? []
            let bundle = FlutterAppBundle(dir: dir)
            let candidates = bundle.isDebug ? engines.map { $0 + "-debug" } : engines
            guard let rt = paths.installedRuntime(for: candidates) else {
                throw DeviceError(Self.buildMissingRuntime(engines: engines, mode: bundle.isDebug ? .debug : .release))
            }
            let native = dir.appendingPathComponent("native")
            let staged = try Substitutes.stage(for: meta["nativeLibs"] as? [String] ?? [], into: native, apk: apk.path)
            Substitutes.patchNativeAssetsManifest(assets: bundle.assets, staged: staged)
            try FileManager.default.createDirectory(at: bundle.data, withIntermediateDirectories: true)
            argv = [
                rt.dir.appendingPathComponent("denizen-host").path,
                "--assets", bundle.assets.path,
                "--icu", rt.dir.appendingPathComponent("icudtl.dat").path,
                "--data", bundle.data.path,
                "--title", label,
                "--native", native.path,
                "--package", pkg,
                "--version", meta["versionName"] as? String ?? "",
                "--build", meta["versionCode"] as? String ?? "",
                "--engine-args=" + Self.engineSwitches(extras).joined(separator: " "),
                "--record-control", controlFIFO(pkg).path,
            ]
            if !bundle.isDebug {
                argv += ["--aot", bundle.libapp.path]
                if bundle.impellerReady { argv.append("--impeller") }
            }
        }
        let p = Process()
        p.executableURL = URL(fileURLWithPath: argv[0])
        p.arguments = Array(argv.dropFirst())
        let pipe = Pipe()
        p.standardOutput = pipe
        p.standardError = pipe
        try p.run()
        let pid = p.processIdentifier
        lock.lock()
        running[pkg] = p
        launched.append(p)
        foreground = pkg
        lock.unlock()
        logcat.add("I", "ActivityManager", 1, "Start proc \(pid):\(pkg)")
        let log = logcat
        Thread.detachNewThread {
            var pending = Data()
            let h = pipe.fileHandleForReading
            while true {
                let chunk = h.availableData
                if chunk.isEmpty { break }
                pending.append(chunk)
                while let nl = pending.firstIndex(of: 0x0a) {
                    let line = String(decoding: pending[pending.startIndex..<nl], as: UTF8.self)
                    pending.removeSubrange(pending.startIndex...nl)
                    log.addHostLine(line, pid: pid)
                }
            }
            p.waitUntilExit()
            log.add("I", "ActivityManager", 1, "Process \(pkg) (pid \(pid)) has died: exit \(p.terminationStatus)")
        }
    }

    // MARK: - logcat

    private func logcatCommand(_ a: [String], stream: AdbStream, emit: (Data) -> Void) {
        if a.contains("-c") { logcat.clear(); return }
        var tail: Int?
        var since: String?
        var tags: Set<String> = []
        var i = 0
        while i < a.count {
            switch a[i] {
            case "-t": tail = i + 1 < a.count ? Int(a[i + 1]) : nil; i += 2
            case "-T": since = i + 1 < a.count ? a[i + 1] : nil; i += 2
            case "-s": if i + 1 < a.count { tags.insert(a[i + 1]) }; i += 2
            case "-v", "-b", "-e", "--pid": i += 2
            default: i += 1
            }
        }
        let dumpOnly = tail != nil || a.contains("-d")
        var cursor = logcat.start(tail: tail, since: since == "0" ? nil : since, now: since == "0")
        repeat {
            let (lines, next) = logcat.lines(from: cursor, wait: !dumpOnly)
            cursor = next
            for l in lines where tags.isEmpty || tags.contains(l.tag) { emit(Data((l.text + "\n").utf8)) }
            if dumpOnly { break }
        } while !stream.isClosed
    }

    // MARK: - sync (push/pull)

    private func sync(_ s: AdbStream) {
        func u32(_ d: Data, _ at: Int) -> UInt32 {
            d.withUnsafeBytes { UInt32(littleEndian: $0.loadUnaligned(fromByteOffset: at, as: UInt32.self)) }
        }
        func packet(_ id: String, _ values: [UInt32], _ tail: Data = Data()) -> Data {
            var d = Data(id.utf8)
            for v in values { withUnsafeBytes(of: v.littleEndian) { d.append(contentsOf: $0) } }
            return d + tail
        }
        func fail(_ msg: String) { s.write(packet("FAIL", [UInt32(msg.utf8.count)], Data(msg.utf8))) }
        while let head = s.read(exactly: 8) {
            let id = String(decoding: head.prefix(4), as: UTF8.self)
            let len = Int(u32(head, 4))
            guard let body = s.read(exactly: len) else { return }
            let arg = String(decoding: body, as: UTF8.self)
            switch id {
            case "STAT":
                let attrs = try? FileManager.default.attributesOfItem(atPath: map(arg).path)
                let isDir = (attrs?[.type] as? FileAttributeType) == .typeDirectory
                let mode: UInt32 = attrs == nil ? 0 : (isDir ? 0o040755 : 0o100644)
                let size = UInt32(truncatingIfNeeded: (attrs?[.size] as? Int) ?? 0)
                let mtime = UInt32(truncatingIfNeeded: Int((attrs?[.modificationDate] as? Date)?.timeIntervalSince1970 ?? 0))
                s.write(packet("STAT", [mode, size, mtime]))
            case "SEND":
                let path = arg.split(separator: ",").dropLast().joined(separator: ",")
                let url = map(path.isEmpty ? arg : path)
                try? FileManager.default.createDirectory(at: url.deletingLastPathComponent(), withIntermediateDirectories: true)
                FileManager.default.createFile(atPath: url.path, contents: nil)
                let fh = try? FileHandle(forWritingTo: url)
                var ok = fh != nil
                while let h = s.read(exactly: 8) {
                    let kind = String(decoding: h.prefix(4), as: UTF8.self)
                    let n = Int(u32(h, 4))
                    if kind == "DATA" {
                        guard let chunk = s.read(exactly: n) else { return }
                        if ok { ok = (try? fh?.write(contentsOf: chunk)) != nil }
                    } else {
                        break  // DONE (its length field is the mtime)
                    }
                }
                try? fh?.close()
                if ok { s.write(packet("OKAY", [0])) } else { fail("couldn't write \(path)") }
            case "RECV":
                guard let d = try? Data(contentsOf: map(arg)) else { fail("No such file: \(arg)"); continue }
                var off = 0
                while off < d.count {
                    let end = min(d.count, off + 64 * 1024)
                    s.write(packet("DATA", [UInt32(end - off)], d.subdata(in: off..<end)))
                    off = end
                }
                s.write(packet("DONE", [0]))
            case "LIST":
                let dir = map(arg)
                for name in (try? FileManager.default.contentsOfDirectory(atPath: dir.path)) ?? [] {
                    let attrs = try? FileManager.default.attributesOfItem(atPath: dir.appendingPathComponent(name).path)
                    let isDir = (attrs?[.type] as? FileAttributeType) == .typeDirectory
                    s.write(packet("DENT", [isDir ? 0o040755 : 0o100644, UInt32(truncatingIfNeeded: (attrs?[.size] as? Int) ?? 0), 0,
                                            UInt32(name.utf8.count)], Data(name.utf8)))
                }
                s.write(packet("DONE", [0, 0, 0, 0]))
            default:  // QUIT
                return
            }
        }
    }

    // MARK: - tcp (adb forward)

    private func tcp(port: UInt16, _ s: AdbStream) {
        let fd = socket(AF_INET, SOCK_STREAM, 0)
        guard fd >= 0 else { return }
        var addr = sockaddr_in()
        addr.sin_family = sa_family_t(AF_INET)
        addr.sin_port = port.bigEndian
        addr.sin_addr.s_addr = inet_addr("127.0.0.1")
        let ok = withUnsafePointer(to: &addr) {
            $0.withMemoryRebound(to: sockaddr.self, capacity: 1) { connect(fd, $0, socklen_t(MemoryLayout<sockaddr_in>.size)) }
        }
        guard ok == 0 else { close(fd); return }
        var one: Int32 = 1
        setsockopt(fd, SOL_SOCKET, SO_NOSIGPIPE, &one, socklen_t(MemoryLayout<Int32>.size))
        let done = DispatchSemaphore(value: 0)
        Thread.detachNewThread {
            while let d = s.read() { if !writeAll(fd, d) { break } }
            shutdown(fd, SHUT_WR)
            done.signal()
        }
        var buf = [UInt8](repeating: 0, count: 64 * 1024)
        while true {
            let n = Darwin.read(fd, &buf, buf.count)
            if n <= 0 { break }
            if !s.write(Data(buf[0..<n])) { break }
        }
        close(fd)
        s.close()
        _ = done.wait(timeout: .now() + 1)
    }
}

struct DeviceError: Error, CustomStringConvertible {
    let description: String
    init(_ d: String) { description = d }
}

/// The device log: app output as Android logcat lines ("-v time" format).
final class Logcat: @unchecked Sendable {
    struct Line {
        let seq: Int
        let date: Date
        let tag: String
        let text: String
    }

    private let cond = NSCondition()
    private var lines: [Line] = []
    private var nextSeq = 0
    private let limit = 20000
    private let fmt: DateFormatter = {
        let f = DateFormatter()
        f.locale = Locale(identifier: "en_US_POSIX")
        f.dateFormat = "MM-dd HH:mm:ss.SSS"
        return f
    }()

    func add(_ priority: String, _ tag: String, _ pid: Int32, _ message: String) {
        cond.lock()
        let now = Date()
        let text = "\(fmt.string(from: now)) \(priority)/\(tag)(\(String(format: "%5d", pid))): \(message)"
        lines.append(Line(seq: nextSeq, date: now, tag: tag, text: text))
        nextSeq += 1
        if lines.count > limit { lines.removeFirst(lines.count - limit) }
        cond.broadcast()
        cond.unlock()
    }

    /// A line the host printed: "[flutter] ..." is the app's log (print, debugPrint, the VM
    /// service banner), "[denizen] ..." is Denizen's own.
    func addHostLine(_ line: String, pid: Int32) {
        if line.hasPrefix("[flutter] ") {
            add("I", "flutter", pid, String(line.dropFirst(10)))
        } else if line.hasPrefix("[denizen] ") {
            add("I", "denizen", pid, String(line.dropFirst(10)))
        } else if line.hasPrefix("[ERROR:") || line.hasPrefix("E/") {
            add("E", "flutter", pid, line)
        } else {
            add("I", "flutter", pid, line)
        }
    }

    func clear() {
        cond.lock()
        lines.removeAll()
        cond.unlock()
    }

    /// Where a reader starts: the last `tail` lines, lines after a "-T" timestamp, or now.
    func start(tail: Int?, since: String?, now: Bool) -> Int {
        cond.lock()
        defer { cond.unlock() }
        if now { return nextSeq }
        if let tail { return max(lines.first?.seq ?? 0, nextSeq - tail) }
        if let since {
            // "-T 'MM-dd HH:mm:ss.SSS'": lines after that moment (this year).
            if let after = lines.first(where: { fmt.string(from: $0.date) > since }) { return after.seq }
            return nextSeq
        }
        return lines.first?.seq ?? 0
    }

    func lines(from seq: Int, wait: Bool) -> ([Line], Int) {
        cond.lock()
        defer { cond.unlock() }
        if wait {
            while nextSeq <= seq { if !cond.wait(until: Date().addingTimeInterval(0.5)) { break } }
        }
        let out = lines.filter { $0.seq >= seq }
        return (out, max(seq, nextSeq))
    }
}
