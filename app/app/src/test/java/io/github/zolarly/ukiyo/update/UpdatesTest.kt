package io.github.zolarly.ukiyo.update

import java.io.ByteArrayOutputStream
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class UpdatesTest {
    private val hash = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"
    private val manifest = """{"versionCode":10101,"versionName":"1.1.1","size":3,"sha256":"$hash"}"""
    private val release = Release(10101, "1.1.1", 3, hash)

    @Test fun onlyOfferNewerVersions() {
        assertEquals(release, newerRelease(manifest, 10100))
        assertNull(newerRelease(manifest, 10101))
        assertNull(newerRelease(manifest, 10200))
        assertEquals("https://github.com/zolarly/Ukiyo/releases/download/v1.1.1/Ukiyo.apk", release.url)
    }

    @Test fun rejectInvalidManifests() {
        for (bad in listOf(
            manifest.replace("1.1.1", "../other"),
            manifest.replace("10101", "10102"),
            manifest.replace(":3,", ":0,"),
            manifest.replace(":3,", ":268435457,"),
            manifest.replace(hash, "1234"),
        )) {
            assertThrows(IllegalArgumentException::class.java) { newerRelease(bad, 1) }
        }
    }

    @Test fun verifiedCopyPreservesBytesAndReportsProgress() = runBlocking {
        val output = ByteArrayOutputStream()
        var percent = 0
        copyVerified("abc".byteInputStream(), output, release) { percent = it }
        assertEquals("abc", output.toString("UTF-8"))
        assertEquals(100, percent)
    }

    @Test fun rejectTruncatedOversizedOrCorruptDownloads() {
        for (data in listOf("ab", "abcd", "xyz")) {
            assertThrows(IllegalArgumentException::class.java) {
                runBlocking { copyVerified(data.byteInputStream(), ByteArrayOutputStream(), release) {} }
            }
        }
    }
}
