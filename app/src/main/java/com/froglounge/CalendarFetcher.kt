package com.froglounge

import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Reads today's events from an iCloud *public* calendar link (an .ics / webcal
 * feed Hannah shares — no password needed). Parses non-recurring VEVENTs whose
 * start is today (local) and returns them as {name,time} JSON for the web UI.
 * Best-effort and never throws; recurring events are skipped in this version.
 */
object CalendarFetcher {

    fun fetchTodayJson(link: String): String {
        return try {
            val events = fetchToday(link)
            val arr = JSONArray()
            for (e in events) {
                arr.put(JSONObject().put("name", e.first).put("time", e.second))
            }
            arr.toString()
        } catch (e: Exception) {
            "[]"
        }
    }

    private fun fetchToday(link: String): List<Pair<String, String>> {
        var url = link.trim()
        if (url.isEmpty()) return emptyList()
        if (url.startsWith("webcal://", true)) url = "https://" + url.substring(9)
        if (!url.startsWith("http", true)) return emptyList()

        val raw = httpGet(url) ?: return emptyList()
        // unfold folded lines (continuation lines begin with space or tab)
        val text = raw.replace("\r\n", "\n").replace("\n ", "").replace("\n\t", "")
        val lines = text.split("\n")

        val today = Calendar.getInstance()
        val tY = today.get(Calendar.YEAR); val tM = today.get(Calendar.MONTH); val tD = today.get(Calendar.DAY_OF_MONTH)

        val out = ArrayList<Triple<Long, String, String>>()
        var inEvent = false
        var summary = ""
        var dtStartRaw = ""
        for (line in lines) {
            when {
                line.startsWith("BEGIN:VEVENT") -> { inEvent = true; summary = ""; dtStartRaw = "" }
                line.startsWith("END:VEVENT") -> {
                    if (inEvent && dtStartRaw.isNotEmpty()) {
                        val parsed = parseDt(dtStartRaw)
                        if (parsed != null) {
                            val c = Calendar.getInstance(); c.time = parsed.first
                            if (c.get(Calendar.YEAR) == tY && c.get(Calendar.MONTH) == tM && c.get(Calendar.DAY_OF_MONTH) == tD) {
                                val time = if (parsed.second) "All Day"
                                    else SimpleDateFormat("h:mm a", Locale.getDefault()).format(parsed.first)
                                out.add(Triple(parsed.first.time, summary.ifBlank { "Event" }, time))
                            }
                        }
                    }
                    inEvent = false
                }
                inEvent && line.startsWith("SUMMARY") -> summary = unescape(line.substringAfter(":", ""))
                inEvent && line.startsWith("DTSTART") -> dtStartRaw = line
            }
        }
        out.sortBy { it.first }
        return out.map { Pair(it.second, it.third) }
    }

    /** Returns (date, isAllDay) or null. */
    private fun parseDt(line: String): Pair<Date, Boolean>? {
        return try {
            val value = line.substringAfter(":", "").trim()
            val isDateOnly = line.contains("VALUE=DATE", true) || value.length == 8
            if (isDateOnly) {
                val f = SimpleDateFormat("yyyyMMdd", Locale.US)
                f.timeZone = TimeZone.getDefault()
                Pair(f.parse(value) ?: return null, true)
            } else if (value.endsWith("Z")) {
                val f = SimpleDateFormat("yyyyMMdd'T'HHmmss'Z'", Locale.US)
                f.timeZone = TimeZone.getTimeZone("UTC")
                Pair(f.parse(value) ?: return null, false)
            } else {
                val f = SimpleDateFormat("yyyyMMdd'T'HHmmss", Locale.US)
                f.timeZone = TimeZone.getDefault()
                Pair(f.parse(value) ?: return null, false)
            }
        } catch (e: Exception) {
            null
        }
    }

    private fun unescape(s: String): String =
        s.replace("\\,", ",").replace("\\;", ";").replace("\\n", " ").replace("\\\\", "\\")

    private fun httpGet(urlStr: String): String? {
        return try {
            val c = URL(urlStr).openConnection() as HttpURLConnection
            c.instanceFollowRedirects = true
            c.connectTimeout = 15000
            c.readTimeout = 20000
            c.setRequestProperty("User-Agent", "FrogLounge/1.0")
            val code = c.responseCode
            if (code !in 200..299) { c.disconnect(); return null }
            val txt = BufferedReader(InputStreamReader(c.inputStream, Charsets.UTF_8)).use { it.readText() }
            c.disconnect()
            txt
        } catch (e: Exception) {
            null
        }
    }
}
