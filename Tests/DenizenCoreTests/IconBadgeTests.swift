@testable import DenizenCore
import CoreGraphics
import Foundation
import ImageIO
import Testing
import UniformTypeIdentifiers

struct IconBadgeTests {
    /// A 512 px PNG: a solid red square inset by `pad` on transparent ground.
    func icon(pad: Int) throws -> URL {
        let ctx = CGContext(data: nil, width: 512, height: 512, bitsPerComponent: 8, bytesPerRow: 0,
                            space: CGColorSpace(name: CGColorSpace.sRGB)!,
                            bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue)!
        ctx.setFillColor(CGColor(red: 1, green: 0, blue: 0, alpha: 1))
        ctx.fill(CGRect(x: pad, y: pad, width: 512 - 2 * pad, height: 512 - 2 * pad))
        let url = FileManager.default.temporaryDirectory.appendingPathComponent("badge-test-\(UUID().uuidString).png")
        let dest = CGImageDestinationCreateWithURL(url as CFURL, UTType.png.identifier as CFString, 1, nil)!
        CGImageDestinationAddImage(dest, ctx.makeImage()!, nil)
        #expect(CGImageDestinationFinalize(dest))
        return url
    }

    /// RGBA at (x, y), y counted from the top.
    func pixel(_ url: URL, _ x: Int, _ y: Int) -> [UInt8] {
        let img = CGImageSourceCreateImageAtIndex(CGImageSourceCreateWithURL(url as CFURL, nil)!, 0, nil)!
        let ctx = CGContext(data: nil, width: img.width, height: img.height, bitsPerComponent: 8, bytesPerRow: 0,
                            space: CGColorSpace(name: CGColorSpace.sRGB)!,
                            bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue)!
        ctx.draw(img, in: CGRect(x: 0, y: 0, width: img.width, height: img.height))
        let p = ctx.data!.assumingMemoryBound(to: UInt8.self) + y * ctx.bytesPerRow + x * 4
        return [p[0], p[1], p[2], p[3]]
    }

    @Test func badgeSitsOnThePaddedIconsCorner() throws {
        let url = try icon(pad: 50)  // body 50...462
        defer { try? FileManager.default.removeItem(at: url) }
        let before = [pixel(url, 100, 100), pixel(url, 256, 256), pixel(url, 200, 200)]
        #expect(IconBadge.apply(toPNG: url))
        // Badge side = 412 * 0.38 ≈ 157, hanging ~16 px past the body: spans ~321...478.
        // Its dark tile is just inside its own ring, near the body's corner.
        let tile = pixel(url, 440, 440)
        #expect(tile[0] < 60 && tile[3] == 255, "badge tile at the corner, got \(tile)")
        // The icon's top-left and centre stay untouched.
        #expect(pixel(url, 100, 100) == before[0])
        #expect(pixel(url, 256, 256) == before[1])
        // Nothing drawn far outside the body (beyond the overhang).
        #expect(pixel(url, 500, 500)[3] < 60)
    }

    @Test func fullBleedIconKeepsTheBadgeOnCanvas() throws {
        let url = try icon(pad: 0)
        defer { try? FileManager.default.removeItem(at: url) }
        let before = [pixel(url, 100, 100), pixel(url, 256, 256), pixel(url, 200, 200)]
        #expect(IconBadge.apply(toPNG: url))
        let tile = pixel(url, 450, 450)
        #expect(tile[0] < 60, "badge tile in the corner, got \(tile)")
        #expect(pixel(url, 200, 200) == before[2])
    }

    @Test func badgeArtDecodes() {
        let data = Data(base64Encoded: IconBadge.badgePNG)
        #expect(data != nil)
        let img = data.flatMap { CGImageSourceCreateWithData($0 as CFData, nil) }.flatMap { CGImageSourceCreateImageAtIndex($0, 0, nil) }
        #expect(img?.width == 192)
    }
}
