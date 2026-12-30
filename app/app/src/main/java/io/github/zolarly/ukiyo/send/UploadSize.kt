package io.github.zolarly.ukiyo.send

import java.io.InputStream
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

data class UploadSize(val bytes: Long, val limitMB: Long) {
    val overLimit = bytes > (limitMB shl 20)
}

// 先加总相册给出的大小。仅当相册没提供大小时才读流计数，超限就停。
internal suspend fun measureUpload(
    sizes: List<Long>,
    limitMB: Long,
    open: (Int) -> InputStream,
): UploadSize {
    val limit = limitMB shl 20
    var total = sizes.sumOf { it.coerceAtLeast(0) }
    for ((index, size) in sizes.withIndex()) {
        if (total > limit) break
        if (size >= 0) continue
        open(index).use { input ->
            val buffer = ByteArray(64 * 1024)
            while (total <= limit) {
                currentCoroutineContext().ensureActive()
                val count = input.read(buffer, 0, minOf(buffer.size.toLong(), limit - total + 1).toInt())
                if (count < 0) break
                total += count
            }
        }
    }
    return UploadSize(total, limitMB)
}
