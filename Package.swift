// swift-tools-version:6.0
import PackageDescription

let package = Package(
    name: "apk-on-mac",
    platforms: [.macOS(.v15)],
    products: [.executable(name: "aom", targets: ["aom"])],
    targets: [
        .target(name: "AOMCore"),
        .executableTarget(name: "aom", dependencies: ["AOMCore"]),
        .testTarget(name: "AOMCoreTests", dependencies: ["AOMCore"]),
    ]
)
