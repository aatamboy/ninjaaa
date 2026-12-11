package com.ussdninja

import android.os.SystemClock
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow

data class StepResult(val success: Boolean, val message: String, val fatal: Boolean = false)

/** One in-flight USSD step shared between the runner loop and the accessibility service. */
class StepCtx(val reply: String, val deferred: CompletableDeferred<StepResult>) {
    val beganAt = SystemClock.elapsedRealtime()
    var typed = false
    var typeTries = 0
    var typedAt = 0L
    var sent = false
    var sentAt = 0L
    @Volatile var done = false
    fun finish(r: StepResult) { done = true; deferred.complete(r) }
}

object UssdBridge {
    @Volatile var active: StepCtx? = null
    @Volatile var eventsSeen = 0
    val connected = MutableStateFlow(false)

    fun begin(reply: String, d: CompletableDeferred<StepResult>) { eventsSeen = 0; active = StepCtx(reply, d) }
    fun end() { active = null }
}
