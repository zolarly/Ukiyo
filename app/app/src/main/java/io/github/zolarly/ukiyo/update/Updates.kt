package io.github.zolarly.ukiyo.update

import android.content.Context
import android.content.pm.PackageManager
import io.github.zolarly.ukiyo.BuildConfig
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.coroutines.executeAsync
import org.json.JSONObject

// 发布源与用户可修改的文件服务器分开，更新请求不携带登录令牌。
private const val RELEASES = "https://github.com/zolarly/Ukiyo/releases"
private val client = OkHttpClient.Builder()
    .followSslRedirects(false)
    .readTimeout(30, TimeUnit.SECONDS)
    .build()

internal data class Release(val code: Int, val version: String, val size: Long, val sha256: String) {
    val url get() = "$RELEASES/download/v$version/Ukiyo.apk"
}

internal fun newerRelease(text: String, installed: Int): Release? {
    val json = JSONObject(text)
    val version = json.getString("versionName")
    require(version.matches(Regex("""[1-9][0-9]{0,4}(\.(0|[1-9][0-9]?)){2}""")))
    val (major, minor, patch) = version.split('.').map(String::toInt)
    val code = major * 10000 + minor * 100 + patch
    require(json.getLong("versionCode") == code.toLong())
    val size = json.getLong("size")
    require(size in 1..(256L shl 20))
    val hash = json.getString("sha256")
    require(hash.matches(Regex("[0-9a-f]{64}")))
    return if (code > installed) Release(code, version, size, hash) else null
}

internal suspend fun checkRelease(): Release? = withContext(Dispatchers.IO) {
    val request = Request.Builder().url("$RELEASES/latest/download/ukiyo.json").build()
    client.newCall(request).executeAsync().use { response ->
        check(response.isSuccessful)
        val source = response.body.source()
        require(!source.request(8193))
        newerRelease(source.readUtf8(), BuildConfig.VERSION_CODE)
    }
}

internal suspend fun downloadUpdate(context: Context, release: Release, progress: (Int) -> Unit): File =
    withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        val apk = File.createTempFile("Ukiyo-", ".apk", dir)
        try {
            val request = Request.Builder().url(release.url).build()
            client.newCall(request).executeAsync().use { response ->
                check(response.isSuccessful)
                apk.outputStream().use { output ->
                    copyVerified(response.body.byteStream(), output, release, progress)
                }
            }
            verifyPackage(context, apk, release)
            apk
        } catch (e: Exception) {
            apk.delete()
            throw e
        }
    }

internal suspend fun copyVerified(input: InputStream, output: OutputStream, release: Release, progress: (Int) -> Unit) {
    val digest = MessageDigest.getInstance("SHA-256")
    val buffer = ByteArray(64 * 1024)
    var total = 0L
    while (true) {
        currentCoroutineContext().ensureActive()
        val count = input.read(buffer)
        if (count == -1) break
        total += count
        require(total <= release.size)
        digest.update(buffer, 0, count)
        output.write(buffer, 0, count)
        progress((100 * total / release.size).toInt())
    }
    require(total == release.size && digest.digest().toHexString() == release.sha256)
}

@Suppress("DEPRECATION")
internal fun verifyPackage(context: Context, apk: File, release: Release) {
    val pm = context.packageManager
    val flags = PackageManager.GET_SIGNING_CERTIFICATES
    val candidate = requireNotNull(pm.getPackageArchiveInfo(apk.path, flags))
    require(candidate.packageName == context.packageName)
    require(candidate.longVersionCode == release.code.toLong() && release.code > BuildConfig.VERSION_CODE)
    require(candidate.versionName == release.version)
    val installed = pm.getPackageInfo(context.packageName, flags)
    val trusted = requireNotNull(installed.signingInfo).apkContentsSigners.toSet()
    require(trusted.isNotEmpty() && trusted == candidate.signingInfo?.apkContentsSigners?.toSet())
}
