// SPDX-License-Identifier: AGPL-3.0-only
// Copyright (C) 2026 Lewewe
package top.yzc26623.hyperliquidglass.demo

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.yzc26623.hyperliquidglass.compose.glassBackdrop
import top.yzc26623.hyperliquidglass.compose.liquidGlass
import top.yzc26623.hyperliquidglass.compose.rememberGlassBackdrop

/** Glass over moving composables. */
class ComposeActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val backdrop = rememberGlassBackdrop()
            val shift by rememberInfiniteTransition(label = "scroll").animateFloat(
                0f, -320f, infiniteRepeatable(tween(4000), RepeatMode.Reverse), label = "shift",
            )
            val text = TextStyle(color = Color.White, fontSize = 24.sp)
            Box(Modifier.fillMaxSize()) {
                Column(Modifier.fillMaxSize().glassBackdrop(backdrop).background(Color(0xFF1E3A8A))) {
                    Column(Modifier.wrapContentHeight(Alignment.Top, unbounded = true).offset(y = shift.dp)) {
                        val colors = listOf(Color(0xFF1E3A8A), Color(0xFFEC4899), Color(0xFFF59E0B), Color(0xFF10B981))
                        repeat(24) {
                            Box(Modifier.fillMaxWidth().height(56.dp).background(colors[it % 4])) {
                                BasicText("HyperLiquidGlass Compose 液态玻璃 $it", Modifier.align(Alignment.CenterStart), text)
                            }
                        }
                    }
                }
                Box(
                    Modifier.align(Alignment.Center).padding(24.dp).fillMaxWidth().height(160.dp)
                        .liquidGlass(backdrop),
                    contentAlignment = Alignment.Center,
                ) { BasicText("Compose glass", style = text) }
            }
        }
    }
}
