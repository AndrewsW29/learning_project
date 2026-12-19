import Foundation

/// Stored values stay metric; this only changes what a person sees and types.
enum UnitSystem: String, CaseIterable, Identifiable {
    case metric
    case imperial

    var id: String { rawValue }

    var title: String { self == .metric ? "Metric (kg, cm)" : "Imperial (lb, in)" }

    private static let kgPerLb = 0.45359237
    private static let cmPerInch = 2.54
    private static let inchesPerFoot = 12

    private static func round1(_ value: Double) -> Double { (value * 10).rounded() / 10 }

    static func kgToLb(_ kg: Double) -> Double { round1(kg / kgPerLb) }
    static func lbToKg(_ lb: Double) -> Double { round1(lb * kgPerLb) }
    static func cmToInches(_ cm: Double) -> Double { round1(cm / cmPerInch) }
    static func inchesToCm(_ inches: Double) -> Double { round1(inches * cmPerInch) }

    /// 178.0 shows as 178 and 84.7 stays 84.7, like the web app.
    private static func number(_ value: Double) -> String {
        value == value.rounded() ? String(Int(value)) : String(value)
    }

    func formatWeight(kg: Double) -> String {
        self == .imperial ? "\(Self.number(Self.kgToLb(kg))) lb" : "\(Self.number(kg)) kg"
    }

    func formatHeight(cm: Double) -> String {
        guard self == .imperial else { return "\(Self.number(cm)) cm" }
        let total = Int((cm / Self.cmPerInch).rounded())
        return "\(total / Self.inchesPerFoot) ft \(total % Self.inchesPerFoot) in"
    }
}
