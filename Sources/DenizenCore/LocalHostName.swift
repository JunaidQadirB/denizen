import Foundation
import dnssd

/// A local-only mDNS host name (e.g. `Denizen.local`) that resolves to 127.0.0.1 for as long
/// as this process runs. adb names a TCP device by the host it was connected with, so
/// `adb connect Denizen.local:5595` lists the device as `Denizen.local:5595` instead of
/// `127.0.0.1:5595`. No root needed, nothing written to /etc/hosts, gone when we exit.
public final class LocalHostName: @unchecked Sendable {
    public let name: String
    private var conn: DNSServiceRef?
    private var record: DNSRecordRef?
    private var record6: DNSRecordRef?

    /// Registers `name` (a full name ending in `.local`) and waits briefly for mDNSResponder
    /// to accept it. Returns nil if the name couldn't be registered (taken, or no mDNSResponder).
    public init?(_ name: String) {
        self.name = name
        guard DNSServiceCreateConnection(&conn) == DNSServiceErrorType(kDNSServiceErr_NoError), let conn else { return nil }
        var addr: [UInt8] = [127, 0, 0, 1]
        let accepted = DispatchSemaphore(value: 0)
        let box = Unmanaged.passRetained(ResultBox(accepted)).toOpaque()
        let err = DNSServiceRegisterRecord(
            conn, &record, DNSServiceFlags(kDNSServiceFlagsUnique), UInt32(kDNSServiceInterfaceIndexLocalOnly),
            name, UInt16(kDNSServiceType_A), UInt16(kDNSServiceClass_IN), 4, &addr, 0,
            { _, _, _, error, ctx in
                let box = Unmanaged<ResultBox>.fromOpaque(ctx!).takeUnretainedValue()
                box.error = error
                box.done.signal()
            }, box)
        guard err == DNSServiceErrorType(kDNSServiceErr_NoError) else {
            Unmanaged<ResultBox>.fromOpaque(box).release()
            DNSServiceRefDeallocate(conn)
            self.conn = nil
            return nil
        }
        DNSServiceSetDispatchQueue(conn, DispatchQueue(label: "denizen.mdns"))
        let result = Unmanaged<ResultBox>.fromOpaque(box).takeUnretainedValue()
        guard accepted.wait(timeout: .now() + 2) == .success, result.error == DNSServiceErrorType(kDNSServiceErr_NoError) else {
            DNSServiceRefDeallocate(conn)
            self.conn = nil
            return nil
        }
        // Also answer the IPv6 lookup (with ::ffff:127.0.0.1, which reaches our IPv4
        // listener); unanswered, getaddrinfo waits about 5 s for it on every connect.
        var mapped: [UInt8] = [0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0xff, 0xff, 127, 0, 0, 1]
        _ = DNSServiceRegisterRecord(
            conn, &record6, DNSServiceFlags(kDNSServiceFlagsUnique), UInt32(kDNSServiceInterfaceIndexLocalOnly),
            name, UInt16(kDNSServiceType_AAAA), UInt16(kDNSServiceClass_IN), 16, &mapped, 0,
            { _, _, _, _, _ in }, nil)
    }

    deinit { if let conn { DNSServiceRefDeallocate(conn) } }

    private final class ResultBox: @unchecked Sendable {
        let done: DispatchSemaphore
        var error: DNSServiceErrorType = DNSServiceErrorType(kDNSServiceErr_NoError)
        init(_ done: DispatchSemaphore) { self.done = done }
    }
}
