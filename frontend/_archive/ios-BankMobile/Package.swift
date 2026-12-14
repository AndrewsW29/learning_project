// swift-tools-version:6.0
import PackageDescription

let package = Package(
    name: "BankCore",
    platforms: [.iOS(.v17), .macOS(.v14)],
    products: [
        .library(name: "BankCore", targets: ["BankCore"])
    ],
    targets: [
        .target(name: "BankCore"),
        .testTarget(name: "BankCoreTests", dependencies: ["BankCore"])
    ]
)
