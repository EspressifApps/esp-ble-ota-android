package com.espressif.bleota.android

import org.junit.Assert.assertEquals
import org.junit.Test
import java.text.DecimalFormatSymbols

class TransferProgressTest {
    @Test
    fun smallFirmwareCompletesOnFirstAck() {
        assertEquals(0, TransferProgress.confirmedBytes(0, 256))
        assertEquals(256, TransferProgress.confirmedBytes(1, 256))
    }

    @Test
    fun fullSectorsCountOnlyFirmwareBytes() {
        assertEquals(4096, TransferProgress.confirmedBytes(1, 8192))
        assertEquals(8192, TransferProgress.confirmedBytes(2, 8192))
        assertEquals(50, TransferProgress.percent(4096, 8192))
    }

    @Test
    fun partialLastSectorDoesNotRoundUpEarly() {
        val total = 8193
        assertEquals(99, TransferProgress.percent(TransferProgress.confirmedBytes(2, total), total))
        assertEquals(total, TransferProgress.confirmedBytes(3, total))
        assertEquals(100, TransferProgress.percent(total, total))
    }

    @Test
    fun resyncAndRestartUseAbsoluteOffsets() {
        val positions = listOf(0, 1, 2, 1, 2, 3, 0)
        assertEquals(
            listOf(0, 4096, 8192, 4096, 8192, 10000, 0),
            positions.map { TransferProgress.confirmedBytes(it, 10000) }
        )
    }

    @Test
    fun boundsAndLargeFilesDoNotOverflow() {
        assertEquals(0, TransferProgress.confirmedBytes(-1, 123))
        assertEquals(123, TransferProgress.confirmedBytes(Int.MAX_VALUE, 123))
        assertEquals(0, TransferProgress.percent(0, 0))
        assertEquals(0, TransferProgress.percent(-1, 123))
        assertEquals(100, TransferProgress.percent(124, 123))
        assertEquals(99, TransferProgress.percent(Int.MAX_VALUE - 1, Int.MAX_VALUE))
    }

    @Test
    fun sizesUseAtMostTwoDecimalPlaces() {
        val separator = DecimalFormatSymbols.getInstance().decimalSeparator
        assertEquals("0 B", TransferProgress.formatSize(0))
        assertEquals("1023 B", TransferProgress.formatSize(1023))
        assertEquals("1 KB", TransferProgress.formatSize(1024))
        assertEquals("1${separator}25 KB", TransferProgress.formatSize(1280))
        assertEquals("1 MB", TransferProgress.formatSize(1024 * 1024))
        assertEquals("1${separator}33 MB", TransferProgress.formatSize(1394606))
    }
}
