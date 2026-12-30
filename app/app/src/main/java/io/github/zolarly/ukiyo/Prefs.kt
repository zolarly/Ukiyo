package io.github.zolarly.ukiyo

import android.content.Context
import androidx.core.content.edit
import io.github.zolarly.ukiyo.net.Tokens
import io.github.zolarly.ukiyo.net.serverOrigin

class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("ukiyo", Context.MODE_PRIVATE)

    init {
        // 同一台服务器换用域名，升级时保留登录状态。
        sp.getString("server", null)?.let { old ->
            val migrated = serverOrigin(old)
            if (migrated != old) sp.edit { putString("server", migrated) }
        }
    }

    var server: String
        get() = sp.getString("server", null) ?: BuildConfig.DEFAULT_SERVER
        set(value) {
            val v = serverOrigin(value)
            if (v != server) clearLogin()
            sp.edit { putString("server", v) }
        }

    val access get() = sp.getString("access", null)
    val refresh get() = sp.getString("refresh", null)
    val username get() = sp.getString("username", null)
    val loggedIn get() = refresh != null

    var lastUpdateCheck: Long
        get() = sp.getLong("lastUpdateCheck", 0)
        set(value) = sp.edit { putLong("lastUpdateCheck", value) }

    fun saveLogin(t: Tokens) = sp.edit {
        putString("access", t.access)
        putString("refresh", t.refresh)
        putString("username", t.username)
    }

    fun clearLogin() = sp.edit {
        remove("access")
        remove("refresh")
        remove("username")
    }
}
