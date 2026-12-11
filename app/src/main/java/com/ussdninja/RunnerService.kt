package com.ussdninja

import android.app.*
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import kotlinx.coroutines.*

/** Foreground service: tells Android (and HiOS/XOS/One UI) "this process is doing something important". */
class RunnerService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var obs: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        val ch = NotificationChannel(CHANNEL, "USSD Ninja run", NotificationManager.IMPORTANCE_LOW)
        getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACT_PAUSE -> RunnerEngine.pause()
            ACT_RESUME -> RunnerEngine.resume()
            ACT_CANCEL -> RunnerEngine.cancel()
        }
        val type = if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0
        ServiceCompat.startForeground(this, NOTIF_ID, build(RunnerEngine.state.value), type)
        if (obs == null) {
            obs = scope.launch {
                RunnerEngine.state.collect { s ->
                    if (s.phase == Phase.IDLE || s.phase == Phase.FINISHED || s.phase == Phase.CANCELLED) {
                        stopForeground(STOP_FOREGROUND_REMOVE)
                        stopSelf()
                    } else {
                        getSystemService(NotificationManager::class.java).notify(NOTIF_ID, build(s))
                    }
                }
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() { scope.cancel(); super.onDestroy() }

    private fun action(a: String, label: String, code: Int): NotificationCompat.Action {
        val pi = PendingIntent.getService(
            this, code, Intent(this, RunnerService::class.java).setAction(a),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Action.Builder(0, label, pi).build()
    }

    private fun build(s: RunState): Notification {
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        val title = when (s.phase) {
            Phase.PAUSED -> "⏸ Paused · Round ${s.round}/${s.totalRounds}"
            else -> "🥷 Round ${s.round}/${s.totalRounds} · ${s.index}/${s.total}"
        }
        val b = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.stat_sys_phone_call)
            .setContentTitle(title)
            .setContentText(s.banner)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(open)
        if (s.phase == Phase.PAUSED) b.addAction(action(ACT_RESUME, "Resume", 2))
        else b.addAction(action(ACT_PAUSE, "Pause", 1))
        b.addAction(action(ACT_CANCEL, "Cancel", 3))
        return b.build()
    }

    companion object {
        const val CHANNEL = "ninja_run"
        const val NOTIF_ID = 277
        const val ACT_PAUSE = "com.ussdninja.PAUSE"
        const val ACT_RESUME = "com.ussdninja.RESUME"
        const val ACT_CANCEL = "com.ussdninja.CANCEL"
    }
}
