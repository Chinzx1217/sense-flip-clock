import Foundation

/// 中文 / English by the system's language
func T(_ zh: String, _ en: String) -> String {
    (Locale.preferredLanguages.first ?? "en").hasPrefix("zh") ? zh : en
}

struct Weather: Codable {
    var temp: Double      // °C
    var code: Int         // WMO weather code
    var icon: Int         // the picture's number (htc_w<icon>.png)
    var at: Date
}

struct Place: Identifiable {
    let id = UUID()
    let name: String
    let more: String
    let lat: Double
    let lon: Double
}

/// The settings and the kept weather, shared by the app and its widget (an app group).
/// If you build this under your own Apple ID, change the group here and in project.yml to your own.
enum Store {
    static let group = "group.io.github.chinzx1217.senseclock"
    static var d: UserDefaults { UserDefaults(suiteName: group) ?? .standard }

    static var city: String {
        get { d.string(forKey: "city") ?? "" }
        set { d.set(newValue, forKey: "city") }
    }
    static var hasPlace: Bool { d.object(forKey: "lat") != nil }
    static var lat: Double { d.double(forKey: "lat") }
    static var lon: Double { d.double(forKey: "lon") }
    static func setPlace(_ p: Place) {
        d.set(p.name, forKey: "city")
        d.set(p.lat, forKey: "lat")
        d.set(p.lon, forKey: "lon")
        d.removeObject(forKey: "weather")
    }
    static var h24: Bool {
        get { d.bool(forKey: "h24") }
        set { d.set(newValue, forKey: "h24") }
    }
    static var fahrenheit: Bool {
        get { d.bool(forKey: "f") }
        set { d.set(newValue, forKey: "f") }
    }
    static var showTemp: Bool {
        get { d.object(forKey: "showTemp") == nil ? true : d.bool(forKey: "showTemp") }
        set { d.set(newValue, forKey: "showTemp") }
    }
    static var weather: Weather? {
        get { d.data(forKey: "weather").flatMap { try? JSONDecoder().decode(Weather.self, from: $0) } }
        set { d.set(newValue.flatMap { try? JSONEncoder().encode($0) }, forKey: "weather") }
    }
    static func tempText(_ w: Weather) -> String {
        fahrenheit ? "\(Int((w.temp * 9 / 5 + 32).rounded()))°F" : "\(Int(w.temp.rounded()))°C"
    }
}

/// The weather: Open-Meteo, no key, no account. Only the chosen city's coordinates are sent.
enum WeatherService {
    /// the picture for a weather (the same table as the Android app)
    static func icon(code: Int, day: Bool, temp: Double, wind: Double) -> Int {
        let wet = (51...67).contains(code) || (80...82).contains(code)
        let snowy = (71...77).contains(code) || code == 85 || code == 86
        if code < 95 && !snowy && !wet {
            if temp <= 3 { return 31 }
            if wind >= 35 { return 32 }
        }
        switch code {
        case 0: return day ? (temp >= 35 ? 30 : 1) : 33
        case 1: return day ? 2 : 34
        case 2: return day ? 4 : 36
        case 3: return day ? 7 : 38
        case 45, 48: return 11
        case 51, 53, 55: return day ? 12 : 40
        case 56, 57, 66, 67: return 26
        case 61, 63, 65: return 18
        case 71, 73, 75: return 22
        case 77: return 19
        case 80, 81: return day ? 14 : 39
        case 82: return day ? 13 : 40
        case 85, 86: return day ? 23 : 44
        case 95: return day ? 17 : 41
        case 96, 99: return day ? 15 : 42
        default: return day ? 6 : 38
        }
    }

    /// asks for the weather when the kept one is older than half an hour; `done` on any thread
    static func refresh(force: Bool = false, done: @escaping (Bool) -> Void) {
        guard Store.hasPlace else { done(false); return }
        if !force, let w = Store.weather, Date().timeIntervalSince(w.at) < 30 * 60 { done(false); return }
        let s = String(format: "https://api.open-meteo.com/v1/forecast?latitude=%.3f&longitude=%.3f&current=temperature_2m,weather_code,is_day,wind_speed_10m&timezone=auto",
                       Store.lat, Store.lon)
        guard let url = URL(string: s) else { done(false); return }
        var req = URLRequest(url: url, timeoutInterval: 8)
        req.setValue("SenseFlipClock/1.0", forHTTPHeaderField: "User-Agent")
        URLSession.shared.dataTask(with: req) { data, _, _ in
            guard let data = data,
                  let root = try? JSONSerialization.jsonObject(with: data) as? [String: Any],
                  let cur = root["current"] as? [String: Any] else { done(false); return }
            let code = (cur["weather_code"] as? NSNumber)?.intValue ?? 0
            let day = ((cur["is_day"] as? NSNumber)?.intValue ?? 1) == 1
            let temp = (cur["temperature_2m"] as? NSNumber)?.doubleValue ?? 20
            let wind = (cur["wind_speed_10m"] as? NSNumber)?.doubleValue ?? 0
            Store.weather = Weather(temp: temp, code: code, icon: icon(code: code, day: day, temp: temp, wind: wind), at: Date())
            done(true)
        }.resume()
    }

    static func search(_ q: String, done: @escaping ([Place]) -> Void) {
        var c = URLComponents(string: "https://geocoding-api.open-meteo.com/v1/search")!
        c.queryItems = [URLQueryItem(name: "name", value: q), URLQueryItem(name: "count", value: "10"),
                        URLQueryItem(name: "language", value: T("zh", "en"))]
        guard let url = c.url else { done([]); return }
        URLSession.shared.dataTask(with: url) { data, _, _ in
            var out = [Place]()
            if let data = data, let root = try? JSONSerialization.jsonObject(with: data) as? [String: Any],
               let list = root["results"] as? [[String: Any]] {
                for r in list {
                    guard let name = r["name"] as? String, let lat = (r["latitude"] as? NSNumber)?.doubleValue,
                          let lon = (r["longitude"] as? NSNumber)?.doubleValue else { continue }
                    let more = [r["admin1"] as? String, r["country"] as? String].compactMap { $0 }.joined(separator: ", ")
                    out.append(Place(name: name, more: more, lat: lat, lon: lon))
                }
            }
            DispatchQueue.main.async { done(out) }
        }.resume()
    }
}
