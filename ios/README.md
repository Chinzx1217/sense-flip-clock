# iPhone / iPad home screen widget (source only)

**This part has never been compiled or run.** It was written on a Windows PC, where iOS widgets cannot
be built (they need Swift and Xcode). Expect to fix a few compiler errors the first time. Pull requests
are welcome.

What it is: a small app (settings: city, 12 / 24 hours, °C / °F) with a home screen widget that shows
the flip clock with the weather. iOS 14 or newer, iPhone and iPad.

What iOS does not allow, so it is not here:

- no flip movement (a widget is a set of still pictures, one per minute),
- no full-screen weather animation (nothing may be drawn over the iOS home screen).

## Build (on a Mac)

1. Install Xcode and [XcodeGen](https://github.com/yonaskolb/XcodeGen): `brew install xcodegen`
2. `cd ios && xcodegen && open SenseFlipClock.xcodeproj`
3. In Xcode choose your team for **both** targets. With your own Apple ID, change the bundle
   identifiers and the app group (`group.io.github.chinzx1217.senseclock`, in `project.yml` and in
   `Shared/Store.swift`) to names of your own, then run `xcodegen` again.
4. Run it on your device, open the app once and set the city, then add the widget from the home screen.

A free Apple ID signs an app for 7 days; a paid developer account for a year.

---

# iPhone / iPad 主屏幕小组件（只有源代码）

**这一部分从来没有编译过，也没有运行过。** 它是在 Windows 电脑上写的，iOS 小组件在那上面编不了（要 Swift 和
Xcode）。第一次编译大概要修几个报错。欢迎提 PR。

内容：一个小 app（设置城市、12 / 24 小时、°C / °F）带一个主屏幕小组件，显示翻页时钟和天气。iOS 14 以上，
iPhone 和 iPad 都可以。

iOS 不允许、所以这里没有的：

- 没有翻页动作（小组件是一组静止的图，一分钟一张），
- 没有全屏天气动画（iOS 主屏幕上面不能画任何东西）。

## 编译（要 Mac）

1. 装 Xcode 和 [XcodeGen](https://github.com/yonaskolb/XcodeGen)：`brew install xcodegen`
2. `cd ios && xcodegen && open SenseFlipClock.xcodeproj`
3. 在 Xcode 里给**两个** target 都选你的 team。用自己的 Apple ID 的话，把 bundle id 和 app group
   （`group.io.github.chinzx1217.senseclock`，在 `project.yml` 和 `Shared/Store.swift` 里）改成你自己的名字，
   再跑一次 `xcodegen`。
4. 装到手机上，先打开 app 设城市，再到主屏幕添加小组件。

免费 Apple ID 签的 app 有效 7 天；付费开发者账号一年。
