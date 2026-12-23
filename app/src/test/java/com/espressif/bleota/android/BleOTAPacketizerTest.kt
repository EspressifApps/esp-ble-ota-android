package com.espressif.bleota.android

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream

class BleOTAPacketizerTest {
    @Test
    fun packetSizeUsesNegotiatedMtu() {
        val expected = mapOf(
            203 to 200,
            247 to 244,
            465 to 462,
            466 to 463,
            491 to 488,
            500 to 497,
        )

        expected.forEach { (mtu, packetSize) ->
            assertEquals("MTU $mtu", packetSize, BleOTAPacketizer.packetSizeForMtu(mtu))
        }
    }

    @Test
    fun reportedMtusProducePacketsThatFitAndReconstructSector() {
        val sector = ByteArray(4096) { (it * 31).toByte() }
        val expectedPayloads = mapOf(
            203 to List(20) { 197 } + 156,
            247 to List(16) { 241 } + listOf(239, 1),
            465 to List(8) { 459 } + 424,
            466 to List(8) { 460 } + 416,
            491 to List(8) { 485 } + 216,
        )

        expectedPayloads.forEach { (mtu, payloads) ->
            assertSectorPackets(sector, 0x1234, mtu, payloads)
        }
    }

    @Test
    fun finalPacketReservesCrcSpaceAtEveryMtuBoundary() {
        for (mtu in BleOTAPacketizer.DEFAULT_MTU..517) {
            val packetSize = BleOTAPacketizer.packetSizeForMtu(mtu)
            val maxPayloadSize = packetSize - BleOTAPacketizer.OTA_HEADER_SIZE
            val maxLastPayloadSize = maxPayloadSize - BleOTAPacketizer.OTA_CRC_SIZE
            val sizes = listOf(
                1,
                maxLastPayloadSize,
                maxLastPayloadSize + 1,
                maxPayloadSize,
                maxPayloadSize + 1,
                4096,
            ).filter { it > 0 }.distinct()

            sizes.forEach { size ->
                val sector = ByteArray(size) { (it * 17).toByte() }
                assertSectorPackets(sector, 0xabcd, mtu)
            }
        }
    }

    private fun assertSectorPackets(
        sector: ByteArray,
        sectorIndex: Int,
        mtu: Int,
        expectedPayloads: List<Int>? = null,
    ) {
        val packetSize = BleOTAPacketizer.packetSizeForMtu(mtu)
        val packets = BleOTAPacketizer.packetizeSector(sector, sectorIndex, packetSize)
        val restored = ByteArrayOutputStream()

        assertTrue("MTU $mtu produced no packets", packets.isNotEmpty())
        if (expectedPayloads != null) {
            assertEquals("MTU $mtu payload sizes", expectedPayloads, packets.map { packet ->
                val last = packet[BleOTAPacketizer.OTA_HEADER_SIZE - 1].toInt() == -1
                packet.size - BleOTAPacketizer.OTA_HEADER_SIZE -
                    if (last) BleOTAPacketizer.OTA_CRC_SIZE else 0
            })
        }

        packets.forEachIndexed { index, packet ->
            assertTrue("MTU $mtu packet $index is ${packet.size} bytes", packet.size <= packetSize)
            assertEquals(sectorIndex and 0xff, packet[0].toInt() and 0xff)
            assertEquals(sectorIndex shr 8 and 0xff, packet[1].toInt() and 0xff)

            val last = packet[2].toInt() == -1
            assertEquals("MTU $mtu packet $index last marker", index == packets.lastIndex, last)
            if (!last) {
                assertEquals(index and 0xff, packet[2].toInt() and 0xff)
            }

            val payloadSize = packet.size - BleOTAPacketizer.OTA_HEADER_SIZE -
                if (last) BleOTAPacketizer.OTA_CRC_SIZE else 0
            assertTrue("MTU $mtu packet $index has no firmware data", payloadSize > 0)
            restored.write(packet, BleOTAPacketizer.OTA_HEADER_SIZE, payloadSize)

            if (last) {
                val crcOffset = packet.size - BleOTAPacketizer.OTA_CRC_SIZE
                val receivedCrc = (packet[crcOffset].toInt() and 0xff) or
                    ((packet[crcOffset + 1].toInt() and 0xff) shl 8)
                assertEquals(EspCRC16.crc(sector), receivedCrc)
            }
        }

        assertArrayEquals("MTU $mtu did not reconstruct the sector", sector, restored.toByteArray())
    }
}
