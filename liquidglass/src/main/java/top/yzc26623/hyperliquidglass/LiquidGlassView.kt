// SPDX-License-Identifier: AGPL-3.0-only
// Copyright (C) 2026 Lewewe
package top.yzc26623.hyperliquidglass

import android.content.Context
import android.util.AttributeSet
import android.view.View
import android.widget.FrameLayout

/**
 * A FrameLayout made of liquid glass, for layouts. Give it `app:glassBackdrop="@id/..."` in XML,
 * or set [backdrop] in code.
 */
class LiquidGlassView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) :
    FrameLayout(context, attrs) {

    private var backdropId = NO_ID
    private var remove: (() -> Unit)? = null

    var backdrop: Backdrop? = null
        set(value) {
            field = value
            apply()
        }

    var style = GlassStyle()
        set(value) {
            field = value
            apply()
        }

    init {
        val a = context.obtainStyledAttributes(attrs, R.styleable.LiquidGlassView)
        val d = GlassStyle()
        backdropId = a.getResourceId(R.styleable.LiquidGlassView_glassBackdrop, NO_ID)
        style = GlassStyle(
            cornerRadius = a.getDimension(R.styleable.LiquidGlassView_glassCornerRadius, d.cornerRadius),
            bevel = a.getDimension(R.styleable.LiquidGlassView_glassBevel, d.bevel),
            refraction = a.getDimension(R.styleable.LiquidGlassView_glassRefraction, d.refraction),
            dispersion = a.getFloat(R.styleable.LiquidGlassView_glassDispersion, d.dispersion),
            blur = a.getDimension(R.styleable.LiquidGlassView_glassBlur, d.blur),
            saturation = a.getFloat(R.styleable.LiquidGlassView_glassSaturation, d.saturation),
            tint = a.getColor(R.styleable.LiquidGlassView_glassTint, d.tint),
            highlight = a.getFloat(R.styleable.LiquidGlassView_glassHighlight, d.highlight),
            lightAngle = a.getFloat(R.styleable.LiquidGlassView_glassLightAngle, d.lightAngle),
        )
        a.recycle()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (backdrop == null && backdropId != NO_ID) {
            rootView.findViewById<View>(backdropId)?.let { backdrop = Backdrop.view(it) }
        }
    }

    private fun apply() {
        remove?.invoke()
        remove = backdrop?.let { liquidGlass(it, style) }
    }
}
