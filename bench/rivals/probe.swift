// probe: the one measuring tool for the rivals benchmark (bench/rivals/README in docs/RIVALS.md).
//
// Every rival is measured by this same external tool, so the numbers do not depend on any
// rival's own logging. Build: swiftc -O -o <out> probe.swift (bench/rivals/build-probe.sh).
//
//   probe procs  <selection>                      the selected processes, one JSON object
//   probe mem    <selection>                      memory and CPU time per process (JSON)
//   probe watch  <selection> --t0 <epoch s> --timeout <s> --settle <s> [--min <pt>] [--png <file>]
//                                                 waits for the first on-screen window owned by the
//                                                 selection, then captures that window for <settle> s
//   probe capture --wid <id> --png <file>         one window, window only (never the screen)
//
// <selection> is any mix of
//   --root <pid>       that process and all its descendants
//   --prefix <path>    every process whose executable path starts with <path>
//   --name <comm>      every process whose short name (p_comm) is exactly <comm>
// and is re-evaluated on every poll, so processes that start later are picked up.
//
// Memory comes from proc_pid_rusage (RUSAGE_INFO_V4): ri_phys_footprint is what Activity Monitor
// shows as Memory and `footprint` prints as Footprint; ri_lifetime_max_phys_footprint is the peak
// footprint the process ever reached (what /usr/bin/time -l prints as "peak memory footprint").
// CPU time is ri_user_time + ri_system_time.

import AppKit
import CoreGraphics
import Darwin
import Foundation
import ImageIO
import UniformTypeIdentifiers

// MARK: - arguments

struct Selection {
    var roots: [pid_t] = []
    var prefixes: [String] = []
    var names: [String] = []
    var isEmpty: Bool { roots.isEmpty && prefixes.isEmpty && names.isEmpty }
}

func fail(_ message: String) -> Never {
    FileHandle.standardError.write(("probe: " + message + "\n").data(using: .utf8)!)
    exit(2)
}

var args = Array(CommandLine.arguments.dropFirst())
guard let command = args.first else { fail("usage: probe procs|mem|watch|capture ...") }
args.removeFirst()

var selection = Selection()
var options: [String: String] = [:]
var i = 0
while i < args.count {
    let key = args[i]
    guard i + 1 < args.count else { fail("missing value for \(key)") }
    let value = args[i + 1]
    switch key {
    case "--root":
        guard let p = pid_t(value) else { fail("--root needs a pid, got \(value)") }
        selection.roots.append(p)
    case "--prefix": selection.prefixes.append(value)
    case "--name": selection.names.append(value)
    case "--t0", "--timeout", "--settle", "--min", "--png", "--wid", "--x", "--y", "--text", "--file":
        options[String(key.dropFirst(2))] = value
    default: fail("unknown option \(key)")
    }
    i += 2
}

func doubleOption(_ key: String, _ fallback: Double) -> Double {
    guard let s = options[key] else { return fallback }
    guard let v = Double(s) else { fail("--\(key) needs a number, got \(s)") }
    return v
}

// MARK: - processes

struct ProcInfo {
    let pid: pid_t
    let ppid: pid_t
    let comm: String
    let path: String
}

func allProcesses() -> [ProcInfo] {
    let capacity = Int(proc_listallpids(nil, 0)) + 64
    var pids = [pid_t](repeating: 0, count: capacity)
    let n = Int(proc_listallpids(&pids, Int32(capacity * MemoryLayout<pid_t>.size)))
    var out: [ProcInfo] = []
    out.reserveCapacity(n)
    for pid in pids.prefix(max(0, n)) where pid > 0 {
        var info = proc_bsdinfo()
        let size = Int32(MemoryLayout<proc_bsdinfo>.size)
        guard proc_pidinfo(pid, PROC_PIDTBSDINFO, 0, &info, size) == size else { continue }
        let comm = withUnsafeBytes(of: info.pbi_comm) { raw in
            String(decoding: raw.prefix(while: { $0 != 0 }), as: UTF8.self)
        }
        var pathBuf = [CChar](repeating: 0, count: 4096)
        let len = proc_pidpath(pid, &pathBuf, UInt32(pathBuf.count))
        let path = len > 0 ? String(cString: pathBuf) : ""
        out.append(ProcInfo(pid: pid, ppid: pid_t(info.pbi_ppid), comm: comm, path: path))
    }
    return out
}

func select(_ sel: Selection) -> [ProcInfo] {
    let procs = allProcesses()
    var children: [pid_t: [pid_t]] = [:]
    for p in procs { children[p.ppid, default: []].append(p.pid) }
    var chosen = Set<pid_t>()
    var todo = sel.roots.filter { root in procs.contains { $0.pid == root } }
    while let p = todo.popLast() {
        if chosen.insert(p).inserted { todo.append(contentsOf: children[p] ?? []) }
    }
    for p in procs {
        if sel.prefixes.contains(where: { !$0.isEmpty && p.path.hasPrefix($0) }) || sel.names.contains(p.comm) {
            chosen.insert(p.pid)
        }
    }
    return procs.filter { chosen.contains($0.pid) }.sorted { $0.pid < $1.pid }
}

// MARK: - memory and CPU

var timebase = mach_timebase_info_data_t()
mach_timebase_info(&timebase)

func usage(_ pid: pid_t) -> [String: Any]? {
    var info = rusage_info_v4()
    let rc = withUnsafeMutablePointer(to: &info) { ptr -> Int32 in
        ptr.withMemoryRebound(to: rusage_info_t?.self, capacity: 1) { proc_pid_rusage(pid, RUSAGE_INFO_V4, $0) }
    }
    guard rc == 0 else { return nil }
    // ri_user_time / ri_system_time are in mach absolute time units on Apple Silicon
    let cpuNs = Double(info.ri_user_time + info.ri_system_time) * Double(timebase.numer) / Double(timebase.denom)
    return [
        "footprint": info.ri_phys_footprint,
        "peak_footprint": info.ri_lifetime_max_phys_footprint,
        "resident": info.ri_resident_size,
        "cpu_s": cpuNs / 1e9,
    ]
}

func json(_ obj: Any) -> String {
    let data = try! JSONSerialization.data(withJSONObject: obj, options: [.sortedKeys])
    return String(decoding: data, as: UTF8.self)
}

func memReport(_ sel: Selection) -> [String: Any] {
    var rows: [[String: Any]] = []
    var footprint: UInt64 = 0, peak: UInt64 = 0, resident: UInt64 = 0, cpu = 0.0
    var unreadable: [Int32] = []
    for p in select(sel) {
        guard let u = usage(p.pid) else { unreadable.append(p.pid); continue }
        var row = u
        row["pid"] = p.pid
        row["ppid"] = p.ppid
        row["comm"] = p.comm
        row["path"] = p.path
        rows.append(row)
        footprint += u["footprint"] as! UInt64
        peak += u["peak_footprint"] as! UInt64
        resident += u["resident"] as! UInt64
        cpu += u["cpu_s"] as! Double
    }
    return ["t": Date().timeIntervalSince1970, "procs": rows, "unreadable": unreadable,
            "footprint": footprint, "peak_footprint_sum": peak, "resident": resident, "cpu_s": cpu]
}

// MARK: - windows

struct Win {
    let id: CGWindowID
    let pid: pid_t
    let owner: String
    let bounds: CGRect
}

func windows(of pids: Set<pid_t>, minSide: Double) -> [Win] {
    guard let list = CGWindowListCopyWindowInfo([.optionOnScreenOnly, .excludeDesktopElements], kCGNullWindowID)
        as? [[String: Any]] else { return [] }
    var out: [Win] = []
    for w in list {
        guard let pid = w[kCGWindowOwnerPID as String] as? pid_t, pids.contains(pid),
              let layer = w[kCGWindowLayer as String] as? Int, layer == 0,
              let num = w[kCGWindowNumber as String] as? CGWindowID,
              let b = w[kCGWindowBounds as String] as? [String: Double],
              let width = b["Width"], let height = b["Height"], width >= minSide, height >= minSide
        else { continue }
        let alpha = w[kCGWindowAlpha as String] as? Double ?? 1
        guard alpha > 0 else { continue }
        out.append(Win(id: num, pid: pid, owner: w[kCGWindowOwnerName as String] as? String ?? "",
                       bounds: CGRect(x: b["X"] ?? 0, y: b["Y"] ?? 0, width: width, height: height)))
    }
    return out
}

// CGWindowListCreateImage is marked unavailable in the macOS 15+ SDK but still exported and working;
// it is the only synchronous, fast way to grab one window's pixels (window only, never the screen).
typealias CreateImageFn = @convention(c) (CGRect, UInt32, UInt32, UInt32) -> Unmanaged<CGImage>?
let createImage: CreateImageFn = {
    guard let sym = dlsym(UnsafeMutableRawPointer(bitPattern: -2), "CGWindowListCreateImage") else {
        fail("CGWindowListCreateImage not found")
    }
    return unsafeBitCast(sym, to: CreateImageFn.self)
}()

func captureWindow(_ id: CGWindowID) -> CGImage? {
    // kCGWindowListOptionIncludingWindow = 1 << 3; kCGWindowImageBoundsIgnoreFraming = 1 << 0,
    // kCGWindowImageNominalResolution = 1 << 4 (1x: cheaper, enough for change detection)
    createImage(.null, 1 << 3, id, (1 << 0) | (1 << 4))?.takeRetainedValue()
}

func capturePNG(_ id: CGWindowID, _ path: String) -> Bool {
    // full (Retina) resolution for the saved screenshot
    guard let img = createImage(.null, 1 << 3, id, 1 << 0)?.takeRetainedValue() else { return false }
    let url = URL(fileURLWithPath: path)
    guard let dest = CGImageDestinationCreateWithURL(url as CFURL, UTType.png.identifier as CFString, 1, nil) else { return false }
    CGImageDestinationAddImage(dest, img, nil)
    return CGImageDestinationFinalize(dest)
}

/// A 32x32 grayscale thumbnail: enough to tell whether the window's content changed.
func signature(_ img: CGImage) -> [UInt8] {
    let side = 32
    var px = [UInt8](repeating: 0, count: side * side)
    let ctx = CGContext(data: &px, width: side, height: side, bitsPerComponent: 8, bytesPerRow: side,
                        space: CGColorSpaceCreateDeviceGray(), bitmapInfo: CGImageAlphaInfo.none.rawValue)!
    ctx.interpolationQuality = .medium
    ctx.draw(img, in: CGRect(x: 0, y: 0, width: side, height: side))
    return px
}

func meanAbsDiff(_ a: [UInt8], _ b: [UInt8]) -> Double {
    guard a.count == b.count, !a.isEmpty else { return 255 }
    var s = 0
    for k in 0..<a.count { s += abs(Int(a[k]) - Int(b[k])) }
    return Double(s) / Double(a.count)
}

func spread(_ a: [UInt8]) -> Double {
    guard let lo = a.min(), let hi = a.max() else { return 0 }
    return Double(hi) - Double(lo)
}

// MARK: - input safety

func activate(_ pid: pid_t) {
    guard let app = NSRunningApplication(processIdentifier: pid) else { return }
    app.activate(options: [.activateAllWindows])
    for _ in 0..<40 {
        if NSWorkspace.shared.frontmostApplication?.processIdentifier == pid { break }
        usleep(25000)
    }
    usleep(150000)
}

/// The id of the topmost visible window (any layer) that contains `point`, in front-to-back order.
func topWindow(at point: CGPoint) -> CGWindowID? {
    guard let list = CGWindowListCopyWindowInfo([.optionOnScreenOnly], kCGNullWindowID) as? [[String: Any]] else { return nil }
    for w in list {
        guard let b = w[kCGWindowBounds as String] as? [String: Double],
              let num = w[kCGWindowNumber as String] as? CGWindowID else { continue }
        let alpha = w[kCGWindowAlpha as String] as? Double ?? 1
        let rect = CGRect(x: b["X"] ?? 0, y: b["Y"] ?? 0, width: b["Width"] ?? 0, height: b["Height"] ?? 0)
        if alpha > 0.01 && rect.contains(point) { return num }
    }
    return nil
}

// MARK: - commands

switch command {
case "procs":
    if selection.isEmpty { fail("procs needs a selection") }
    print(json(select(selection).map { ["pid": $0.pid, "ppid": $0.ppid, "comm": $0.comm, "path": $0.path] as [String: Any] }))

case "mem":
    if selection.isEmpty { fail("mem needs a selection") }
    print(json(memReport(selection)))

case "capture":
    guard let s = options["wid"], let wid = CGWindowID(s), let png = options["png"] else { fail("capture needs --wid and --png") }
    print(json(["ok": capturePNG(wid, png)]))

case "focus":
    // Whether a person could be interacting with the selection's window right now: is the mouse cursor over
    // one of its windows, and is one of its processes the active app (which receives the keyboard).
    if selection.isEmpty { fail("focus needs a selection") }
    let pids = Set(select(selection).map(\.pid))
    let cursor = CGEvent(source: nil)?.location ?? .zero
    let over = windows(of: pids, minSide: 1).contains { $0.bounds.contains(cursor) }
    let front = NSWorkspace.shared.frontmostApplication?.processIdentifier ?? 0
    print(json(["cursor_over": over, "frontmost": pids.contains(front)]))

case "windows":
    if selection.isEmpty { fail("windows needs a selection") }
    let ws = windows(of: Set(select(selection).map(\.pid)), minSide: doubleOption("min", 120))
    print(json(ws.map { ["wid": $0.id, "pid": $0.pid, "owner": $0.owner, "x": $0.bounds.minX, "y": $0.bounds.minY,
                         "w": $0.bounds.width, "h": $0.bounds.height] as [String: Any] }))

case "click":
    // A left click at (x, y) points from the window's top-left corner (title bar included). Events posted
    // to one pid are ignored by AppKit apps that are not active, so this activates the window's app, checks
    // that the window is the topmost one at that point (so the click cannot land in any other window),
    // clicks through the HID tap, and puts the cursor back where it was.
    guard let ws = options["wid"], let wid = CGWindowID(ws), let x = Double(options["x"] ?? ""), let y = Double(options["y"] ?? "")
    else { fail("click needs --wid --x --y") }
    guard let list = CGWindowListCopyWindowInfo([.optionIncludingWindow], wid) as? [[String: Any]], let w = list.first,
          let pid = w[kCGWindowOwnerPID as String] as? pid_t, let b = w[kCGWindowBounds as String] as? [String: Double]
    else { fail("window \(wid) not found") }
    let point = CGPoint(x: (b["X"] ?? 0) + x, y: (b["Y"] ?? 0) + y)
    activate(pid)
    guard let top = topWindow(at: point), top == wid else {
        print(json(["error": "window \(wid) is not the topmost window at \(point); refusing to click", "top": topWindow(at: point) ?? 0]))
        exit(1)
    }
    let src = CGEventSource(stateID: .hidSystemState)
    let saved = CGEvent(source: nil)?.location ?? point
    for type in [CGEventType.mouseMoved, .leftMouseDown, .leftMouseUp] {
        guard let e = CGEvent(mouseEventSource: src, mouseType: type, mouseCursorPosition: point, mouseButton: .left) else { fail("event") }
        if type != .mouseMoved { e.setIntegerValueField(.mouseEventClickState, value: 1) }
        e.post(tap: .cghidEventTap)
        usleep(70000)
    }
    CGWarpMouseCursorPosition(saved)
    print(json(["pid": pid, "x": point.x, "y": point.y]))

case "type":
    // Types text into the app that owns --wid, after making it the active app and checking that it is.
    guard let ws = options["wid"], let wid = CGWindowID(ws), let text = options["text"] else { fail("type needs --wid --text") }
    guard let list = CGWindowListCopyWindowInfo([.optionIncludingWindow], wid) as? [[String: Any]], let w = list.first,
          let pid = w[kCGWindowOwnerPID as String] as? pid_t else { fail("window \(wid) not found") }
    activate(pid)
    guard NSWorkspace.shared.frontmostApplication?.processIdentifier == pid else {
        print(json(["error": "pid \(pid) is not the active app; refusing to type"]))
        exit(1)
    }
    let src = CGEventSource(stateID: .hidSystemState)
    // digit key codes on a US layout, so apps that read the key code (not only the characters) see the right key
    let codes: [Character: CGKeyCode] = ["0": 29, "1": 18, "2": 19, "3": 20, "4": 21, "5": 23, "6": 22, "7": 26, "8": 28, "9": 25, ".": 47]
    for ch in text {
        for down in [true, false] {
            guard let e = CGEvent(keyboardEventSource: src, virtualKey: codes[ch] ?? 0, keyDown: down) else { fail("event") }
            var u = Array(String(ch).utf16)
            e.keyboardSetUnicodeString(stringLength: u.count, unicodeString: &u)
            e.post(tap: .cghidEventTap)
            usleep(40000)
        }
    }
    print(json(["pid": pid, "typed": text]))

case "clip-save", "clip-restore":
    // DadosD copies a generated number to the clipboard. The rivals use the real Mac clipboard, so the
    // harness saves every item and type before an interaction test and puts them back afterwards.
    guard let file = options["file"] else { fail("\(command) needs --file") }
    let pb = NSPasteboard.general
    if command == "clip-save" {
        let items: [[String: Data]] = (pb.pasteboardItems ?? []).map { item in
            var d: [String: Data] = [:]
            for t in item.types { if let data = item.data(forType: t) { d[t.rawValue] = data } }
            return d
        }
        let data = try! PropertyListSerialization.data(fromPropertyList: items, format: .binary, options: 0)
        try! data.write(to: URL(fileURLWithPath: file))
        print(json(["saved_items": items.count]))
    } else {
        let data = try! Data(contentsOf: URL(fileURLWithPath: file))
        let items = try! PropertyListSerialization.propertyList(from: data, format: nil) as! [[String: Data]]
        pb.clearContents()
        let restored = items.map { d -> NSPasteboardItem in
            let item = NSPasteboardItem()
            for (t, v) in d { item.setData(v, forType: NSPasteboard.PasteboardType(t)) }
            return item
        }
        print(json(["restored_items": restored.count, "ok": restored.isEmpty ? true : pb.writeObjects(restored)]))
    }

case "watch":
    if selection.isEmpty { fail("watch needs a selection") }
    let t0 = doubleOption("t0", Date().timeIntervalSince1970)
    let timeout = doubleOption("timeout", 120)
    let settle = doubleOption("settle", 8)
    let minSide = doubleOption("min", 120)
    let start = Date().timeIntervalSince1970
    var pids = Set(select(selection).map(\.pid))
    var lastRefresh = start
    var first: Win?
    var firstT = 0.0
    // 1. first window: poll every 5 ms, re-reading the process set every 50 ms
    while Date().timeIntervalSince1970 - start < timeout {
        let now = Date().timeIntervalSince1970
        if now - lastRefresh > 0.05 {
            pids = Set(select(selection).map(\.pid))
            lastRefresh = now
        }
        if let w = windows(of: pids, minSide: minSide).max(by: { $0.bounds.width * $0.bounds.height < $1.bounds.width * $1.bounds.height }) {
            first = w
            firstT = Date().timeIntervalSince1970
            break
        }
        usleep(5000)
    }
    guard let firstWin = first else {
        print(json(["error": "no window within \(timeout) s", "pids": Array(pids)]))
        exit(1)
    }
    // 2. capture the largest window of the selection as fast as possible for `settle` seconds
    var samples: [(t: Double, wid: CGWindowID, sig: [UInt8])] = []
    var current = firstWin
    var blankCaptures = 0
    let captureEnd = firstT + settle
    while Date().timeIntervalSince1970 < captureEnd {
        pids = Set(select(selection).map(\.pid))
        if let w = windows(of: pids, minSide: minSide).max(by: { $0.bounds.width * $0.bounds.height < $1.bounds.width * $1.bounds.height }) {
            current = w
        }
        let t = Date().timeIntervalSince1970
        if let img = captureWindow(current.id) {
            samples.append((t, current.id, signature(img)))
        } else {
            blankCaptures += 1
        }
        usleep(15000)
    }
    var result: [String: Any] = [
        "first_window_ms": (firstT - t0) * 1000,
        "first_window": ["wid": firstWin.id, "pid": firstWin.pid, "owner": firstWin.owner,
                          "w": firstWin.bounds.width, "h": firstWin.bounds.height],
        "final_window": ["wid": current.id, "pid": current.pid, "owner": current.owner,
                          "w": current.bounds.width, "h": current.bounds.height],
        "captures": samples.count, "failed_captures": blankCaptures,
    ]
    if let last = samples.last {
        // visually complete: the first capture after which every capture stays within 1.0 grey level
        // (mean absolute difference on a 32x32 thumbnail) of the final one
        var complete = last.t
        for k in stride(from: samples.count - 1, through: 0, by: -1) {
            if samples[k].wid == last.wid && meanAbsDiff(samples[k].sig, last.sig) <= 1.0 { complete = samples[k].t } else { break }
        }
        result["visually_complete_ms"] = (complete - t0) * 1000
        // first content: first capture that is not a single flat colour
        if let fc = samples.first(where: { spread($0.sig) > 24 }) { result["first_content_ms"] = (fc.t - t0) * 1000 }
        result["final_spread"] = spread(last.sig)
        // still changing at the end (animation, blinking caret): visually_complete is then the end of the window
        if samples.count >= 3 {
            let tail = samples.suffix(min(10, samples.count))
            result["changing_at_end"] = tail.contains { meanAbsDiff($0.sig, last.sig) > 1.0 }
        }
        if let png = options["png"] { result["png_ok"] = capturePNG(last.wid, png) }
    }
    print(json(result))

default:
    fail("unknown command \(command)")
}
