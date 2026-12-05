import DenizenCore
import Foundation

let usage = """
denizen — run Android apps on macOS

usage:
  denizen probe <app.apk> [-j|--json]
                                     what the APK is made of and which lane runs it
  denizen run <app.apk> [-f|--force] launch an APK (Flutter, or Java/Kotlin on ART)
  denizen install <app.apk> [-f|--force]
                                     make ~/Applications/<Name>.app for an APK
                                     (-f, --force: try apps Denizen knows it can't run yet)
  denizen list | ls                  installed apps
  denizen upgrade | u                refresh every installed app (after updating denizen)
  denizen setup | s                  make Denizen Installer.app (double-click .apk files)
  denizen runtime list | rls         engine runtimes staged, and any build running
  denizen runtime build | rb <app.apk|rev...>
                                     build the runtime an APK needs, in the background
                                     (about an hour; needs the engine checkout)
  denizen runtime sdk | rsdk [-b|--build]
                                     whether your Flutter SDK's engine has its debug and
                                     release runtimes; -b starts the missing ones
  denizen device | d [port]          be an Android device for adb and `flutter run -d denizen`
                                     (debug builds hot-reload; default port 5585)
  denizen device | d -i|--install    keep the device running (a login agent); -u|--uninstall removes it
  denizen test | t [files|dirs] [-n|--no-window] [-w|--window] [-H|--headless] [flutter test options]
                                     run a Flutter project's integration tests on Denizen
                                     (default: integration_test/), with a progress window;
                                     DENIZEN_TEST_WINDOW=0 (environment or .env) or CI turns it off
  denizen link | ln [dir]            put `denizen` on your PATH (a symlink to this binary)
  denizen -v | --version             version, build time and the source commit
  denizen -h | --help                this help
"""

func fail(_ msg: String) -> Never {
    FileHandle.standardError.write(Data((msg + "\n").utf8))
    exit(1)
}

/// An app Denizen knows it can't run is told plainly (Denizen Installer shows this
/// text in its alert); anything else keeps the "<what> failed:" prefix.
func failure(_ what: String, _ error: Error) -> String {
    if case RunError.unsupported = error { return "\(error)" }
    return "\(what): \(error)"
}

/// Short options, per command (the first word). `denizen test` has its own: its other options go
/// to flutter test, whose short letters (-d -D -h -j -P -r -t -v -x) it must not take.
let shortOptions: [String: [String: String]] = [
    "probe": ["-j": "--json"],
    "device": ["-i": "--install", "-u": "--uninstall"],
    "runtime": ["-b": "--build"],
]
/// Short command names: the first word becomes the command it stands for.
let commandAliases: [String: [String]] = [
    "d": ["device"], "ls": ["list"], "u": ["upgrade"], "s": ["setup"], "t": ["test"],
    "rls": ["runtime", "list"], "rl": ["runtime", "list"], "rsdk": ["runtime", "sdk"],
    "rb": ["runtime", "build"], "ln": ["link"], "l": ["link"],
]
let typed = Array(CommandLine.arguments.dropFirst())
let given = typed.first.flatMap { commandAliases[$0] }.map { $0 + typed.dropFirst() } ?? typed
let rawArgs = given.first.flatMap { shortOptions[$0] }.map { map in given.map { map[$0] ?? $0 } } ?? given
/// --force / -f (try an app Denizen knows it can't run yet) may come anywhere on the line.
let force = given.first != "test" && (rawArgs.contains("--force") || rawArgs.contains("-f"))
let args = given.first == "test" ? rawArgs : rawArgs.filter { $0 != "--force" && $0 != "-f" }
guard let cmd = args.first else { print(DenizenVersion.line() + "\n\n" + usage); exit(0) }

// A release (Homebrew) carries its runtimes beside the binary: stage them on its first run.
if !["-v", "--version", "version", "-h", "--help", "help"].contains(cmd),
   let exe = Bundle.main.executableURL, let payload = Bundled.payload(near: exe) {
    do {
        let copied = try Bundled.stage(from: payload, into: DenizenPaths().root)
        if !copied.isEmpty {
            FileHandle.standardError.write(Data("[denizen] set up this release's runtimes: \(copied.joined(separator: ", "))\n".utf8))
        }
    } catch {
        fail("could not set up this release's runtimes: \(error)")
    }
}

switch cmd {
case "icon":
    // The app's icon as a PNG, without installing (Denizen Installer's confirmation shows it).
    guard args.count >= 3 else { fail("usage: denizen icon <app.apk> <out.png>") }
    let ok = (try? MacAppBundle.iconPNG(apk: args[1], to: URL(fileURLWithPath: args[2]))) ?? false
    if !ok { fail("no icon found in \(args[1])") }

case "probe":
    guard args.count >= 2 else { fail(usage) }
    let json = args.contains("--json")
    do {
        let probe = try ApkProbe(apk: args[1], workDir: FileManager.default.temporaryDirectory)
        print(json ? ProbeReport.json(probe) : ProbeReport.text(probe))
    } catch {
        fail("probe failed: \(error)")
    }

case "run":
    guard args.count >= 2 else { fail(usage) }
    let apk = args[1]
    let extra = Array(args.dropFirst(2))
    do {
        let paths = DenizenPaths()
        let probe = try ApkProbe(apk: apk, workDir: FileManager.default.temporaryDirectory)
        if let reason = probe.unsupportedReason, !force { throw RunError.unsupported(reason) }
        if probe.lane == .java {
            // Lane J: denizen-art runs the APK directly (manifest and resources are read from it).
            let launcher = try JavaAppBundle.launcher(paths: paths)
            let cargs = [launcher.path, apk].map { strdup($0) } + [nil]
            execv(launcher.path, cargs)
            fail("could not start \(launcher.path): \(String(cString: strerror(errno)))")
        }
        guard probe.lane == .flutter else { throw RunError.notFlutter }
        // A debug APK (no snapshot, kernel for the JIT VM) runs on the debug runtime.
        let debug = probe.snapshot == nil
        let candidates = debug ? probe.engineRevisions.map { $0 + "-debug" } : probe.engineRevisions
        let found: (revision: String, dir: URL)?
        if debug {
            found = paths.installedRuntime(for: candidates)
        } else if let r = paths.releaseRuntime(for: probe) {
            if !r.exact {
                FileHandle.standardError.write(Data(("[denizen] no runtime for engine \(candidates.first.map { String($0.prefix(10)) } ?? "?"); "
                        + "using \(r.revision.prefix(10)), which has the same Dart version\n").utf8))
            }
            found = (r.revision, r.dir)
        } else {
            found = nil
        }
        guard let runtime = found else {
            throw RunError.noRuntime(candidates)
        }
        let id = ApkIdentity.read(apk: apk)
        let bundle = try FlutterAppBundle.prepare(apk: apk, into: paths.app(id: id.package),
                                                  engineRevision: debug ? nil : runtime.revision)
        let native = bundle.dir.appendingPathComponent("native")
        let arm64Libs = probe.nativeLibs.filter { $0.abi == ApkProbe.preferredABI }.map(\.name)
        let staged = try Substitutes.stage(for: arm64Libs, into: native, apk: apk)
        Substitutes.patchNativeAssetsManifest(assets: bundle.assets, staged: staged)
        if !staged.isEmpty { FileHandle.standardError.write(Data("[denizen] substituted: \(staged.joined(separator: ", "))\n".utf8)) }
        let host = runtime.dir.appendingPathComponent("denizen-host").path
        var argv = [
            host,
            "--assets", bundle.assets.path,
            "--icu", runtime.dir.appendingPathComponent("icudtl.dat").path,
            "--data", bundle.data.path,
            "--title", id.label,
            "--native", native.path,
            "--package", id.package,
            "--version", id.versionName ?? "",
            "--build", id.versionCode ?? "",
        ]
        if debug {
            argv.append("--engine-args=--vm-service-port=0")
        } else {
            argv += ["--aot", bundle.libapp.path]
        }
        if bundle.impellerReady && !extra.contains("--skia") { argv.append("--impeller") }
        argv += extra
        let cargs = argv.map { strdup($0) } + [nil]
        execv(host, cargs)
        fail("could not start \(host): \(String(cString: strerror(errno)))")
    } catch {
        fail(failure("run failed", error))
    }

case "install":
    guard args.count >= 2 else { fail(usage) }
    do {
        let app = try MacAppBundle.install(apk: args[1], force: force)
        print("installed: \(app.appURL.path)")
    } catch {
        fail(failure("install failed", error))
    }

case "list":
    let apps = InstalledApps.list()
    if apps.isEmpty { print("no apps installed yet: denizen install <app.apk>") }
    for a in apps { print("\(a.name.padding(toLength: 28, withPad: " ", startingAt: 0)) \(a.package)") }

case "upgrade":
    for (app, error) in InstalledApps.upgradeAll() {
        print(error == nil ? "upgraded: \(app.name)" : "FAILED:   \(app.name): \(error!)")
    }

case "setup":
    do {
        // The real binary, even when run from PATH or through a symlink.
        let exe = URL(fileURLWithPath: Bundle.main.executablePath ?? CommandLine.arguments[0]).resolvingSymlinksInPath()
        let app = try InstalledApps.setupInstaller(denizenExecutable: exe)
        print("installed: \(app.path)")
    } catch {
        fail("setup failed: \(error)")
    }

case "runtime":
    switch args.count > 1 ? args[1] : "list" {
    case "list":
        let revs = RuntimeBuilds.staged()
        if revs.isEmpty { print("no runtimes staged") }
        for r in revs { print("staged:   \(r)") }
        if let info = RuntimeBuilds.current() { print("building: \(info)") }
        if let sdk = FlutterSDK.locate() {
            let missing = sdk.missingModes()
            print("sdk:      \(sdk.name): " + (missing.isEmpty ? "ready" : "no \(missing.map(\.rawValue).joined(separator: " or ")) runtime (denizen runtime sdk --build)"))
        }
    case "sdk":
        guard let sdk = FlutterSDK.locate() else {
            fail("no Flutter SDK found: put `flutter` on your PATH or set FLUTTER_ROOT")
        }
        let paths = DenizenPaths()
        print("\(sdk.name) at \(sdk.root.path)")
        for mode in RuntimeBuilds.Mode.allCases {
            let staged = paths.installedRuntime(for: [mode.runtimeName(sdk.engineRevision)]) != nil
            print("  \(mode.rawValue): \(staged ? "staged" : "missing")")
        }
        let missing = sdk.missingModes(paths: paths)
        if missing.isEmpty { print("ready: `flutter run -d denizen` works in debug and --release"); exit(0) }
        guard args.contains("--build") else {
            print("build the missing runtime\(missing.count > 1 ? "s" : ""): denizen runtime sdk --build")
            exit(1)
        }
        do {
            let exe = URL(fileURLWithPath: Bundle.main.executablePath ?? CommandLine.arguments[0])
            guard let script = RuntimeBuilds.buildScript(executable: exe) else { throw RuntimeBuilds.BuildError.noScript }
            let log = try RuntimeBuilds.start(revisions: [sdk.engineRevision], modes: missing, script: script)
            print("building \(missing.map(\.rawValue).joined(separator: " and ")) in the background (about an hour each). Progress: tail -f \(log.path)")
        } catch {
            fail("runtime build failed: \(error)")
        }
    case "build":
        guard args.count >= 3 else { fail(usage) }
        do {
            var revs = Array(args.dropFirst(2))
            if revs.count == 1, revs[0].hasSuffix(".apk") {
                let probe = try ApkProbe(apk: revs[0], workDir: FileManager.default.temporaryDirectory)
                guard probe.lane == .flutter else { throw RunError.notFlutter }
                revs = probe.engineRevisions
            }
            if let have = DenizenPaths().installedRuntime(for: revs) {
                print("already staged: \(have.revision)")
                exit(0)
            }
            let exe = URL(fileURLWithPath: Bundle.main.executablePath ?? CommandLine.arguments[0])
            guard let script = RuntimeBuilds.buildScript(executable: exe) else { throw RuntimeBuilds.BuildError.noScript }
            let log = try RuntimeBuilds.start(revisions: revs, script: script)
            print("building in the background (about an hour). Progress: tail -f \(log.path)")
        } catch {
            fail("runtime build failed: \(error)")
        }
    default:
        fail(usage)
    }

case "device":
    // An Android device for adb and `flutter run -d denizen` (see DenizenDevice).
    if args.contains("--install") || args.contains("--uninstall") {
        let exe = URL(fileURLWithPath: Bundle.main.executablePath ?? CommandLine.arguments[0]).resolvingSymlinksInPath()
        do {
            if args.contains("--install") {
                let plist = try DeviceAgent.install(denizenExecutable: exe)
                print("Denizen device starts at login and stays running (\(plist.path)). `flutter devices` lists it as Denizen.")
            } else {
                try DeviceAgent.uninstall()
                print("Denizen device agent removed.")
            }
        } catch {
            fail("device agent: \(error)")
        }
        exit(0)
    }
    let port = args.count > 1 ? UInt16(args[1]) ?? DenizenDevice.defaultPort : DenizenDevice.defaultPort
    print("Denizen device on 127.0.0.1:\(port): adb lists it as \(DenizenDevice.hostName):\(port), model Denizen")
    do {
        try DenizenDevice().serve(port: port)
    } catch {
        fail("device failed: \(error) (is another Denizen device or an emulator on port \(port)?)")
    }

case "test":
    TestCommand.main(Array(rawArgs.dropFirst()))

case "link":
    // A symlink in a PATH directory the user can write (Homebrew's bin first), or the one given.
    let me = URL(fileURLWithPath: CommandLine.arguments[0]).resolvingSymlinksInPath()
    let fm = FileManager.default
    let pathDirs = (ProcessInfo.processInfo.environment["PATH"] ?? "").split(separator: ":").map(String.init)
    let home = fm.homeDirectoryForCurrentUser.path
    let preferred = ["/opt/homebrew/bin", "/usr/local/bin", "\(home)/.local/bin", "\(home)/bin"]
    let dir: String
    if args.count >= 2 {
        dir = (args[1] as NSString).expandingTildeInPath
    } else if let d = preferred.first(where: { pathDirs.contains($0) && fm.isWritableFile(atPath: $0) }) {
        dir = d
    } else {
        fail("no writable folder on your PATH among \(preferred.joined(separator: ", ")); run: denizen link <dir>")
    }
    let link = URL(fileURLWithPath: dir).appendingPathComponent("denizen")
    if let existing = try? fm.destinationOfSymbolicLink(atPath: link.path),
       URL(fileURLWithPath: existing).resolvingSymlinksInPath() == me {
        print("already linked: \(link.path) -> \(me.path)")
        exit(0)
    }
    if fm.fileExists(atPath: link.path) || (try? fm.destinationOfSymbolicLink(atPath: link.path)) != nil {
        guard (try? fm.destinationOfSymbolicLink(atPath: link.path)) != nil else {
            fail("\(link.path) exists and is not a symlink; remove it or pass another folder")
        }
        try? fm.removeItem(at: link)
    }
    do {
        try fm.createSymbolicLink(at: link, withDestinationURL: me)
        print("linked: \(link.path) -> \(me.path)")
        if !pathDirs.contains(dir) { print("note: \(dir) is not on your PATH") }
    } catch {
        fail("link failed: \(error)")
    }

case "-v", "--version", "version":
    print(DenizenVersion.line())

case "-h", "--help", "help":
    print(DenizenVersion.line() + "\n\n" + usage)

default:
    fail("unknown command \(cmd)\n\n\(usage)")
}
