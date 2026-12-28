package com.froglounge

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.webkit.JavascriptInterface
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
 * (assets/dashboard/index.html). A small JS bridge (FrogBridge) lets the page
 * launch installed apps and switch inputs. If anything crashes, the stack trace
 * is shown on screen so it can be photographed (there is no adb to the TV box).
 */
class MainActivity : AppCompatActivity() {

    private var web: WebView? = null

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
        w.setBackgroundColor(Color.parseColor("#06130d"))
        w.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            mediaPlaybackRequiresUserGesture = false
            cacheMode = WebSettings.LOAD_NO_CACHE
            allowFileAccess = true
        }
        w.isFocusableInTouchMode = true
        w.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                loadPhotos()
            }
        }
        w.addJavascriptInterface(Bridge(), "FrogBridge")
        setContentView(w)
        w.loadUrl("file:///android_asset/dashboard/index.html")
        w.requestFocus()
    }

    private fun loadPhotos() {
        val token = Config.ICLOUD_ALBUM_TOKEN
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

    inner class Bridge {
        @JavascriptInterface
        fun launchApp(name: String, pkgsCsv: String) {
            runOnUiThread { tryLaunch(name, pkgsCsv) }
        }

        @JavascriptInterface
        fun hdmi(n: Int) {
            runOnUiThread { toast("HDMI $n switching turns on with the Roku setup") }
        }

        @JavascriptInterface
        fun backToRoku() {
            runOnUiThread { toast("Back To Roku turns on with the Roku setup") }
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
        // fallback: match an installed launchable app by label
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
