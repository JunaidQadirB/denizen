import Foundation

/// The header of a Dart AOT snapshot embedded in an ELF `libapp.so`.
///
/// Kind numbering follows the observed AOT value (2); re-check against
/// runtime/vm/snapshot.h once the engine tree is synced.
/// Layout (observed in Flutter 3.50 / Dart snapshot hash 6b959e99…):
///   int32 magic (0xdcdcf5f5) · int64 length · int64 kind ·
///   char[32] version hash · NUL-terminated features string
public struct DartSnapshotInfo: Equatable {
    public enum Kind: Int64, CustomStringConvertible {
        case full = 0, fullJIT = 1, fullAOT = 2, none = 3, invalid = 4
        public var description: String {
            switch self {
            case .full: "full"
            case .fullJIT: "full-jit"
            case .fullAOT: "full-aot"
            case .none: "none"
            case .invalid: "invalid"
            }
        }
    }

    public static let magic: UInt32 = 0xdcdc_f5f5
    /// Symbols that carry the snapshot data, newest layout first.
    public static let dataSymbols = ["_kDartSnapshotData", "_kDartVmSnapshotData"]

    public let symbol: String
    public let length: Int64
    public let kindRaw: Int64
    public let versionHash: String
    public let features: [String]

    public var kind: Kind? { Kind(rawValue: kindRaw) }

    /// The OS tag in the features string, e.g. "android" or "macos".
    public var targetOS: String? {
        features.first { DartSnapshotInfo.knownOSes.contains($0) }
    }
    public var targetArch: String? {
        features.first { DartSnapshotInfo.knownArches.contains($0) }
    }
    public var compressedPointers: Bool { features.contains("compressed-pointers") }

    static let knownOSes: Set<String> = ["android", "linux", "macos", "ios", "windows", "fuchsia"]
    static let knownArches: Set<String> = ["arm64", "arm", "x64", "ia32", "riscv64"]

    public enum Error: Swift.Error, Equatable {
        case noSnapshotSymbol
        case badMagic(UInt32)
        case unreadable
    }

    public init(elf: ELFFile) throws {
        guard let sym = DartSnapshotInfo.dataSymbols.lazy.compactMap({ elf.symbol(named: $0) }).first else {
            throw Error.noSnapshotSymbol
        }
        guard let header = elf.bytes(atVirtualAddress: sym.value, count: 20 + 32),
              let off = elf.fileOffset(ofVirtualAddress: sym.value) else {
            throw Error.unreadable
        }
        let magic = try header.le(UInt32.self, at: 0)
        guard magic == DartSnapshotInfo.magic else { throw Error.badMagic(magic) }

        symbol = sym.name
        length = Int64(bitPattern: try header.le(UInt64.self, at: 4))
        kindRaw = Int64(bitPattern: try header.le(UInt64.self, at: 12))
        guard let hash = String(data: header.subdata(in: 20..<52), encoding: .ascii) else {
            throw Error.unreadable
        }
        versionHash = hash
        let featureString = elf.data.cString(at: off + 52) ?? ""
        features = featureString.split(separator: " ").map(String.init)
    }
}
