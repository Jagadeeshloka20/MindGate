package com.mindgate.app

import android.content.Context
import java.time.LocalDate

data class DaySummary(val date: LocalDate, val minutes: Int, val scrolls: Int, val opens: Int)

class Prefs(context: Context) {
    private val sp = context.applicationContext
        .getSharedPreferences("mindgate", Context.MODE_PRIVATE)

    init {
        if (sp.getString("install", null) == null) {
            sp.edit().putString("install", LocalDate.now().toString()).apply()
        }
    }

    var guarded: Set<String>
        get() = sp.getStringSet("guarded", emptySet()) ?: emptySet()
        set(v) = sp.edit().putStringSet("guarded", HashSet(v)).apply()

    /** Wait time on the first open of the day, in seconds. */
    var baseDelaySec: Int
        get() = sp.getInt("pause", 10)
        set(v) = sp.edit().putInt("pause", v).apply()

    /** Extra seconds added for every further open that day. */
    var delayStepSec: Int
        get() = sp.getInt("step", 5)
        set(v) = sp.edit().putInt("step", v).apply()

    /** Daily minutes per guarded app. 0 = off. */
    var dailyLimitMin: Int
        get() = sp.getInt("limit", 30)
        set(v) = sp.edit().putInt("limit", v).apply()

    /** Daily opens per guarded app. 0 = off. */
    var openLimit: Int
        get() = sp.getInt("open_limit", 0)
        set(v) = sp.edit().putInt("open_limit", v).apply()

    /** Daily scroll count across all guarded apps. 0 = off. */
    var scrollLimit: Int
        get() = sp.getInt("scroll_limit", 100)
        set(v) = sp.edit().putInt("scroll_limit", v).apply()

    /** Streak goal: total minutes per day in guarded apps. */
    var goalMin: Int
        get() = sp.getInt("goal", 60)
        set(v) = sp.edit().putInt("goal", v).apply()

    var quietOn: Boolean
        get() = sp.getBoolean("quiet_on", false)
        set(v) = sp.edit().putBoolean("quiet_on", v).apply()

    var quietStart: Int
        get() = sp.getInt("quiet_start", 23 * 60)
        set(v) = sp.edit().putInt("quiet_start", v).apply()

    var quietEnd: Int
        get() = sp.getInt("quiet_end", 6 * 60)
        set(v) = sp.edit().putInt("quiet_end", v).apply()

    private fun sumLong(prefix: String): Long =
        sp.all.filterKeys { it.startsWith(prefix) }.values.sumOf { (it as? Long) ?: 0L }

    private fun sumInt(prefix: String): Int =
        sp.all.filterKeys { it.startsWith(prefix) }.values.sumOf { (it as? Int) ?: 0 }

    /** At the first access of a new day, save yesterday's totals and clear the counters. */
    private fun rollDay() {
        val today = LocalDate.now().toString()
        val last = sp.getString("day", null)
        if (last == today) return
        val e = sp.edit()
        if (last != null) {
            val minutes = sumLong("used_") / 60_000L
            e.putString("h_$last", "$minutes,${sumInt("scrolls_")},${sumInt("opens_")}")
        }
        sp.all.keys
            .filter { it.startsWith("used_") || it.startsWith("scrolls_") || it.startsWith("opens_") }
            .forEach { e.remove(it) }
        e.putString("day", today).apply()
    }

    fun usedMs(pkg: String): Long {
        rollDay()
        return sp.getLong("used_$pkg", 0L)
    }

    fun addUsedMs(pkg: String, ms: Long) {
        rollDay()
        sp.edit().putLong("used_$pkg", usedMs(pkg) + ms).apply()
    }

    fun opens(pkg: String): Int {
        rollDay()
        return sp.getInt("opens_$pkg", 0)
    }

    fun addOpen(pkg: String) {
        rollDay()
        sp.edit().putInt("opens_$pkg", opens(pkg) + 1).apply()
    }

    /** Adds one scroll and returns the new total across all apps. */
    fun addScroll(pkg: String): Int {
        rollDay()
        sp.edit().putInt("scrolls_$pkg", sp.getInt("scrolls_$pkg", 0) + 1).apply()
        return totalScrolls()
    }

    fun totalScrolls(): Int {
        rollDay()
        return sumInt("scrolls_")
    }

    fun totalOpens(): Int {
        rollDay()
        return sumInt("opens_")
    }

    fun totalUsedMs(): Long {
        rollDay()
        return sumLong("used_")
    }

    /** Oldest first, today last. */
    fun lastDays(n: Int): List<DaySummary> {
        rollDay()
        val today = LocalDate.now()
        return (n - 1 downTo 0).map { back ->
            val d = today.minusDays(back.toLong())
            if (back == 0) {
                DaySummary(d, (totalUsedMs() / 60_000L).toInt(), totalScrolls(), totalOpens())
            } else {
                val p = sp.getString("h_$d", null)?.split(",")
                DaySummary(
                    d,
                    p?.getOrNull(0)?.toIntOrNull() ?: 0,
                    p?.getOrNull(1)?.toIntOrNull() ?: 0,
                    p?.getOrNull(2)?.toIntOrNull() ?: 0
                )
            }
        }
    }

    /** Completed days in a row (not counting today) with total guarded minutes at or under the goal. */
    fun streak(): Int {
        rollDay()
        val install = runCatching { LocalDate.parse(sp.getString("install", null)) }
            .getOrDefault(LocalDate.now())
        val oks = mutableListOf<Boolean>()
        var d = LocalDate.now().minusDays(1)
        while (!d.isBefore(install) && oks.size < 365) {
            val m = sp.getString("h_$d", null)?.split(",")?.getOrNull(0)?.toIntOrNull() ?: 0
            oks.add(m <= goalMin)
            d = d.minusDays(1)
        }
        return Logic.streak(oks)
    }
}
