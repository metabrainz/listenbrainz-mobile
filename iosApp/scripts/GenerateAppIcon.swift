import CoreGraphics
import Foundation
import ImageIO
import UniformTypeIdentifiers

let args = CommandLine.arguments
guard args.count == 4 else {
    FileHandle.standardError.write("usage: GenerateAppIcon.swift <foreground.xml> <colors.xml> <output.png>\n".data(using: .utf8)!)
    exit(1)
}
let foregroundURL = URL(fileURLWithPath: args[1])
let colorsURL = URL(fileURLWithPath: args[2])
let outputURL = URL(fileURLWithPath: args[3])
let size = 1024
let ns = "android:"

let colors = try XMLDocument(contentsOf: colorsURL)
guard let background = try colors.nodes(forXPath: "//color[@name='ic_launcher_background']").first?.stringValue else {
    fatalError("ic_launcher_background not found in \(colorsURL.path)")
}

func attr(_ element: XMLElement, _ name: String, _ fallback: String? = nil) -> String? {
    element.attribute(forName: ns + name)?.stringValue ?? fallback
}

var clipCount = 0

func convert(_ element: XMLElement) -> String {
    switch element.name {
    case "group":
        let transform = "translate(\(attr(element, "translateX", "0")!) \(attr(element, "translateY", "0")!)) scale(\(attr(element, "scaleX", "1")!) \(attr(element, "scaleY", "1")!))"
        var defs = "", inner = "", clipId: String?
        for child in element.children?.compactMap({ $0 as? XMLElement }) ?? [] {
            if child.name == "clip-path" {
                clipCount += 1
                clipId = "c\(clipCount)"
                defs += "<clipPath id=\"\(clipId!)\"><path d=\"\(attr(child, "pathData")!)\"/></clipPath>"
            } else {
                inner += convert(child)
            }
        }
        let clip = clipId.map { " clip-path=\"url(#\($0))\"" } ?? ""
        return defs + "<g transform=\"\(transform)\"\(clip)>\(inner)</g>"
    case "path":
        var color = attr(element, "fillColor", "#000000")!
        var alpha = Double(attr(element, "fillAlpha", "1")!)!
        if color.count == 9 {
            alpha *= Double(Int(color.dropFirst().prefix(2), radix: 16)!) / 255
            color = "#" + color.suffix(6)
        }
        return "<path d=\"\(attr(element, "pathData")!)\" fill=\"\(color)\" fill-opacity=\"\(alpha)\"/>"
    default:
        return ""
    }
}

let vector = try XMLDocument(contentsOf: foregroundURL).rootElement()!
let viewport = Double(attr(vector, "viewportWidth")!)!
// Crop to the 72dp area an adaptive icon mask leaves visible, matching the Play Store icon.
let inset = viewport / 6
let body = (vector.children ?? []).compactMap { $0 as? XMLElement }.map(convert).joined()
let svg = """
<svg xmlns="http://www.w3.org/2000/svg" width="\(size)" height="\(size)" viewBox="\(inset) \(inset) \(viewport - 2 * inset) \(viewport - 2 * inset)">\
<rect width="\(viewport)" height="\(viewport)" fill="\(background)"/>\(body)</svg>
"""

let workDir = FileManager.default.temporaryDirectory.appendingPathComponent(UUID().uuidString)
try FileManager.default.createDirectory(at: workDir, withIntermediateDirectories: true)
defer { try? FileManager.default.removeItem(at: workDir) }
let svgURL = workDir.appendingPathComponent("icon.svg")
try svg.write(to: svgURL, atomically: true, encoding: .utf8)

// CoreGraphics has no SVG renderer, but Quick Look's WebKit-backed one handles it.
let quickLook = Process()
quickLook.executableURL = URL(fileURLWithPath: "/usr/bin/qlmanage")
quickLook.arguments = ["-t", "-s", "\(size)", "-o", workDir.path, svgURL.path]
quickLook.standardOutput = FileHandle.nullDevice
try quickLook.run()
quickLook.waitUntilExit()

guard let source = CGImageSourceCreateWithURL(workDir.appendingPathComponent("icon.svg.png") as CFURL, nil),
      let rendered = CGImageSourceCreateImageAtIndex(source, 0, nil) else {
    fatalError("Quick Look failed to render \(svgURL.path)")
}

// App Store rejects app icons with an alpha channel.
let context = CGContext(data: nil, width: size, height: size, bitsPerComponent: 8, bytesPerRow: 0,
                        space: CGColorSpace(name: CGColorSpace.sRGB)!, bitmapInfo: CGImageAlphaInfo.noneSkipLast.rawValue)!
context.draw(rendered, in: CGRect(x: 0, y: 0, width: size, height: size))

try FileManager.default.createDirectory(at: outputURL.deletingLastPathComponent(), withIntermediateDirectories: true)
let destination = CGImageDestinationCreateWithURL(outputURL as CFURL, UTType.png.identifier as CFString, 1, nil)!
CGImageDestinationAddImage(destination, context.makeImage()!, nil)
guard CGImageDestinationFinalize(destination) else { fatalError("Failed to write \(outputURL.path)") }
