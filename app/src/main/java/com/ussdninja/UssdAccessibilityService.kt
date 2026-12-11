package com.ussdninja

import android.accessibilityservice.AccessibilityService
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

/**
 * Reads the USSD pop-up, types the reply number, presses Send, then dismisses the result dialog.
 * Only does anything while RunnerEngine has an active step (UssdBridge.active != null).
 */
class UssdAccessibilityService : AccessibilityService() {
    private val handler = Handler(Looper.getMainLooper())
    private var scheduled = false

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        UssdBridge.connected.value = true
    }

    override fun onUnbind(intent: Intent?): Boolean {
        instance = null
        UssdBridge.connected.value = false
        return super.onUnbind(intent)
    }

    override fun onInterrupt() {}

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (UssdBridge.active == null) return
        if (event?.packageName?.toString() == packageName) return
        schedule(300)
    }

    fun kick() { handler.post { schedule(600) } }

    private fun schedule(delayMs: Long) {
        if (scheduled) return
        scheduled = true
        handler.postDelayed({ scheduled = false; tick() }, delayMs)
    }

    private fun tick() {
        val ctx = UssdBridge.active ?: return
        try {
            handle(ctx)
        } catch (e: Exception) {
            // AccessibilityNodeInfo frequently goes stale mid-read on some OEM dialers; one bad
            // read should not kill the whole step. Swallow, log, and let the next poll retry.
            Log.w("UssdNinja", "handle() failed (likely a stale node) — will retry", e)
        }
        if (UssdBridge.active === ctx && !ctx.done) schedule(600) // self-poll: some OEMs drop events
    }

    private fun handle(ctx: StepCtx) {
        val now = SystemClock.elapsedRealtime()
        for (root in candidateRoots()) {
            val snap = snapshot(root)
            if (snap.edit == null && snap.buttons.isEmpty()) continue // progress dialog / nothing useful
            UssdBridge.eventsSeen++
            val msg = snap.texts.joinToString(" ").replace(Regex("\\s+"), " ").trim()
            val edit = snap.edit

            if (edit != null) {
                if (!ctx.sent) {
                    if (!ctx.typed) {
                        ctx.typeTries++
                        ctx.typed = typeInto(edit, ctx.reply)
                        ctx.typedAt = now
                        if (!ctx.typed && ctx.typeTries >= 4) {
                            dismiss(snap)
                            ctx.finish(StepResult(false, "Couldn't type into the USSD box (this OEM blocks SET_TEXT/PASTE)"))
                        }
                        return
                    }
                    edit.refresh()
                    val cur = edit.text?.toString()?.filter { it in '0'..'9' }
                    if (cur != ctx.reply && ctx.typeTries < 4) { ctx.typed = false; return }
                    val send = pick(snap.buttons, SEND) ?: snap.buttons.firstOrNull { !isCancel(it) }
                    if (send != null && click(send)) {
                        ctx.sent = true
                        ctx.sentAt = now
                        Store.setVerified(true)
                    }
                    return
                }
                if (now - ctx.sentAt > 4000) {
                    dismiss(snap)
                    ctx.finish(StepResult(false, "Unexpected extra prompt: ${msg.take(120)}"))
                }
                return
            }

            // No input box => this is a message dialog.
            if (WAITING.containsMatchIn(msg) && now - ctx.beganAt < 6000) return
            dismiss(snap)
            ctx.finish(
                if (ctx.sent) StepResult(true, "Reply sent → ${msg.ifBlank { "(no message)" }.take(140)}")
                else StepResult(false, "No reply prompt appeared: ${msg.ifBlank { "(empty dialog)" }.take(140)}")
            )
            return
        }
    }

    // ---------------------------------------------------------------- helpers

    private class Snap {
        val texts = mutableListOf<String>()
        var edit: AccessibilityNodeInfo? = null
        val buttons = mutableListOf<AccessibilityNodeInfo>()
    }

    private fun snapshot(root: AccessibilityNodeInfo): Snap { val s = Snap(); walk(root, s, 0); return s }

    private fun walk(n: AccessibilityNodeInfo?, s: Snap, depth: Int) {
        if (n == null || depth > 30) return
        val cls = n.className?.toString().orEmpty()
        val txt = n.text?.toString()?.trim().orEmpty()
        when {
            cls.contains("EditText") -> { if (s.edit == null) s.edit = n }
            cls.contains("Button") || (n.isClickable && txt.isNotEmpty() && n.childCount == 0) -> s.buttons.add(n)
            txt.isNotEmpty() -> s.texts.add(txt)
        }
        for (i in 0 until n.childCount) walk(n.getChild(i), s, depth + 1)
    }

    private fun candidateRoots(): List<AccessibilityNodeInfo> {
        val list = mutableListOf<AccessibilityNodeInfo>()
        try { windows.forEach { w -> try { w.root?.let { list.add(it) } } catch (_: Exception) { } } }
        catch (_: Exception) { }
        try { rootInActiveWindow?.let { r -> if (list.none { it.windowId == r.windowId }) list.add(r) } }
        catch (_: Exception) { }
        return try { list.filter { pkgOk(runCatching { it.packageName?.toString() }.getOrNull()) } }
        catch (_: Exception) { emptyList() }
    }

    private fun pkgOk(p: String?): Boolean {
        if (p == null || p == packageName || p == "com.android.systemui") return false
        if (Store.looseMatch.value) return true
        return WHITELIST.any { p.contains(it) }
    }

    private fun typeInto(edit: AccessibilityNodeInfo, text: String): Boolean = try {
        edit.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        if (edit.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)) true
        else {
            (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
                .setPrimaryClip(ClipData.newPlainText("reply", text))
            edit.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
            edit.performAction(AccessibilityNodeInfo.ACTION_PASTE)
        }
    } catch (_: Exception) { false }

    private fun label(n: AccessibilityNodeInfo) = (n.text ?: n.contentDescription)?.toString()?.trim().orEmpty()
    private fun isCancel(n: AccessibilityNodeInfo) = label(n).lowercase() in CANCEL

    private fun pick(buttons: List<AccessibilityNodeInfo>, labels: List<String>): AccessibilityNodeInfo? {
        for (l in labels) buttons.firstOrNull { label(it).equals(l, true) }?.let { return it }
        return null
    }

    private fun click(node: AccessibilityNodeInfo): Boolean = try {
        var n: AccessibilityNodeInfo? = node
        while (n != null && !n.isClickable) n = n.parent
        n?.performAction(AccessibilityNodeInfo.ACTION_CLICK) ?: false
    } catch (_: Exception) { false }

    private fun dismiss(snap: Snap) {
        val b = pick(snap.buttons, OK) ?: snap.buttons.firstOrNull()
        if (b == null || !click(b)) performGlobalAction(GLOBAL_ACTION_BACK)
    }

    companion object {
        @Volatile var instance: UssdAccessibilityService? = null

        private val SEND = listOf("send", "ok", "submit", "reply", "envoyer", "enviar", "إرسال", "ارسال", "okay", "yes", "continue")
        private val OK = listOf("ok", "okay", "dismiss", "close", "done", "cancel", "موافق", "تم", "إلغاء", "إغلاق")
        private val CANCEL = setOf("cancel", "dismiss", "close", "no", "annuler", "cancelar", "إلغاء", "إغلاق")
        private val WAITING = Regex("running|please wait|loading|processing|in progress|connecting", RegexOption.IGNORE_CASE)
        private val WHITELIST = listOf(
            "phone", "telecom", "dialer", "ussd", "mmi", "incall", "stk", "transsion", "mediatek", "hios", "xos"
        )

        fun isEnabled(ctx: Context): Boolean {
            val cr = ctx.contentResolver
            if (Settings.Secure.getInt(cr, Settings.Secure.ACCESSIBILITY_ENABLED, 0) != 1) return false
            val enabled = Settings.Secure.getString(cr, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
            val cn = ComponentName(ctx, UssdAccessibilityService::class.java)
            return enabled.split(':').any {
                it.equals(cn.flattenToString(), true) || it.equals(cn.flattenToShortString(), true)
            }
        }

        /** Best-effort: close whatever USSD dialog is on screen (used on cancel / timeout). */
        fun dismissNow() {
            val s = instance ?: return
            s.handler.post {
                try {
                    for (root in s.candidateRoots()) {
                        val snap = s.snapshot(root)
                        if (snap.edit != null || snap.buttons.isNotEmpty()) { s.dismiss(snap); return@post }
                    }
                } catch (_: Exception) { }
            }
        }
    }
}
