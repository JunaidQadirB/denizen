import AOMCore
import Foundation

let usage = """
aom — run Android APKs on macOS

usage:
  aom probe <app.apk> [--json]   what the APK is made of and which lane runs it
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
case "-h", "--help", "help":
    print(usage)
default:
    fail("unknown command \(cmd)\n\n\(usage)")
}
