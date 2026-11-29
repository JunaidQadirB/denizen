import DenizenCore
import Foundation

let usage = """
denizen — run Android apps on macOS

usage:
  denizen probe <app.apk> [--json]   what the APK is made of and which lane runs it
  denizen run <app.apk>              launch an APK (Flutter, or Java/Kotlin on ART)
  denizen install <app.apk>          make ~/Applications/<Name>.app for an APK
  denizen list                       installed apps
  denizen upgrade                    refresh every installed app (after updating denizen)
  denizen setup                      make APK Installer.app (double-click .apk files)
"""

func fail(_ msg: String) -> Never {
    FileHandle.standardError.write(Data((msg + "\n").utf8))
    exit(1)
}

let args = Array(CommandLine.arguments.dropFirst())
guard let cmd = args.first else { print(usage); exit(0) }

switch cmd {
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
        if probe.lane == .java {
            // Lane J: denizen-art runs the APK directly (manifest and resources are read from it).
            let launcher = try JavaAppBundle.launcher(paths: paths)
            let cargs = [launcher.path, apk].map { strdup($0) } + [nil]
            execv(launcher.path, cargs)
            fail("could not start \(launcher.path): \(String(cString: strerror(errno)))")
        }
        guard probe.lane == .flutter else { throw RunError.notFlutter }
        guard let runtime = paths.installedRuntime(for: probe.engineRevisions) else {
            throw RunError.noRuntime(probe.engineRevisions)
        }
        let id = ApkIdentity.read(apk: apk)
        let bundle = try FlutterAppBundle.prepare(apk: apk, into: paths.app(id: id.package), engineRevision: runtime.revision)
        let native = bundle.dir.appendingPathComponent("native")
        let arm64Libs = probe.nativeLibs.filter { $0.abi == ApkProbe.preferredABI }.map(\.name)
        let staged = try Substitutes.stage(for: arm64Libs, into: native, apk: apk)
        Substitutes.patchNativeAssetsManifest(assets: bundle.assets, staged: staged)
        if !staged.isEmpty { FileHandle.standardError.write(Data("[denizen] substituted: \(staged.joined(separator: ", "))\n".utf8)) }
        let host = runtime.dir.appendingPathComponent("denizen-host").path
        var argv = [
            host,
            "--aot", bundle.libapp.path,
            "--assets", bundle.assets.path,
            "--icu", runtime.dir.appendingPathComponent("icudtl.dat").path,
            "--data", bundle.data.path,
            "--title", id.label,
            "--native", native.path,
            "--package", id.package,
            "--version", id.versionName ?? "",
            "--build", id.versionCode ?? "",
        ]
        if bundle.impellerReady && !extra.contains("--skia") { argv.append("--impeller") }
        argv += extra
        let cargs = argv.map { strdup($0) } + [nil]
        execv(host, cargs)
        fail("could not start \(host): \(String(cString: strerror(errno)))")
    } catch {
        fail("run failed: \(error)")
    }

case "install":
    guard args.count >= 2 else { fail(usage) }
    do {
        let app = try MacAppBundle.install(apk: args[1])
        print("installed: \(app.appURL.path)")
    } catch {
        fail("install failed: \(error)")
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

case "-h", "--help", "help":
    print(usage)

default:
    fail("unknown command \(cmd)\n\n\(usage)")
}
