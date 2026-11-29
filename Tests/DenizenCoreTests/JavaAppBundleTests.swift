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

    @Test func runtimeRootHonoursOverride() {
        setenv("DENIZEN_ART_ROOT", "/tmp/art-root", 1)
        defer { unsetenv("DENIZEN_ART_ROOT") }
        #expect(JavaAppBundle.runtimeRoot().path == "/tmp/art-root")
    }
}
