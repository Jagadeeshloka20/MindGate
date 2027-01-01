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

class GuardService : AccessibilityService() {

    companion object {
        @Volatile
        var instance: GuardService? = null
    }

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var prefs: Prefs
    private var current: String? = null
    private var startedAt = 0L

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
            val used = prefs.usedMs(pkg) + (SystemClock.elapsedRealtime() - startedAt)
            val limit = prefs.dailyLimitMin
            if (limit > 0 && used >= limit * 60_000L) {
                closeSession()
                showPause(pkg, blocked = true)
                return
            }
            handler.postDelayed(this, 15_000)
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        prefs = Prefs(this)
        instance = this
        registerReceiver(screenOff, IntentFilter(Intent.ACTION_SCREEN_OFF))
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val e = event ?: return
        if (e.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = e.packageName?.toString() ?: return
        if (pkg == packageName || pkg == "com.android.systemui" || pkg in keyboardPackages()) return
        if (pkg == current) return

        closeSession()
        current = pkg
        if (pkg !in prefs.guarded) return

        val limit = prefs.dailyLimitMin
        val blocked = limit > 0 && prefs.usedMs(pkg) >= limit * 60_000L
        showPause(pkg, blocked)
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

    private fun showPause(pkg: String, blocked: Boolean) {
        val i = Intent(this, PauseActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
            putExtra("pkg", pkg)
            putExtra("blocked", blocked)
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
