// SPDX-License-Identifier: AGPL-3.0-only
// Copyright (C) 2026 Lewewe
package top.yzc26623.hyperliquidglass.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionOnScreen
import top.yzc26623.hyperliquidglass.Backdrop
import top.yzc26623.hyperliquidglass.GlassPainter
import top.yzc26623.hyperliquidglass.GlassStyle

/** Composables recorded so that glass can refract them. */
class GlassBackdropState internal constructor(internal val layer: GraphicsLayer) {
    internal var origin by mutableStateOf(Offset.Zero)
}

@Composable
fun rememberGlassBackdrop(): GlassBackdropState {
    val layer = rememberGraphicsLayer()
    return remember(layer) { GlassBackdropState(layer) }
}

/** Marks what lies behind the glass. The glass must not be inside it. */
fun Modifier.glassBackdrop(state: GlassBackdropState): Modifier = this
    .onGloballyPositioned { state.origin = it.positionOnScreen() }
    .drawWithContent {
        state.layer.record { this@drawWithContent.drawContent() }
        drawLayer(state.layer)
    }

/** Liquid glass behind this composable, refracting what [state] records. */
fun Modifier.liquidGlass(state: GlassBackdropState, style: GlassStyle = GlassStyle()): Modifier =
    glass(style) { scope, canvas ->
        canvas.translate(state.origin.x, state.origin.y)
        CanvasDrawScope().draw(scope.density, scope.layoutDirection, Canvas(canvas), state.layer.size.let {
            androidx.compose.ui.geometry.Size(it.width.toFloat(), it.height.toFloat())
        }) { drawLayer(state.layer) }
    }

/** The same, over any [Backdrop]: a wallpaper bitmap, an Android view. */
fun Modifier.liquidGlass(backdrop: Backdrop, style: GlassStyle = GlassStyle()): Modifier =
    glass(style) { _, canvas -> backdrop.draw(canvas) }

private class Scope(val density: androidx.compose.ui.unit.Density, val layoutDirection: androidx.compose.ui.unit.LayoutDirection)

private fun Modifier.glass(style: GlassStyle, behind: (Scope, android.graphics.Canvas) -> Unit): Modifier = composed {
    val painter = remember(style) { GlassPainter(style) }
    val at = remember { mutableStateOf(Offset.Zero) }
    onGloballyPositioned { at.value = it.positionOnScreen() }.drawBehind {
        val scope = Scope(this, layoutDirection)
        drawIntoCanvas { canvas ->
            painter.draw(
                canvas.nativeCanvas, size.width.toInt(), size.height.toInt(), at.value.x, at.value.y,
                Backdrop { behind(scope, it) },
            )
        }
    }
}
