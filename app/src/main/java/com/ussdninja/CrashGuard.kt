package com.ussdninja

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Installs a last-resort Thread.UncaughtExceptionHandler. It does NOT swallow the crash —
 * trying to keep running after a truly unknown failure can leave the app in a worse, silently
 * broken state than just restarting. What it does do: record what/when/where so the next
 * launch can show it, make sure the run's wake lock and in-flight accessibility step are
 * released (so a stuck bridge doesn't wedge the NEXT launch too), and only then hand off to
 * Android's normal crash handling. Combined with saved run-progress, this turns "the app died"
 * into "the app restarted and offered Resume" instead of silent data loss.
 */
object CrashGuard {
    fun install(ctx: Context) {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
                val reason = throwable.message ?: throwable.javaClass.simpleName
                Store.recordCrash("$stamp · ${throwable.javaClass.simpleName}: $reason")
                UssdBridge.active?.finish(StepResult(false, "App restarted mid-step"))
                UssdBridge.end()
            } catch (_: Throwable) {
                // Never let cleanup-during-crash throw a second exception and hide the first.
            }
            previous?.onUncaughtException(thread, throwable)
        }
    }
}
