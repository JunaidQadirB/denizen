import Foundation

/// The device side of adb's wire protocol (what adbd speaks), over TCP on localhost.
///
/// adb's server looks for emulators by connecting to localhost ports 5555-5585, so a
/// listener there shows up in `adb devices` (as emulator-<port-1>) with nothing to
/// configure. Messages are a 24-byte header (command, arg0, arg1, length, checksum,
/// magic) and a payload; streams are opened by the host with OPEN and carry WRTE
/// messages, each acknowledged with OKAY before the next is sent.
public final class AdbTransport: @unchecked Sendable {
    static let CNXN: UInt32 = 0x4e58_4e43
    static let OPEN: UInt32 = 0x4e45_504f
    static let OKAY: UInt32 = 0x5941_4b4f
    static let CLSE: UInt32 = 0x4553_4c43
    static let WRTE: UInt32 = 0x4554_5257
    static let AUTH: UInt32 = 0x4854_5541
    /// Protocol version with checksums skipped (as adbd since Android 9).
    static let version: UInt32 = 0x0100_0001
    static let maxData: UInt32 = 256 * 1024

    public typealias ServiceHandler = @Sendable (String, AdbStream) -> Void

    private let fd: Int32
    private let banner: String
    private let handler: ServiceHandler
    private let writeLock = NSLock()
    private let streamsLock = NSLock()
    private var streams: [UInt32: AdbStream] = [:]
    private var nextId: UInt32 = 1
    private(set) var peerMaxData: UInt32 = 4096

    init(fd: Int32, banner: String, handler: @escaping ServiceHandler) {
        self.fd = fd
        self.banner = banner
        self.handler = handler
    }

    /// Listens on 127.0.0.1:port and serves every adb server that connects. Never returns.
    public static func serve(port: UInt16, banner: String, handler: @escaping ServiceHandler) throws -> Never {
        let listener = socket(AF_INET, SOCK_STREAM, 0)
        guard listener >= 0 else { throw POSIXError(.init(rawValue: errno) ?? .EIO) }
        var yes: Int32 = 1
        setsockopt(listener, SOL_SOCKET, SO_REUSEADDR, &yes, socklen_t(MemoryLayout<Int32>.size))
        var addr = sockaddr_in()
        addr.sin_family = sa_family_t(AF_INET)
        addr.sin_port = port.bigEndian
        addr.sin_addr.s_addr = inet_addr("127.0.0.1")
        let bound = withUnsafePointer(to: &addr) {
            $0.withMemoryRebound(to: sockaddr.self, capacity: 1) {
                bind(listener, $0, socklen_t(MemoryLayout<sockaddr_in>.size))
            }
        }
        guard bound == 0, listen(listener, 8) == 0 else {
            throw POSIXError(.init(rawValue: errno) ?? .EADDRINUSE)
        }
        while true {
            let conn = accept(listener, nil, nil)
            if conn < 0 { continue }
            var one: Int32 = 1
            setsockopt(conn, Int32(IPPROTO_TCP), TCP_NODELAY, &one, socklen_t(MemoryLayout<Int32>.size))
            setsockopt(conn, SOL_SOCKET, SO_NOSIGPIPE, &one, socklen_t(MemoryLayout<Int32>.size))
            let t = AdbTransport(fd: conn, banner: banner, handler: handler)
            Thread.detachNewThread { t.run() }
        }
    }

    // MARK: - connection

    func run() {
        defer {
            streamsLock.lock()
            let all = Array(streams.values)
            streams.removeAll()
            streamsLock.unlock()
            for s in all { s.remoteClosed() }
            close(fd)
        }
        while let (cmd, arg0, arg1, payload) = readMessage() {
            switch cmd {
            case Self.CNXN:
                peerMaxData = max(4096, min(arg1, 1024 * 1024))
                send(Self.CNXN, Self.version, Self.maxData, Data(banner.utf8))
            case Self.AUTH:
                // We never ask for auth, so a host shouldn't send it; answer with our banner.
                send(Self.CNXN, Self.version, Self.maxData, Data(banner.utf8))
            case Self.OPEN:
                var raw = String(decoding: payload, as: UTF8.self)
                while raw.hasSuffix("\0") { raw.removeLast() }
                let name = raw
                let stream = newStream(remoteId: arg0)
                send(Self.OKAY, stream.localId, arg0, Data())
                let handler = self.handler
                Thread.detachNewThread {
                    handler(name, stream)
                    stream.close()
                }
            case Self.WRTE:
                if let s = stream(arg1) {
                    s.received(payload)
                    send(Self.OKAY, s.localId, s.remoteId, Data())
                }
            case Self.OKAY:
                stream(arg1)?.acknowledged()
            case Self.CLSE:
                if let s = stream(arg1) {
                    forget(s.localId)
                    s.remoteClosed()
                }
            default:
                break
            }
        }
    }

    private func newStream(remoteId: UInt32) -> AdbStream {
        streamsLock.lock()
        defer { streamsLock.unlock() }
        let s = AdbStream(transport: self, localId: nextId, remoteId: remoteId)
        nextId += 1
        streams[s.localId] = s
        return s
    }

    private func stream(_ id: UInt32) -> AdbStream? {
        streamsLock.lock()
        defer { streamsLock.unlock() }
        return streams[id]
    }

    func forget(_ id: UInt32) {
        streamsLock.lock()
        streams[id] = nil
        streamsLock.unlock()
    }

    // MARK: - framing

    func send(_ cmd: UInt32, _ arg0: UInt32, _ arg1: UInt32, _ payload: Data) {
        var header = Data(capacity: 24)
        var checksum: UInt32 = 0
        for b in payload { checksum &+= UInt32(b) }
        for v in [cmd, arg0, arg1, UInt32(payload.count), checksum, cmd ^ 0xffff_ffff] {
            withUnsafeBytes(of: v.littleEndian) { header.append(contentsOf: $0) }
        }
        writeLock.lock()
        defer { writeLock.unlock() }
        _ = writeAll(fd, header) && writeAll(fd, payload)
    }

    private func readMessage() -> (UInt32, UInt32, UInt32, Data)? {
        guard let h = readExactly(fd, 24) else { return nil }
        func u32(_ i: Int) -> UInt32 {
            h.withUnsafeBytes { UInt32(littleEndian: $0.loadUnaligned(fromByteOffset: i * 4, as: UInt32.self)) }
        }
        let (cmd, a0, a1, len) = (u32(0), u32(1), u32(2), u32(3))
        guard u32(5) == cmd ^ 0xffff_ffff, len <= 16 * 1024 * 1024 else { return nil }
        guard let payload = len == 0 ? Data() : readExactly(fd, Int(len)) else { return nil }
        return (cmd, a0, a1, payload)
    }
}

/// One adb stream (a service the host opened). Reads block until data or close; writes
/// block until the host acknowledges, as adb's flow control requires.
public final class AdbStream: @unchecked Sendable {
    let localId: UInt32
    let remoteId: UInt32
    private unowned let transport: AdbTransport
    private let cond = NSCondition()
    private var inbox = Data()
    private var closedByRemote = false
    private var closedLocally = false
    private var awaitingAck = false

    init(transport: AdbTransport, localId: UInt32, remoteId: UInt32) {
        self.transport = transport
        self.localId = localId
        self.remoteId = remoteId
    }

    /// Whether the host has closed the stream (e.g. Ctrl-C on `adb logcat`).
    public var isClosed: Bool {
        cond.lock()
        defer { cond.unlock() }
        return closedByRemote || closedLocally
    }

    func received(_ data: Data) {
        cond.lock()
        inbox.append(data)
        cond.broadcast()
        cond.unlock()
    }

    func acknowledged() {
        cond.lock()
        awaitingAck = false
        cond.broadcast()
        cond.unlock()
    }

    func remoteClosed() {
        cond.lock()
        closedByRemote = true
        cond.broadcast()
        cond.unlock()
    }

    /// Sends data to the host. Returns false once the stream is closed.
    @discardableResult
    public func write(_ data: Data) -> Bool {
        var offset = 0
        let chunk = Int(min(transport.peerMaxData, AdbTransport.maxData))
        while offset < data.count || data.isEmpty {
            cond.lock()
            while awaitingAck && !closedByRemote { cond.wait() }
            if closedByRemote || closedLocally {
                cond.unlock()
                return false
            }
            awaitingAck = true
            cond.unlock()
            let end = min(data.count, offset + chunk)
            transport.send(AdbTransport.WRTE, localId, remoteId, data.subdata(in: offset..<end))
            offset = end
            if data.isEmpty { break }
        }
        return true
    }

    @discardableResult
    public func write(_ text: String) -> Bool { write(Data(text.utf8)) }

    /// Up to `max` bytes the host sent; nil once it closed and nothing is left.
    public func read(max: Int = 65536) -> Data? {
        cond.lock()
        defer { cond.unlock() }
        while inbox.isEmpty && !closedByRemote { cond.wait() }
        if inbox.isEmpty { return nil }
        let n = min(max, inbox.count)
        let out = inbox.prefix(n)
        inbox.removeFirst(n)
        return Data(out)
    }

    /// Exactly n bytes, or nil if the stream closed first.
    public func read(exactly n: Int) -> Data? {
        var out = Data()
        while out.count < n {
            guard let d = read(max: n - out.count) else { return nil }
            out.append(d)
        }
        return out
    }

    /// Closes our side: waits for the last write's acknowledgement, then sends CLSE.
    public func close() {
        cond.lock()
        if closedLocally {
            cond.unlock()
            return
        }
        let deadline = Date().addingTimeInterval(2)
        while awaitingAck && !closedByRemote && cond.wait(until: deadline) {}
        closedLocally = true
        let remoteGone = closedByRemote
        cond.broadcast()
        cond.unlock()
        transport.forget(localId)
        if !remoteGone { transport.send(AdbTransport.CLSE, localId, remoteId, Data()) }
    }
}

func writeAll(_ fd: Int32, _ data: Data) -> Bool {
    data.withUnsafeBytes { raw -> Bool in
        guard var p = raw.baseAddress else { return true }
        var left = raw.count
        while left > 0 {
            let n = Darwin.write(fd, p, left)
            if n <= 0 {
                if n < 0 && errno == EINTR { continue }
                return false
            }
            p += n
            left -= n
        }
        return true
    }
}

func readExactly(_ fd: Int32, _ n: Int) -> Data? {
    var out = Data(count: n)
    var got = 0
    while got < n {
        let r = out.withUnsafeMutableBytes { Darwin.read(fd, $0.baseAddress! + got, n - got) }
        if r <= 0 {
            if r < 0 && errno == EINTR { continue }
            return nil
        }
        got += r
    }
    return out
}
