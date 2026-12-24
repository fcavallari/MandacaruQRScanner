// Builds qr-codes.html, the manual test sheet, from cases.json and template.html in this folder.
// Each QR image is drawn by macOS's own generator and read back with macOS's own detector, so a
// case whose image does not carry its exact text fails the run. Needs a Mac with Xcode's tools.
//
//   swift docs/manual-tests/generate.swift
import AppKit
import CoreImage
import Foundation

struct Case: Codable {
    let id: String
    let group: String
    /// The app version in which the expected behaviour arrived, shown as a tag on the sheet.
    let since: String?
    let title: String
    let payload: String
    let expect: [String]
}

let folder = URL(fileURLWithPath: #filePath).deletingLastPathComponent()
let cases = try JSONDecoder().decode([Case].self, from: Data(contentsOf: folder.appendingPathComponent("cases.json")))
let template = try String(contentsOf: folder.appendingPathComponent("template.html"), encoding: .utf8)
let marker = "/*__CASES__*/[]"
guard template.contains(marker) else { fatalError("template.html has no \(marker) marker") }

let context = CIContext()
let detector = CIDetector(ofType: CIDetectorTypeQRCode, context: context,
                          options: [CIDetectorAccuracy: CIDetectorAccuracyHigh])!
let scale = 8
let quietZone = 4 * scale
var unreadable: [String] = []
var rows: [[String: Any]] = []

for testCase in cases {
    let filter = CIFilter(name: "CIQRCodeGenerator")!
    filter.setValue(Data(testCase.payload.utf8), forKey: "inputMessage")
    filter.setValue("M", forKey: "inputCorrectionLevel")
    let modules = context.createCGImage(filter.outputImage!, from: filter.outputImage!.extent)!
    let side = modules.width * scale + 2 * quietZone

    // One module becomes a square of `scale` pixels on a white canvas with a four-module quiet zone.
    let canvas = CGContext(data: nil, width: side, height: side, bitsPerComponent: 8, bytesPerRow: 0,
                           space: CGColorSpaceCreateDeviceRGB(),
                           bitmapInfo: CGImageAlphaInfo.noneSkipLast.rawValue)!
    canvas.setFillColor(CGColor(red: 1, green: 1, blue: 1, alpha: 1))
    canvas.fill(CGRect(x: 0, y: 0, width: side, height: side))
    canvas.interpolationQuality = .none
    canvas.draw(modules, in: CGRect(x: quietZone, y: quietZone,
                                    width: modules.width * scale, height: modules.height * scale))
    let image = canvas.makeImage()!
    let png = NSBitmapImageRep(cgImage: image).representation(using: .png, properties: [:])!

    let read = (detector.features(in: CIImage(cgImage: image)).first as? CIQRCodeFeature)?.messageString
    if read != testCase.payload { unreadable.append(testCase.id) }

    var row: [String: Any] = [
        "id": testCase.id, "group": testCase.group, "title": testCase.title,
        "payload": testCase.payload, "expect": testCase.expect, "png": png.base64EncodedString(),
    ]
    if let since = testCase.since { row["since"] = since }
    rows.append(row)
}

guard unreadable.isEmpty else { fatalError("QR images that did not read back as written: \(unreadable)") }

// JSONSerialization writes "/" as "\/", so a payload cannot close the script element early.
// Sorted keys keep the file the same from one run to the next.
let json = String(data: try JSONSerialization.data(withJSONObject: rows, options: [.sortedKeys]), encoding: .utf8)!
let html = template.replacingOccurrences(of: marker, with: json)
try html.write(to: folder.appendingPathComponent("qr-codes.html"), atomically: true, encoding: .utf8)
print("qr-codes.html: \(cases.count) cases, every image read back as written")
