package com.froglounge

import android.content.Intent
import android.content.pm.ResolveInfo
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.LinkedHashMap
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var clock: TextView
    private lateinit var dateLine: TextView
    private lateinit var greeting: TextView
    private lateinit var weatherIcon: ImageView
    private lateinit var weatherTemp: TextView
    private lateinit var weatherCond: TextView

    // Placeholder dates — real "together" date and birthdays.
    private val sinceYear = 2026
    private val sinceMonth = Calendar.MAY
    private val sinceDay = 29

    private val notes = listOf(
        "Still crazy about you!", "You are so beautiful.", "Love you to the moon & back!",
        "Hope you have a great day.", "I LOVE YOU!", "It\u2019s super frog!",
        "You look great today!", "I love you beautiful.", "Thinking about you always.",
        "My favorite person.", "You make everything better.", "Lucky to be yours.",
        "You\u2019re my whole world.", "Hey gorgeous.", "Miss you already.",
        "Prettiest girl alive.", "You and me, always.", "So proud of you.",
        "You\u2019re my happy place.", "Forever my girl.", "Cutest ever.",
        "Obsessed with you.", "My heart is yours.", "You light me up.",
        "Can\u2019t wait to see you.", "My ride or die.", "You make me so happy.",
        "Always in your corner.", "You\u2019re everything.", "Love you more."
    )

    private val handler = Handler(Looper.getMainLooper())
    private val tick = object : Runnable {
        override fun run() {
            updateDynamic()
            handler.postDelayed(this, 1000L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        clock = findViewById(R.id.clock)
        dateLine = findViewById(R.id.dateLine)
        greeting = findViewById(R.id.greeting)
        weatherIcon = findViewById(R.id.weatherIcon)
        weatherTemp = findViewById(R.id.weatherTemp)
        weatherCond = findViewById(R.id.weatherCond)

        val grid = findViewById<RecyclerView>(R.id.appGrid)
        grid.layoutManager = GridLayoutManager(this, 4)
        grid.setHasFixedSize(true)
        grid.adapter = AppAdapter(loadApps()) { launchApp(it) }

        buildCalendar()
        buildAgenda()
        updateCounters()
        findViewById<TextView>(R.id.dailyNote).text = "\u201c${dailyNote()}\u201d  \u2013DOMINIC"
    }

    override fun onResume() {
        super.onResume()
        updateDynamic()
        handler.post(tick)
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(tick)
    }

    private fun updateDynamic() {
        val now = Date()
        clock.text = SimpleDateFormat("h:mm a", Locale.getDefault()).format(now)
        dateLine.text = SimpleDateFormat("EEEE, MMMM d", Locale.getDefault()).format(now)
        val h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val g = when {
            h < 12 -> "Good Morning"
            h < 17 -> "Good Afternoon"
            else -> "Good Evening"
        }
        greeting.text = "$g,\nHannah"

        val night = h < 6 || h >= 19
        weatherIcon.setImageResource(if (night) R.drawable.ic_moon else R.drawable.ic_sun)
        // Placeholder weather until Open-Meteo (Visalia) is wired in a later phase.
        weatherTemp.text = if (night) "58\u00B0" else "72\u00B0"
        weatherCond.text = if (night) "Clear Night" else "Sunny"
    }

    // ---- counters ----

    private fun updateCounters() {
        val cal = Calendar.getInstance()
        val today = Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }
        val since = Calendar.getInstance().apply { set(sinceYear, sinceMonth, sinceDay, 0, 0, 0); set(Calendar.MILLISECOND, 0) }

        val totalDays = ((today.timeInMillis - since.timeInMillis) / 86_400_000L).toInt()

        var years = today.get(Calendar.YEAR) - since.get(Calendar.YEAR)
        var months = today.get(Calendar.MONTH) - since.get(Calendar.MONTH)
        var days = today.get(Calendar.DAY_OF_MONTH) - since.get(Calendar.DAY_OF_MONTH)
        if (days < 0) {
            months--
            val tmp = today.clone() as Calendar
            tmp.add(Calendar.MONTH, -1)
            days += tmp.getActualMaximum(Calendar.DAY_OF_MONTH)
        }
        if (months < 0) { years--; months += 12 }

        val sb = StringBuilder()
        if (years > 0) sb.append(years).append(if (years == 1) " Year " else " Years ")
        sb.append(months).append(if (months == 1) " Month " else " Months ")
        sb.append(days).append(if (days == 1) " Day" else " Days")
        sb.append(" Together")
        findViewById<TextView>(R.id.togetherAmount).text = sb.toString()
        findViewById<TextView>(R.id.daysTogether).text = "$totalDays Days"

        findViewById<TextView>(R.id.hbDom).text = daysWord(daysUntil(Calendar.DECEMBER, 17))
        findViewById<TextView>(R.id.hbHannah).text = daysWord(daysUntil(Calendar.JULY, 6))
        cal.clear()
    }

    private fun daysUntil(month: Int, day: Int): Int {
        val today = Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }
        val target = today.clone() as Calendar
        target.set(Calendar.MONTH, month)
        target.set(Calendar.DAY_OF_MONTH, day)
        if (target.timeInMillis < today.timeInMillis) target.add(Calendar.YEAR, 1)
        return ((target.timeInMillis - today.timeInMillis) / 86_400_000L).toInt()
    }

    private fun daysWord(n: Int): String = when (n) {
        0 -> "Today"
        1 -> "1 Day"
        else -> "$n Days"
    }

    private fun dailyNote(): String {
        val doy = Calendar.getInstance().get(Calendar.DAY_OF_YEAR)
        return notes[doy % notes.size]
    }

    // ---- calendar ----

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun buildCalendar() {
        val container = findViewById<LinearLayout>(R.id.calendarContainer)
        container.removeAllViews()
        val now = Calendar.getInstance()
        findViewById<TextView>(R.id.monthLabel).text =
            SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(now.time)

        // weekday header
        val header = rowLayout()
        for (d in listOf("S", "M", "T", "W", "T", "F", "S")) {
            header.addView(cell(d, false, false, ContextCompat.getColor(this, R.color.sage), 10f))
        }
        container.addView(header)

        val month = now.get(Calendar.MONTH)
        val year = now.get(Calendar.YEAR)
        val today = now.get(Calendar.DAY_OF_MONTH)
        val first = Calendar.getInstance().apply { set(year, month, 1) }
        val startOffset = first.get(Calendar.DAY_OF_WEEK) - 1 // Sun=0
        val daysInMonth = first.getActualMaximum(Calendar.DAY_OF_MONTH)

        var day = 1
        for (week in 0 until 6) {
            if (day > daysInMonth) break
            val row = rowLayout()
            for (col in 0 until 7) {
                if ((week == 0 && col < startOffset) || day > daysInMonth) {
                    row.addView(cell("", false, false, Color.TRANSPARENT, 12f))
                } else {
                    val isToday = day == today
                    row.addView(
                        cell(
                            day.toString(), isToday, true,
                            if (isToday) ContextCompat.getColor(this, R.color.jungle)
                            else ContextCompat.getColor(this, R.color.cream),
                            12f
                        )
                    )
                    day++
                }
            }
            container.addView(row)
        }
    }

    private fun rowLayout(): LinearLayout {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        )
        return row
    }

    private fun cell(text: String, highlight: Boolean, dayCell: Boolean, textColor: Int, size: Float): TextView {
        val tv = TextView(this)
        tv.text = text
        tv.gravity = Gravity.CENTER
        tv.setTextColor(textColor)
        tv.textSize = size
        tv.setTypeface(null, Typeface.BOLD)
        val lp = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
        lp.setMargins(dp(2), dp(2), dp(2), dp(2))
        tv.layoutParams = lp
        if (highlight) {
            tv.setBackgroundResource(R.drawable.today_bg)
        }
        return tv
    }

    private fun buildAgenda() {
        val c = findViewById<LinearLayout>(R.id.agendaContainer)
        c.removeAllViews()
        val now = Calendar.getInstance()
        findViewById<TextView>(R.id.todayWd).text =
            SimpleDateFormat("EEEE", Locale.getDefault()).format(now.time)
        findViewById<TextView>(R.id.todayNum).text = now.get(Calendar.DAY_OF_MONTH).toString()

        // Sample agenda until the iCloud calendar is wired.
        addAgendaRow(c, "Petco", "12:30 \u2013 9:00 PM")
    }

    private fun addAgendaRow(parent: LinearLayout, name: String, time: String) {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        val dot = TextView(this)
        dot.text = "\u2022"
        dot.setTextColor(ContextCompat.getColor(this, R.color.greensoft))
        dot.textSize = 14f
        row.addView(dot)
        val nm = TextView(this)
        nm.text = "  $name"
        nm.setTextColor(ContextCompat.getColor(this, R.color.cream))
        nm.textSize = 13f
        nm.setTypeface(null, Typeface.BOLD)
        row.addView(nm)
        val sep = TextView(this)
        sep.text = "  |  "
        sep.setTextColor(ContextCompat.getColor(this, R.color.gold))
        sep.textSize = 12f
        row.addView(sep)
        val tm = TextView(this)
        tm.text = time
        tm.setTextColor(ContextCompat.getColor(this, R.color.sage))
        tm.textSize = 12f
        row.addView(tm)
        parent.addView(row)
    }

    // ---- apps ----

    data class AppEntry(val label: String, val pkg: String, val launch: Intent)

    private fun loadApps(): List<AppEntry> {
        val pm = packageManager
        val result = LinkedHashMap<String, AppEntry>()
        for (cat in listOf(Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER)) {
            val intent = Intent(Intent.ACTION_MAIN).addCategory(cat)
            for (ri: ResolveInfo in pm.queryIntentActivities(intent, 0)) {
                val pkg = ri.activityInfo.packageName
                if (pkg == packageName || result.containsKey(pkg)) continue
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
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        // home screen: do nothing
    }
}
