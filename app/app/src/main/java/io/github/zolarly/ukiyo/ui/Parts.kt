package io.github.zolarly.ukiyo.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import io.github.zolarly.ukiyo.formatRemaining
import io.github.zolarly.ukiyo.ui.theme.Abyss
import io.github.zolarly.ukiyo.ui.theme.Blossom
import io.github.zolarly.ukiyo.ui.theme.Dim
import io.github.zolarly.ukiyo.ui.theme.Gold
import io.github.zolarly.ukiyo.ui.theme.Lavender
import io.github.zolarly.ukiyo.ui.theme.Moon
import io.github.zolarly.ukiyo.ui.theme.Tide
import kotlin.math.abs
import kotlinx.coroutines.delay

/** 主操作按钮：一条发光的渐变胶囊。 */
@Composable
fun GlowButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: List<Color> = listOf(Blossom, Lavender),
) {
    val fill = if (enabled) Brush.horizontalGradient(colors) else SolidColor(Moon.copy(alpha = 0.1f))
    Box(
        modifier
            .height(56.dp)
            .clip(CircleShape)
            .background(fill)
            .border(1.dp, Moon.copy(alpha = if (enabled) .48f else .12f), CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = if (enabled) Abyss else Dim)
    }
}

/** 次要按钮：细描边胶囊。 */
@Composable
fun GhostButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    color: Color = Moon,
) {
    val c = if (enabled) color else Dim.copy(alpha = 0.4f)
    Box(
        modifier
            .height(56.dp)
            .glass()
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge, color = c)
    }
}

/** 文字链接式的小操作。 */
@Composable
fun TextAction(text: String, onClick: () -> Unit, color: Color = Tide) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = color,
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp),
    )
}

private const val DAY = 24 * 60 * 60 * 1000f

/** 只在显示的分钟数变化时更新，过期后停止计时。 */
@Composable
fun Incense(expiresAt: Long, active: Boolean, modifier: Modifier = Modifier) {
    val owner = LocalLifecycleOwner.current
    val left by produceState(expiresAt - System.currentTimeMillis(), expiresAt, active, owner) {
        if (!active) return@produceState
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                val remaining = expiresAt - System.currentTimeMillis()
                value = remaining
                if (remaining <= 0) break
                delay((remaining - 1) % 60_000 + 1)
            }
        }
    }
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Canvas(Modifier.width(88.dp).height(12.dp)) {
            val end = size.width * (left / DAY).coerceIn(0f, 1f)
            drawLine(Moon.copy(alpha = .16f), Offset(0f, center.y), Offset(size.width, center.y), 2.dp.toPx(), StrokeCap.Round)
            if (end > 0f) {
                val tip = Offset(end, center.y)
                drawLine(Gold, Offset(0f, center.y), tip, 2.dp.toPx(), StrokeCap.Round)
                drawCircle(Gold, 2.5.dp.toPx(), tip)
            }
        }
        Text(formatRemaining(left), style = MaterialTheme.typography.bodyMedium, color = Gold)
    }
}

fun Modifier.pageMotion(pager: PagerState, page: Int): Modifier = graphicsLayer {
    val offset = abs(pager.getOffsetDistanceInPages(page)).coerceAtMost(1f)
    scaleX = 1f - .045f * offset
    scaleY = scaleX
}

private val tabs = listOf(Symbol.Send to "发送", Symbol.Receive to "接收", Symbol.Profile to "我的")

@Composable
fun TabBar(pager: PagerState, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().height(72.dp).glass().padding(6.dp).drawWithCache {
            val width = size.width / tabs.size
            val radius = CornerRadius(size.height / 2)
            val fill = Brush.verticalGradient(
                listOf(Color(0x9FC3CCFF), Color(0x728F91E9), Color(0x617B70CB), Color(0x8DBBD4FF)),
            )
            val edge = Brush.verticalGradient(listOf(Color(0xD4FFFFFF), Color(0x30FFFFFF), Color(0x72B6CAFF)))
            val stroke = Stroke(1.dp.toPx())
            onDrawBehind {
                val p = (pager.currentPage + pager.currentPageOffsetFraction).coerceIn(0f, 2f)
                val stretch = abs(pager.currentPageOffsetFraction) * width * .17f
                val pos = Offset(width * p - stretch, 0f)
                val bounds = Size(width + 2 * stretch, size.height)
                drawRoundRect(fill, pos, bounds, radius)
                drawRoundRect(edge, pos, bounds, radius, style = stroke)
            }
        },
    ) {
        tabs.forEachIndexed { i, (symbol, label) ->
            val selected = pager.currentPage == i
            val color = if (selected) Color.White else Moon.copy(alpha = .78f)
            Column(
                Modifier.weight(1f).fillMaxHeight().clip(CircleShape)
                    .selectable(selected = selected, role = Role.Tab, interactionSource = null,
                        indication = null, onClick = { onSelect(i) }),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Glyph(symbol, color, 23.dp)
                Spacer(Modifier.height(3.dp))
                Text(label, fontSize = 11.sp, lineHeight = 14.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal, color = color)
            }
        }
    }
}

/** 一排单选的胶囊。 */
@Composable
fun <T> Choices(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        options.forEach { (value, label) ->
            val on = value == selected
            Box(
                Modifier
                    .weight(1f)
                    .height(44.dp)
                    .clip(CircleShape)
                    .background(if (on) Blossom.copy(alpha = .25f) else Abyss.copy(alpha = .28f))
                    .border(1.dp, if (on) Blossom else Moon.copy(alpha = 0.18f), CircleShape)
                    .selectable(selected = on, enabled = enabled, role = Role.RadioButton) { onSelect(value) },
                contentAlignment = Alignment.Center,
            ) {
                Text(label, color = if (on) Blossom else if (enabled) Dim else Dim.copy(alpha = 0.4f))
            }
        }
    }
}

private val panelShape = RoundedCornerShape(24.dp)

/** 半透明的面板，用在列表项和结果区。 */
fun Modifier.panel(): Modifier = this
    .glass(panelShape)
    .padding(20.dp)
