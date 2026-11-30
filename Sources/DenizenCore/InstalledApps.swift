import CoreServices
import Foundation
import UniformTypeIdentifiers

/// The .apps `denizen install` made, found by their DenizenSourcePackage key.
public enum InstalledApps {
    public struct App {
        public let url: URL
        public let package: String
        public let name: String
    }

    public static var applications: URL {
        FileManager.default.homeDirectoryForCurrentUser.appendingPathComponent("Applications")
    }

    public static func list() -> [App] {
        let fm = FileManager.default
        let items = (try? fm.contentsOfDirectory(at: applications, includingPropertiesForKeys: nil)) ?? []
        return items.filter { $0.pathExtension == "app" }.compactMap { url in
            guard let info = NSDictionary(contentsOf: url.appendingPathComponent("Contents/Info.plist")),
                  // AOMSourcePackage: apps installed before the rename, until `denizen upgrade`.
                  let pkg = (info["DenizenSourcePackage"] ?? info["AOMSourcePackage"]) as? String else { return nil }
            return App(url: url, package: pkg, name: info["CFBundleName"] as? String ?? url.deletingPathExtension().lastPathComponent)
        }.sorted { $0.name < $1.name }
    }

    /// Re-installs every app from its stored APK, picking up host, shader and
    /// substitute updates. App data is kept.
    public static func upgradeAll(paths: DenizenPaths = DenizenPaths()) -> [(App, Error?)] {
        list().map { app in
            let apk = paths.app(id: app.package).appendingPathComponent("app.apk")
            do {
                _ = try MacAppBundle.install(apk: apk.path, paths: paths, force: true)
                return (app, nil)
            } catch {
                return (app, error)
            }
        }
    }

    /// Builds ~/Applications/Denizen Installer.app: double-click an .apk to
    /// install and open it. `denizenExecutable` is copied inside it.
    public static func setupInstaller(denizenExecutable: URL, paths: DenizenPaths = DenizenPaths()) throws -> URL {
        let fm = FileManager.default
        // Every runtime has a copy of the installer; the newest build is the one to use
        // (directory order is arbitrary, and older runtimes keep older installers).
        func built(_ dir: URL) -> Date {
            let attrs = try? fm.attributesOfItem(atPath: dir.appendingPathComponent("denizen-installer").path)
            return attrs?[.modificationDate] as? Date ?? .distantPast
        }
        guard let runtime = (try? fm.contentsOfDirectory(atPath: paths.root.appendingPathComponent("runtime").path))?
            .map({ paths.runtime(revision: $0) })
            .filter({ fm.isExecutableFile(atPath: $0.appendingPathComponent("denizen-installer").path) })
            .max(by: { built($0) < built($1) }) else {
            throw RunError.noRuntime(["(any)"])
        }
        let app = applications.appendingPathComponent("Denizen Installer.app")
        try? fm.removeItem(at: app)
        // Its name before 2026-11-30: to the Trash, so there aren't two installers.
        let old = applications.appendingPathComponent("APK Installer.app")
        if fm.fileExists(atPath: old.path) { try? fm.trashItem(at: old, resultingItemURL: nil) }
        let contents = app.appendingPathComponent("Contents")
        try fm.createDirectory(at: contents.appendingPathComponent("MacOS"), withIntermediateDirectories: true)
        try fm.createDirectory(at: contents.appendingPathComponent("Resources"), withIntermediateDirectories: true)
        try fm.copyItem(at: runtime.appendingPathComponent("denizen-installer"),
                        to: contents.appendingPathComponent("MacOS/Denizen Installer"))
        try fm.copyItem(at: denizenExecutable.resolvingSymlinksInPath(), to: contents.appendingPathComponent("Resources/denizen"))
        let icon = runtime.appendingPathComponent("Denizen.icns")
        let hasIcon = fm.fileExists(atPath: icon.path)
        if hasIcon { try fm.copyItem(at: icon, to: contents.appendingPathComponent("Resources/Denizen.icns")) }

        let apkType = "com.android.package-archive"
        let foreignApkTypes = ["org.macapk.apk"]
        var plist: [String: Any] = [
            "CFBundleExecutable": "Denizen Installer",
            "CFBundleIdentifier": "denizen.installer",
            "CFBundleName": "Denizen Installer",
            "CFBundlePackageType": "APPL",
            "CFBundleShortVersionString": "1.0",
            "LSMinimumSystemVersion": "15.0",
            "NSHighResolutionCapable": true,
            "CFBundleDocumentTypes": [[
                "CFBundleTypeName": "Android package",
                "CFBundleTypeRole": "Viewer",
                "LSHandlerRank": "Owner",
                // Other apps export their own UTI for .apk (Mac.apk: org.macapk.apk),
                // which then wins over ours, so claim those too.
                "LSItemContentTypes": [apkType] + foreignApkTypes,
            ]],
            "UTImportedTypeDeclarations": [[
                "UTTypeIdentifier": apkType,
                "UTTypeDescription": "Android package",
                "UTTypeConformsTo": ["public.data", "public.archive", "public.zip-archive"],
                "UTTypeTagSpecification": ["public.filename-extension": ["apk"], "public.mime-type": ["application/vnd.android.package-archive"]],
            ]],
        ]
        if hasIcon { plist["CFBundleIconFile"] = "Denizen" }
        try PropertyListSerialization.data(fromPropertyList: plist, format: .xml, options: 0)
            .write(to: contents.appendingPathComponent("Info.plist"))
        try Zip.run("/usr/bin/codesign", ["--force", "--deep", "--sign", "-", app.path])
        _ = try? Zip.run("/System/Library/Frameworks/CoreServices.framework/Frameworks/LaunchServices.framework/Support/lsregister", ["-f", app.path])
        // `denizen setup` is the user asking for this, so make Denizen Installer the
        // default for every type .apk files resolve to.
        for type in [apkType] + foreignApkTypes + [UTType(filenameExtension: "apk")?.identifier].compactMap({ $0 }) {
            LSSetDefaultRoleHandlerForContentType(type as CFString, .all, "denizen.installer" as CFString)
        }
        return app
    }
}
