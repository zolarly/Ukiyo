package io.github.zolarly.ukiyo.history

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.zolarly.ukiyo.BuildConfig
import io.github.zolarly.ukiyo.Prefs
import io.github.zolarly.ukiyo.net.Api
import io.github.zolarly.ukiyo.net.Fix
import io.github.zolarly.ukiyo.net.MyShare
import io.github.zolarly.ukiyo.net.describeError
import io.github.zolarly.ukiyo.send.copyText
import io.github.zolarly.ukiyo.send.shareText
import io.github.zolarly.ukiyo.settings.ServerDialog
import io.github.zolarly.ukiyo.ui.GlowButton
import io.github.zolarly.ukiyo.ui.Glyph
import io.github.zolarly.ukiyo.ui.Incense
import io.github.zolarly.ukiyo.ui.Symbol
import io.github.zolarly.ukiyo.ui.TextAction
import io.github.zolarly.ukiyo.ui.glass
import io.github.zolarly.ukiyo.ui.panel
import io.github.zolarly.ukiyo.ui.theme.Dim
import io.github.zolarly.ukiyo.ui.theme.Ember
import io.github.zolarly.ukiyo.ui.theme.Lavender
import io.github.zolarly.ukiyo.ui.theme.Moon
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** 「我的」页：账号、服务器，以及 24 小时内发出的分享。[visible] 变成 true 时重新拉取列表。 */
@Composable
fun MineScreen(
    prefs: Prefs,
    account: String?,
    visible: Boolean,
    onLogin: () -> Unit,
    onAccountChange: () -> Unit,
    onCheckUpdates: () -> Unit,
) {
    var editServer by remember { mutableStateOf(false) }
    val host = prefs.server.substringAfter("://")
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var reload by remember { mutableIntStateOf(0) }
    var list by remember(account) { mutableStateOf<List<MyShare>?>(null) }
    var error by remember(account) { mutableStateOf<Throwable?>(null) }
    var confirm by remember(account) { mutableStateOf<MyShare?>(null) }

    LaunchedEffect(reload, account, visible) {
        if (!visible || account == null) return@LaunchedEffect
        error = null
        try {
            list = Api.myShares()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e
        }
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(top = 28.dp, bottom = 16.dp),
    ) {
        item {
            Text("我的", style = MaterialTheme.typography.displaySmall, color = Moon)
        }
        item {
            Column(Modifier.fillMaxWidth().panel(), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Box(Modifier.size(56.dp).glass(accent = Lavender), contentAlignment = Alignment.Center) {
                        Glyph(Symbol.Profile, size = 27.dp)
                    }
                    Column(Modifier.weight(1f)) {
                        Text(account ?: "未登录", style = MaterialTheme.typography.titleLarge, color = Moon,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (account == null) {
                            Text("登录后可管理最近 24 小时的分享", style = MaterialTheme.typography.bodyMedium, color = Dim)
                        }
                    }
                    if (account != null) TextAction("退出登录", {
                        Api.logout()
                        onAccountChange()
                    }, Dim)
                }
                if (account == null) GlowButton("登录或注册", onLogin, Modifier.fillMaxWidth())
            }
        }
        item {
            Column(Modifier.fillMaxWidth().glass(RoundedCornerShape(24.dp))) {
                Preference("更换服务器", host) { editServer = true }
                HorizontalDivider(Modifier.padding(horizontal = 20.dp), color = Moon.copy(alpha = .15f))
                Preference("检查更新", "v${BuildConfig.VERSION_NAME}", onCheckUpdates)
            }
        }
        if (account == null) return@LazyColumn
        item {
            Text("我发出的", style = MaterialTheme.typography.titleLarge, color = Moon, modifier = Modifier.padding(top = 8.dp))
        }
        val current = list
        val failure = error
        when {
            failure != null -> item {
                val info = describeError(failure)
                Text(info.message, color = Ember, style = MaterialTheme.typography.bodyLarge)
                when (info.fix) {
                    Fix.LOGIN -> GlowButton("去登录", onLogin, Modifier.fillMaxWidth().padding(top = 16.dp))
                    Fix.RETRY -> GlowButton("重试", { reload++ }, Modifier.fillMaxWidth().padding(top = 16.dp))
                    Fix.NONE -> {}
                }
            }
            current == null -> item {
                Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    if (visible) CircularProgressIndicator()
                }
            }
            current.isEmpty() -> item {
                Text("最近 24 小时内没有发出过文件", style = MaterialTheme.typography.bodyLarge, color = Dim)
            }
            else -> items(current, key = { it.token }) { s ->
                Column(Modifier.fillMaxWidth().panel(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text("${s.count} 个文件", style = MaterialTheme.typography.titleLarge, color = Moon, modifier = Modifier.weight(1f))
                        val views = if (s.maxViews > 0) "${s.viewsUsed}/${s.maxViews}" else "${s.viewsUsed}"
                        Text("已打开 $views 次", style = MaterialTheme.typography.bodyMedium, color = Dim)
                    }
                    Incense(s.expiresAt, visible)
                    Text(s.url, style = MaterialTheme.typography.bodySmall, color = Dim, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Row(Modifier.padding(top = 2.dp)) {
                        TextAction("复制", { context.copyText(s.url) })
                        TextAction("分享", { context.shareText(s.url) })
                        Spacer(Modifier.weight(1f))
                        TextAction("提前销毁", { confirm = s }, Ember)
                    }
                }
            }
        }
    }

    if (editServer) {
        ServerDialog(
            prefs,
            onDone = {
                editServer = false
                onAccountChange()
            },
            onDismiss = { editServer = false },
        )
    }
    confirm?.let { s ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text("提前销毁？") },
            text = { Text("服务器上的文件会立刻删除，对方再打开链接会显示「已销毁」，不能恢复。") },
            confirmButton = {
                TextButton(onClick = {
                    confirm = null
                    scope.launch {
                        try {
                            Api.deleteShare(s.token)
                            reload++
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            Toast.makeText(context, describeError(e).message, Toast.LENGTH_SHORT).show()
                        }
                    }
                }) { Text("销毁", color = Ember) }
            },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("取消") } },
        )
    }
}

@Composable
private fun Preference(label: String, value: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(label, style = MaterialTheme.typography.titleMedium, color = Moon)
        Text(value, Modifier.weight(1f), color = Dim, maxLines = 1, overflow = TextOverflow.Ellipsis,
            textAlign = androidx.compose.ui.text.style.TextAlign.End, style = MaterialTheme.typography.bodyMedium)
        Glyph(Symbol.Chevron, Dim, 16.dp)
    }
}
