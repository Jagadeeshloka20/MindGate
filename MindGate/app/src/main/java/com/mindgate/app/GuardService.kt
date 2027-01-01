package com.mindgate.app

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.inputmethod.InputMethodManager
import androidx.core.content.ContextCompat

class GuardService : AccessibilityService() {

    companion object {
        @Volatile
        var instance: GuardService? = null
    }

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var prefs: Prefs
    private var current: String? = null
    private var startedAt = 0L
    private var lastScrollAt = 0L

    private val screenOff = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            closeSession()
            current = null
        }
    }

    private val tick = object : Runnable {
        override fun run() {
            val pkg = current ?: return
            if (startedAt == 0L) return
            val reason = blockReason(pkg, SystemClock.elapsedRealtime() - startedAt)
            if (reason != Block.NONE) {
                closeSession()
                showPause(pkg, reason)
                return
            }
            handler.postDelayed(this, 15_000)
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        prefs = Prefs(this)
        instance = this
        ContextCompat.registerReceiver(
            this,
            screenOff,
            IntentFilter(Intent.ACTION_SCREEN_OFF),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val e = event ?: return
        val pkg = e.packageName?.toString() ?: return
        when (e.eventType) {
            AccessibilityEvent.TYPE_VIEW_SCROLLED -> onScroll(pkg)
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> onWindow(pkg)
        }
    }

    private fun onWindow(pkg: String) {
        if (pkg == packageName || pkg == "com.android.systemui" || pkg in keyboardPackages()) return
        if (pkg == current) return

        closeSession()
        current = pkg
        if (pkg !in prefs.guarded) return
        showPause(pkg, blockReason(pkg))
    }

    /** Counts one scroll when a guarded app is in use, at most once every 0.9 s. */
    private fun onScroll(pkg: String) {
        if (pkg != current || startedAt == 0L) return
        val now = SystemClock.elapsedRealtime()
        if (now - lastScrollAt < 900) return
        lastScrollAt = now
        val total = prefs.addScroll(pkg)
        val cap = prefs.scrollLimit
        if (cap > 0 && total >= cap) {
            closeSession()
            showPause(pkg, Block.SCROLLS)
        }
    }

    private fun blockReason(pkg: String, extraMs: Long = 0L): Block {
        if (prefs.quietOn && Logic.inQuietHours(Logic.minutesOfDay(), prefs.quietStart, prefs.quietEnd)) {
            return Block.SLEEP
        }
        val limit = prefs.dailyLimitMin
        if (limit > 0 && prefs.usedMs(pkg) + extraMs >= limit * 60_000L) return Block.TIME
        val openCap = prefs.openLimit
        if (openCap > 0 && prefs.opens(pkg) >= openCap) return Block.OPENS
        val scrollCap = prefs.scrollLimit
        if (scrollCap > 0 && prefs.totalScrolls() >= scrollCap) return Block.SCROLLS
        return Block.NONE
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        instance = null
        handler.removeCallbacks(tick)
        runCatching { unregisterReceiver(screenOff) }
        super.onDestroy()
    }

    private fun keyboardPackages(): List<String> {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        return imm.enabledInputMethodList.map { it.packageName }
    }

    private fun showPause(pkg: String, reason: Block) {
        val i = Intent(this, PauseActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
            putExtra("pkg", pkg)
            putExtra("reason", reason.name)
        }
        startActivity(i)
    }

    /** Called by PauseActivity when the user chooses to continue. */
    fun startSession(pkg: String) {
        current = pkg
        startedAt = SystemClock.elapsedRealtime()
        handler.removeCallbacks(tick)
        handler.postDelayed(tick, 15_000)
    }

    /** Called by PauseActivity when the user chooses to leave. */
    fun denyAndHome() {
        current = null
        startedAt = 0L
        handler.removeCallbacks(tick)
        performGlobalAction(GLOBAL_ACTION_HOME)
    }

    private fun closeSession() {
        val pkg = current
        if (pkg != null && startedAt != 0L) {
            prefs.addUsedMs(pkg, SystemClock.elapsedRealtime() - startedAt)
        }
        startedAt = 0L
        handler.removeCallbacks(tick)
    }
}
