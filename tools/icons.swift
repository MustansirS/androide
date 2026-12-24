// Fits square pictures into Android's round icons: swift tools/icons.swift OUT_FOLDER PICTURE...
// Android shows the middle 72 of 108 units and cuts them into a circle; the rest only shows while an icon moves.
import AppKit

let size = 432, inner = 288, margin = (size - inner) / 2
for path in CommandLine.arguments.dropFirst(2) {
    let picture = NSImage(contentsOfFile: path)!.cgImage(forProposedRect: nil, context: nil, hints: nil)!
    let context = CGContext(data: nil, width: size, height: size, bitsPerComponent: 8, bytesPerRow: 0,
                            space: CGColorSpace(name: CGColorSpace.sRGB)!, bitmapInfo: CGImageAlphaInfo.noneSkipLast.rawValue)!
    context.interpolationQuality = .high
    // The edges continue as a mirror image, except at the bottom, where the lowest line is stretched.
    let lowest = picture.cropping(to: CGRect(x: 0, y: picture.height - 2, width: picture.width, height: 1))!
    for column in -1...1 {
        for row in 0...2 {
            context.saveGState()
            context.translateBy(x: CGFloat(margin + column * inner + (column == 0 ? 0 : inner)), y: CGFloat(margin + (row - 1) * inner + (row == 2 ? inner : 0)))
            context.scaleBy(x: column == 0 ? 1 : -1, y: row == 2 ? -1 : 1)
            context.draw(row == 0 ? lowest : picture, in: CGRect(x: 0, y: 0, width: inner, height: inner))
            context.restoreGState()
        }
    }
    let out = URL(fileURLWithPath: CommandLine.arguments[1]).appendingPathComponent((path as NSString).lastPathComponent)
    try! NSBitmapImageRep(cgImage: context.makeImage()!).representation(using: .png, properties: [:])!.write(to: out)
}
