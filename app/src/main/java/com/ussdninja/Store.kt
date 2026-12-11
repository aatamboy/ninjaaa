package com.ussdninja

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Tiny persistent store: single-slot values, settings and run progress. */
object Store {
    private lateinit var sp: SharedPreferences

    private val _reply = MutableStateFlow<String?>(null)
    private val _last = MutableStateFlow<String?>(null)
    private val _rounds = MutableStateFlow("1")
    private val _dialOnly = MutableStateFlow(false)
    private val _sim = MutableStateFlow(-1)
    private val _loose = MutableStateFlow(false)
    private val _verified = MutableStateFlow(false)

    val reply: StateFlow<String?> get() = _reply
    val last: StateFlow<String?> get() = _last
    val rounds: StateFlow<String> get() = _rounds
    val dialOnly: StateFlow<Boolean> get() = _dialOnly
    val sim: StateFlow<Int> get() = _sim
    val looseMatch: StateFlow<Boolean> get() = _loose
    val verified: StateFlow<Boolean> get() = _verified

    fun init(ctx: Context) {
        sp = try {
            val masterKey = MasterKey.Builder(ctx).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build()
            EncryptedSharedPreferences.create(
                ctx, "ninja_secure", masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        } catch (e: Exception) {
            // Rare OEM Keystore quirks: fall back rather than crash the app on launch.
            Log.w("UssdNinja", "Encrypted prefs unavailable, falling back to plain storage", e)
            ctx.getSharedPreferences("ninja", Context.MODE_PRIVATE)
        }
        _reply.value = sp.getString("reply", null)
        _last.value = sp.getString("last", null)
        _rounds.value = sp.getString("rounds", "1") ?: "1"
        _dialOnly.value = sp.getBoolean("dialOnly", false)
        _sim.value = sp.getInt("sim", -1)
        _loose.value = sp.getBoolean("loose", false)
        _verified.value = sp.getBoolean("verified", false)
    }

    fun setReply(v: String?) { sp.edit().apply { if (v == null) remove("reply") else putString("reply", v) }.apply(); _reply.value = v }
    fun setLast(v: String?) { sp.edit().apply { if (v == null) remove("last") else putString("last", v) }.apply(); _last.value = v }
    fun setRounds(v: String) { sp.edit().putString("rounds", v).apply(); _rounds.value = v }
    fun setDialOnly(v: Boolean) { sp.edit().putBoolean("dialOnly", v).apply(); _dialOnly.value = v }
    fun setSim(v: Int) { sp.edit().putInt("sim", v).apply(); _sim.value = v }
    fun setLoose(v: Boolean) { sp.edit().putBoolean("loose", v).apply(); _loose.value = v }
    fun setVerified(v: Boolean) { sp.edit().putBoolean("verified", v).apply(); _verified.value = v }

    // ---- run progress (survives process death so a run can be resumed) ----
    val progActive get() = sp.getBoolean("p_active", false)
    val progRound get() = sp.getInt("p_round", 1)
    val progIndex get() = sp.getInt("p_index", 0)   // next 0-based index to run
    val progRounds get() = sp.getInt("p_rounds", 1)
    val progOk get() = sp.getInt("p_ok", 0)
    val progFailed get() = sp.getInt("p_failed", 0)
    val progLog get() = sp.getString("p_log", "") ?: ""

    fun saveProgress(round: Int, nextIndex: Int, rounds: Int, ok: Int, failed: Int) {
        sp.edit().putBoolean("p_active", true).putInt("p_round", round)
            .putInt("p_index", nextIndex).putInt("p_rounds", rounds)
            .putInt("p_ok", ok).putInt("p_failed", failed).apply()
    }
    /** Keeps only the tail so this never grows unbounded in the encrypted prefs file. */
    fun saveLog(lines: List<String>) {
        sp.edit().putString("p_log", lines.takeLast(60).joinToString("
")).apply()
    }
    fun clearProgress() { sp.edit().putBoolean("p_active", false).apply() }

    // ---- crash diagnostics (survives restarts; shown on the Diagnostics card) ----
    val crashCount get() = sp.getInt("crash_count", 0)
    val lastCrash get() = sp.getString("crash_last", null)
    fun recordCrash(summary: String) {
        sp.edit().putInt("crash_count", crashCount + 1).putString("crash_last", summary).apply()
    }
    fun clearCrashes() { sp.edit().remove("crash_count").remove("crash_last").apply() }
}
