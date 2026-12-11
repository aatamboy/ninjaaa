package com.ussdninja

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.telecom.TelecomManager
import androidx.core.content.ContextCompat

object Dialer {
    /** Returns null on success, or a classified error string. Uses TelecomManager.placeCall so
     * it works from a foreground service without bringing the dialer UI to the front. */
    fun dial(ctx: Context, ussd: String, simIndex: Int): String? {
        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.CALL_PHONE) != PackageManager.PERMISSION_GRANTED)
            return "CALL_PHONE permission missing"
        val uri = Uri.parse("tel:" + Uri.encode(ussd))   // '#' -> %23
        return try {
            val tm = ctx.getSystemService(Context.TELECOM_SERVICE) as TelecomManager
            val extras = Bundle()
            if (simIndex >= 0 &&
                ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED
            ) {
                try {
                    tm.callCapablePhoneAccounts.getOrNull(simIndex)?.let {
                        extras.putParcelable(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, it)
                    }
                } catch (_: SecurityException) { }
            }
            tm.placeCall(uri, extras)
            null
        } catch (e: SecurityException) {
            "CALL_PHONE permission missing: ${e.message}"
        } catch (e: IllegalStateException) {
            "busy: ${e.message}" // TelecomManager throws this while a call is already active
        } catch (e: Exception) {
            // Fallback path some OEMs need; still goes through the classifier above.
            try {
                ctx.startActivity(Intent(Intent.ACTION_CALL, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                null
            } catch (e2: Exception) {
                "Dial failed: ${e2.message ?: e2.javaClass.simpleName}"
            }
        }
    }
}
