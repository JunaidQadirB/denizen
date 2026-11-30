import Foundation

/// The client side of the adb server's host protocol (what the `adb` command speaks to the
/// server on localhost:5037): a 4-hex-digit length, the request, then OKAY or FAIL and,
/// for most requests, a length-prefixed reply. Talking to the socket directly means we
/// never start an adb server that isn't already running.
enum AdbHost {
    static var port: UInt16 {
        UInt16(ProcessInfo.processInfo.environment["ANDROID_ADB_SERVER_PORT"] ?? "") ?? 5037
    }

    /// The reply payload, or nil if no server is running or it answered FAIL.
    static func request(_ req: String) -> String? {
        let fd = socket(AF_INET, SOCK_STREAM, 0)
        guard fd >= 0 else { return nil }
        defer { close(fd) }
        var tv = timeval(tv_sec: 2, tv_usec: 0)
        setsockopt(fd, SOL_SOCKET, SO_RCVTIMEO, &tv, socklen_t(MemoryLayout<timeval>.size))
        var addr = sockaddr_in()
        addr.sin_family = sa_family_t(AF_INET)
        addr.sin_port = port.bigEndian
        addr.sin_addr.s_addr = inet_addr("127.0.0.1")
        let ok = withUnsafePointer(to: &addr) {
            $0.withMemoryRebound(to: sockaddr.self, capacity: 1) {
                connect(fd, $0, socklen_t(MemoryLayout<sockaddr_in>.size)) == 0
            }
        }
        guard ok else { return nil }
        let msg = Array((String(format: "%04x", req.utf8.count) + req).utf8)
        guard write(fd, msg, msg.count) == msg.count else { return nil }
        var data = [UInt8]()
        var buf = [UInt8](repeating: 0, count: 4096)
        while true {
            let n = read(fd, &buf, buf.count)
            if n <= 0 { break }
            data += buf[0..<n]
        }
        guard data.count >= 4, String(decoding: data[0..<4], as: UTF8.self) == "OKAY" else { return nil }
        guard data.count >= 8, let len = Int(String(decoding: data[4..<8], as: UTF8.self), radix: 16),
              data.count >= 8 + len else { return "" }
        return String(decoding: data[8..<(8 + len)], as: UTF8.self)
    }
}
