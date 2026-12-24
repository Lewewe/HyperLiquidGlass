// SPDX-License-Identifier: AGPL-3.0-only
// Copyright (C) 2026 Lewewe
//
// The refraction profile and the rounded-rectangle SDF gradient follow Kyant0/AndroidLiquidGlass
// (Copyright 2025 Kyant, Apache License 2.0). See NOTICE.
package top.yzc26623.hyperliquidglass

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.ColorFilter
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.PixelFormat
import android.graphics.RenderEffect
import android.graphics.RenderNode
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.annotation.TargetApi
import android.graphics.drawable.Drawable
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** What lies behind the glass, drawn in screen coordinates. */
fun interface Backdrop {
    fun draw(canvas: Canvas)

    /** Asked once a frame: true when what is behind has been redrawn, so the glass is too. */
    val changed: Boolean get() = false

    companion object {
        /** A still picture covering the screen: a wallpaper, album art, a screenshot. */
        fun bitmap(bitmap: Bitmap, left: Float = 0f, top: Float = 0f) =
            Backdrop { it.drawBitmap(bitmap, left, top, null) }

        /** A live view in the same window. It must not contain the glass, or it draws itself. */
        fun view(source: View): Backdrop {
            val at = IntArray(2)
            return object : Backdrop {
                override fun draw(canvas: Canvas) {
                    source.getLocationOnScreen(at)
                    canvas.translate(at[0].toFloat(), at[1].toFloat())
                    source.draw(canvas)
                }
                override val changed get() = source.anyDirty()
            }
        }
    }
}

// Invalidating a child does not mark its parents, so a whole tree has to be asked.
private fun View.anyDirty(): Boolean = visibility == View.VISIBLE &&
    (isDirty || this is ViewGroup && (0 until childCount).any { getChildAt(it).anyDirty() })

/** Sizes are in pixels. */
data class GlassStyle(
    val cornerRadius: Float = 64f,
    /** Width of the curved rim. */
    val bevel: Float = 56f,
    /** How far the rim bends what is behind it. */
    val refraction: Float = 72f,
    /** Colour fringe at the rim, 0 to 1. */
    val dispersion: Float = 0.05f,
    val blur: Float = 6f,
    val saturation: Float = 1.5f,
    val tint: Int = 0x14FFFFFF,
    val highlight: Float = 0.6f,
    /** Where the light comes from, degrees clockwise from the right. */
    val lightAngle: Float = 225f,
)

/**
 * Puts liquid glass behind this view's content. Returns the way back: it restores the old
 * background and stops watching the view.
 */
fun View.liquidGlass(backdrop: Backdrop, style: GlassStyle = GlassStyle()): () -> Unit {
    val before = background
    val view = this
    background = LiquidGlassDrawable(view, backdrop, style)
    // A view moved by translation or a parent's scroll is not redrawn, but what is behind it changed.
    val follow = object : ViewTreeObserver.OnPreDrawListener, View.OnAttachStateChangeListener {
        private val at = IntArray(2)
        private var x = Int.MIN_VALUE
        private var y = Int.MIN_VALUE
        override fun onPreDraw(): Boolean {
            getLocationOnScreen(at)
            if (at[0] != x || at[1] != y || backdrop.changed) {
                x = at[0]
                y = at[1]
                view.invalidate()
            }
            return true
        }
        override fun onViewAttachedToWindow(v: View) = v.viewTreeObserver.addOnPreDrawListener(this)
        override fun onViewDetachedFromWindow(v: View) = v.viewTreeObserver.removeOnPreDrawListener(this)
    }
    addOnAttachStateChangeListener(follow)
    if (isAttachedToWindow) viewTreeObserver.addOnPreDrawListener(follow)
    return {
        removeOnAttachStateChangeListener(follow)
        viewTreeObserver.removeOnPreDrawListener(follow)
        background = before
    }
}

/**
 * Draws one pane of glass on any canvas. [liquidGlass] is the easy way in; use this from your own
 * view or renderer. Android 13+ refracts, Android 12 frosts, older systems and software canvases
 * get a tinted pane.
 */
class GlassPainter(style: GlassStyle = GlassStyle()) {
    /** Cheap to change every frame: the shader is kept. */
    var style = style
        set(value) {
            field = value
            glass?.style = value
        }

    private val glass: GpuGlass? = when {
        Build.VERSION.SDK_INT >= 33 -> ShaderGlass(style)
        Build.VERSION.SDK_INT >= 31 -> FrostGlass(style)
        else -> null
    }
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    /** The pane covers 0,0 to [width],[height] of [canvas], and sits at [screenX],[screenY]. */
    fun draw(canvas: Canvas, width: Int, height: Int, screenX: Float, screenY: Float, backdrop: Backdrop, alpha: Float = 1f) {
        if (width <= 0 || height <= 0) return
        if (glass != null && canvas.isHardwareAccelerated) {
            glass.draw(canvas, width, height, screenX, screenY, backdrop, alpha)
        } else {
            val radius = min(style.cornerRadius, min(width, height) / 2f)
            // Nothing is blurred here, so the fill has to be stronger to keep text readable.
            paint.style = Paint.Style.FILL
            // No tint means white here, not transparent black.
            paint.color = if (style.tint ushr 24 == 0) -1 else style.tint
            paint.alpha = (maxOf(style.tint ushr 24, 0x66) * alpha).toInt()
            canvas.drawRoundRect(0f, 0f, width.toFloat(), height.toFloat(), radius, radius, paint)
            paint.rim(canvas, width, height, radius, style.highlight * alpha)
        }
    }
}

private fun Paint.rim(canvas: Canvas, width: Int, height: Int, radius: Float, strength: Float) {
    style = Paint.Style.STROKE
    strokeWidth = 2f
    color = -1
    this.alpha = (strength.coerceIn(0f, 1f) * 255).toInt()
    canvas.drawRoundRect(1f, 1f, width - 1f, height - 1f, radius, radius, this)
}

/** The backdrop is recorded into a node, a little past the edges, and filtered on the GPU. */
@TargetApi(31)
private abstract class GpuGlass(style: GlassStyle) {
    var style = style
        set(value) {
            if (value != field) width = 0
            field = value
        }
    protected val node = RenderNode("liquidGlass")
    private var width = 0
    private var height = 0
    private var pad = 0

    /** How far past its edges the glass reads. */
    abstract fun reach(): Int

    abstract fun effect(width: Float, height: Float, pad: Float): RenderEffect

    open fun draw(canvas: Canvas, width: Int, height: Int, screenX: Float, screenY: Float, backdrop: Backdrop, alpha: Float) {
        if (width != this.width || height != this.height) {
            this.width = width
            this.height = height
            pad = reach()
            node.setPosition(-pad, -pad, width + pad, height + pad)
            node.setRenderEffect(effect(width.toFloat(), height.toFloat(), pad.toFloat()))
        }
        val record = node.beginRecording()
        try {
            record.translate(pad - screenX, pad - screenY)
            backdrop.draw(record)
        } finally {
            node.endRecording()
        }
        node.alpha = alpha
        canvas.drawRenderNode(node)
    }

    protected fun saturated(): RenderEffect {
        var input = RenderEffect.createColorFilterEffect(
            ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(style.saturation) }),
        )
        if (style.blur > 0) input = RenderEffect.createBlurEffect(style.blur, style.blur, input, Shader.TileMode.CLAMP)
        return input
    }
}

@TargetApi(33)
private class ShaderGlass(style: GlassStyle) : GpuGlass(style) {
    private val shader = RuntimeShader(GLASS_AGSL)

    override fun reach() = (style.refraction + style.blur * 2).toInt()

    override fun effect(width: Float, height: Float, pad: Float): RenderEffect {
        val half = min(width, height) / 2
        shader.setFloatUniform("size", width, height)
        shader.setFloatUniform("pad", pad)
        shader.setFloatUniform("radius", min(style.cornerRadius, half))
        shader.setFloatUniform("bevel", min(style.bevel, half).coerceAtLeast(1f))
        shader.setFloatUniform("refraction", style.refraction)
        shader.setFloatUniform("dispersion", style.dispersion)
        shader.setColorUniform("tint", style.tint)
        val angle = Math.toRadians(style.lightAngle.toDouble()).toFloat()
        shader.setFloatUniform("light", cos(angle), sin(angle))
        shader.setFloatUniform("highlight", style.highlight)
        return RenderEffect.createChainEffect(RenderEffect.createRuntimeShaderEffect(shader, "content"), saturated())
    }
}

/** Android 12: blur, tint and a rim. No refraction without a runtime shader. */
@TargetApi(31)
private class FrostGlass(style: GlassStyle) : GpuGlass(style) {
    private val outline = Path()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun reach() = (style.blur * 2).toInt()

    override fun effect(width: Float, height: Float, pad: Float) = saturated()

    override fun draw(canvas: Canvas, width: Int, height: Int, screenX: Float, screenY: Float, backdrop: Backdrop, alpha: Float) {
        val radius = min(style.cornerRadius, min(width, height) / 2f)
        outline.rewind()
        outline.addRoundRect(0f, 0f, width.toFloat(), height.toFloat(), radius, radius, Path.Direction.CW)
        val saved = canvas.save()
        canvas.clipPath(outline)
        super.draw(canvas, width, height, screenX, screenY, backdrop, alpha)
        paint.style = Paint.Style.FILL
        paint.color = style.tint
        paint.alpha = ((style.tint ushr 24) * alpha).toInt()
        canvas.drawPaint(paint)
        canvas.restoreToCount(saved)
        paint.rim(canvas, width, height, radius, style.highlight * alpha)
    }
}

private class LiquidGlassDrawable(
    private val view: View,
    private val backdrop: Backdrop,
    style: GlassStyle,
) : Drawable() {
    private val painter = GlassPainter(style)
    private val at = IntArray(2)
    private var opacity = 1f

    override fun draw(canvas: Canvas) {
        view.getLocationOnScreen(at)
        val saved = canvas.save()
        canvas.translate(bounds.left.toFloat(), bounds.top.toFloat())
        painter.draw(canvas, bounds.width(), bounds.height(), (at[0] + bounds.left).toFloat(), (at[1] + bounds.top).toFloat(), backdrop, opacity)
        canvas.restoreToCount(saved)
    }

    override fun setAlpha(alpha: Int) {
        opacity = alpha / 255f
        invalidateSelf()
    }

    override fun setColorFilter(colorFilter: ColorFilter?) = Unit

    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.TRANSLUCENT
}

@TargetApi(33)
private const val GLASS_AGSL = """
uniform shader content;
uniform float2 size;
uniform float pad;
uniform float radius;
uniform float bevel;
uniform float refraction;
uniform float dispersion;
layout(color) uniform half4 tint;
uniform float2 light;
uniform float highlight;

float distanceToEdge(float2 p, float2 halfSize) {
    float2 q = abs(p) - (halfSize - float2(radius));
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - radius;
}

// Outward direction of the nearest edge. The corner is taken rounder than it is, so the
// direction turns gradually instead of creasing along the diagonal.
float2 outward(float2 p, float2 halfSize) {
    float r = min(radius * 1.5, min(halfSize.x, halfSize.y));
    float2 q = abs(p) - (halfSize - float2(r));
    // Strictly greater: on the boundary itself max(q, 0) is zero, and normalising it draws a line.
    float2 away = (q.x > 0.0 || q.y > 0.0)
        ? normalize(max(q, 0.0))
        : float2(step(q.y, q.x), 1.0 - step(q.y, q.x));
    return sign(p) * away;
}

half4 main(float2 coord) {
    float2 halfSize = size * 0.5;
    float2 p = coord - float2(pad) - halfSize;
    float d = distanceToEdge(p, halfSize);
    float cover = clamp(0.5 - d, 0.0, 1.0);
    if (cover <= 0.0) return half4(0.0);

    // 0 in the flat middle, 1 at the very edge, along a circular bevel.
    float x = 1.0 - clamp(-d / bevel, 0.0, 1.0);
    float slope = 1.0 - sqrt(1.0 - x * x);
    float2 normal = outward(p, halfSize);
    // Sampled inward: the rim shows a squeezed image of what lies just inside it.
    float2 bend = -normal * slope * refraction;

    half4 color = content.eval(coord + bend);
    if (dispersion > 0.0 && slope > 0.0) {
        color.r = content.eval(coord + bend * (1.0 - dispersion)).r;
        color.b = content.eval(coord + bend * (1.0 + dispersion)).b;
    }
    color.rgb = mix(color.rgb, tint.rgb, tint.a);

    // A thin bright line along the edge, strongest facing the light and, weaker, opposite it.
    float line = 1.0 - smoothstep(0.0, 2.5, -d);
    float facing = dot(normal, light);
    float shine = line * highlight * pow(abs(facing), 2.0) * (facing > 0.0 ? 1.0 : 0.6);
    color.rgb += half3(shine);

    return half4(min(color.rgb, half3(1.0)), 1.0) * cover;
}
"""
