package com.froglounge

import android.util.Base64
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom

/**
 * Spotify Authorization Code + PKCE (no client secret). The authorize page is
 * shown in the WebView; the froglounge://callback redirect is caught natively,
 * and the code is exchanged for tokens here. Tokens are handed to the web UI,
 * which then calls the Spotify Web API directly (it allows CORS with a token).
 */
object SpotifyAuth {

    data class Tokens(val access: String, val refresh: String, val expiresAt: Long)

    fun makeVerifier(): String {
        val chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-._~"
        val sr = SecureRandom()
        val sb = StringBuilder()
        repeat(64) { sb.append(chars[sr.nextInt(chars.length)]) }
        return sb.toString()
    }

    private fun challenge(verifier: String): String {
        val d = MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII))
        return Base64.encodeToString(d, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)
    }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    fun authorizeUrl(verifier: String): String {
        val ch = challenge(verifier)
        return "https://accounts.spotify.com/authorize?client_id=${Config.SPOTIFY_CLIENT_ID}" +
            "&response_type=code&redirect_uri=${enc(Config.SPOTIFY_REDIRECT)}" +
            "&code_challenge_method=S256&code_challenge=$ch&scope=${enc(Config.SPOTIFY_SCOPES)}"
    }

    private fun form(params: Map<String, String>): String =
        params.entries.joinToString("&") { enc(it.key) + "=" + enc(it.value) }

    private fun postToken(body: String): JSONObject? {
        return try {
            val c = URL("https://accounts.spotify.com/api/token").openConnection() as HttpURLConnection
            c.requestMethod = "POST"
            c.doOutput = true
            c.connectTimeout = 15000
            c.readTimeout = 20000
            c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
            OutputStreamWriter(c.outputStream, Charsets.UTF_8).use { it.write(body) }
            val code = c.responseCode
            val s = if (code in 200..299) c.inputStream else (c.errorStream ?: c.inputStream)
            val txt = BufferedReader(InputStreamReader(s, Charsets.UTF_8)).use { it.readText() }
            c.disconnect()
            if (code in 200..299) JSONObject(txt) else null
        } catch (e: Exception) {
            null
        }
    }

    fun exchange(code: String, verifier: String): Tokens? {
        val o = postToken(
            form(
                mapOf(
                    "grant_type" to "authorization_code",
                    "code" to code,
                    "redirect_uri" to Config.SPOTIFY_REDIRECT,
                    "client_id" to Config.SPOTIFY_CLIENT_ID,
                    "code_verifier" to verifier
                )
            )
        ) ?: return null
        return toTokens(o, null)
    }

    fun refresh(refreshToken: String): Tokens? {
        val o = postToken(
            form(
                mapOf(
                    "grant_type" to "refresh_token",
                    "refresh_token" to refreshToken,
                    "client_id" to Config.SPOTIFY_CLIENT_ID
                )
            )
        ) ?: return null
        return toTokens(o, refreshToken)
    }

    private fun toTokens(o: JSONObject, fallbackRefresh: String?): Tokens {
        val access = o.optString("access_token")
        val refresh = o.optString("refresh_token", fallbackRefresh ?: "")
        val exp = o.optLong("expires_in", 3600L)
        return Tokens(access, refresh, System.currentTimeMillis() + (exp - 60) * 1000)
    }
}
