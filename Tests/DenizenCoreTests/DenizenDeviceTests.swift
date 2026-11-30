@testable import DenizenCore
import Foundation
import Testing

struct DenizenDeviceTests {
    @Test func tokenizesLikeShQuotesIncluded() {
        // adb's legacy install quotes the path; flutter quotes the logcat timestamp.
        #expect(DenizenDevice.tokenize("pm 'install' -r -t \"/data/local/tmp/app debug.apk\"")
            == ["pm", "install", "-r", "-t", "/data/local/tmp/app debug.apk"])
        #expect(DenizenDevice.tokenize("logcat -v time -T '11-30 20:01:02.345'")
            == ["logcat", "-v", "time", "-T", "11-30 20:01:02.345"])
        #expect(DenizenDevice.tokenize("echo -n ''") == ["echo", "-n", ""])
    }

    @Test func pmOperandsDropOptionsAndTheirValues() {
        // Android Studio's session install.
        #expect(DenizenDevice.pmOperands(["-r", "-t", "--user", "current", "--full", "-S", "5521"]) == [])
        #expect(DenizenDevice.pmOperands(["-S", "5521", "123456789", "base.apk", "-"]) == ["123456789", "base.apk", "-"])
        #expect(DenizenDevice.pmOperands(["-r", "--user", "0", "/data/local/tmp/app.apk"]) == ["/data/local/tmp/app.apk"])
    }

    @Test func intentExtrasBecomeEngineSwitches() {
        let s = DenizenDevice.engineSwitches([
            "enable-dart-profiling": "true", "start-paused": "true", "trace-skia": "false",
            "dart-flags": "--foo",
        ])
        #expect(s.contains("--enable-dart-profiling"))
        #expect(s.contains("--start-paused"))
        #expect(!s.contains("--trace-skia"))
        #expect(s.contains("--dart-flags=--foo"))
        #expect(s.last == "--vm-service-port=0")  // the VM service is always on, on any free port
    }

    @Test func logcatFollowsFromNowOrATimestamp() {
        let log = Logcat()
        log.add("I", "flutter", 42, "first")
        let now = log.start(tail: nil, since: nil, now: true)
        log.add("I", "flutter", 42, "second")
        let (lines, _) = log.lines(from: now, wait: false)
        #expect(lines.map(\.text).allSatisfy { $0.hasSuffix("I/flutter(   42): second") })
        #expect(lines.count == 1)
        // "-t 1": just the last line, the one flutter reads its "-T" timestamp from.
        let (last, _) = log.lines(from: log.start(tail: 1, since: nil, now: false), wait: false)
        #expect(last.count == 1 && last[0].text.hasSuffix("second"))
    }

    @Test func mapsDevicePathsUnderTheDeviceRoot() {
        let root = FileManager.default.temporaryDirectory.appendingPathComponent("dev-\(UUID().uuidString)")
        let device = DenizenDevice(paths: DenizenPaths(root: root))
        #expect(device.map("/data/local/tmp/x.apk").path == root.appendingPathComponent("device/fs/data/local/tmp/x.apk").path)
        #expect(device.map("rel.txt").path.hasSuffix("device/fs/data/local/tmp/rel.txt"))
        #expect(device.banner.contains("ro.product.model=Denizen"))
    }
}
