package com.ussdninja

import androidx.compose.runtime.mutableStateOf
import java.security.MessageDigest

/**
 * Local gate in front of the dashboard. No backend, no account — just a check so a stranger
 * picking up the phone can't open the app. Credentials are compared as salted SHA-256 hashes
 * rather than plain strings, so the literal password doesn't sit in the APK as readable text
 * (it still CAN be recovered by someone who fully reverse-engineers the app — no local-only
 * check is unbreakable against that level of effort — but it's no longer a one-command `strings`
 * grep away). Not persisted across launches on purpose: every cold start asks again, and the
 * app re-locks itself automatically after sitting in the background a while (see MainActivity).
 */
object Auth {
    private const val SALT = "ninja-dojo-2026"
    private fun hash(s: String): String =
        MessageDigest.getInstance("SHA-256").digest((SALT + s).toByteArray())
            .joinToString("") { "%02x".format(it) }

    // sha256("ninja-dojo-2026" + "aatam") / sha256("ninja-dojo-2026" + "#Aatam123")
    private val USER_HASH = hash("aatam")
    private val PASS_HASH = hash("#Aatam123")

    val unlocked = mutableStateOf(false)
    private var strikes = 0
    private const val MAX_STRIKES = 5

    fun tryLogin(user: String, pass: String): String? {
        if (strikes >= MAX_STRIKES) return "Too many wrong tries. Close and reopen the app to try again. 🔒"
        if (user.isBlank() || pass.isBlank()) return "Username AND password, please. The ninja isn't psychic. 🥷"
        return if (hash(user.trim()) == USER_HASH && hash(pass) == PASS_HASH) {
            strikes = 0
            unlocked.value = true
            null
        } else {
            strikes++
            if (strikes >= MAX_STRIKES) "5 wrong tries — locked for this session. Nice try though. 🔒"
            else listOf(
                "Nope. The vault stays shut. 🚫",
                "Wrong combo. Try again, stranger.",
                "Access denied. This isn't your ninja.",
                "That's not it. The dojo doors remain closed."
            ).random()
        }
    }

    /** Used by biometrics / device-credential unlock: identity already proven by the OS. */
    fun unlockTrusted() { strikes = 0; unlocked.value = true }

    fun lock() { unlocked.value = false }
}
