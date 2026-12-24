# HyperPane

Liquid glass for ordinary Android Views, made for Xposed modules. One file, no dependencies, Android 13+.

给普通 Android View 用的液态玻璃，为 Xposed 模块而做。只有一个文件，无依赖，需要 Android 13 及以上。

```kotlin
val remove = card.liquidGlass(Backdrop.bitmap(wallpaper))
// later: remove()  // puts the old background back
```

## What is behind the glass / 玻璃后面是什么

An app cannot see through its own window, so you say what to refract:

应用看不到自己窗口后面的内容，所以要由你指定折射什么：

| Backdrop | Use it for / 适用 |
|---|---|
| `Backdrop.bitmap(bitmap)` | A wallpaper, album art or screenshot covering the screen / 铺满屏幕的壁纸、封面或截图 |
| `Backdrop.view(view)` | A live view in the same window, behind the glass / 同一窗口中位于玻璃下方的 View |
| `Backdrop { canvas -> }` | Anything you can draw, in screen coordinates / 任何可绘制的内容（屏幕坐标） |

`Backdrop.view` follows the view as it redraws. For your own backdrop, override `changed` or call `invalidate()` on the glass view.

`Backdrop.view` 会随目标 View 重绘自动更新。自定义背景请重写 `changed`，或对玻璃 View 调用 `invalidate()`。

## Style / 样式

`GlassStyle` sets corner radius, bevel width, refraction, colour fringe, blur, saturation, tint and the rim light. Sizes are in pixels.

`GlassStyle` 可调圆角、斜面宽度、折射、色散、模糊、饱和度、着色和边缘光。尺寸单位为像素。

## Demo

```sh
./gradlew :demo:installDebug
```

## License / 许可

AGPL-3.0. A module that ships this library must publish its own source under a compatible license.

AGPL-3.0。使用本库并发布的模块，需要以兼容的许可证公开自己的源代码。

See [NOTICE](NOTICE) for code that follows [AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass).
