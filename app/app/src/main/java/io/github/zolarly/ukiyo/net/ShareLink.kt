package io.github.zolarly.ukiyo.net

import okhttp3.HttpUrl.Companion.defaultPort
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

private const val officialHost = "zolarly.site"
private val officialHosts = setOf("8.148.94.53", officialHost, "www.$officialHost")

// 只迁移浮世的旧入口，保留其他自建服务器的地址、端口以及下载票据。
internal fun canonicalUkiyoUrl(value: String): String {
    val url = value.toHttpUrlOrNull() ?: return value
    if (url.host !in officialHosts || url.port != defaultPort(url.scheme)) return value
    return url.newBuilder().scheme("https").host(officialHost).port(443).build().toString()
}

internal fun serverOrigin(value: String) = canonicalUkiyoUrl(value.trim()).trimEnd('/')

data class ShareLink(val server: String, val token: String) {
    val apiUrl get() = "$server/api/shares/$token"
    val url get() = "$server/s/$token"
}

private val linkRe = Regex("""((?i:https?)://[A-Za-z0-9.-]+(?::\d+)?)/s/([A-Za-z0-9_-]{22})(?![A-Za-z0-9_-])""")

// 外部应用也能直接启动 MainActivity，不能把参数中夹带的其他链接当成分享。
internal fun parseAppLink(value: String, publicOrigin: String): ShareLink? {
    val match = linkRe.matchEntire(value.substringBefore('#').substringBefore('?')) ?: return null
    val origin = match.groupValues[1].toHttpUrlOrNull() ?: return null
    val target = publicOrigin.toHttpUrlOrNull() ?: return null
    if (origin.host != target.host) return null
    val port = if (origin.scheme == "http" && origin.port == 80) 443 else origin.port
    if (port != target.port) return null
    return ShareLink(publicOrigin, match.groupValues[2])
}

/** 从任意文字（比如整条微信消息）里找出第一个分享链接。 */
fun findShareLink(text: String): ShareLink? =
    linkRe.find(text)?.let { ShareLink(serverOrigin(it.groupValues[1]), it.groupValues[2]) }
