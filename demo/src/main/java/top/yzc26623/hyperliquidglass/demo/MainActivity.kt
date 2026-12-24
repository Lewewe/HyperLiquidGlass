// SPDX-License-Identifier: AGPL-3.0-only
// Copyright (C) 2026 Lewewe
package top.yzc26623.hyperliquidglass.demo

import android.annotation.SuppressLint
import android.app.Activity
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.Bundle
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import top.yzc26623.hyperliquidglass.Backdrop
import top.yzc26623.hyperliquidglass.GlassStyle
import top.yzc26623.hyperliquidglass.liquidGlass

/** Stripes and text behind, so bending is easy to judge. Drag the panes. */
class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val picture = object : View(this) {
            private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            private val colors = intArrayOf(0xFF1E3A8A.toInt(), 0xFFEC4899.toInt(), 0xFFF59E0B.toInt(), 0xFF10B981.toInt())

            override fun onDraw(canvas: Canvas) {
                // Scrolls for ever, to show the glass following a moving backdrop.
                canvas.translate(0f, -(android.os.SystemClock.uptimeMillis() / 4 % 640).toFloat())
                var i = 0
                var y = 0f
                while (y < height + 640) {
                    paint.color = colors[i++ % colors.size]
                    canvas.drawRect(0f, y, width.toFloat(), y + 160f, paint)
                    paint.color = Color.WHITE
                    paint.textSize = 72f
                    canvas.drawText("HyperLiquidGlass liquid glass 液态玻璃 $i", 40f, y + 104f, paint)
                    y += 160f
                }
                paint.color = Color.BLACK
                var x = 0f
                while (x < width) {
                    canvas.drawRect(x, 0f, x + 6f, height + 640f, paint)
                    x += 180f
                }
                postInvalidateOnAnimation()
            }
        }
        val root = FrameLayout(this)
        picture.id = R.id.picture
        root.addView(picture)
        layoutInflater.inflate(R.layout.xml_pane, root)

        fun pane(text: String, w: Int, h: Int, top: Int, style: GlassStyle) {
            val view = TextView(this).apply {
                this.text = text
                textSize = 18f
                setTextColor(Color.WHITE)
                setShadowLayer(8f, 0f, 2f, 0x99000000.toInt())
                gravity = Gravity.CENTER
            }
            root.addView(view, FrameLayout.LayoutParams(w, h, Gravity.CENTER_HORIZONTAL).apply { topMargin = top })
            view.liquidGlass(Backdrop.view(picture), style)
            drag(view)
        }
        pane("Card", 1100, 420, 420, GlassStyle())
        pane("Clear", 1100, 300, 980, GlassStyle(blur = 0f, saturation = 1f, tint = 0, refraction = 80f, bevel = 70f))
        pane("●", 260, 260, 1420, GlassStyle(cornerRadius = 130f, bevel = 100f, refraction = 120f))
        pane("Frosted", 1100, 360, 1820, GlassStyle(blur = 36f, tint = 0x33FFFFFF))
        setContentView(root)
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun drag(view: View) {
        var dx = 0f
        var dy = 0f
        view.setOnTouchListener { v, e ->
            if (e.action == MotionEvent.ACTION_DOWN) {
                dx = v.translationX - e.rawX
                dy = v.translationY - e.rawY
            } else if (e.action == MotionEvent.ACTION_MOVE) {
                v.translationX = e.rawX + dx
                v.translationY = e.rawY + dy
            }
            true
        }
    }
}
