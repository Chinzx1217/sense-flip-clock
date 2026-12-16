<div align="center">

<img src="docs/banner.jpg" width="760" alt="The flip clock above eight of its weather pictures">

# Sense Flip Clock

**The classic HTC Sense flip clock as an Android home screen widget, with full-screen weather animations**

[![Release](https://img.shields.io/github/v/release/Chinzx1217/sense-flip-clock?color=blue)](../../releases/latest)
![Android 2.2+](https://img.shields.io/badge/Android-2.2%2B-3DDC84?logo=android&logoColor=white)
![Pure Java](https://img.shields.io/badge/code-pure_Java-orange)
[![License: MIT](https://img.shields.io/badge/code_license-MIT-green)](LICENSE)

[**Download**](../../releases/latest) · [How to use](#how-to-use) · [Build](#build) · [**中文**](#sense-翻页时钟中文) · [YouTube ❤](https://www.youtube.com/@xiaohei1217)

</div>

Rain with drops on the glass and a wiper that clears them, lightning under storm clouds, snow and frost,
sunlight, a starry night, drifting clouds, wind with leaves.

**If you like it, please support me by subscribing on YouTube: https://www.youtube.com/@xiaohei1217 ❤**

> Unofficial fan remake, not affiliated with HTC. The code is MIT; the artwork belongs to HTC and is not
> covered by the licence. See [NOTICE.md](NOTICE.md).

## Download

Get the APK from [Releases](../../releases). One APK for every device: Android 2.2 (yes, an HTC HD2) up
to the newest Android, 32-bit and 64-bit (the app is pure Java, there is no native code in it).

## How to use

1. Install the APK and open the app once. Set your **city**.
   The weather comes from a free source without a key or an account: **Open-Meteo**, **MET Norway** or
   **wttr.in**. "Weather source" in the app chooses one, or *automatic* (the first that answers). Under
   "Update the weather now" the app shows when the weather was last updated and from which source, and
   why the last try failed if it did.
2. Long-press the home screen → **Widgets** → **Sense Flip Clock**.
3. For the full-screen animation over the home screen, allow **display over other apps** (the app has a
   row that opens that setting). The animation never takes a touch: the home screen works as usual
   while it plays.
4. Tap the **weather picture** on the widget to play the animation. It can also play by itself every
   5 / 10 / 30 / 60 minutes (off by default).
   Two more switches: **play once when the weather is updated**, and **play once when you come back
   to the home screen from an app** (as on the original HTC). For the second one the app has to know
   which app is in front: with "usage access" (given once by hand) a small service looks that up about
   once a second while the screen is on, and does nothing while it is off.
   **SenseFlipClock-HomeReturn.apk** is the same app plus an optional accessibility service that is
   told this at once, without polling. On some phones Play Protect refuses to install a sideloaded app
   that has an accessibility service ("App not installed"), so the normal **SenseFlipClock.apk** comes
   without it. Both have the same signature.
   The animation is for the home screen: it fades away when another app is opened. To know that,
   Android 5+ wants **usage access** once (a row in the app opens it); without it, the first touch on
   the screen while it plays fades it out instead.
5. In the app you can preview all ten animations.

## Good to know

- A home screen widget is a picture the launcher shows; it cannot animate by itself. The minute flip
  on the widget is done by handing the launcher a few in-between pictures quickly, so it is a short
  flip, not as smooth as in the app (where the cards really flip).
- The widget has no seconds.
- The clock is kept going by one alarm per minute that does not wake the device. Some phones' battery
  savers stop that: if the time stops, exclude the app from battery optimisation.
- Battery: nothing runs in the background. One alarm per minute redraws the picture (it does not wake
  a sleeping device), the weather is asked for every half hour, and the animation only plays when
  you tap it unless you turn on "play by itself".
- A failed weather update never removes the weather that is shown. It is tried again after 1, 2, 4 ...
  up to 30 minutes, and also when the widget is tapped, the app is opened or the phone is woken; on
  Android 5+ the system's own job fetches it as soon as there is a network.
- The widget is 4 x 3 cells by default; resize it like any widget if you want it bigger or smaller.
- Before Android 7.1 the weather is fetched over plain HTTP (those systems cannot speak today's HTTPS
  or do not know today's certificates; MET Norway, HTTPS only, is left out there),
  and the animations have fewer pieces because such phones draw without the graphics chip.
- Tested on one modern phone only. Android 2.x support was written carefully but could not be tried
  on a real HD2 yet. If something looks wrong on yours, please open an issue with a screenshot.

## iPhone / iPad

The source of an iOS 14+ home screen widget is in [`ios/`](ios/README.md). It has **not been compiled
yet** (it needs a Mac with Xcode). iOS allows no flip movement and no full-screen animation in a widget.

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
| `Fetch.java` | Android 5+: the system job that fetches the weather when the alarm's short try failed |
| `Show.java` | the ten weather animations |
| `Overlay.java` | plays an animation in a window over the home screen |
| `W.java` | the weather (Open-Meteo, MET Norway, wttr.in) and the settings |
| `MainActivity.java` | the app's screen: clock, settings, previews |

---

# Sense 翻页时钟（中文）

经典的 HTC Sense 翻页时钟，做成 Android 桌面小部件，保留全屏天气动画：下雨时玻璃上有水滴、雨刷会把它扫掉，
雷暴有乌云和闪电，还有下雪结霜、阳光、星空、飘云、刮风落叶。

**喜欢的话请支持一下我的 YouTube：https://www.youtube.com/@xiaohei1217 ❤**

> 爱好者做的非官方重制，和 HTC 无关。代码是 MIT 许可；图片素材版权归 HTC，不在许可之内。见 [NOTICE.md](NOTICE.md)。

## 下载

到 [Releases](../../releases) 下载 APK。一个 APK 通吃：Android 2.2（对，HTC HD2）到最新的 Android，
32 位和 64 位都行（纯 Java，里面没有原生代码）。

## 用法

1. 安装后先打开一次 app，设置**城市**。
   天气来自免费、不用密钥也不用帐号的天气源：**Open-Meteo**、**MET Norway（挪威气象局）**或 **wttr.in**。
   app 里的「天气源」可以选一个，或者选「自动」（用第一个有回应的）。「马上更新天气」下面会显示上次更新的
   时间和用的天气源；上次没更新成功的话，也会写出原因。
2. 长按桌面 → **小部件** → **Sense 翻页时钟**。
3. 要在桌面上方播全屏动画，需要允许**显示在其他应用上层**（app 里有一行可以直接打开这个设置）。
   动画不挡触摸，播的时候桌面照常用。
4. 点小部件中间的**天气图标**播一次动画。也可以设成每 5 / 10 / 30 / 60 分钟自己播（默认关）。
   还有两个开关：**天气更新时播一次**，和**从 app 回到桌面时播一次**（像原版 HTC）。第二个要知道哪个
   app 在前面：给一次「使用情况访问」后，屏幕亮着时有个小服务大约每秒查一次，屏幕关了就完全不动。
   **SenseFlipClock-HomeReturn.apk** 是同一个 app 再加一个可选的辅助功能服务（即时得到通知，不用查）。
   有些手机的 Play 保护机制不让侧载带辅助功能的 app（显示「未安装应用」），所以普通的
   **SenseFlipClock.apk** 不带它。两个签名相同。
   动画是给桌面看的：打开别的 app 时它会淡出收掉。Android 5 以上要知道这件事，需要给一次
   **使用情况访问**权限（app 里有一行可以打开）；没给的话，播的时候碰一下屏幕它就淡出。
5. 在 app 里可以预览全部十种动画。

## iPhone / iPad

iOS 14 以上主屏幕小组件的源代码在 [`ios/`](ios/README.md)。**还没有编译过**（要 Mac 和 Xcode）。
iOS 的小组件不能有翻页动作，也不能有全屏动画。

## 要知道的

- 桌面小部件只是一张图，自己不能动。小部件上换分钟的翻页，是快速换几张中间画面做出来的，比较短，
  没有 app 里（卡片真的翻）那么顺。
- 小部件没有秒数。
- 时钟靠每分钟一次、不唤醒手机的闹钟来走。有些手机的省电功能会把它停掉：时间不走的话，把这个 app
  排除出电池优化。
- 耗电：后台什么都不跑。每分钟一次闹钟重画一张图（不会唤醒睡着的手机），天气半小时取一次，
  动画只在你点的时候播，除非你打开「自动播放」。
- 天气更新失败时，原来显示的天气不会消失。之后隔 1、2、4 … 最多 30 分钟再试；点小部件、打开 app、
  点亮手机时也会补一次；Android 5 以上还有系统任务，一有网络就去取。
- 小部件默认 4×3 格；想大想小，像别的小部件一样长按拉。
- Android 7.1 之前天气走普通 HTTP（那些系统连不上现在的 HTTPS 或不认识现在的证书；只有 HTTPS 的 MET Norway 在那里不用），动画的东西也少一些（老手机没有显卡加速）。
- 目前只在一台新手机上实测过。Android 2.x 的支持是仔细写的，但还没在真的 HD2 上试过。
  你的机器上有哪里不对，请开 issue 并附截图。
