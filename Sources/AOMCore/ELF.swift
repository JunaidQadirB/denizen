import Foundation

/// Minimal read-only ELF64 little-endian parser: enough to find dynamic
/// symbols and read the bytes behind them.
public struct ELFFile {
    public enum Error: Swift.Error, Equatable {
        case notELF
        case unsupported(String)
        case truncated
    }

    public struct Symbol: Equatable {
        public let name: String
        public let value: UInt64
        public let size: UInt64
    }

    public struct Segment {
        public let type: UInt32
        public let offset: UInt64
        public let vaddr: UInt64
        public let fileSize: UInt64
        public let memSize: UInt64
    }

    public let data: Data
    public let machine: UInt16
    public let segments: [Segment]
    public let dynamicSymbols: [Symbol]

    public static let machineAArch64: UInt16 = 183
    public static let machineARM: UInt16 = 40
    public static let machineX86_64: UInt16 = 62

    public init(data: Data) throws {
        self.data = data
        guard data.count >= 64, data.prefix(4) == Data([0x7F, 0x45, 0x4C, 0x46]) else {
            throw Error.notELF
        }
        guard data[4] == 2 else { throw Error.unsupported("only ELF64") }
        guard data[5] == 1 else { throw Error.unsupported("only little-endian") }

        machine = try data.le(UInt16.self, at: 18)
        let phoff = try data.le(UInt64.self, at: 32)
        let shoff = try data.le(UInt64.self, at: 40)
        let phentsize = Int(try data.le(UInt16.self, at: 54))
        let phnum = Int(try data.le(UInt16.self, at: 56))
        let shentsize = Int(try data.le(UInt16.self, at: 58))
        let shnum = Int(try data.le(UInt16.self, at: 60))

        var segs: [Segment] = []
        for i in 0..<phnum {
            let o = Int(phoff) + i * phentsize
            segs.append(Segment(
                type: try data.le(UInt32.self, at: o),
                offset: try data.le(UInt64.self, at: o + 8),
                vaddr: try data.le(UInt64.self, at: o + 16),
                fileSize: try data.le(UInt64.self, at: o + 32),
                memSize: try data.le(UInt64.self, at: o + 40)
            ))
        }
        segments = segs

        // Sections: find SHT_DYNSYM (11) and its linked string table.
        struct Section { let type: UInt32; let link: UInt32; let offset: UInt64; let size: UInt64; let entsize: UInt64 }
        var sections: [Section] = []
        for i in 0..<shnum {
            let o = Int(shoff) + i * shentsize
            sections.append(Section(
                type: try data.le(UInt32.self, at: o + 4),
                link: try data.le(UInt32.self, at: o + 40),
                offset: try data.le(UInt64.self, at: o + 24),
                size: try data.le(UInt64.self, at: o + 32),
                entsize: try data.le(UInt64.self, at: o + 56)
            ))
        }

        var syms: [Symbol] = []
        if let dynsym = sections.first(where: { $0.type == 11 }), Int(dynsym.link) < sections.count {
            let strtab = sections[Int(dynsym.link)]
            let entsize = dynsym.entsize == 0 ? 24 : Int(dynsym.entsize)
            let count = Int(dynsym.size) / entsize
            for i in 0..<count {
                let o = Int(dynsym.offset) + i * entsize
                let nameOff = Int(try data.le(UInt32.self, at: o))
                let name = data.cString(at: Int(strtab.offset) + nameOff) ?? ""
                if name.isEmpty { continue }
                syms.append(Symbol(
                    name: name,
                    value: try data.le(UInt64.self, at: o + 8),
                    size: try data.le(UInt64.self, at: o + 16)
                ))
            }
        }
        dynamicSymbols = syms
    }

    public func symbol(named name: String) -> Symbol? {
        dynamicSymbols.first { $0.name == name }
    }

    /// File offset of a virtual address, via the PT_LOAD segments.
    public func fileOffset(ofVirtualAddress vaddr: UInt64) -> Int? {
        for s in segments where s.type == 1 && vaddr >= s.vaddr && vaddr < s.vaddr + s.fileSize {
            return Int(s.offset + (vaddr - s.vaddr))
        }
        return nil
    }

    public func bytes(atVirtualAddress vaddr: UInt64, count: Int) -> Data? {
        guard let off = fileOffset(ofVirtualAddress: vaddr), off + count <= data.count else { return nil }
        return data.subdata(in: off..<(off + count))
    }
}

extension Data {
    func le<T: FixedWidthInteger>(_: T.Type, at offset: Int) throws -> T {
        let size = MemoryLayout<T>.size
        guard offset >= 0, offset + size <= count else { throw ELFFile.Error.truncated }
        var value: T = 0
        for i in 0..<size {
            value |= T(self[startIndex + offset + i]) << (8 * i)
        }
        return value
    }

    func cString(at offset: Int) -> String? {
        guard offset >= 0, offset < count else { return nil }
        var end = offset
        while end < count, self[startIndex + end] != 0 { end += 1 }
        return String(data: subdata(in: offset..<end), encoding: .utf8)
    }
}
