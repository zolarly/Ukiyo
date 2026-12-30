package io.github.zolarly.ukiyo.update

import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import io.github.zolarly.ukiyo.BuildConfig
import io.github.zolarly.ukiyo.Transfers
import io.github.zolarly.ukiyo.formatSize

@Composable
internal fun UpdateDialog(vm: UpdateViewModel, receivingFiles: () -> Boolean) {
    val context = LocalContext.current
    val state = vm.state
    if (state == UpdateState.Idle) return

    fun notify(message: String) = Toast.makeText(context, message, Toast.LENGTH_LONG).show()
    fun busy(): Boolean {
        if (!Transfers.busy && !receivingFiles()) return false
        notify("文件正在传输，请等完成后再安装")
        return true
    }
    fun install() {
        val apk = (vm.state as? UpdateState.Ready)?.apk ?: return
        if (busy()) return
        if (!apk.isFile) {
            vm.dismiss()
            notify("安装包缓存已清理，请重新检查更新")
            return
        }
        try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", apk)
            context.startActivity(Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            })
        } catch (_: RuntimeException) {
            notify("无法打开系统安装器，请检查系统安装设置")
        }
    }

    val settings = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (context.packageManager.canRequestPackageInstalls()) install()
        else notify("未允许 Ukiyo 安装更新，可以稍后再试")
    }
    val allowed = state is UpdateState.Ready && context.packageManager.canRequestPackageInstalls()
    AlertDialog(
        onDismissRequest = vm::dismiss,
        title = {
            Text(when (state) {
                is UpdateState.Available -> "发现新版本 ${state.release.version}"
                is UpdateState.Downloading -> "正在下载更新"
                is UpdateState.Ready -> "更新已下载"
                is UpdateState.Failed -> "更新未完成"
                UpdateState.Current -> "已是最新版本"
                else -> "正在检查更新"
            })
        },
        text = {
            Text(when (state) {
                is UpdateState.Available -> "当前版本 ${BuildConfig.VERSION_NAME}，安装包 ${formatSize(state.release.size)}。\n安装会关闭 Ukiyo，请先保存收到的文件。"
                is UpdateState.Downloading -> if (state.percent == 100) "正在校验安装包…" else "已下载 ${state.percent}%"
                is UpdateState.Ready -> if (allowed) "校验通过。请在系统安装器中确认更新。"
                    else "校验通过。请在系统设置中允许 Ukiyo 安装应用，返回后确认更新。"
                is UpdateState.Failed -> state.message
                else -> "当前版本 ${BuildConfig.VERSION_NAME}"
            })
        },
        confirmButton = {
            when (state) {
                is UpdateState.Available -> TextButton(onClick = { vm.download(state.release) }) { Text("下载更新") }
                is UpdateState.Ready -> TextButton(onClick = {
                    if (context.packageManager.canRequestPackageInstalls()) {
                        install()
                    } else if (!busy()) {
                        try {
                            settings.launch(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, "package:${context.packageName}".toUri()))
                        } catch (_: RuntimeException) {
                            notify("请在系统设置中允许 Ukiyo 安装未知应用")
                        }
                    }
                }) { Text(if (allowed) "安装更新" else "去授权") }
                is UpdateState.Failed -> TextButton(onClick = {
                    vm.dismiss()
                    vm.checkForUpdates()
                }) { Text("重试") }
                else -> TextButton(onClick = vm::dismiss) { Text(if (state == UpdateState.Current) "知道了" else "取消") }
            }
        },
        dismissButton = {
            if (state is UpdateState.Available || state is UpdateState.Ready || state is UpdateState.Failed) {
                TextButton(onClick = vm::dismiss) { Text("稍后再说") }
            }
        },
    )
}
