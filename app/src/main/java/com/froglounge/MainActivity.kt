package com.froglounge

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import org.json.JSONArray
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter

/**
 * The launcher is a full-screen WebView rendering the Frog Lounge dashboard
 * (assets/dashboard/index.html). FrogBridge lets the page launch apps, switch
 * inputs, run the iCloud photo slideshow, and connect Spotify (PKCE auth, with
 * the froglounge:// redirect caught here). Crashes are shown on screen so they
 * can be photographed (no adb to the TV box).
 */
class MainActivity : AppCompatActivity() {

    private var web: WebView? = null
    private val prefs by lazy { getSharedPreferences("frog", Context.MODE_PRIVATE) }
    private val dashboardUrl = "file:///android_asset/dashboard/index.html"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val crash = File(filesDir, FrogApp.CRASH_FILE)
        if (crash.exists()) {
            val txt = try { crash.readText() } catch (e: Exception) { e.toString() }
            try { crash.delete() } catch (_: Exception) {}
            showCrash(txt)
            return
        }
        try {
            setupWeb()
        } catch (e: Throwable) {
            showCrash(stackOf(e))
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun setupWeb() {
        val w = WebView(this)
        web = w
        RokuControl.setBase((prefs.getString("roku_ip", "") ?: "").ifBlank { Config.ROKU_IP })
        w.setBackgroundColor(Color.parseColor("#06130d"))
        w.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            mediaPlaybackRequiresUserGesture = false
            cacheMode = WebSettings.LOAD_DEFAULT
            allowFileAccess = true
            userAgentString = userAgentString.replace("; wv", "")
        }
        w.isFocusableInTouchMode = true
        w.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                return handleUrl(request?.url?.toString())
            }

            @Deprecated("Deprecated in Java")
            override fun shouldOverrideUrlLoading(view: WebView?, url: String?): Boolean {
                return handleUrl(url)
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                if (url != null && url.startsWith("file:")) {
                    loadPhotos()
                    loadSpotify()
                    loadCalendar()
                }
            }
        }
        w.addJavascriptInterface(Bridge(), "FrogBridge")
        setContentView(w)
        w.loadUrl(dashboardUrl)
        w.requestFocus()
    }

    /** Catch the Spotify PKCE redirect; let every other URL load normally. */
    private fun handleUrl(url: String?): Boolean {
        if (url == null) return false
        if (!url.startsWith(Config.SPOTIFY_REDIRECT)) return false
        val uri = Uri.parse(url)
        val code = uri.getQueryParameter("code")
        val verifier = prefs.getString("sp_verifier", null)
        if (code != null && verifier != null) {
            Thread {
                val t = SpotifyAuth.exchange(code, verifier)
                if (t != null) saveTokens(t)
                runOnUiThread { web?.loadUrl(dashboardUrl) }
            }.start()
        } else {
            runOnUiThread { web?.loadUrl(dashboardUrl) }
        }
        return true
    }

    private fun saveTokens(t: SpotifyAuth.Tokens) {
        prefs.edit()
            .putString("sp_access", t.access)
            .putString("sp_refresh", t.refresh)
            .putLong("sp_exp", t.expiresAt)
            .apply()
    }

    private fun albumToken(): String {
        val saved = (prefs.getString("album_link", "") ?: "").trim()
        val raw = if (saved.isNotBlank()) saved else Config.ICLOUD_ALBUM_TOKEN.trim()
        return if (raw.contains("#")) raw.substringAfterLast("#").trim() else raw
    }

    private fun loadPhotos() {
        val token = albumToken()
        if (token.isBlank()) return
        Thread {
            val urls = PhotoFetcher.fetchUrls(token)
            if (urls.isEmpty()) return@Thread
            val arr = JSONArray(urls).toString()
            runOnUiThread {
                web?.evaluateJavascript("window.FrogPhotos && window.FrogPhotos($arr);", null)
            }
        }.start()
    }

    private fun loadCalendar() {
        val link = (prefs.getString("cal_link", "") ?: "").trim().ifBlank { Config.CALENDAR_URL.trim() }
        if (link.isBlank()) return
        Thread {
            val json = CalendarFetcher.fetchTodayJson(link)
            runOnUiThread {
                web?.evaluateJavascript("window.FrogAgenda && window.FrogAgenda($json);", null)
            }
        }.start()
    }

    private fun loadSpotify() {
        val access = prefs.getString("sp_access", null)
        val refresh = prefs.getString("sp_refresh", null)
        val exp = prefs.getLong("sp_exp", 0L)
        if (access == null && refresh == null) return
        Thread {
            var token = access
            if ((token == null || System.currentTimeMillis() > exp) && refresh != null) {
                val t = SpotifyAuth.refresh(refresh)
                if (t != null) { saveTokens(t); token = t.access }
            }
            val tk = token ?: return@Thread
            runOnUiThread {
                web?.evaluateJavascript("window.FrogSpotify && window.FrogSpotify('$tk');", null)
            }
        }.start()
    }

    inner class Bridge {
        @JavascriptInterface
        fun launchApp(name: String, pkgsCsv: String) {
            runOnUiThread { tryLaunch(name, pkgsCsv) }
        }

        @JavascriptInterface
        fun connectSpotify() {
            val v = SpotifyAuth.makeVerifier()
            prefs.edit().putString("sp_verifier", v).apply()
            val url = SpotifyAuth.authorizeUrl(v)
            runOnUiThread { web?.loadUrl(url) }
        }

        @JavascriptInterface
        fun spotifyRefresh() {
            loadSpotify()
        }

        @JavascriptInterface
        fun saveConfig(album: String, cal: String, roku: String) {
            prefs.edit()
                .putString("album_link", album.trim())
                .putString("cal_link", cal.trim())
                .putString("roku_ip", roku.trim())
                .apply()
            RokuControl.setBase(roku.trim().ifBlank { Config.ROKU_IP })
            runOnUiThread {
                toast("Saved")
                loadPhotos()
                loadCalendar()
            }
        }

        @JavascriptInterface
        fun getConfig(): String {
            val a = prefs.getString("album_link", "") ?: ""
            val c = prefs.getString("cal_link", "") ?: ""
            val r = prefs.getString("roku_ip", "") ?: ""
            return org.json.JSONObject().put("album", a).put("cal", c).put("roku", r).toString()
        }

        @JavascriptInterface
        fun hdmi(n: Int) {
            Thread {
                val ok = RokuControl.key("InputHDMI$n")
                runOnUiThread { toast(if (ok) "Switched to HDMI $n" else "Couldn't reach the Roku on this wifi") }
            }.start()
        }

        @JavascriptInterface
        fun backToRoku() {
            Thread {
                val ok = RokuControl.key("Home")
                runOnUiThread { toast(if (ok) "Back to Roku home" else "Couldn't reach the Roku on this wifi") }
            }.start()
        }

        @JavascriptInterface
        fun goHome() {
        }

        @JavascriptInterface
        fun getApps(): String = "[]"
    }

    private fun tryLaunch(name: String, pkgsCsv: String) {
        val pm = packageManager
        for (raw in pkgsCsv.split(",")) {
            val pkg = raw.trim()
            if (pkg.isEmpty()) continue
            val intent = pm.getLaunchIntentForPackage(pkg)
            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                try { startActivity(intent); return } catch (_: Exception) {}
            }
        }
        try {
            val main = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            for (ri in pm.queryIntentActivities(main, 0)) {
                val label = ri.loadLabel(pm).toString()
                if (label.contains(name, true) || name.contains(label, true)) {
                    val li = pm.getLaunchIntentForPackage(ri.activityInfo.packageName)
                    if (li != null) {
                        li.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        startActivity(li); return
                    }
                }
            }
        } catch (_: Exception) {}
        toast("$name isn't installed on this box yet")
    }

    private fun toast(m: String) = Toast.makeText(this, m, Toast.LENGTH_SHORT).show()

    private fun stackOf(e: Throwable): String {
        val sw = StringWriter(); e.printStackTrace(PrintWriter(sw)); return sw.toString()
    }

    private fun showCrash(text: String) {
        val sv = ScrollView(this)
        val tv = TextView(this)
        tv.setPadding(40, 40, 40, 40)
        tv.setTextColor(Color.WHITE)
        tv.setBackgroundColor(Color.rgb(0x20, 0, 0))
        tv.textSize = 11f
        tv.typeface = Typeface.MONOSPACE
        tv.text = "FROG LOUNGE CRASH (photograph this):\n\n$text"
        sv.addView(tv)
        setContentView(sv)
    }

    override fun onResume() {
        super.onResume()
        web?.onResume()
    }

    override fun onPause() {
        super.onPause()
        web?.onPause()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        // Close Settings if it's open; otherwise do nothing (this is Home).
        web?.evaluateJavascript("window.FrogBack && window.FrogBack();", null)
    }
}
