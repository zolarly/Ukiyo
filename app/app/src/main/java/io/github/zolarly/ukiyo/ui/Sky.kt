package io.github.zolarly.ukiyo.ui

import android.app.ActivityManager
import android.graphics.ImageDecoder
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.zolarly.ukiyo.R
import io.github.zolarly.ukiyo.ui.theme.Abyss
import io.github.zolarly.ukiyo.ui.theme.Dim
import io.github.zolarly.ukiyo.ui.theme.Gold
import io.github.zolarly.ukiyo.ui.theme.Lavender
import io.github.zolarly.ukiyo.ui.theme.Moon
import io.github.zolarly.ukiyo.ui.theme.Night
import io.github.zolarly.ukiyo.ui.theme.Tide
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// 各图只在进入组合时解码一次。按设备短边缩小，避免低内存机加载原尺寸纹理。
@Composable
private fun artwork(id: Int): ImageBitmap? {
    val app = LocalContext.current.applicationContext
    val image by produceState<ImageBitmap?>(null, id) {
        value = withContext(Dispatchers.IO) {
            val metrics = app.resources.displayMetrics
            val lowRam = app.getSystemService(ActivityManager::class.java).isLowRamDevice
            val limit = minOf(metrics.widthPixels, metrics.heightPixels, if (lowRam) 600 else 1120)
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(app.resources, id)) { decoder, info, _ ->
                val size = info.size
                if (size.width > limit) decoder.setTargetSize(limit, size.height * limit / size.width)
            }.asImageBitmap()
        }
    }
    return image
}

@Composable
fun Sky(position: () -> Float, modifier: Modifier = Modifier) {
    val sky = artwork(R.drawable.stardust)
    Box(modifier.fillMaxSize().drawWithCache {
        val warm = Brush.radialGradient(
            listOf(Color(0x804D2345), Color(0x9910071B)), size.center, size.width * 0.84f,
        )
        val pole = Offset(size.width * .86f, size.height * .19f)
        val cool = Brush.radialGradient(listOf(Color(0x80457FDA), Color(0xA005112B)), pole, size.height)
        val arc = Stroke(.7.dp.toPx())
        val halo = Brush.radialGradient(listOf(Color.White, Color.Transparent), pole, 16.dp.toPx())
        onDrawBehind {
            val p = position().coerceIn(0f, 2f)
            if (sky == null) drawRect(Night) else {
                val scale = max(size.width / sky.width, size.height / sky.height) * 1.05f
                val w = (sky.width * scale).roundToInt()
                val h = (sky.height * scale).roundToInt()
                val x = (size.width - w) / 2 + (.98f - p) * size.width * .023f
                drawImage(sky, dstOffset = IntOffset(x.roundToInt(), ((size.height - h) / 2).roundToInt()),
                    dstSize = IntSize(w, h))
            }
            val receive = 1f - kotlin.math.abs(1f - p)
            if (receive > 0f) drawRect(warm, alpha = receive)
            if (p > 1f) {
                val alpha = p - 1f
                drawRect(cool, alpha = alpha)
                // 固定星轨，随「我的」页淡入。
                for (i in 1..34) {
                    val r = size.width * (.06f + i * i * .0011f)
                    drawArc(Moon, (i * 137 % 360).toFloat(), 24f + i % 5 * 18f, false,
                        pole - Offset(r, r), Size(r * 2, r * 2), alpha * (.08f + .04f * (i % 4)), arc)
                }
                drawCircle(halo, 16.dp.toPx(), pole, alpha * .46f)
                drawCircle(Moon, 2.dp.toPx(), pole, alpha)
            }
        }
    })
}

/** 发送与接收共用的空闲画面。按压星体或下方按钮，都触发同一操作。 */
@Composable
fun TransferHero(
    receive: Boolean,
    onTap: () -> Unit,
    availableHeight: Dp,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    progress: Float = 0f,
    content: @Composable BoxScope.() -> Unit = {},
) {
    val art = artwork(if (receive) R.drawable.horizon else R.drawable.orbit)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) .92f else 1f, spring(.65f, 480f), label = "按压")
    val level = progress.coerceIn(0f, 1f)
    val action = if (receive) "粘贴分享链接" else "选择照片和视频"
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val full = minOf(maxWidth * 1.09f, (availableHeight * .58f).coerceAtLeast(180.dp), 428.dp)
        val width by animateDpAsState(
            if (compact) 198.dp else full, tween(300), label = "星体尺寸",
        )
        val top by animateDpAsState(
            if (compact) 0.dp else ((availableHeight - full - 94.dp) * .55f).coerceAtLeast(0.dp),
            tween(300), label = "星体位置",
        )
        if (!compact && availableHeight >= 420.dp) {
            Row(Modifier.align(Alignment.TopCenter).padding(top = 24.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Glyph(Symbol.Orbit, size = 26.dp)
                Text("Ukiyo", color = Moon, fontSize = 24.sp, fontWeight = FontWeight.Medium, letterSpacing = .6.sp)
            }
        }
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(top))
            Box(
                Modifier.height(width).fillMaxWidth()
                    .graphicsLayer { scaleX = scale; scaleY = scale },
                contentAlignment = Alignment.Center,
            ) {
                if (art != null) Image(
                    art, contentDescription = null,
                    modifier = Modifier.requiredSize(if (receive) width * 1.32f else width),
                    contentScale = ContentScale.Fit,
                )
                if (compact) {
                    Canvas(Modifier.size(width * .5875f)) {
                        val disk = Path().apply { addOval(androidx.compose.ui.geometry.Rect(Offset.Zero, size)) }
                        clipPath(disk) {
                            drawRect(Abyss.copy(alpha = .44f))
                            val y = size.height * (1f - level)
                            if (level > 0f) {
                                val wave = Path().apply {
                                    moveTo(0f, y)
                                    cubicTo(size.width * .42f, y - 12.dp.toPx(), size.width * .6f, y + 12.dp.toPx(), size.width, y)
                                    lineTo(size.width, size.height); lineTo(0f, size.height); close()
                                }
                                drawPath(wave, Brush.verticalGradient(listOf(Tide.copy(alpha = .78f), Color(0xD82F52A4)), y, size.height + 1f))
                            }
                        }
                    }
                    content()
                } else {
                    Box(Modifier.size(width * .64f).clearAndSetSemantics {}
                        .clickable(interactionSource = interaction, indication = null, onClick = onTap))
                }
            }
            if (!compact) {
                Row(
                    Modifier.glass(accent = if (receive) Gold else Lavender)
                        .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onTap)
                        .padding(horizontal = 26.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Glyph(if (receive) Symbol.Link else Symbol.Plus, Moon, 21.dp)
                    Text(action, color = Moon, fontWeight = FontWeight.Medium, fontSize = 17.sp)
                }
                Text(
                    if (receive) "从剪贴板读取 Ukiyo 分享链接" else "原画质传输 · 24 小时后自动销毁",
                    modifier = Modifier.padding(top = 14.dp),
                    color = Dim, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}
