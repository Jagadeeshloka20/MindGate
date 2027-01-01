package com.mindgate.app

import android.content.Context
import java.time.LocalDate

class Prefs(context: Context) {
    private val sp = context.applicationContext
        .getSharedPreferences("mindgate", Context.MODE_PRIVATE)

    var guarded: Set<String>
        get() = sp.getStringSet("guarded", emptySet()) ?: emptySet()
        set(v) = sp.edit().putStringSet("guarded", HashSet(v)).apply()

    var pauseSeconds: Int
        get() = sp.getInt("pause", 10)
        set(v) = sp.edit().putInt("pause", v).apply()

    /** Daily limit in minutes per guarded app. 0 = no limit. */
    var dailyLimitMin: Int
        get() = sp.getInt("limit", 30)
        set(v) = sp.edit().putInt("limit", v).apply()

    private fun rollDay() {
        val today = LocalDate.now().toString()
        if (sp.getString("day", null) != today) {
            val e = sp.edit()
            sp.all.keys
                .filter { it.startsWith("used_") || it.startsWith("opens_") }
                .forEach { e.remove(it) }
            e.putString("day", today).apply()
        }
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
}
