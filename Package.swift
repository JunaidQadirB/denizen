// swift-tools-version:6.0
import PackageDescription

let package = Package(
    name: "denizen",
    platforms: [.macOS(.v15)],
    products: [.executable(name: "denizen", targets: ["denizen"])],
    targets: [
        .target(name: "DenizenCore"),
        .executableTarget(name: "denizen", dependencies: ["DenizenCore"]),
        .testTarget(name: "DenizenCoreTests", dependencies: ["DenizenCore"]),
    ]
)
