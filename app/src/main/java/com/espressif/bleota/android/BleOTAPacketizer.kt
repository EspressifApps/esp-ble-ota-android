package com.espressif.bleota.android

internal object BleOTAPacketizer {
    const val ATT_HEADER_SIZE = 3
    const val OTA_HEADER_SIZE = 3
    const val OTA_CRC_SIZE = 2
    const val DEFAULT_MTU = 23

    fun packetSizeForMtu(mtu: Int): Int {
        return mtu.coerceAtLeast(DEFAULT_MTU) - ATT_HEADER_SIZE
    }

    fun packetizeSector(sector: ByteArray, sectorIndex: Int, packetSize: Int): List<ByteArray> {
        require(packetSize >= OTA_HEADER_SIZE + OTA_CRC_SIZE + 1) {
            "packetSize must leave room for OTA header, CRC and firmware data"
        }

        val packets = ArrayList<ByteArray>()
        val maxPayloadSize = packetSize - OTA_HEADER_SIZE
        val maxLastPayloadSize = maxPayloadSize - OTA_CRC_SIZE
        val sectorCrc = EspCRC16.crc(sector)
        var offset = 0
        var sequence = 0

        while (offset < sector.size) {
            val remaining = sector.size - offset
            val read = if (remaining <= maxLastPayloadSize) {
                remaining
            } else {
                minOf(maxPayloadSize, remaining - 1)
            }
            val last = read == remaining
            val length = read + OTA_HEADER_SIZE + if (last) OTA_CRC_SIZE else 0
            val packet = ByteArray(length).also {
                it[0] = (sectorIndex and 0xff).toByte()
                it[1] = (sectorIndex shr 8 and 0xff).toByte()
                it[2] = (if (last) -1 else sequence).toByte()
            }
            System.arraycopy(sector, offset, packet, OTA_HEADER_SIZE, read)
            if (last) {
                packet[length - OTA_CRC_SIZE] = (sectorCrc and 0xff).toByte()
                packet[length - 1] = (sectorCrc shr 8 and 0xff).toByte()
            }

            packets.add(packet)
            offset += read
            sequence = if (last) -1 else sequence + 1
        }

        return packets
    }
}
