package io.github.zolarly.ukiyo.send

import java.io.ByteArrayInputStream
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UploadSizeTest {
    private val mb = 1L shl 20

    @Test
    fun mixedBatchUsesOneLimit() = runBlocking {
        val sizes = listOf(500 * mb, 12 * mb)
        val exact = measureUpload(sizes, 512) { error("known size") }
        assertEquals(512 * mb, exact.bytes)
        assertFalse(exact.overLimit)
        assertTrue(measureUpload(sizes + 1L, 512) { error("known size") }.overLimit)
        assertTrue(measureUpload(sizes, 300) { error("known size") }.overLimit)
    }

    @Test
    fun unknownSizeCountsOnlyUpToFirstExcessByte() = runBlocking {
        val stream = ByteArrayInputStream(ByteArray(100))
        val size = measureUpload(listOf(-1L, mb - 10, -1L), 1) { index ->
            assertEquals(0, index)
            stream
        }
        assertTrue(size.overLimit)
        assertEquals(89, stream.available())
    }

    @Test
    fun unknownSizeCanFitExactly() = runBlocking {
        val size = measureUpload(listOf(mb - 10, -1L), 1) { ByteArrayInputStream(ByteArray(10)) }
        assertEquals(mb, size.bytes)
        assertFalse(size.overLimit)
    }
}
