package io.github.zolarly.ukiyo.update

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.zolarly.ukiyo.Prefs
import java.io.File
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch

internal sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object Current : UpdateState
    data class Available(val release: Release) : UpdateState
    class Downloading : UpdateState {
        var percent by mutableIntStateOf(0)
    }
    data class Ready(val apk: File) : UpdateState
    data class Failed(val message: String) : UpdateState
}

internal class UpdateViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = Prefs(app)
    private var job: Job? = null
    var state by mutableStateOf<UpdateState>(UpdateState.Idle)
        private set

    fun checkForUpdates(automatic: Boolean = false) {
        if (state != UpdateState.Idle) return
        val now = System.currentTimeMillis()
        if (automatic && now - prefs.lastUpdateCheck in 0 until TimeUnit.DAYS.toMillis(1)) return
        if (job?.isActive == true) {
            // 手动检查可以接着用后台正在进行的请求。
            if (!automatic) state = UpdateState.Checking
            return
        }
        if (!automatic) state = UpdateState.Checking
        job = viewModelScope.launch {
            try {
                val release = checkRelease()
                prefs.lastUpdateCheck = now
                if (release != null) state = UpdateState.Available(release)
                else if (state == UpdateState.Checking) state = UpdateState.Current
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                ensureActive()
                if (state == UpdateState.Checking) {
                    state = UpdateState.Failed("无法获取发布信息，请确认网络能访问 GitHub 且已有正式版本。")
                }
            }
        }
    }

    fun download(release: Release) {
        val downloading = UpdateState.Downloading()
        state = downloading
        job = viewModelScope.launch {
            try {
                val apk = downloadUpdate(getApplication(), release) { downloading.percent = it }
                state = UpdateState.Ready(apk)
            } catch (e: CancellationException) {
                throw e
            } catch (_: IllegalArgumentException) {
                ensureActive()
                state = UpdateState.Failed("安装包校验失败，请确认当前版本和更新包使用同一签名。")
            } catch (_: Exception) {
                ensureActive()
                state = UpdateState.Failed("下载失败，请检查网络和剩余存储空间。")
            }
        }
    }

    fun dismiss() {
        job?.cancel()
        (state as? UpdateState.Ready)?.apk?.delete()
        state = UpdateState.Idle
    }
}
