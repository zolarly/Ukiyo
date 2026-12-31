package io.github.zolarly.ukiyo.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.zolarly.ukiyo.ui.theme.Moon

// 高光、暗部和边缘反射都固定在控件自身，不采样或模糊背后的画面。
private val rim = Brush.linearGradient(
    0f to Color(0xE6FFFFFF), .23f to Color(0x48DFEDFF),
    .47f to Color(0x1FDDDFFF), .78f to Color(0x36E4E1FF), 1f to Color(0xB3FBF9FF),
)
private val reflection = Brush.verticalGradient(
    0f to Color(0x30FFFFFF), .08f to Color(0x16FFFFFF), .52f to Color(0x02FFFFFF),
    .9f to Color(0x100A0E33), 1f to Color(0x22BED6FF),
)

fun Modifier.glass(shape: Shape = CircleShape, accent: Color? = null): Modifier {
    val body = if (accent == null) {
        Brush.linearGradient(listOf(Color(0xB937405E), Color(0xC710152D), Color(0xB6232B4C)))
    } else {
        Brush.linearGradient(listOf(accent.copy(alpha = .62f), Color(0x753C4C7B), accent.copy(alpha = .32f)))
    }
    return clip(shape).background(body).background(reflection).border(1.dp, rim, shape)
}

internal enum class Symbol { Send, Receive, Profile, Plus, Link, Orbit, Chevron }

@Composable
internal fun Glyph(symbol: Symbol, tint: Color = Moon, size: Dp = 24.dp) {
    Canvas(Modifier.size(size)) {
        val pen = Stroke(1.8f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        scale(this.size.width / 24f, pivot = Offset.Zero) {
            when (symbol) {
                Symbol.Plus -> {
                    drawLine(tint, Offset(4f, 12f), Offset(20f, 12f), 2.1f, StrokeCap.Round)
                    drawLine(tint, Offset(12f, 4f), Offset(12f, 20f), 2.1f, StrokeCap.Round)
                }
                Symbol.Send -> drawPath(Path().apply {
                    moveTo(3f, 10f)
                    lineTo(20f, 3f)
                    quadraticTo(21.7f, 2.3f, 21f, 4f)
                    lineTo(14f, 21f)
                    quadraticTo(13.5f, 22f, 13f, 21f)
                    lineTo(10f, 14f)
                    lineTo(3f, 11f)
                    quadraticTo(2f, 10.5f, 3f, 10f)
                    moveTo(10f, 14f)
                    lineTo(20.7f, 3.3f)
                }, tint, style = pen)
                Symbol.Receive -> drawPath(Path().apply {
                    moveTo(12f, 3f); lineTo(12f, 14f)
                    moveTo(7.5f, 9.5f); lineTo(12f, 14f); lineTo(16.5f, 9.5f)
                    moveTo(3f, 14f); lineTo(3f, 17f)
                    quadraticTo(3f, 20.5f, 6.5f, 20.5f)
                    lineTo(17.5f, 20.5f); quadraticTo(21f, 20.5f, 21f, 17f); lineTo(21f, 14f)
                }, tint, style = pen)
                Symbol.Profile -> {
                    drawCircle(tint, 4.2f, Offset(12f, 7.3f), style = pen)
                    drawPath(Path().apply {
                        moveTo(3.5f, 20f)
                        cubicTo(4f, 11.8f, 20f, 11.8f, 20.5f, 20f)
                        quadraticTo(20.5f, 21f, 19f, 21f)
                        lineTo(5f, 21f); quadraticTo(3.5f, 21f, 3.5f, 20f)
                    }, tint, style = pen)
                }
                Symbol.Chevron -> drawPath(Path().apply {
                    moveTo(9f, 5f)
                    lineTo(16f, 12f)
                    lineTo(9f, 19f)
                }, tint, style = pen)
                Symbol.Link -> {
                    repeat(2) {
                        rotate(it * 180f, Offset(12f, 12f)) {
                            drawPath(Path().apply {
                                moveTo(10.5f, 7.5f); lineTo(13.5f, 4.5f)
                                cubicTo(18f, 0f, 24f, 6f, 19.5f, 10.5f)
                                lineTo(16.5f, 13.5f)
                            }, tint, style = pen)
                        }
                    }
                    drawLine(tint, Offset(8f, 16f), Offset(16f, 8f), 2f, StrokeCap.Round)
                }
                Symbol.Orbit -> rotate(-24f, Offset(12f, 12f)) {
                    drawCircle(tint, 7.5f, Offset(12f, 12f), style = Stroke(1.55f))
                    drawOval(tint, Offset(.5f, 9f), androidx.compose.ui.geometry.Size(23f, 6f), style = Stroke(1.35f))
                    drawCircle(tint, 1.65f, Offset(21f, 4f))
                }
            }
        }
    }
}
