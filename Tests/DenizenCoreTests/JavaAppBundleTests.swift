import Foundation
import Testing
@testable import DenizenCore

@Suite struct JavaAppBundleTests {
    @Test func shellQuoteSurvivesSpacesAndQuotes() {
        #expect(JavaAppBundle.shellQuote("/a b/c") == "'/a b/c'")
        #expect(JavaAppBundle.shellQuote("it's") == "'it'\\''s'")
    }

    @Test func launchScriptExecsTheLauncher() {
        let script = JavaAppBundle.launchScript(launcher: "/rt/bin/denizen-art",
                                                apk: "/Apps Support/x/app.apk",
                                                appsDir: "/Apps Support")
        #expect(script.hasPrefix("#!/bin/sh\n"))
        // exec keeps the app one process: the script's pid becomes denizen-art's.
        #expect(script.contains("DENIZEN_APPS_DIR='/Apps Support' exec '/rt/bin/denizen-art' '/Apps Support/x/app.apk'"))
    }

    @Test func badgingListsPermissions() {
        let badging = """
            package: name='work.denizen.audiotest' versionCode='1' versionName='1.0'
            uses-permission: name='android.permission.RECORD_AUDIO'
            uses-permission-sdk-23: name='android.permission.INTERNET'
            uses-permission: name='android.permission.RECORD_AUDIO'
            application-label:'Audio Test'
            """
        let id = ApkIdentity.parseBadging(badging, fallback: "/x/audiotest.apk")
        #expect(id.permissions == ["android.permission.RECORD_AUDIO", "android.permission.INTERNET"])
        #expect(id.label == "Audio Test")
    }

    @Test func recordAudioGetsAMicrophoneUsageDescription() {
        let usage = JavaAppBundle.privacyUsage(permissions: ["android.permission.INTERNET", "android.permission.RECORD_AUDIO"])
        #expect(usage["NSMicrophoneUsageDescription"]?.isEmpty == false)
        #expect(JavaAppBundle.privacyUsage(permissions: ["android.permission.INTERNET"]).isEmpty)
    }

    @Test func runtimeRootHonoursOverride() {
        setenv("DENIZEN_ART_ROOT", "/tmp/art-root", 1)
        defer { unsetenv("DENIZEN_ART_ROOT") }
        #expect(JavaAppBundle.runtimeRoot().path == "/tmp/art-root")
    }
}
