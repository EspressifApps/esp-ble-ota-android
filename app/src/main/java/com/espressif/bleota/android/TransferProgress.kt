package com.espressif.bleota.android

import java.text.DecimalFormat

internal object TransferProgress {
    const val SECTOR_SIZE = 4096

    // The next sector index is also the number of sectors the device has accepted.
    fun confirmedBytes(nextSector: Int, totalBytes: Int): Int =
        (nextSector.toLong() * SECTOR_SIZE).coerceIn(0L, totalBytes.toLong()).toInt()

    fun percent(transferredBytes: Int, totalBytes: Int): Int {
        if (totalBytes <= 0) return 0
        return (transferredBytes.coerceIn(0, totalBytes) * 100L / totalBytes).toInt()
    }

    fun formatSize(bytes: Int): String = when {
        bytes < 1024 -> "$bytes B"
        bytes < 1024 * 1024 -> "${DecimalFormat("0.##").format(bytes / 1024.0)} KB"
        else -> "${DecimalFormat("0.##").format(bytes / (1024.0 * 1024))} MB"
    }
}
