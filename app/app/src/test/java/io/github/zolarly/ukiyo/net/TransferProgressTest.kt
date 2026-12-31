package io.github.zolarly.ukiyo.net

import org.junit.Assert.assertEquals
import org.junit.Test

class TransferProgressTest {
    @Test
    fun throttlesIntermediateUpdatesAndFlushesFinalBytes() {
        var time = 0L
        val values = mutableListOf<Long>()
        val progress = TransferProgress(120L, { values.add(it) }) { time }
        time = 199_000_000L
        progress.report(170L)
        time = 200_000_000L
        progress.report(220L)
        progress.report(240L)
        progress.report(250L, finished = true)
        assertEquals(listOf(120L, 220L, 250L), values)
    }

    @Test
    fun shortTransferStillReportsCompletionOnce() {
        val values = mutableListOf<Long>()
        val progress = TransferProgress(0L, { values.add(it) }) { 0L }
        progress.report(42L)
        progress.report(42L, finished = true)
        progress.report(42L, finished = true)
        assertEquals(listOf(0L, 42L), values)
    }
}
