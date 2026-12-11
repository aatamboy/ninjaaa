package com.ussdninja

/**
 * Central place that turns a raw failure into: (a) a category, (b) whether it's worth
 * retrying automatically, and (c) a human explanation. Every recoverable-error path in the
 * app should go through here instead of inventing its own message, so behaviour stays
 * consistent and every failure ends up classified rather than just "something broke".
 */
enum class ErrorKind(val retryable: Boolean) {
    TELEPHONY_BUSY(true),        // line in use / call already active — transient
    NO_SIGNAL(true),             // airplane mode, no service, radio warming up
    NO_SIM(false),                // nothing to dial with
    PERMISSION_DENIED(false),     // needs the user to grant something
    ACCESSIBILITY_LOST(true),     // OEM killed the helper mid-run — can fall back
    ACCESSIBILITY_BLOCKED(false), // helper alive but OEM won't let it type/click
    CARRIER_TIMEOUT(true),        // dialog never showed / USSD session timed out
    STORAGE_FAULT(false),         // Room/DB I/O problem
    UNKNOWN(true)
}

object ErrorKit {
    fun classify(message: String?): ErrorKind {
        val m = (message ?: "").lowercase()
        return when {
            "call_phone" in m || "permission" in m -> ErrorKind.PERMISSION_DENIED
            "no sim" in m || "sim_state" in m || "absent" in m -> ErrorKind.NO_SIM
            "airplane" in m || "out of service" in m || "no service" in m || "radio" in m -> ErrorKind.NO_SIGNAL
            "busy" in m || "offhook" in m || "call in progress" in m || "ringing" in m -> ErrorKind.TELEPHONY_BUSY
            "blocks set_text" in m || "won't let" in m || "blocked" in m -> ErrorKind.ACCESSIBILITY_BLOCKED
            "no ussd dialog" in m || "timeout" in m -> ErrorKind.CARRIER_TIMEOUT
            "database" in m || "sqlite" in m || "room" in m -> ErrorKind.STORAGE_FAULT
            "accessibility" in m || "helper" in m -> ErrorKind.ACCESSIBILITY_LOST
            else -> ErrorKind.UNKNOWN
        }
    }

    fun explain(kind: ErrorKind): String = when (kind) {
        ErrorKind.TELEPHONY_BUSY -> "The line was busy — waiting a moment and retrying."
        ErrorKind.NO_SIGNAL -> "No cellular signal right now — waiting for it to come back."
        ErrorKind.NO_SIM -> "No SIM detected. Insert one and restart the run."
        ErrorKind.PERMISSION_DENIED -> "A permission is missing. Open the Setup Guide to grant it."
        ErrorKind.ACCESSIBILITY_LOST -> "The accessibility helper got killed by the OEM — switching to dial-only mode for the rest of this run."
        ErrorKind.ACCESSIBILITY_BLOCKED -> "This phone's OEM is blocking auto-typing. Try Compatibility mode, or use dial-only."
        ErrorKind.CARRIER_TIMEOUT -> "The carrier didn't respond in time — logging it and moving on."
        ErrorKind.STORAGE_FAULT -> "A storage hiccup occurred. Your data is safe; this step was skipped."
        ErrorKind.UNKNOWN -> "An unexpected hiccup — logging it and moving on."
    }

    fun emoji(kind: ErrorKind): String = when (kind) {
        ErrorKind.TELEPHONY_BUSY -> "📵"; ErrorKind.NO_SIGNAL -> "📶"; ErrorKind.NO_SIM -> "📴"
        ErrorKind.PERMISSION_DENIED -> "🔑"; ErrorKind.ACCESSIBILITY_LOST -> "🧩"
        ErrorKind.ACCESSIBILITY_BLOCKED -> "🚧"; ErrorKind.CARRIER_TIMEOUT -> "⏱"
        ErrorKind.STORAGE_FAULT -> "💾"; ErrorKind.UNKNOWN -> "❓"
    }
}
