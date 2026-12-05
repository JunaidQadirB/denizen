import Foundation

/// Where a `flutter test --reporter json` run is, folded from its event stream: which file
/// and test are running, each file's tests and how they went, and each failure's message.
/// `denizen test` draws its window and terminal lines from this.
public struct TestProgress: Sendable {
    public enum State: String, Sendable {
        case waiting, building, running, passed, failed, skipped
    }

    public struct Case: Sendable, Identifiable {
        public let id: Int
        public let name: String
        public var state: State = .running
        /// Index into `failures`, for a failed test.
        public var failure: Int?
    }

    public struct File: Sendable, Identifiable {
        public let path: String
        public var id: String { path }
        public var name: String { (path as NSString).lastPathComponent }
        public var state: State = .waiting
        /// What the build is doing ("Running Gradle task 'assembleDebug'..."), while building.
        public var step: String?
        public var testCount: Int?
        public var tests: [Case] = []
        public var started: Date?
        public var finished: Date?

        public var passed: Int { tests.filter { $0.state == .passed }.count }
        public var failed: Int { tests.filter { $0.state == .failed }.count }
        public var skipped: Int { tests.filter { $0.state == .skipped }.count }
        public var done: Bool { state == .passed || state == .failed }
        public var active: Bool { state == .building || state == .running }
        public var duration: TimeInterval? {
            guard let started else { return nil }
            return (finished ?? Date()).timeIntervalSince(started)
        }
    }

    public struct Failure: Sendable, Identifiable {
        public let id: Int
        public let file: String
        public let test: String
        /// What went wrong: the exception flutter_test printed, else the error it reported.
        public var message: String
        public var screenshot: URL?
    }

    public private(set) var files: [File]
    public private(set) var failures: [Failure] = []
    /// The test running now, if any.
    public private(set) var currentTest: String?
    public private(set) var started = Date()
    public private(set) var finished: Date?
    /// nil while running; then whether every test passed.
    public private(set) var success: Bool?

    public var passed: Int { files.reduce(0) { $0 + $1.passed } }
    public var failed: Int { files.reduce(0) { $0 + $1.failed } }
    public var skipped: Int { files.reduce(0) { $0 + $1.skipped } }
    public var filesDone: Int { files.filter(\.done).count }
    public var currentFile: Int? { files.firstIndex(where: \.active) }

    /// Files done plus the share of the current file's tests that are done, out of all files.
    public var fraction: Double {
        guard !files.isEmpty else { return 0 }
        var done = Double(filesDone)
        if let i = currentFile, let count = files[i].testCount, count > 0 {
            done += Double(files[i].passed + files[i].failed + files[i].skipped) / Double(count)
        }
        return min(done / Double(files.count), 1)
    }

    private var suites: [Int: Int] = [:]  // suite id -> file index
    private var tests: [Int: (name: String, file: Int, hidden: Bool)] = [:]
    private var failureFor: [Int: Int] = [:]  // test id -> failures index
    private var exception: [Int: [String]] = [:]  // test id -> the exception block it printed

    public init(files: [String]) {
        self.files = files.map { File(path: $0) }
    }

    /// What one event means for a person watching, as terminal lines.
    public enum Note: Sendable, Equatable {
        case fileStarted(index: Int)
        case testPassed(String)
        case testFailed(failure: Int)
        case testSkipped(String)
        case fileFinished(index: Int)
        case finished
    }

    /// The test a line says just went wrong (an exception printed, or an error reported): the
    /// moment to capture the screen, before the next test changes it.
    public static func failureStarts(_ line: String) -> Int? {
        guard line.contains(#""type":"error""#) || line.contains("EXCEPTION CAUGHT BY"),
              let r = line.range(of: #""testID":\d+"#, options: .regularExpression) else { return nil }
        return Int(line[r].dropFirst(9))
    }

    /// Folds one line of the run's stdout in. Lines that aren't JSON events are build output.
    public mutating func apply(line: String, now: Date = Date()) -> [Note] {
        guard line.hasPrefix("{"), let data = line.data(using: .utf8),
              let event = try? JSONSerialization.jsonObject(with: data) as? [String: Any] else {
            let text = line.trimmingCharacters(in: .whitespaces)
            if let i = currentFile, files[i].state == .building, !text.isEmpty {
                // "Running Gradle task 'assembleDebug'...   23.0s" -> the step, without the timer.
                files[i].step = text.replacingOccurrences(of: #"\s{2,}\S+$"#, with: "", options: .regularExpression)
            }
            return []
        }
        return apply(event: event, now: now)
    }

    public mutating func apply(event e: [String: Any], now: Date = Date()) -> [Note] {
        var notes: [Note] = []
        switch e["type"] as? String {
        case "suite":
            guard let s = e["suite"] as? [String: Any], let id = s["id"] as? Int, let path = s["path"] as? String else { break }
            let index = files.firstIndex { Self.same($0.path, path) } ?? {
                files.append(File(path: path))
                return files.count - 1
            }()
            suites[id] = index

        case "testStart":
            guard let t = e["test"] as? [String: Any], let id = t["id"] as? Int, let name = t["name"] as? String,
                  let suite = t["suiteID"] as? Int, let file = suites[suite] else { break }
            let loading = name.hasPrefix("loading ")
            let hidden = loading || name == "(setUpAll)" || name == "(tearDownAll)"
            tests[id] = (name, file, hidden)
            if loading {
                // A file starts when flutter starts building and installing it.
                finishOpenFiles(except: file, now: now, notes: &notes)
                files[file].state = .building
                files[file].started = now
                notes.append(.fileStarted(index: file))
            } else if !hidden {
                if files[file].state == .building { files[file].state = .running; files[file].step = nil }
                files[file].tests.append(Case(id: id, name: name))
                currentTest = name
            }

        case "group":
            guard let g = e["group"] as? [String: Any], g["parentID"] is NSNull || g["parentID"] == nil,
                  let suite = g["suiteID"] as? Int, let file = suites[suite], let count = g["testCount"] as? Int else { break }
            files[file].testCount = count

        case "print":
            // flutter_test prints the exception, then reports only "Test failed. See exception logs above."
            guard let id = e["testID"] as? Int, let message = e["message"] as? String else { break }
            if message.contains("EXCEPTION CAUGHT BY") {
                exception[id] = []
            } else if exception[id] != nil, !message.hasPrefix("═════") {
                exception[id]!.append(message)
            }

        case "error":
            guard let id = e["testID"] as? Int, let t = tests[id] else { break }
            var message = (e["error"] as? String ?? "").trimmingCharacters(in: .whitespacesAndNewlines)
            if let block = exception.removeValue(forKey: id), !block.isEmpty,
               message.isEmpty || message.contains("See exception logs above") {
                message = Self.summary(block)
            }
            if let f = failureFor[id] {
                if !message.contains("See exception logs above") { failures[f].message += "\n\n" + message }
            } else {
                failureFor[id] = failures.count
                let label = t.hidden ? "\(files[t.file].name) (\(t.name.hasPrefix("loading ") ? "build" : t.name))" : t.name
                failures.append(Failure(id: failures.count, file: files[t.file].path, test: label, message: message))
            }

        case "testDone":
            guard let id = e["testID"] as? Int, let t = tests[id] else { break }
            let result = e["result"] as? String ?? "success"
            let skipped = e["skipped"] as? Bool == true
            if t.name == currentTest { currentTest = nil }
            if result != "success" && !skipped {
                if failureFor[id] == nil {
                    failureFor[id] = failures.count
                    failures.append(Failure(id: failures.count, file: files[t.file].path, test: t.name, message: result))
                }
                notes.append(.testFailed(failure: failureFor[id]!))
                if t.hidden {
                    // A file that didn't build or install, or whose setUpAll failed: a failed test of its own.
                    files[t.file].tests.append(Case(id: id, name: failures[failureFor[id]!].test, state: .failed, failure: failureFor[id]))
                }
            } else if !t.hidden {
                notes.append(skipped ? .testSkipped(t.name) : .testPassed(t.name))
            }
            if let c = files[t.file].tests.firstIndex(where: { $0.id == id }) {
                files[t.file].tests[c].state = skipped ? .skipped : result == "success" ? .passed : .failed
                files[t.file].tests[c].failure = failureFor[id]
            }
            let f = files[t.file]
            if let count = f.testCount, f.passed + f.failed + f.skipped >= count, f.active {
                finish(t.file, now: now, notes: &notes)
            }

        case "done":
            finishOpenFiles(except: nil, now: now, notes: &notes)
            currentTest = nil
            finished = now
            success = (e["success"] as? Bool ?? false) && failed == 0
            notes.append(.finished)

        default:
            break
        }
        return notes
    }

    /// The part of a printed exception worth reading: what failed and where, without the stack.
    static func summary(_ block: [String]) -> String {
        var out: [String] = []
        var i = 0
        while i < block.count {
            let l = block[i]
            if l.hasPrefix("When the exception was thrown") {
                // Skip the stack, up to the line that says where the expectation was.
                while i < block.count, !block[i].hasPrefix("This was caught by") { i += 1 }
                continue
            }
            if l.hasPrefix("This was caught by"), i + 1 < block.count {
                out.append(block[i + 1].trimmingCharacters(in: .whitespaces)
                    .replacingOccurrences(of: #"^file://.*/([^/]+)"#, with: "at $1", options: .regularExpression))
                i += 2
                continue
            }
            if l.hasPrefix("The test description was") { break }
            if l.hasPrefix("The following") && l.hasSuffix(":") { i += 1; continue }
            out.append(l)
            i += 1
        }
        return out.joined(separator: "\n").trimmingCharacters(in: .whitespacesAndNewlines)
    }

    /// The run ended without a "done" event (stopped, or flutter crashed).
    public mutating func end(now: Date = Date()) {
        guard finished == nil else { return }
        var notes: [Note] = []
        finishOpenFiles(except: nil, now: now, notes: &notes)
        currentTest = nil
        finished = now
        success = false
    }

    public mutating func attach(screenshot: URL, toFailure index: Int) {
        guard failures.indices.contains(index) else { return }
        failures[index].screenshot = screenshot
    }

    /// The failure recorded for a test id, once its error event has been folded in.
    public func failure(forTest id: Int) -> Int? { failureFor[id] }

    private mutating func finishOpenFiles(except keep: Int?, now: Date, notes: inout [Note]) {
        for i in files.indices where i != keep && files[i].active {
            finish(i, now: now, notes: &notes)
        }
    }

    private mutating func finish(_ i: Int, now: Date, notes: inout [Note]) {
        for c in files[i].tests.indices where files[i].tests[c].state == .running { files[i].tests[c].state = .failed }
        files[i].state = files[i].failed > 0 || files[i].passed + files[i].skipped == 0 ? .failed : .passed
        files[i].finished = now
        files[i].step = nil
        notes.append(.fileFinished(index: i))
    }

    static func same(_ a: String, _ b: String) -> Bool {
        URL(fileURLWithPath: a).standardizedFileURL.path == URL(fileURLWithPath: b).standardizedFileURL.path
    }

    // MARK: - time left

    /// Seconds left, from how long each file took last time (files never timed count as the
    /// average of those that were). nil until there is anything to go on.
    public func remaining(lastDurations: [String: TimeInterval], now: Date = Date()) -> TimeInterval? {
        guard success == nil else { return 0 }
        let known = files.compactMap { lastDurations[$0.path] } + files.filter(\.done).compactMap(\.duration)
        guard !known.isEmpty else { return nil }
        let average = known.reduce(0, +) / Double(known.count)
        var left: TimeInterval = 0
        for f in files where !f.done {
            let expected = lastDurations[f.path] ?? average
            if let started = f.started {
                left += max(expected - now.timeIntervalSince(started), 0)
            } else {
                left += expected
            }
        }
        return left
    }
}

/// How long each test file took last time, per machine (for the time-left estimate).
public enum TestDurations {
    static func file(_ paths: DenizenPaths) -> URL { paths.root.appendingPathComponent("test-durations.json") }

    public static func load(paths: DenizenPaths = DenizenPaths()) -> [String: TimeInterval] {
        guard let data = try? Data(contentsOf: file(paths)),
              let obj = try? JSONSerialization.jsonObject(with: data) as? [String: Double] else { return [:] }
        return obj
    }

    /// Keeps the durations of files that ran to the end.
    public static func save(_ progress: TestProgress, paths: DenizenPaths = DenizenPaths()) {
        var all = load(paths: paths)
        for f in progress.files where f.done {
            if let d = f.duration { all[f.path] = d }
        }
        if let data = try? JSONSerialization.data(withJSONObject: all, options: [.prettyPrinted, .sortedKeys]) {
            try? data.write(to: file(paths), options: .atomic)
        }
    }
}
