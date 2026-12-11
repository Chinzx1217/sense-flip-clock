import SwiftUI
import UIKit

/// The pictures (the folder "htc" in the bundle), made no bigger than they are shown: a widget may only
/// hold small pictures, and has little memory.
enum Art {
    private static var cache = [String: UIImage]()

    static func image(_ name: String, side: CGFloat) -> UIImage? {
        let px = max(8, (side * 3).rounded())
        let key = "\(name)@\(Int(px))"
        if let i = cache[key] { return i }
        let b = Bundle.main
        guard let url = b.url(forResource: "htc_" + name, withExtension: "png", subdirectory: "htc")
                ?? b.url(forResource: "htc_" + name, withExtension: "png"),
              let src = UIImage(contentsOfFile: url.path) else { return nil }
        let k = min(1, px / max(src.size.width, src.size.height))
        var out = src
        if k < 1 {
            let size = CGSize(width: (src.size.width * k).rounded(), height: (src.size.height * k).rounded())
            let f = UIGraphicsImageRendererFormat()
            f.scale = 1
            out = UIGraphicsImageRenderer(size: size, format: f).image { _ in src.draw(in: CGRect(origin: .zero, size: size)) }
        }
        cache[key] = out
        return out
    }
}

/// The flip clock, laid out as in the original widget (452 x 306 of its units): the dark panel at (0, 34),
/// the two cards at (22, 5) and (233, 5), the weather's picture 143 wide at (149, 160), the date under the
/// minutes. Kept whole and in the middle of whatever room it gets.
struct ClockFace: View {
    let date: Date

    private func pic(_ name: String, _ x: CGFloat, _ y: CGFloat, _ w: CGFloat, _ h: CGFloat, _ k: CGFloat) -> some View {
        Group {
            if let ui = Art.image(name, side: max(w, h) * k) {
                Image(uiImage: ui).resizable().interpolation(.high)
            } else {
                Color.clear
            }
        }
        .frame(width: w * k, height: h * k)
        .offset(x: x * k, y: y * k)
    }

    /// a card (197 x 216) with its digits; one digit alone stands in the middle
    private func card(_ text: String, half: String?, lead: CGFloat, at x0: CGFloat, _ k: CGFloat) -> some View {
        let mid = (216 * 0.463).rounded()
        let digits = Array(text.prefix(2))
        let first: CGFloat = digits.count >= 2 ? lead : 61
        return ZStack(alignment: .topLeading) {
            pic("card", x0, 5, 197, 216, k)
            pic("tabup", x0 + 13, 5 + 17, 173, mid - 17, k)
            pic("tabdown", x0 + 13, 5 + mid, 173, 193 - mid, k)
            ForEach(0..<digits.count, id: \.self) { i in
                pic("d\(digits[i])", x0 + first + CGFloat(i) * 80, 5 + 38, 75, 129, k)
            }
            if let half = half {
                pic(half, x0 + 23, 5 + 149, 35.2, 17.6, k)
            }
            Color(white: 0.42).opacity(0.9).frame(width: 171 * k, height: max(0.5, 0.5 * k)).offset(x: (x0 + 13) * k, y: (5 + mid) * k - max(0.5, 0.5 * k))
            Color.white.opacity(0.75).frame(width: 171 * k, height: max(0.5, 0.5 * k)).offset(x: (x0 + 13) * k, y: (5 + mid) * k)
        }
    }

    private func label(_ s: String, _ x: CGFloat, _ w: CGFloat, _ a: Alignment, _ k: CGFloat) -> some View {
        Text(s)
            .font(.system(size: 16 * k))
            .foregroundColor(.white)
            .shadow(color: Color.black.opacity(0.7), radius: 2 * k, x: 0, y: k)
            .lineLimit(1)
            .minimumScaleFactor(0.5)
            .frame(width: w * k, height: 28 * k, alignment: a)
            .offset(x: x * k, y: 212 * k)
    }

    var body: some View {
        GeometryReader { g in
            let k = min(g.size.width / 452, g.size.height / 306)
            let cal = Calendar.current
            let h = cal.component(.hour, from: date), m = cal.component(.minute, from: date)
            let h24 = Store.h24
            let hours = h24 ? String(format: "%02d", h) : String(h % 12 == 0 ? 12 : h % 12)
            let w = Store.weather
            ZStack(alignment: .topLeading) {
                pic("panel", 0, 34, 452, 272, k)
                card(hours, half: h24 ? nil : (h < 12 ? "am" : "pm"), lead: hours.count > 1 ? 21 : 15, at: 22, k)
                card(String(format: "%02d", m), half: nil, lead: 24, at: 233, k)
                if let w = w, w.icon > 0 {
                    pic("w\(w.icon)", 149, 160, 143, 143, k)
                }
                label(Self.dateText(date), 296, 140, .trailing, k)
                if Store.showTemp {
                    label(Store.hasPlace ? (w.map { Store.tempText($0) + "  " } ?? "") + Store.city : T("打开 app 设城市", "Open the app to set a city"),
                          16, 136, .leading, k)
                }
            }
            .frame(width: 452 * k, height: 306 * k, alignment: .topLeading)
            .position(x: g.size.width / 2, y: g.size.height / 2)
        }
    }

    static func dateText(_ d: Date) -> String {
        let f = DateFormatter()
        f.locale = Locale.current
        f.dateFormat = T("yyyy/MM/dd EEEE", "EEE, d MMM yyyy")
        return f.string(from: d)
    }
}
