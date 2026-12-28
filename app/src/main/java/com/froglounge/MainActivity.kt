package com.froglounge

import android.content.Intent
import android.content.pm.ResolveInfo
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.LinkedHashMap
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var clock: TextView
    private lateinit var greeting: TextView
    private lateinit var dateLine: TextView

    private val handler = Handler(Looper.getMainLooper())
    private val tick = object : Runnable {
        override fun run() {
            updateClock()
            handler.postDelayed(this, 1000L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        clock = findViewById(R.id.clock)
        greeting = findViewById(R.id.greeting)
        dateLine = findViewById(R.id.dateLine)

        val grid = findViewById<RecyclerView>(R.id.appGrid)
        grid.layoutManager = GridLayoutManager(this, 6)
        grid.setHasFixedSize(true)
        grid.adapter = AppAdapter(loadApps()) { launchApp(it) }
    }

    override fun onResume() {
        super.onResume()
        updateClock()
        handler.post(tick)
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(tick)
    }

    private fun updateClock() {
        val now = Date()
        clock.text = SimpleDateFormat("h:mm a", Locale.getDefault()).format(now)
        dateLine.text = SimpleDateFormat("EEEE, MMMM d", Locale.getDefault()).format(now)
        val h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val g = when {
            h < 12 -> "Good Morning"
            h < 17 -> "Good Afternoon"
            else -> "Good Evening"
        }
        greeting.text = "$g, Hannah"
    }

    data class AppEntry(val label: String, val pkg: String, val launch: Intent)

    private fun loadApps(): List<AppEntry> {
        val pm = packageManager
        val result = LinkedHashMap<String, AppEntry>()
        // Prefer Android TV (leanback) launchers, then fall back to regular launchers.
        for (cat in listOf(Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER)) {
            val intent = Intent(Intent.ACTION_MAIN).addCategory(cat)
            for (ri: ResolveInfo in pm.queryIntentActivities(intent, 0)) {
                val pkg = ri.activityInfo.packageName
                if (pkg == packageName) continue
                if (result.containsKey(pkg)) continue
                val li = pm.getLaunchIntentForPackage(pkg) ?: Intent(Intent.ACTION_MAIN).apply {
                    addCategory(cat)
                    setClassName(pkg, ri.activityInfo.name)
                }
                li.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                result[pkg] = AppEntry(ri.loadLabel(pm).toString(), pkg, li)
            }
        }
        return result.values.sortedBy { it.label.lowercase(Locale.getDefault()) }
    }

    private fun launchApp(entry: AppEntry) {
        try {
            startActivity(entry.launch)
        } catch (_: Exception) {
            // App may have been uninstalled; ignore for now.
        }
    }

    // On the home screen the Back button should not leave the launcher.
    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        // no-op: this is the home screen
    }
}
