package com.mjuspy.controletv.tv

import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress

object WakeOnLan {

    fun send(macs: List<String>, host: String?) {
        val packets = macs.mapNotNull { packet(it) }
        if (packets.isEmpty()) return
        val targets = buildList {
            add("255.255.255.255")
            host?.let { subnetBroadcast(it) }?.let { add(it) }
        }.mapNotNull { runCatching { InetAddress.getByName(it) }.getOrNull() }

        runCatching {
            DatagramSocket().use { socket ->
                socket.broadcast = true
                repeat(3) {
                    for (data in packets) {
                        for (target in targets) {
                            for (port in intArrayOf(9, 7)) {
                                runCatching { socket.send(DatagramPacket(data, data.size, target, port)) }
                            }
                        }
                    }
                    Thread.sleep(120)
                }
            }
        }
    }

    private fun packet(mac: String): ByteArray? {
        val hex = mac.replace(Regex("[^0-9A-Fa-f]"), "")
        if (hex.length != 12) return null
        val address = ByteArray(6) { hex.substring(it * 2, it * 2 + 2).toInt(16).toByte() }
        return ByteArray(6 + 16 * 6) { i -> if (i < 6) 0xFF.toByte() else address[(i - 6) % 6] }
    }

    private fun subnetBroadcast(host: String): String? {
        val parts = host.split('.')
        return if (parts.size == 4) "${parts[0]}.${parts[1]}.${parts[2]}.255" else null
    }
}
