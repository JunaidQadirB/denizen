import Foundation

/// Thin wrapper over /usr/bin/unzip. An APK is a zip; we only list and
/// extract named entries.
enum Zip {
    struct Entry { let name: String; let size: Int }

    enum Error: Swift.Error, CustomStringConvertible {
        case failed(String, Int32, String)
        var description: String {
            switch self {
            case let .failed(cmd, code, err): "\(cmd) exited \(code): \(err)"
            }
        }
    }

    static func list(_ path: String) throws -> [Entry] {
        // `unzip -Z1` gives names only; `-Zl`-style output varies, so use -Z -l
        // via zipinfo's machine-friendly columns: size is field 4, name is last.
        try parse(zipinfo: run("/usr/bin/zipinfo", ["-l", path]))
    }

    /// One entry per `zipinfo -l` line: perms ver os size type csize method date time name.
    /// Permissions are 10 characters for Unix entries but 7 for "fat" (non-Unix) ones,
    /// so a line is recognised by its shape, not the width of that field.
    static func parse(zipinfo out: String) -> [Entry] {
        var entries: [Entry] = []
        for line in out.split(separator: "\n") {
            let cols = line.split(separator: " ", omittingEmptySubsequences: true)
            guard cols.count >= 10, let kind = cols[0].first, "-dl?".contains(kind),
                  cols[1].contains("."), let size = Int(cols[3]) else { continue }
            let name = cols[9...].joined(separator: " ")
            entries.append(Entry(name: name, size: size))
        }
        return entries
    }

    static func extract(_ path: String, entries: [String], to dir: URL) throws {
        try FileManager.default.createDirectory(at: dir, withIntermediateDirectories: true)
        _ = try run("/usr/bin/unzip", ["-o", "-q", path] + entries + ["-d", dir.path])
    }

    @discardableResult
    static func run(_ tool: String, _ args: [String]) throws -> String {
        let p = Process()
        p.executableURL = URL(fileURLWithPath: tool)
        p.arguments = args
        let out = Pipe(), err = Pipe()
        p.standardOutput = out
        p.standardError = err
        try p.run()
        let data = out.fileHandleForReading.readDataToEndOfFile()
        let errData = err.fileHandleForReading.readDataToEndOfFile()
        p.waitUntilExit()
        // unzip exits 11 when a requested entry is missing; treat as soft.
        guard p.terminationStatus == 0 || (tool.hasSuffix("unzip") && p.terminationStatus == 11) else {
            throw Error.failed(tool, p.terminationStatus, String(decoding: errData, as: UTF8.self))
        }
        return String(decoding: data, as: UTF8.self)
    }
}
