package com.froglounge

import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.URL

/**
 * Controls the Roku TV over the LAN with ECP (External Control Protocol).
 * Finds the Roku by SSDP, then POSTs keypress commands (switch HDMI inputs,
 * go to the Roku home). Requires the box and the Roku TV to be on the same
 * wifi, with "Control by mobile apps" enabled on the Roku. All calls are safe
 * to run off the main thread and never throw.
 */
object RokuControl {

    @Volatile private var base: String? = null // e.g. http://192.168.1.50:8060

    /** Pin the Roku's IP (from config/Setup) so we skip SSDP discovery. */
    fun setBase(ip: String?) {
        if (!ip.isNullOrBlank()) base = "http://" + ip.trim() + ":8060"
    }

    fun discover(): String? {
        base?.let { return it }
        return try {
            val sock = DatagramSocket()
            sock.soTimeout = 1500
            sock.broadcast = true
            val msg = (
                "M-SEARCH * HTTP/1.1\r\n" +
                    "HOST: 239.255.255.250:1900\r\n" +
                    "MAN: \"ssdp:discover\"\r\n" +
                    "ST: roku:ecp\r\n" +
                    "MX: 2\r\n\r\n"
                ).toByteArray()
            val group = InetAddress.getByName("239.255.255.250")
            repeat(3) {
                try { sock.send(DatagramPacket(msg, msg.size, group, 1900)) } catch (_: Exception) {}
            }
            val buf = ByteArray(2048)
            val deadline = System.currentTimeMillis() + 3500
            var found: String? = null
            while (System.currentTimeMillis() < deadline) {
                try {
                    val p = DatagramPacket(buf, buf.size)
                    sock.receive(p)
                    val resp = String(p.data, 0, p.length)
                    if (resp.contains("roku", true) || resp.contains(":8060")) {
                        val m = Regex("LOCATION: *(http://[^\\r\\n ]+)", RegexOption.IGNORE_CASE).find(resp)
                        val loc = m?.groupValues?.get(1)
                        if (loc != null) { found = loc.trimEnd('/'); break }
                    }
                } catch (e: Exception) { break }
            }
            sock.close()
            base = found
            found
        } catch (e: Exception) {
            null
        }
    }

    /** Send an ECP keypress (e.g. InputHDMI1, Home). Returns true on success. */
    fun key(name: String): Boolean {
        val b = discover() ?: return false
        return try {
            val c = URL("$b/keypress/$name").openConnection() as HttpURLConnection
            c.requestMethod = "POST"
            c.connectTimeout = 3000
            c.readTimeout = 3000
            c.doOutput = true
            c.outputStream.use { }
            val ok = c.responseCode in 200..299
            c.disconnect()
            ok
        } catch (e: Exception) {
            false
        }
    }
}
