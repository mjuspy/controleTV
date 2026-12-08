package com.mjuspy.controletv.tv

import android.content.Context
import android.net.wifi.WifiManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.SocketTimeoutException
import java.net.URL

data class FoundTv(val host: String, val name: String)

object TvDiscovery {

    private const val QUERY =
        "M-SEARCH * HTTP/1.1\r\n" +
            "HOST: 239.255.255.250:1900\r\n" +
            "MAN: \"ssdp:discover\"\r\n" +
            "MX: 2\r\n" +
            "ST: urn:lge-com:service:webos-second-screen:1\r\n\r\n"

    suspend fun search(context: Context): List<FoundTv> = withContext(Dispatchers.IO) {
        val wifi = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        val lock = wifi.createMulticastLock("controle-tv").apply {
            setReferenceCounted(false)
            acquire()
        }
        val replies = LinkedHashMap<String, String?>()
        try {
            DatagramSocket().use { socket ->
                socket.soTimeout = 700
                val group = InetAddress.getByName("239.255.255.250")
                val query = QUERY.toByteArray()
                val buffer = ByteArray(4096)
                val deadline = System.currentTimeMillis() + 3500
                var sent = 0
                while (System.currentTimeMillis() < deadline) {
                    if (sent < 3) {
                        socket.send(DatagramPacket(query, query.size, group, 1900))
                        sent++
                    }
                    val packet = DatagramPacket(buffer, buffer.size)
                    try {
                        socket.receive(packet)
                    } catch (e: SocketTimeoutException) {
                        continue
                    }
                    val text = String(packet.data, 0, packet.length)
                    if (!text.contains("webos", ignoreCase = true) && !text.contains("lge", ignoreCase = true)) continue
                    val ip = packet.address?.hostAddress ?: continue
                    if (ip !in replies) replies[ip] = header(text, "LOCATION")
                }
            }
        } catch (e: IOException) {
            replies.size
        } finally {
            lock.release()
        }
        replies.toFound()
    }

    private fun Map<String, String?>.toFound(): List<FoundTv> =
        map { (ip, location) -> FoundTv(ip, location?.let { friendlyName(it) } ?: "TV LG") }

    private fun header(text: String, name: String): String? =
        text.lineSequence()
            .firstOrNull { it.startsWith("$name:", ignoreCase = true) }
            ?.substringAfter(':')
            ?.trim()

    private fun friendlyName(location: String): String? = runCatching {
        val connection = URL(location).openConnection() as HttpURLConnection
        connection.connectTimeout = 1500
        connection.readTimeout = 1500
        val xml = connection.inputStream.bufferedReader().use { it.readText() }
        connection.disconnect()
        Regex("<friendlyName>(.*?)</friendlyName>", RegexOption.DOT_MATCHES_ALL)
            .find(xml)?.groupValues?.get(1)
            ?.replace("&amp;", "&")?.replace("&lt;", "<")?.replace("&gt;", ">")
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
    }.getOrNull()
}
