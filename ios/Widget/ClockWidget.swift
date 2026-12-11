import SwiftUI
import WidgetKit

/// The home screen widget (iOS 14+). iOS shows a widget from pictures prepared ahead: one per minute for
/// the next hour, then it asks again (and the weather is fetched then, at most every half hour).
/// iOS gives a widget no animation of its own and nothing may be drawn over the home screen, so there
/// is no flip and no full-screen weather here: those are in the Android app.
struct ClockEntry: TimelineEntry {
    let date: Date
}

struct ClockProvider: TimelineProvider {
    func placeholder(in context: Context) -> ClockEntry { ClockEntry(date: Date()) }

    func getSnapshot(in context: Context, completion: @escaping (ClockEntry) -> Void) {
        completion(ClockEntry(date: Date()))
    }

    func getTimeline(in context: Context, completion: @escaping (Timeline<ClockEntry>) -> Void) {
        WeatherService.refresh { _ in
            let now = Date()
            let start = Date(timeIntervalSinceReferenceDate: (now.timeIntervalSinceReferenceDate / 60).rounded(.down) * 60)
            let entries = (0..<60).map { ClockEntry(date: start.addingTimeInterval(Double($0) * 60)) }
            completion(Timeline(entries: entries, policy: .after(start.addingTimeInterval(3600))))
        }
    }
}

extension View {
    /// iOS 17 wants every widget to say what its background is
    @ViewBuilder func clearWidgetBackground() -> some View {
        if #available(iOSApplicationExtension 17.0, *) {
            self.containerBackground(for: .widget) { Color.clear }
        } else {
            self
        }
    }
}

extension WidgetConfiguration {
    /// iOS 17 adds margins round a widget: the clock uses all of its room
    func noMargins() -> some WidgetConfiguration {
        if #available(iOSApplicationExtension 17.0, *) {
            return self.contentMarginsDisabled()
        } else {
            return self
        }
    }
}

struct ClockWidgetView: View {
    let entry: ClockEntry
    var body: some View {
        ClockFace(date: entry.date)
            .padding(6)
            .clearWidgetBackground()
    }
}

@main
struct SenseClockWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: "SenseFlipClock", provider: ClockProvider()) { entry in
            ClockWidgetView(entry: entry)
        }
        .configurationDisplayName(T("Sense 翻页时钟", "Sense Flip Clock"))
        .description(T("经典翻页时钟和天气。", "The classic flip clock with the weather."))
        .supportedFamilies([.systemMedium, .systemLarge])
        .noMargins()
    }
}
