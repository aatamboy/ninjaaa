package com.ussdninja

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import androidx.core.content.ContextCompat
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class Phase { IDLE, RUNNING, PAUSED, FINISHED, CANCELLED }

data class LogLine(val time: String, val text: String, val kind: Int) // 0 info, 1 ok, 2 warn

data class RunState(
    val phase: Phase = Phase.IDLE,
    val pausing: Boolean = false,
    val round: Int = 0,
    val totalRounds: Int = 0,
    val index: Int = 0,
    val total: Int = 0,
    val ussd: String = "",
    val banner: String = Jokes.idle.random(),
    val ok: Int = 0,
    val failed: Int = 0,
    val log: List<LogLine> = emptyList(),
    val degraded: Boolean = false // true once we've auto-fallen-back to dial-only mid-run
)

/**
 * Process-wide runner, resilient by design:
 *  - every step is pre-flight checked (SIM/signal/call-state) and classified-retried before
 *    it's counted as a hard failure
 *  - if the accessibility helper is killed mid-run (common on aggressive OEMs), the run
 *    auto-degrades to dial-only for the rest of the queue instead of stalling or crashing
 *  - progress, counters AND the recent log are persisted after every step, so a process
 *    death (OOM kill, OEM task-killer, crash) loses at most the in-flight step
 *  - a crash inside the loop ends that run cleanly instead of taking the app down with it
 */
object RunnerEngine {
    private const val STEP_TIMEOUT_MS = 25_000L
    private const val GAP_MS = 1_500L
    private const val DIAL_ONLY_WAIT_MS = 14_000L
    private const val MAX_STEP_RETRIES = 2
    private const val PREFLIGHT_MAX_WAIT_MS = 20_000L
    private const val PREFLIGHT_POLL_MS = 1_500L

    private lateinit var app: Application
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var job: Job? = null
    private var watchdog: Job? = null
    private val resumeGate = MutableStateFlow(true) // false => pause requested
    private var wl: PowerManager.WakeLock? = null
    @Volatile private var forceDialOnly = false // set true if the helper dies mid-run

    private val _state = MutableStateFlow(RunState())
    val state: StateFlow<RunState> = _state.asStateFlow()

    fun init(app: Application) {
        this.app = app
        if (Store.progActive) { // process died mid-run: restore everything we saved, offer Resume
            val restored = Store.progLog.split("\n").filter { it.isNotBlank() }
                .map { LogLine("--:--:--", it, 0) }
            _state.value = RunState(
                phase = Phase.PAUSED, round = Store.progRound, totalRounds = Store.progRounds,
                index = Store.progIndex, ok = Store.progOk, failed = Store.progFailed,
                log = restored, banner = Jokes.interrupted.random()
            )
            scope.launch {
                val c = runCatching { NinjaDb.get(app).numbers().countOnce() }.getOrDefault(0)
                _state.update { it.copy(total = c) }
            }
        }
    }

    fun isBusy() = _state.value.phase.let { it == Phase.RUNNING || it == Phase.PAUSED }

    /** Returns an error joke, or null if the run started. */
    fun start(rounds: Int): String? {
        if (isBusy()) return Jokes.busy.random()
        if (!app.packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_TELEPHONY))
            return "This device has no telephony radio — it physically can't dial USSD."
        if (Store.reply.value == null) return Jokes.noReply.random()
        if (Store.last.value == null) return Jokes.noLast.random()
        if (rounds < 1) return Jokes.noRounds.random()
        if (!Store.dialOnly.value && !UssdAccessibilityService.isEnabled(app)) return Jokes.a11yOff.random()
        Store.clearProgress()
        forceDialOnly = false
        launchRun(rounds, 1, 0, 0, 0)
        return null
    }

    fun pause() {
        val s = _state.value
        if (s.phase != Phase.RUNNING || s.pausing) return
        resumeGate.value = false
        _state.update { it.copy(pausing = true, banner = Jokes.pausing.random()) }
    }

    fun resume() {
        val s = _state.value
        if (s.phase != Phase.PAUSED && !s.pausing) return
        if (job?.isActive == true) {
            resumeGate.value = true
            _state.update { it.copy(pausing = false) }
        } else if (Store.progActive) {
            launchRun(Store.progRounds, Store.progRound, Store.progIndex, Store.progOk, Store.progFailed)
        }
    }

    fun cancel() {
        val s = _state.value
        if (s.phase != Phase.RUNNING && s.phase != Phase.PAUSED) return
        job?.cancel(); job = null
        watchdog?.cancel(); watchdog = null
        resumeGate.value = true
        UssdBridge.end()
        UssdAccessibilityService.dismissNow()
        Store.clearProgress()
        releaseWake()
        _state.update {
            it.copy(phase = Phase.CANCELLED, pausing = false, round = 0, index = 0, ussd = "",
                banner = Jokes.cancel.random())
        }
        log("🛑 Cancelled by Commander", 2)
    }

    fun clearLog() = _state.update { it.copy(log = emptyList()) }

    // ------------------------------------------------------------------

    private fun launchRun(rounds: Int, startRound: Int, startIndex: Int, okSoFar: Int, failedSoFar: Int) {
        resumeGate.value = true
        _state.update {
            it.copy(phase = Phase.RUNNING, pausing = false, totalRounds = rounds, round = startRound,
                ok = okSoFar, failed = failedSoFar, banner = Jokes.start.random())
        }
        acquireWake()
        ContextCompat.startForegroundService(app, Intent(app, RunnerService::class.java))
        startWatchdog()
        job = scope.launch {
            try {
                val numbers = runCatching { NinjaDb.get(app).numbers().allValues() }.getOrElse { e ->
                    log("💾 Vault read failed: ${e.message}", 2)
                    finishWith("${ErrorKit.emoji(ErrorKind.STORAGE_FAULT)} ${ErrorKit.explain(ErrorKind.STORAGE_FAULT)}")
                    return@launch
                }
                val reply = Store.reply.value
                val last = Store.last.value
                if (reply == null || last == null) { finishWith(Jokes.noReply.random()); return@launch }
                runLoop(numbers, rounds, startRound, startIndex, reply, last)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                // Any truly unexpected failure ends THIS run gracefully instead of crashing the app
                // (SupervisorJob already isolates it from other coroutines, but we still want a clean,
                // resumable state rather than a silently stuck "RUNNING" banner).
                log("💥 Unexpected: ${e.message ?: e.javaClass.simpleName}", 2)
                Store.recordCrash("RunnerEngine loop: ${e.javaClass.simpleName}: ${e.message}")
                finishWith(Jokes.crash.random())
            } finally {
                watchdog?.cancel()
            }
        }
    }

    private suspend fun runLoop(
        numbers: List<String>, rounds: Int, startRound: Int, startIndex: Int, reply: String, last: String
    ) {
        val total = numbers.size
        _state.update { it.copy(total = total) }
        if (total == 0) { finishWith(Jokes.noNumbers.random()); return }
        Store.saveProgress(startRound, startIndex, rounds, _state.value.ok, _state.value.failed)
        log(if (startIndex == 0 && startRound == 1 && _state.value.ok == 0 && _state.value.failed == 0)
            "🚀 Run started: $rounds round(s) × $total number(s)" else "▶ Resumed from saved progress")
        var failStreak = 0
        var r = startRound
        while (r <= rounds) {
            var i = if (r == startRound) startIndex else 0
            while (i < total) {
                gate()
                currentCoroutineContext().ensureActive()
                awaitDeviceReady()
                val ussd = "*277*${numbers[i]}*$last#"
                _state.update { it.copy(round = r, index = i + 1, ussd = ussd, banner = Jokes.running.random()) }
                log("▶ R$r/$rounds · ${i + 1}/$total  $ussd")
                val res = executeStepWithRetries(ussd, reply)
                if (res.fatal) { log("⛔ ${res.message}", 2); finishWith(res.message); return }
                if (res.success) {
                    failStreak = 0
                    log("✅ ${res.message}", 1)
                    _state.update { it.copy(ok = it.ok + 1, banner = Jokes.stepOk.random()) }
                } else {
                    failStreak++
                    log("⚠ ${res.message}", 2)
                    _state.update { it.copy(failed = it.failed + 1, banner = Jokes.stepFail.random()) }
                    if (failStreak >= 5) {
                        failStreak = 0
                        resumeGate.value = false
                        log("🚑 ${Jokes.autoPaused.first()}", 2)
                    }
                }
                i++
                val snap = _state.value
                Store.saveProgress(r, i, rounds, snap.ok, snap.failed)
                Store.saveLog(snap.log.map { it.text })
                delay(GAP_MS)
            }
            r++
        }
        val s = _state.value
        log("🏁 Done. ✅ ${s.ok}  ⚠ ${s.failed}", 1)
        finishWith(Jokes.finished.random())
    }

    private suspend fun gate() {
        if (!resumeGate.value) {
            _state.update { it.copy(phase = Phase.PAUSED, pausing = false, banner = Jokes.pause.random()) }
            log("⏸ Paused (progress saved)")
            resumeGate.first { it }
            _state.update { it.copy(phase = Phase.RUNNING, pausing = false, banner = Jokes.resume.random()) }
            log("▶ Resumed")
        }
    }

    /** Waits (briefly, bounded) for SIM/signal/call-state to look dialable instead of failing
     * a step the instant a transient condition (call in progress, radio reconnecting) is seen. */
    private suspend fun awaitDeviceReady() {
        val start = System.currentTimeMillis()
        while (System.currentTimeMillis() - start < PREFLIGHT_MAX_WAIT_MS) {
            val h = DeviceHealth.snapshot(app)
            val blocker = DeviceHealth.blockingReason(h) ?: return
            if (!blocker.retryable) return // not worth waiting on (e.g. no SIM) — let the step fail+log it
            _state.update { it.copy(banner = "${ErrorKit.emoji(blocker)} ${ErrorKit.explain(blocker)}") }
            delay(PREFLIGHT_POLL_MS)
        }
    }

    private suspend fun executeStepWithRetries(ussd: String, reply: String): StepResult {
        var attempt = 0
        var last: StepResult
        while (true) {
            last = executeStep(ussd, reply)
            if (last.success || last.fatal) return last
            val kind = ErrorKit.classify(last.message)
            if (!kind.retryable || attempt >= MAX_STEP_RETRIES) return last
            attempt++
            log("🔁 Retry $attempt/$MAX_STEP_RETRIES — ${ErrorKit.explain(kind)}", 2)
            delay(1500L * attempt) // simple backoff
        }
    }

    private suspend fun executeStep(ussd: String, reply: String): StepResult {
        val autoMode = !forceDialOnly && UssdAccessibilityService.isEnabled(app)
        val d = CompletableDeferred<StepResult>()
        if (autoMode) UssdBridge.begin(reply, d)
        try {
            val err = Dialer.dial(app, ussd, Store.sim.value)
            if (err != null) {
                val kind = ErrorKit.classify(err)
                return StepResult(false, err, fatal = kind == ErrorKind.PERMISSION_DENIED)
            }
            if (!autoMode) { // dial-only fallback: reply number goes to clipboard, user pastes + taps Send
                (app.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
                    .setPrimaryClip(ClipData.newPlainText("reply", reply))
                delay(DIAL_ONLY_WAIT_MS)
                return StepResult(true, "Dialed (manual mode — reply is on your clipboard)")
            }
            UssdAccessibilityService.instance?.kick()
            val r = withTimeoutOrNull(STEP_TIMEOUT_MS) { d.await() }
            if (r != null) return r
            val seen = UssdBridge.eventsSeen
            UssdAccessibilityService.dismissNow()
            return StepResult(
                false,
                if (seen == 0) "No USSD dialog was visible to the helper (timeout — OEM may be hiding it)"
                else "Timeout: dialog seen but the flow didn't finish"
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return StepResult(false, "Step crashed: ${e.message ?: e.javaClass.simpleName}")
        } finally {
            UssdBridge.end()
        }
    }

    /** Watches the accessibility bridge while a run is active. If it drops (OEM killed the
     * service) mid-run, degrade to dial-only automatically instead of every remaining step
     * timing out one by one. */
    private fun startWatchdog() {
        watchdog?.cancel()
        watchdog = scope.launch {
            var wasConnected = UssdBridge.connected.value
            UssdBridge.connected.collect { connected ->
                if (wasConnected && !connected && !forceDialOnly && _state.value.phase != Phase.IDLE) {
                    forceDialOnly = true
                    log("🧩 ${ErrorKit.explain(ErrorKind.ACCESSIBILITY_LOST)}", 2)
                    _state.update { it.copy(degraded = true) }
                }
                wasConnected = connected
            }
        }
    }

    private fun finishWith(banner: String) {
        Store.clearProgress()
        releaseWake()
        _state.update { it.copy(phase = Phase.FINISHED, pausing = false, banner = banner) }
    }

    private fun log(text: String, kind: Int = 0) {
        val t = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        _state.update { it.copy(log = (it.log + LogLine(t, text, kind)).takeLast(200)) }
    }

    private fun acquireWake() {
        if (wl == null) {
            wl = (app.getSystemService(Context.POWER_SERVICE) as PowerManager)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "ussdninja:run")
                .apply { setReferenceCounted(false); acquire(6 * 60 * 60 * 1000L) }
        }
    }

    private fun releaseWake() {
        wl?.let { if (it.isHeld) it.release() }
        wl = null
    }
}
