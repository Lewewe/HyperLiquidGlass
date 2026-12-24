# HyperLiquidGlass

Liquid glass for Android: in any app, in Xposed modules, from code, XML or Jetpack Compose.

Android 液态玻璃：普通应用和 Xposed 模块都能用，支持代码、XML 和 Jetpack Compose。

## Add it / 引入

```kotlin
repositories { maven("https://jitpack.io") }

dependencies {
    implementation("com.github.Lewewe.HyperLiquidGlass:liquidglass:0.3.0")
    implementation("com.github.Lewewe.HyperLiquidGlass:liquidglass-compose:0.3.0") // Compose only / 仅 Compose 需要
}
```

## Use it / 使用

Any View / 任意 View：

```kotlin
val remove = card.liquidGlass(Backdrop.bitmap(wallpaper))
// later: remove()  // puts the old background back
```

XML:

```xml
<top.yzc26623.hyperliquidglass.LiquidGlassView
    android:layout_width="match_parent"
    android:layout_height="80dp"
    app:glassBackdrop="@id/picture"
    app:glassCornerRadius="40dp" />
```

Jetpack Compose:

```kotlin
val backdrop = rememberGlassBackdrop()
Box {
    Content(Modifier.glassBackdrop(backdrop))
    Toolbar(Modifier.liquidGlass(backdrop))
}
```

For several backdrops, per-frame animation or your own drawing, use `liquidGlass(a, b, layer = { }) { style }` or `liquidGlassBehind`.

需要叠加多个背景、逐帧动画或自绘背景时，使用 `liquidGlass(a, b, layer = { }) { style }` 或 `liquidGlassBehind`。

Your own renderer / 自定义绘制：`GlassPainter(style).draw(canvas, width, height, screenX, screenY, backdrop)`

## What is behind the glass / 玻璃后面是什么

An app cannot see through its own window, so you say what to refract. The glass must not be inside its own backdrop.

应用看不到自己窗口后面的内容，所以要由你指定折射什么。玻璃不能放在它自己的背景内部。

| Backdrop | Use it for / 适用 |
|---|---|
| `Backdrop.bitmap(bitmap)` | A wallpaper, album art or screenshot covering the screen / 铺满屏幕的壁纸、封面或截图 |
| `Backdrop.view(view)` | A live view in the same window / 同一窗口中实时更新的 View |
| `Backdrop { canvas -> }` | Anything you can draw, in screen coordinates / 任何可绘制的内容（屏幕坐标） |
| `rememberGlassBackdrop()` | Composables / Compose 内容 |

`Backdrop.view` follows the view and its children as they redraw. For your own backdrop, override `changed` or call `invalidate()` on the glass view. Video on a `SurfaceView` cannot be captured.

`Backdrop.view` 会随目标 View 及其子 View 重绘自动更新。自定义背景请重写 `changed`，或对玻璃 View 调用 `invalidate()`。`SurfaceView` 上的视频无法截取。

## Android versions / 系统版本

| Android | Glass / 效果 |
|---|---|
| 13+ | Refraction, colour fringe, blur, rim light / 折射、色散、模糊、边缘光 |
| 12 | Blur, tint, rim / 模糊、着色、边线 |
| 7–11 | Tinted pane with a rim / 半透明着色面板和边线 |

## Style / 样式

`GlassStyle` sets corner radius, bevel width, refraction, colour fringe, blur, saturation, tint and the rim light. Sizes are in pixels; XML takes dp.

`GlassStyle` 可调圆角、斜面宽度、折射、色散、模糊、饱和度、着色和边缘光。代码中尺寸单位为像素，XML 中可用 dp。

## Demo

```sh
./gradlew :demo:installDebug
```

## License / 许可

AGPL-3.0. An app or module that ships this library must publish its own source under a compatible license.

AGPL-3.0。使用本库并发布的应用或模块，需要以兼容的许可证公开自己的源代码。

See [NOTICE](NOTICE) for code that follows [AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass).
