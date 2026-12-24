// SPDX-License-Identifier: AGPL-3.0-only
// Copyright (C) 2026 Lewewe
//
// The refraction profile and the rounded-rectangle SDF gradient follow Kyant0/AndroidLiquidGlass
// (Copyright 2025 Kyant, Apache License 2.0). See NOTICE.
package top.yzc26623.hyperpane

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.PixelFormat
import android.graphics.RenderEffect
import android.graphics.RenderNode
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.view.View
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
                override val changed get() = source.isDirty
            }
        }
    }
}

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

private class LiquidGlassDrawable(
    private val view: View,
    private val backdrop: Backdrop,
    private val style: GlassStyle,
) : Drawable() {
    private val node = RenderNode("liquidGlass")
    private val shader = RuntimeShader(GLASS_AGSL)
    private val at = IntArray(2)

    override fun draw(canvas: Canvas) {
        // RenderEffect needs the GPU; a software canvas (a screenshot of the view) gets nothing.
        val w = bounds.width()
        val h = bounds.height()
        if (!canvas.isHardwareAccelerated || w <= 0 || h <= 0) return
        view.getLocationOnScreen(at)
        // Recorded a little past the edges so that refraction and blur have something to read.
        val pad = (style.refraction + style.blur * 2).toInt()
        node.setPosition(bounds.left - pad, bounds.top - pad, bounds.right + pad, bounds.bottom + pad)
        val record = node.beginRecording()
        try {
            record.translate((pad - at[0] - bounds.left).toFloat(), (pad - at[1] - bounds.top).toFloat())
            backdrop.draw(record)
        } finally {
            node.endRecording()
        }
        node.setRenderEffect(effect(w.toFloat(), h.toFloat(), pad.toFloat()))
        canvas.drawRenderNode(node)
    }

    private fun effect(w: Float, h: Float, pad: Float): RenderEffect {
        val half = min(w, h) / 2
        shader.setFloatUniform("size", w, h)
        shader.setFloatUniform("pad", pad)
        shader.setFloatUniform("radius", min(style.cornerRadius, half))
        shader.setFloatUniform("bevel", min(style.bevel, half).coerceAtLeast(1f))
        shader.setFloatUniform("refraction", style.refraction)
        shader.setFloatUniform("dispersion", style.dispersion)
        shader.setColorUniform("tint", style.tint)
        val angle = Math.toRadians(style.lightAngle.toDouble()).toFloat()
        shader.setFloatUniform("light", cos(angle), sin(angle))
        shader.setFloatUniform("highlight", style.highlight)

        var input = RenderEffect.createColorFilterEffect(
            ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(style.saturation) }),
        )
        if (style.blur > 0) {
            input = RenderEffect.createBlurEffect(style.blur, style.blur, input, Shader.TileMode.CLAMP)
        }
        return RenderEffect.createChainEffect(RenderEffect.createRuntimeShaderEffect(shader, "content"), input)
    }

    override fun setAlpha(alpha: Int) {
        node.alpha = alpha / 255f
        invalidateSelf()
    }

    override fun setColorFilter(colorFilter: ColorFilter?) = Unit

    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.TRANSLUCENT
}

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
    float2 away = (q.x >= 0.0 || q.y >= 0.0)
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
