import SwiftUI
import WidgetKit

@main
struct SenseClockApp: App {
    var body: some Scene {
        WindowGroup { ContentView() }
    }
}

/// The app: the clock, and the settings the widget uses (city, 12 / 24 hours, °C / °F).
struct ContentView: View {
    @State private var now = Date()
    @State private var query = ""
    @State private var found = [Place]()
    @State private var searching = false
    @State private var city = Store.city
    @State private var h24 = Store.h24
    @State private var fahrenheit = Store.fahrenheit
    @State private var showTemp = Store.showTemp
    private let tick = Timer.publish(every: 1, on: .main, in: .common).autoconnect()

    private func changed() {
        now = Date()
        WidgetCenter.shared.reloadAllTimelines()
    }

    var body: some View {
        VStack(spacing: 0) {
            ClockFace(date: now)
                .padding(12)
                .frame(maxWidth: .infinity)
                .frame(height: 260)
                .background(LinearGradient(gradient: Gradient(colors: [Color(red: 0.17, green: 0.23, blue: 0.33), Color(red: 0.05, green: 0.07, blue: 0.11)]),
                                           startPoint: .top, endPoint: .bottom))
            Form {
                Section(header: Text(T("天气", "Weather"))) {
                    HStack {
                        Text(T("城市", "City"))
                        Spacer()
                        Text(city.isEmpty ? T("还没设置", "Not set") : city).foregroundColor(.secondary)
                    }
                    HStack {
                        TextField(T("城市名字，例如 Melaka", "City name, e.g. Melaka"), text: $query)
                            .disableAutocorrection(true)
                        Button(T("搜索", "Search")) {
                            let q = query.trimmingCharacters(in: .whitespaces)
                            guard !q.isEmpty else { return }
                            searching = true
                            WeatherService.search(q) { list in
                                found = list
                                searching = false
                            }
                        }
                    }
                    if searching { Text(T("搜索中…", "Searching…")).foregroundColor(.secondary) }
                    ForEach(found) { p in
                        Button(action: {
                            Store.setPlace(p)
                            city = p.name
                            found = []
                            query = ""
                            WeatherService.refresh(force: true) { _ in DispatchQueue.main.async { changed() } }
                        }) {
                            VStack(alignment: .leading) {
                                Text(p.name)
                                Text(p.more).font(.footnote).foregroundColor(.secondary)
                            }
                        }
                    }
                    Toggle(T("华氏度 °F", "Fahrenheit °F"), isOn: $fahrenheit)
                        .onChange(of: fahrenheit) { v in Store.fahrenheit = v; changed() }
                    Toggle(T("时钟上显示城市和温度", "City and temperature on the clock"), isOn: $showTemp)
                        .onChange(of: showTemp) { v in Store.showTemp = v; changed() }
                }
                Section(header: Text(T("时钟", "Clock"))) {
                    Toggle(T("24 小时制", "24-hour clock"), isOn: $h24)
                        .onChange(of: h24) { v in Store.h24 = v; changed() }
                }
                Section(header: Text(T("关于", "About")),
                        footer: Text(T("添加小组件：长按主屏幕 → 左上角 ＋ → Sense Flip Clock。\n\n这是爱好者做的非官方重制，和 HTC 没有任何关系。代码以 MIT 许可开源；图片来自 HTC Sense，版权归 HTC 所有。天气数据来自 Open-Meteo。",
                                       "To add the widget: long-press the home screen → ＋ → Sense Flip Clock.\n\nAn unofficial fan remake, not affiliated with HTC. The code is open source (MIT); the artwork comes from HTC Sense and belongs to HTC. Weather data by Open-Meteo."))) {
                    Link(T("支持作者：订阅我的 YouTube ❤", "Support me: subscribe on YouTube ❤"), destination: URL(string: "https://www.youtube.com/@xiaohei1217")!)
                    Link(T("源代码（GitHub）", "Source code (GitHub)"), destination: URL(string: "https://github.com/Chinzx1217/sense-flip-clock")!)
                }
            }
        }
        .onReceive(tick) { d in
            if Calendar.current.component(.minute, from: d) != Calendar.current.component(.minute, from: now) { now = d }
        }
        .onAppear {
            WeatherService.refresh { got in if got { DispatchQueue.main.async { changed() } } }
        }
    }
}
