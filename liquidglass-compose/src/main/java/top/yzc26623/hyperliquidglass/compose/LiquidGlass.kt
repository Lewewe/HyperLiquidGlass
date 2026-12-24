// SPDX-License-Identifier: AGPL-3.0-only
// Copyright (C) 2026 Lewewe
package top.yzc26623.hyperliquidglass.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.neverEqualPolicy
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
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
    liquidGlass(state, style = { style })

/**
 * The same, over several recordings stacked in order, with a style that may change every frame.
 * Move or scale the glass through [layer], so that it keeps showing what is really behind it.
 */
fun Modifier.liquidGlass(
    vararg states: GlassBackdropState,
    layer: GraphicsLayerScope.() -> Unit = {},
    style: DrawScope.() -> GlassStyle,
): Modifier = liquidGlassBehind(style, layer) { at ->
    val origin = at.positionOnScreen()
    // How much the layer above has scaled the glass.
    val sx = ((at.localToScreen(Offset(size.width, 0f)).x - origin.x) / size.width).takeIf { it > 0f } ?: 1f
    val sy = ((at.localToScreen(Offset(0f, size.height)).y - origin.y) / size.height).takeIf { it > 0f } ?: 1f
    scale(1f / sx, 1f / sy, Offset.Zero) {
        states.forEach { state ->
            translate(state.origin.x - origin.x, state.origin.y - origin.y) { drawLayer(state.layer) }
        }
    }
}

/** The same, over any [Backdrop] drawn in screen coordinates: a wallpaper bitmap, an Android view. */
fun Modifier.liquidGlass(backdrop: Backdrop, style: GlassStyle = GlassStyle()): Modifier =
    liquidGlassBehind({ style }) { at ->
        val origin = at.positionOnScreen()
        drawIntoCanvas {
            it.nativeCanvas.translate(-origin.x, -origin.y)
            backdrop.draw(it.nativeCanvas)
        }
    }

/** The same, over whatever [behind] draws, in the coordinates of the glass itself. */
fun Modifier.liquidGlassBehind(
    style: DrawScope.() -> GlassStyle,
    layer: GraphicsLayerScope.() -> Unit = {},
    behind: DrawScope.(LayoutCoordinates) -> Unit,
): Modifier = composed {
    val painter = remember { GlassPainter() }
    var at by remember { mutableStateOf<LayoutCoordinates?>(null, neverEqualPolicy()) }
    // A layer that moves does not redraw its content; this asks for it.
    val moved = remember { mutableIntStateOf(0) }
    val moves = remember { intArrayOf(0) }
    graphicsLayer {
        layer()
        moved.intValue = ++moves[0]
    }.onGloballyPositioned { at = it }.drawBehind {
        moved.intValue
        val coordinates = at?.takeIf { it.isAttached } ?: return@drawBehind
        painter.style = style()
        val outer = this
        drawIntoCanvas { canvas ->
            painter.draw(canvas.nativeCanvas, size.width.toInt(), size.height.toInt(), 0f, 0f, Backdrop { record ->
                CanvasDrawScope().draw(outer, outer.layoutDirection, Canvas(record), outer.size) { behind(coordinates) }
            })
        }
    }
}