package com.mindgate.app

import java.time.LocalTime

enum class Block { NONE, TIME, OPENS, SCROLLS, SLEEP }

object Logic {
    /** Seconds to wait on the Nth open of the day (1-based). Grows each time, up to [cap]. */
    fun delaySeconds(base: Int, step: Int, openNumber: Int, cap: Int = 120): Int {
        val extra = step * (openNumber - 1).coerceAtLeast(0)
        return (base + extra).coerceAtMost(cap)
    }

    /** Quiet hours in minutes since midnight. Works across midnight (e.g. 23:00 to 06:00). */
    fun inQuietHours(nowMin: Int, startMin: Int, endMin: Int): Boolean = when {
        startMin == endMin -> false
        startMin < endMin -> nowMin in startMin until endMin
        else -> nowMin >= startMin || nowMin < endMin
    }

    fun minutesOfDay(): Int {
        val t = LocalTime.now()
        return t.hour * 60 + t.minute
    }

    /** Days are listed newest first. The streak is how many in a row are true. */
    fun streak(okNewestFirst: List<Boolean>): Int = okNewestFirst.takeWhile { it }.size

    /** Returns emoji to label. */
    fun brainState(scrolls: Int): Pair<String, String> = when {
        scrolls < 25 -> "😄" to "Fresh"
        scrolls < 75 -> "🙂" to "Warming up"
        scrolls < 150 -> "😵" to "Foggy"
        else -> "🧟" to "Brain rot"
    }

    fun formatMinutes(m: Int): String = "%02d:%02d".format(m / 60, m % 60)
}
