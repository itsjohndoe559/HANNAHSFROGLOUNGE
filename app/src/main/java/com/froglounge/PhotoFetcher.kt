package com.froglounge

import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

/**
 * Pulls image URLs from an iCloud Shared Album ("Public Website" link).
 * This has to run natively (not in the WebView) because iCloud's shared-stream
 * endpoints do not send CORS headers. Everything is wrapped so it can only ever
 * return a list (possibly empty) and never throw into the UI.
 */
object PhotoFetcher {

    data class Resp(val code: Int, val host: String?, val body: String)

    private fun post(urlStr: String, json: String): Resp {
        val url = URL(urlStr)
        val c = url.openConnection() as HttpURLConnection
        c.requestMethod = "POST"
        c.instanceFollowRedirects = false
        c.connectTimeout = 15000
        c.readTimeout = 20000
        c.doOutput = true
        c.setRequestProperty("Content-Type", "text/plain")
        c.setRequestProperty("Origin", "https://www.icloud.com")
        c.setRequestProperty("Referer", "https://www.icloud.com/")
        OutputStreamWriter(c.outputStream, Charsets.UTF_8).use { it.write(json) }
        val code = c.responseCode
        val mmeHost = c.getHeaderField("X-Apple-MMe-Host")
        val stream = if (code in 200..299) c.inputStream else (c.errorStream ?: c.inputStream)
        val body = BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { it.readText() }
        c.disconnect()
        return Resp(code, mmeHost, body)
    }

    fun fetchUrls(token: String): List<String> {
        if (token.isBlank()) return emptyList()
        return try {
            var host = "p01-sharedstreams.icloud.com"
            val base = "https://%s/$token/sharedstreams"
            // 1. resolve the correct partition host
            val r1 = post(String.format(base, host) + "/webstream", "{\"streamCtAg\":null}")
            if (r1.code == 330) {
                val h = r1.host ?: runCatching { JSONObject(r1.body).optString("X-Apple-MMe-Host") }.getOrNull()
                if (!h.isNullOrBlank()) host = h
            }
            // 2. webstream -> photos
            val wsBody = post(String.format(base, host) + "/webstream", "{\"streamCtAg\":null}").body
            val photos = JSONObject(wsBody).optJSONArray("photos") ?: return emptyList()
            if (photos.length() == 0) return emptyList()
            val guids = JSONArray()
            val chosen = LinkedHashMap<String, String>() // guid -> checksum (largest derivative)
            for (i in 0 until photos.length()) {
                val p = photos.getJSONObject(i)
                val guid = p.optString("photoGuid")
                if (guid.isBlank()) continue
                val derivs = p.optJSONObject("derivatives") ?: continue
                var bestChecksum: String? = null
                var bestSize = -1L
                val keys = derivs.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val d = derivs.optJSONObject(k) ?: continue
                    val sz = d.optString("fileSize", "0").toLongOrNull() ?: 0L
                    val cs = d.optString("checksum")
                    if (cs.isNotBlank() && sz > bestSize) { bestSize = sz; bestChecksum = cs }
                }
                if (bestChecksum != null) { guids.put(guid); chosen[guid] = bestChecksum }
            }
            if (chosen.isEmpty()) return emptyList()
            // 3. webasseturls -> signed URLs
            val auBody = post(
                String.format(base, host) + "/webasseturls",
                JSONObject().put("photoGuids", guids).toString()
            ).body
            val au = JSONObject(auBody)
            val items = au.optJSONObject("items") ?: return emptyList()
            val locations = au.optJSONObject("locations") ?: return emptyList()
            val urls = ArrayList<String>()
            for ((_, checksum) in chosen) {
                val item = items.optJSONObject(checksum) ?: continue
                val loc = locations.optJSONObject(item.optString("url_location")) ?: continue
                val scheme = loc.optString("scheme", "https")
                val hostArr = loc.optJSONArray("hosts") ?: continue
                if (hostArr.length() == 0) continue
                urls.add(scheme + "://" + hostArr.getString(0) + item.optString("url_path"))
            }
            urls
        } catch (_: Exception) {
            emptyList()
        }
    }
}
