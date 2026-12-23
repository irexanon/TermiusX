package com.termiusx.monitor

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress

object WakeOnLanSender {

    /**
     * Builds the standard 102-byte Wake-on-LAN magic packet:
     * 6 bytes of 0xFF followed by the 6-byte target MAC repeated 16 times.
     */
    fun buildMagicPacket(macAddress: String): ByteArray {
        val macBytes = ServerOpsParsers.parseMacBytes(macAddress)
            ?: throw IllegalArgumentException("Invalid MAC address. Expected format like AA:BB:CC:DD:EE:FF.")
        val packet = ByteArray(6 + 16 * 6)
        for (i in 0 until 6) {
            packet[i] = 0xFF.toByte()
        }
        for (i in 0 until 16) {
            System.arraycopy(macBytes, 0, packet, 6 + i * 6, 6)
        }
        return packet
    }

    suspend fun send(config: WolHostConfig): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val normalizedMac = ServerOpsParsers.normalizeMacAddress(config.macAddress)
                ?: throw IllegalArgumentException("Invalid MAC address. Expected format like AA:BB:CC:DD:EE:FF.")
            val targetHost = config.broadcastIp.trim().ifBlank { "255.255.255.255" }
            val port = config.port.takeIf { it in 1..65535 } ?: 9
            val bytes = buildMagicPacket(normalizedMac)
            val address = InetAddress.getByName(targetHost)

            DatagramSocket().use { socket ->
                socket.broadcast = true
                // Send twice for reliability over UDP/Wi-Fi
                val datagram = DatagramPacket(bytes, bytes.size, address, port)
                socket.send(datagram)
                socket.send(datagram)
            }
            "Magic packet sent to $normalizedMac ($targetHost:$port)"
        }
    }
}
