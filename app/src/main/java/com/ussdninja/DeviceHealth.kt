package com.ussdninja

import android.content.Context
import android.content.pm.PackageManager
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat

data class Health(
    val hasTelephony: Boolean,
    val hasSim: Boolean,
    val airplaneMode: Boolean,
    val callIdle: Boolean,
    val a11yOn: Boolean,
    val a11yConnected: Boolean,
    val battUnrestricted: Boolean
)

/** One place that answers "is this phone ready to dial right now", used both as a pre-flight
 * check before each USSD step and as the data behind the Diagnostics card. */
object DeviceHealth {
    fun snapshot(ctx: Context): Health {
        val tm = ctx.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
        val hasTelephony = ctx.packageManager.hasSystemFeature(PackageManager.FEATURE_TELEPHONY)
        val simOk = try { tm?.simState == TelephonyManager.SIM_STATE_READY } catch (_: Exception) { true }
        val airplane = try {
            android.provider.Settings.Global.getInt(ctx.contentResolver, android.provider.Settings.Global.AIRPLANE_MODE_ON, 0) != 0
        } catch (_: Exception) { false }
        val idle = try {
            if (ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.READ_PHONE_STATE)
                == PackageManager.PERMISSION_GRANTED
            ) tm?.callState == TelephonyManager.CALL_STATE_IDLE else true
        } catch (_: Exception) { true }
        val battOk = try {
            (ctx.getSystemService(Context.POWER_SERVICE) as android.os.PowerManager)
                .isIgnoringBatteryOptimizations(ctx.packageName)
        } catch (_: Exception) { false }
        return Health(
            hasTelephony = hasTelephony, hasSim = simOk, airplaneMode = airplane, callIdle = idle,
            a11yOn = UssdAccessibilityService.isEnabled(ctx),
            a11yConnected = UssdBridge.connected.value, battUnrestricted = battOk
        )
    }

    /** Returns null when ready to dial, or a classified blocking reason otherwise. */
    fun blockingReason(h: Health): ErrorKind? = when {
        !h.hasTelephony -> ErrorKind.NO_SIM
        h.airplaneMode -> ErrorKind.NO_SIGNAL
        !h.hasSim -> ErrorKind.NO_SIM
        !h.callIdle -> ErrorKind.TELEPHONY_BUSY
        else -> null
    }
}
