import AppKit
import DenizenCore
import Foundation
import SwiftUI

/// `denizen test [files...] [--no-window] [--headless] [flutter test options]`
enum TestCommand {
    static let flags: Set<String> = ["--window", "--no-window", "--headless"]
    /// Letters flutter test doesn't use (it has -d -D -h -j -P -r -t -v -x).
    static let short = ["-w": "--window", "-n": "--no-window", "-H": "--headless"]
    @MainActor static var signalSources: [DispatchSourceSignal] = []

    @MainActor
    static func main(_ given: [String]) -> Never {
        let args = given.map { short[$0] ?? $0 }
        let project = URL(fileURLWithPath: FileManager.default.currentDirectoryPath)
        guard FileManager.default.fileExists(atPath: project.appendingPathComponent("pubspec.yaml").path) else {
            fail("denizen test runs in a Flutter project folder (one with pubspec.yaml)")
        }
        // Words that name files or folders are tests; anything else goes to flutter test.
        var named: [String] = []
        var flutterArgs: [String] = []
        var i = 0
        while i < args.count {
            let a = args[i]
            if flags.contains(a) {
                // ours
            } else if a.hasPrefix("-") {
                flutterArgs.append(a)
                // An option's value ("--dart-define x=y", "--name foo") comes along with it.
                if !a.contains("="), i + 1 < args.count, !args[i + 1].hasPrefix("-"),
                   !FileManager.default.fileExists(atPath: project.appendingPathComponent(args[i + 1]).path) {
                    flutterArgs.append(args[i + 1])
                    i += 1
                }
            } else {
                named.append(a)
            }
            i += 1
        }
        let files = TestRunner.testFiles(named, in: project)
        if files.isEmpty { fail(named.isEmpty ? "no integration_test/*_test.dart in \(project.path)" : "no test files at \(named.joined(separator: " "))") }
        if args.contains("--headless") { setenv("DENIZEN_HEADLESS", "1", 1) }

        let session = TestSession(project: project, flutterArgs: flutterArgs)
        // Ctrl-C or kill: stop flutter and the test apps rather than leaving them running.
        for sig in [SIGINT, SIGTERM] {
            signal(sig, SIG_IGN)
            let source = DispatchSource.makeSignalSource(signal: sig, queue: .global())
            let runner = session.runner
            // @Sendable: written inside this @MainActor function, the closure would otherwise be
            // main-actor isolated, and running it on a global queue traps before any cleanup.
            source.setEventHandler { @Sendable in
                runner.stop()
                runner.disconnect()
                exit(130)
            }
            source.resume()
            signalSources.append(source)
        }
        if TestRunner.showWindow(args: args, project: project) {
            TestWindow.show(session)
            session.start(files: files)
            NSApplication.shared.run()
            exit(session.exitCode)
        }
        session.start(files: files)
        // No window: wait on the main queue (where progress is folded) until the run ends.
        while !session.ended { RunLoop.main.run(mode: .default, before: Date().addingTimeInterval(0.2)) }
        session.runner.disconnect()
        exit(session.exitCode)
    }
}

/// One `denizen test` invocation: its runner and the progress the window and terminal show.
@MainActor @Observable
final class TestSession {
    let project: URL
    let projectName: String
    let flutterArgs: [String]
    let runner: TestRunner
    var progress = TestProgress(files: [])
    var running = false
    var ended = false
    var error: String?
    var lastDurations = TestDurations.load()
    var exitCode: Int32 = 0
    private var shots: [Int: URL] = [:]  // test id -> the screen when it went wrong
    /// Files the user opened or closed; the rest are open while running or failed.
    private var toggled: [String: Bool] = [:]

    func expanded(_ f: TestProgress.File) -> Binding<Bool> {
        Binding(get: { [weak self] in self?.toggled[f.path] ?? (f.active || f.state == .failed) },
                set: { [weak self] in self?.toggled[f.path] = $0 })
    }

    init(project: URL, flutterArgs: [String]) {
        self.project = project
        self.flutterArgs = flutterArgs
        runner = TestRunner(project: project)
        let pubspec = (try? String(contentsOf: project.appendingPathComponent("pubspec.yaml"), encoding: .utf8)) ?? ""
        projectName = pubspec.split(separator: "\n").first { $0.hasPrefix("name:") }
            .map { $0.dropFirst(5).trimmingCharacters(in: .whitespaces) } ?? project.lastPathComponent
    }

    func start(files: [String]) {
        progress = TestProgress(files: files)
        running = true
        ended = false
        error = nil
        runner.reset()
        let total = files.count
        say("denizen test: \(total) file\(total == 1 ? "" : "s") on \(TestRunner.hostName) (log: \(relative(runner.log)))")
        let runner = self.runner
        let args = flutterArgs
        shots = [:]
        Thread.detachNewThread { [weak self] in
            let captured = Seen()  // used on the reader thread only
            do {
                let code = try runner.run(files: files, flutterArgs: args) { line in
                    // Catch the screen as the failure happens, before the next test changes it.
                    var shot: (Int, URL)?
                    if let id = TestProgress.failureStarts(line), !captured.ids.contains(id) {
                        captured.ids.insert(id)
                        if let url = runner.screenshot(name: "\(id)") { shot = (id, url) }
                    }
                    DispatchQueue.main.async { self?.apply(line, shot: shot) }
                }
                DispatchQueue.main.async { self?.finish(code: code, error: nil) }
            } catch {
                DispatchQueue.main.async { self?.finish(code: 1, error: "\(error)") }
            }
        }
    }

    private func apply(_ line: String, shot: (Int, URL)?) {
        if let (id, url) = shot { shots[id] = url }
        let notes = progress.apply(line: line)
        // A screenshot taken at the printed exception joins its failure once that is recorded.
        for (id, url) in shots {
            if let f = progress.failure(forTest: id) {
                progress.attach(screenshot: url, toFailure: f)
                shots[id] = nil
            }
        }
        for n in notes { print(n) }
    }

    private func print(_ note: TestProgress.Note) {
        switch note {
        case .fileStarted(let i):
            say("\n[\(i + 1)/\(progress.files.count)] \(progress.files[i].name)")
        case .testPassed(let name):
            say("  ✓ \(name)")
        case .testSkipped(let name):
            say("  - \(name) (skipped)")
        case .testFailed(let f):
            let failure = progress.failures[f]
            say("  ✗ \(failure.test)")
            for l in failure.message.split(separator: "\n").prefix(6) { say("      \(l)") }
            if let s = failure.screenshot { say("      screenshot: \(relative(s))") }
        case .fileFinished(let i):
            let f = progress.files[i]
            say("  \(f.passed) passed, \(f.failed) failed\(f.duration.map { String(format: ", %.0f s", $0) } ?? "")")
        case .finished:
            break
        }
    }

    private func finish(code: Int32, error: String?) {
        progress.end()
        running = false
        ended = true
        self.error = error
        TestDurations.save(progress)
        lastDurations = TestDurations.load()
        exitCode = progress.success == true ? 0 : 1
        if let error { say("denizen test: \(error)") }
        let p = progress
        say("\n\(p.success == true ? "PASSED" : "FAILED"): \(p.passed) passed, \(p.failed) failed\(p.skipped > 0 ? ", \(p.skipped) skipped" : "") "
            + "in \(p.filesDone) of \(p.files.count) files, \(Self.clock(p.finished?.timeIntervalSince(p.started) ?? 0))")
        for f in p.failures { say("  ✗ \(f.test)  (\((f.file as NSString).lastPathComponent))") }
    }

    func stop() {
        guard running else { return }
        say("denizen test: stopping")
        let runner = self.runner
        Thread.detachNewThread { runner.stop() }
    }

    var failedFiles: [String] { progress.files.filter { $0.state == .failed }.map(\.path) }

    func rerunFailed() {
        let files = failedFiles
        guard !running, !files.isEmpty else { return }
        start(files: files)
    }

    func relative(_ url: URL) -> String {
        url.path.hasPrefix(project.path + "/") ? String(url.path.dropFirst(project.path.count + 1)) : url.path
    }

    private func say(_ s: String) {
        FileHandle.standardOutput.write(Data((s + "\n").utf8))
    }

    static func clock(_ t: TimeInterval) -> String {
        let s = Int(t.rounded())
        return s >= 3600 ? String(format: "%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60) : String(format: "%d:%02d", s / 60, s % 60)
    }
}

// MARK: - window

/// A narrow tool panel at the right edge of the screen: it floats over other windows and
/// never takes the keyboard from the app the user is working in.
@MainActor
enum TestWindow {
    static var panel: NSPanel?
    static var delegate: Delegate?
    static let width: CGFloat = 320

    final class Delegate: NSObject, NSApplicationDelegate {
        let session: TestSession
        init(session: TestSession) { self.session = session }
        func applicationShouldTerminateAfterLastWindowClosed(_ sender: NSApplication) -> Bool { true }
        func applicationDidFinishLaunching(_ notification: Notification) {
            // Launched as .prohibited, so macOS doesn't bring a terminal-started app forward;
            // .accessory now lets the panel take clicks and keys when the user wants it to.
            NSApplication.shared.setActivationPolicy(.accessory)
        }
        func applicationWillTerminate(_ notification: Notification) {
            MainActor.assumeIsolated {
                if session.running { session.runner.stop() }
                session.runner.disconnect()
                exit(session.ended ? session.exitCode : 130)
            }
        }
    }

    static func show(_ session: TestSession) {
        let app = NSApplication.shared
        app.setActivationPolicy(.prohibited)  // see applicationDidFinishLaunching
        let d = Delegate(session: session)
        delegate = d
        app.delegate = d
        app.mainMenu = menu()
        let screen = (NSScreen.main ?? NSScreen.screens[0]).visibleFrame
        let height = min(max(screen.height * 0.75, 420), screen.height)
        let frame = NSRect(x: screen.maxX - width - 12, y: screen.maxY - height - 12, width: width, height: height)
        let p = NSPanel(contentRect: frame,
                        styleMask: [.titled, .closable, .resizable, .utilityWindow, .nonactivatingPanel],
                        backing: .buffered, defer: false)
        p.title = "\(session.projectName) tests"
        p.isFloatingPanel = true
        p.hidesOnDeactivate = false
        p.becomesKeyOnlyIfNeeded = true
        p.isReleasedWhenClosed = false
        p.contentMinSize = NSSize(width: 260, height: 300)
        p.contentView = NSHostingView(rootView: TestProgressView(session: session))
        p.setFrameAutosaveName("DenizenTestPanel")
        p.orderFrontRegardless()
        panel = p
    }

    static func menu() -> NSMenu {
        let main = NSMenu()
        let appItem = NSMenuItem()
        main.addItem(appItem)
        let appMenu = NSMenu()
        appMenu.addItem(withTitle: "Close", action: #selector(NSWindow.performClose(_:)), keyEquivalent: "w")
        appMenu.addItem(withTitle: "Quit denizen test", action: #selector(NSApplication.terminate(_:)), keyEquivalent: "q")
        appItem.submenu = appMenu
        let editItem = NSMenuItem()
        main.addItem(editItem)
        let edit = NSMenu(title: "Edit")
        edit.addItem(withTitle: "Copy", action: #selector(NSText.copy(_:)), keyEquivalent: "c")
        edit.addItem(withTitle: "Select All", action: #selector(NSText.selectAll(_:)), keyEquivalent: "a")
        editItem.submenu = edit
        return main
    }
}

struct TestProgressView: View {
    @Bindable var session: TestSession

    var body: some View {
        let p = session.progress
        VStack(alignment: .leading, spacing: 8) {
            header(p).padding(.horizontal, 12).padding(.top, 10)
            List {
                ForEach(p.files) { f in fileGroup(f) }
            }
            .listStyle(.sidebar)
            buttons.padding(.horizontal, 12).padding(.bottom, 10)
        }
        .font(.callout)
    }

    func header(_ p: TestProgress) -> some View {
        VStack(alignment: .leading, spacing: 5) {
            HStack(alignment: .firstTextBaseline) {
                Text(status(p)).font(.headline).foregroundStyle(statusColor(p))
                Spacer()
                if session.running {
                    TimelineView(.periodic(from: .now, by: 1)) { ctx in
                        Text(times(p, now: ctx.date)).font(.caption.monospacedDigit()).foregroundStyle(.secondary)
                    }
                } else {
                    // Nothing ticks once the run is over: an open panel costs no CPU.
                    Text(times(p, now: Date())).font(.caption.monospacedDigit()).foregroundStyle(.secondary)
                }
            }
            ProgressView(value: p.fraction).tint(p.failed > 0 ? .red : .accentColor)
            HStack(spacing: 10) {
                Label("\(p.passed)", systemImage: "checkmark.circle.fill").foregroundStyle(.green)
                Label("\(p.failed)", systemImage: "xmark.circle.fill").foregroundStyle(p.failed > 0 ? .red : .secondary)
                if p.skipped > 0 { Label("\(p.skipped)", systemImage: "minus.circle").foregroundStyle(.secondary) }
                Spacer()
                Text(filesLeft(p)).foregroundStyle(.secondary)
            }
            .font(.caption.monospacedDigit())
            if let i = p.currentFile {
                let f = p.files[i]
                Text(f.state == .building ? (f.step ?? "Building the app") : (p.currentTest ?? f.name))
                    .font(.caption).foregroundStyle(.secondary).lineLimit(2)
            } else if p.success == nil {
                Text("Starting the test device").font(.caption).foregroundStyle(.secondary)
            }
            if let e = session.error {
                Text(e).font(.caption).foregroundStyle(.red).textSelection(.enabled)
            }
        }
    }

    func fileGroup(_ f: TestProgress.File) -> some View {
        DisclosureGroup(isExpanded: session.expanded(f)) {
            ForEach(f.tests) { t in testRow(t) }
            if f.state == .building {
                Text(f.step ?? "Building the app").font(.caption).foregroundStyle(.secondary).lineLimit(1)
            }
        } label: {
            HStack(spacing: 6) {
                icon(f.state)
                Text(f.name.replacingOccurrences(of: "_test.dart", with: ""))
                    .fontWeight(f.active ? .semibold : .regular)
                    .lineLimit(1).truncationMode(.middle)
                Spacer(minLength: 4)
                if let count = f.testCount ?? (f.tests.isEmpty ? nil : f.tests.count) {
                    Text(f.failed > 0 ? "\(f.failed) ✗ \(f.passed)/\(count)" : "\(f.passed)/\(count)")
                        .foregroundStyle(f.failed > 0 ? .red : .secondary)
                }
                if let d = f.duration, f.state != .waiting {
                    Text(TestSession.clock(d)).foregroundStyle(.secondary)
                } else if let last = session.lastDurations[f.path] {
                    Text("~" + TestSession.clock(last)).foregroundStyle(.tertiary)
                }
            }
            .font(.caption.monospacedDigit())
        }
    }

    @ViewBuilder func testRow(_ t: TestProgress.Case) -> some View {
        if let i = t.failure, session.progress.failures.indices.contains(i) {
            let failure = session.progress.failures[i]
            DisclosureGroup {
                VStack(alignment: .leading, spacing: 6) {
                    Text(failure.message.isEmpty ? "(no message)" : failure.message)
                        .font(.system(size: 10, design: .monospaced))
                        .textSelection(.enabled)
                        .frame(maxWidth: .infinity, alignment: .leading)
                    if let shot = failure.screenshot, let image = NSImage(contentsOf: shot) {
                        Image(nsImage: image).resizable().scaledToFit().frame(maxHeight: 240)
                            .clipShape(RoundedRectangle(cornerRadius: 4))
                            .onTapGesture { NSWorkspace.shared.open(shot) }
                            .help("Open the screenshot")
                    }
                }
            } label: {
                testLabel(t)
            }
        } else {
            testLabel(t)
        }
    }

    func testLabel(_ t: TestProgress.Case) -> some View {
        HStack(alignment: .firstTextBaseline, spacing: 6) {
            icon(t.state).font(.caption2)
            Text(t.name).font(.caption).lineLimit(2).foregroundStyle(t.state == .failed ? .red : .primary)
        }
    }

    @ViewBuilder func icon(_ s: TestProgress.State) -> some View {
        switch s {
        case .waiting: Image(systemName: "circle").foregroundStyle(.tertiary)
        case .building: Image(systemName: "hammer.fill").foregroundStyle(.orange)
        case .running: ProgressView().controlSize(.mini)
        case .passed: Image(systemName: "checkmark.circle.fill").foregroundStyle(.green)
        case .failed: Image(systemName: "xmark.circle.fill").foregroundStyle(.red)
        case .skipped: Image(systemName: "minus.circle").foregroundStyle(.secondary)
        }
    }

    var buttons: some View {
        HStack(spacing: 8) {
            if session.running {
                Button("Stop", role: .destructive) { session.stop() }
            } else {
                Button("Rerun failed") { session.rerunFailed() }.disabled(session.failedFiles.isEmpty)
            }
            Spacer()
            Button { NSWorkspace.shared.open(session.runner.log) } label: { Image(systemName: "doc.text") }
                .help("Open the full log")
            if !session.running { Button("Done") { NSApp.terminate(nil) } }
        }
        .controlSize(.small)
    }

    func filesLeft(_ p: TestProgress) -> String {
        let left = p.files.count - p.filesDone
        return left == 0 ? "\(p.files.count) file\(p.files.count == 1 ? "" : "s")" : "\(left) of \(p.files.count) file\(p.files.count == 1 ? "" : "s") left"
    }

    func status(_ p: TestProgress) -> String {
        if session.running { return "Running" }
        switch p.success {
        case true?: return "Passed"
        case false?: return p.filesDone < p.files.count ? "Stopped" : "Failed"
        case nil: return "Starting"
        }
    }

    func statusColor(_ p: TestProgress) -> Color {
        if session.running { return .primary }
        return p.success == true ? .green : .red
    }

    func times(_ p: TestProgress, now: Date) -> String {
        var s = TestSession.clock((p.finished ?? now).timeIntervalSince(p.started))
        if session.running, let left = p.remaining(lastDurations: session.lastDurations, now: now) {
            s += " · ~\(TestSession.clock(left)) left"
        }
        return s
    }
}

/// Test ids already captured, touched only by the thread reading flutter's output.
final class Seen: @unchecked Sendable {
    var ids = Set<Int>()
}
