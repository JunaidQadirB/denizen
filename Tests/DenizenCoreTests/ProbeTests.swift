import Foundation
import Testing
@testable import DenizenCore

@Suite struct ProbeUnitTests {
    @Test func packageNames() {
        #expect(ApkProbe.packageName("package:url_launcher_android/src/x.dart") == "url_launcher_android")
        #expect(ApkProbe.packageName("package:/x") == nil)
        #expect(ApkProbe.packageName("dart:core") == nil)
    }

    @Test func channelsCollapsePigeonMethods() {
        let got = ApkProbe.channelNames(in: [
            "dev.flutter.pigeon.shared_preferences_android.SharedPreferencesApi.remove",
            "dev.flutter.pigeon.shared_preferences_android.SharedPreferencesApi.clear",
            "plugins.flutter.io/path_provider",
            "flutter/platform",
            "flutter/has spaces",
            "something else",
        ])
        #expect(got == [
            "dev.flutter.pigeon.shared_preferences_android.SharedPreferencesApi",
            "flutter/platform",
            "plugins.flutter.io/path_provider",
        ])
    }

    @Test func nativeLibPolicy() {
        #expect(NativeLibPolicy.classify("libflutter.so") == .engine)
        #expect(NativeLibPolicy.classify("libapp.so") == .snapshot)
        #expect(NativeLibPolicy.classify("libtensorflowlite_jni.so") == .substitute)
        #expect(NativeLibPolicy.classify("libdatastore_shared_counter.so") == .elf)
    }

    @Test func gitSHA() {
        #expect(ApkProbe.isGitSHA("371f77202a73e8dff57a8b3bff75bca55c090aee"))
        #expect(!ApkProbe.isGitSHA("371F77202A73E8DFF57A8B3BFF75BCA55C090AEE"))
        #expect(!ApkProbe.isGitSHA("371f772"))
    }

    @Test func zipListingKeepsEntriesFromNonUnixArchivers() {
        // zipinfo prints 7-character permissions for "fat" (non-Unix) entries.
        let out = """
        Archive:  app.apk
        Zip file size: 100 bytes, number of entries: 2
        -rw----     2.0 fat        7 b-        9 defN 81-Jan-01 01:01 META-INF/androidx.compose.ui_ui.version
        -rw-r--r--  0.0 unx  2102928 b-  1073382 defN 81-Jan-01 01:01 classes.dex
        2 files, 2102935 bytes uncompressed, 1073391 bytes compressed:  49.0%
        """
        let names = Zip.parse(zipinfo: out).map(\.name)
        #expect(names == ["META-INF/androidx.compose.ui_ui.version", "classes.dex"])
    }

    @Test func detectsComposeFromVersionFiles() {
        // R8 renames Compose's classes, but the library version files stay.
        #expect(ApkProbe.usesCompose(entryNames: [
            "classes.dex", "META-INF/androidx.compose.runtime_runtime.version",
        ]))
        #expect(!ApkProbe.usesCompose(entryNames: [
            "classes.dex", "META-INF/androidx.appcompat_appcompat.version",
        ]))
    }

    @Test func composeJavaAppsAreUnsupported() throws {
        let compose = ["META-INF/androidx.compose.ui_ui.version"]
        let reason = try #require(ApkProbe.unsupportedReason(lane: .java, entryNames: compose))
        #expect(reason.contains("Jetpack Compose"))
        #expect(ApkProbe.unsupportedReason(lane: .java, entryNames: ["classes.dex"]) == nil)
        // Flutter apps never run Compose UI, whatever libraries they bundle.
        #expect(ApkProbe.unsupportedReason(lane: .flutter, entryNames: compose) == nil)
        // Compose apps verified to work are let through.
        #expect(ApkProbe.unsupportedReason(lane: .java, entryNames: compose, package: "com.chmouel.noisetimer") == nil)
        #expect(ApkProbe.unsupportedReason(lane: .java, entryNames: compose, package: "com.example.other") != nil)
    }

    @Test func rejectsNonELF() {
        #expect(throws: ELFFile.Error.notELF) { try ELFFile(data: Data(repeating: 0, count: 128)) }
    }

    @Test func snapshotHeaderFromSyntheticELF() throws {
        let elf = try ELFFile(data: SyntheticELF.withSnapshot(
            hash: "6b959e9909a17b8e29b0663a6d99e646",
            features: "product no-asan arm64 android compressed-pointers"))
        let s = try DartSnapshotInfo(elf: elf)
        #expect(s.symbol == "_kDartSnapshotData")
        #expect(s.versionHash == "6b959e9909a17b8e29b0663a6d99e646")
        #expect(s.kind == .fullAOT)
        #expect(s.targetOS == "android")
        #expect(s.targetArch == "arm64")
        #expect(s.compressedPointers)
    }
}

/// Real-APK check. Set DENIZEN_TEST_APK to a Flutter release APK to run it.
@Suite struct ProbeIntegrationTests {
    @Test(.enabled(if: ProcessInfo.processInfo.environment["DENIZEN_TEST_APK"] != nil))
    func probesRealFlutterAPK() throws {
        let path = ProcessInfo.processInfo.environment["DENIZEN_TEST_APK"]!
        let p = try ApkProbe(apk: path, workDir: FileManager.default.temporaryDirectory)
        #expect(p.lane == .flutter)
        let s = try #require(p.snapshot)
        #expect(s.versionHash.count == 32)
        #expect(s.kind == .fullAOT)
        #expect(s.targetOS == "android")
        #expect(!p.engineRevisions.isEmpty)
        #expect(p.channels.contains("flutter/platform"))
    }
}

/// Builds the smallest ELF64 that our parser accepts: one PT_LOAD segment,
/// a .dynsym with `_kDartSnapshotData`, its .dynstr, and a snapshot header.
enum SyntheticELF {
    static func withSnapshot(hash: String, features: String) -> Data {
        var d = Data(count: 0x400)
        func put<T: FixedWidthInteger>(_ v: T, _ at: Int) {
            withUnsafeBytes(of: v.littleEndian) { d.replaceSubrange(at..<(at + $0.count), with: $0) }
        }
        // ELF header
        d.replaceSubrange(0..<4, with: [0x7F, 0x45, 0x4C, 0x46])
        d[4] = 2; d[5] = 1; d[6] = 1
        put(UInt16(3), 16)            // ET_DYN
        put(UInt16(183), 18)          // AArch64
        put(UInt64(0x40), 32)         // phoff
        put(UInt64(0x100), 40)        // shoff
        put(UInt16(56), 54); put(UInt16(1), 56)   // phentsize, phnum
        put(UInt16(64), 58); put(UInt16(3), 60)   // shentsize, shnum
        // PT_LOAD covering the whole file at vaddr == offset
        put(UInt32(1), 0x40); put(UInt64(0), 0x48); put(UInt64(0), 0x50)
        put(UInt64(0x400), 0x60); put(UInt64(0x400), 0x68)
        // Section 1: .dynsym at 0x200 (2 entries), link -> section 2
        let sh1 = 0x100 + 64
        put(UInt32(11), sh1 + 4); put(UInt64(0x200), sh1 + 24); put(UInt64(48), sh1 + 32)
        put(UInt32(2), sh1 + 40); put(UInt64(24), sh1 + 56)
        // Section 2: .dynstr at 0x240
        let sh2 = 0x100 + 128
        let names = Array("\0_kDartSnapshotData\0".utf8)
        put(UInt32(3), sh2 + 4); put(UInt64(0x240), sh2 + 24); put(UInt64(names.count), sh2 + 32)
        d.replaceSubrange(0x240..<(0x240 + names.count), with: names)
        // Symbol #1 -> name offset 1, value 0x300
        put(UInt32(1), 0x218); put(UInt64(0x300), 0x218 + 8); put(UInt64(0x80), 0x218 + 16)
        // Snapshot header at 0x300
        put(UInt32(0xdcdc_f5f5), 0x300)
        put(UInt64(0x1234), 0x304)
        put(UInt64(2), 0x30C)
        let tail = Array((hash + features).utf8) + [0]
        d.replaceSubrange(0x314..<(0x314 + tail.count), with: tail)
        return d
    }
}

@Suite struct IconTests {
    static let table = """
        resource 0x7f0d0000 mipmap/ic_launcher
          (mdpi) (file) res/9w.png type=PNG
          (xxhdpi) (file) res/RJ.png type=PNG
          (xxxhdpi) (file) res/o-.png type=PNG
          (anydpi-v26) (file) res/BW.xml type=XML
        resource 0x7f0d0001 mipmap/ic_launcher_background
          (xxxhdpi) (file) res/3z.png type=PNG
        """

    @Test func adaptiveIconResolvesToLargestPNG() {
        #expect(MacAppBundle.pickIcon(resourceTable: Self.table, iconFile: "res/BW.xml") == "res/o-.png")
    }

    @Test func pngIconIsUsedDirectly() {
        #expect(MacAppBundle.pickIcon(resourceTable: Self.table, iconFile: "res/x.png") == "res/x.png")
    }

    @Test func unknownIconGivesNil() {
        #expect(MacAppBundle.pickIcon(resourceTable: Self.table, iconFile: "res/nope.xml") == nil)
    }
}
