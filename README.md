# Sense Flip Clock

The classic HTC Sense flip clock as an Android home screen widget, with the full-screen weather
animations: rain with drops on the glass and a wiper that clears them, lightning under storm clouds,
snow and frost, sunlight, a starry night, drifting clouds, wind with leaves.

![the clock](docs/clock.png)

**If you like it, please support me by subscribing on YouTube: https://www.youtube.com/@xiaohei1217 ❤**

> Unofficial fan remake, not affiliated with HTC. The code is MIT; the artwork belongs to HTC and is not
> covered by the licence. See [NOTICE.md](NOTICE.md).

## Download

Get the APK from [Releases](../../releases). Android 6.0 or newer.

## How to use

1. Install the APK and open the app once. Set your **city**.
2. Long-press the home screen → **Widgets** → **Sense Flip Clock**.
3. For the full-screen animation over the home screen, allow **display over other apps** (the app has a
   row that opens that setting). The animation never takes a touch: the home screen works as usual
   while it plays.
4. Tap the **weather picture** on the widget to play the animation. It can also play by itself every
   5 / 10 / 30 / 60 minutes (off by default).
5. In the app you can preview all ten animations.

## Good to know

- A home screen widget is a picture the launcher shows; it cannot animate by itself. The minute flip
  on the widget is done by handing the launcher a few in-between pictures quickly, so it is a short
  flip, not as smooth as in the app (where the cards really flip).
- The widget has no seconds.
- The clock is kept going by one alarm per minute that does not wake the device. Some phones' battery
  savers stop that: if the time stops, exclude the app from battery optimisation.
- Version 1.0 was built without a device at hand. If something looks wrong on yours, please open an
  issue with a screenshot.

## Build

No Gradle. You need the Android SDK (build-tools 35.0.0, platform android-35), a JDK and Python 3:

```
set ANDROID_HOME=C:\path\to\Android\Sdk
python build_apk.py
```

The APK is written to `build/SenseFlipClock.apk` (a signing key is made on the first build).

## Where things are

| File | What it does |
| --- | --- |
| `Face.java` | draws the clock (the widget and the app use the same drawing), the flip |
| `ClockWidget.java` | the widget, the minute alarm, the weather update |
| `Show.java` | the ten weather animations |
| `Overlay.java` | plays an animation in a window over the home screen |
| `W.java` | the weather (Open-Meteo) and the settings |
| `MainActivity.java` | the app's screen: clock, settings, previews |

---

# Sense 翻页时钟（中文）

经典的 HTC Sense 翻页时钟，做成 Android 桌面小部件，保留全屏天气动画：下雨时玻璃上有水滴、雨刷会把它扫掉，
雷暴有乌云和闪电，还有下雪结霜、阳光、星空、飘云、刮风落叶。

**喜欢的话请支持一下我的 YouTube：https://www.youtube.com/@xiaohei1217 ❤**

> 爱好者做的非官方重制，和 HTC 无关。代码是 MIT 许可；图片素材版权归 HTC，不在许可之内。见 [NOTICE.md](NOTICE.md)。

## 下载

到 [Releases](../../releases) 下载 APK。需要 Android 6.0 或更新。

## 用法

1. 安装后先打开一次 app，设置**城市**。
2. 长按桌面 → **小部件** → **Sense 翻页时钟**。
3. 要在桌面上方播全屏动画，需要允许**显示在其他应用上层**（app 里有一行可以直接打开这个设置）。
   动画不挡触摸，播的时候桌面照常用。
4. 点小部件中间的**天气图标**播一次动画。也可以设成每 5 / 10 / 30 / 60 分钟自己播（默认关）。
5. 在 app 里可以预览全部十种动画。

## 要知道的

- 桌面小部件只是一张图，自己不能动。小部件上换分钟的翻页，是快速换几张中间画面做出来的，比较短，
  没有 app 里（卡片真的翻）那么顺。
- 小部件没有秒数。
- 时钟靠每分钟一次、不唤醒手机的闹钟来走。有些手机的省电功能会把它停掉：时间不走的话，把这个 app
  排除出电池优化。
- 1.0 版是在没有真机的情况下做出来的。你的机器上有哪里不对，请开 issue 并附截图。
