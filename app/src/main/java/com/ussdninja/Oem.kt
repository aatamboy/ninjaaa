package com.ussdninja

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings

/** Shortcuts into the settings screens users need on Samsung / Infinix / Tecno / others. */
object Oem {
    private fun go(ctx: Context, i: Intent): Boolean = try {
        ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true
    } catch (_: Exception) { false }

    fun openAccessibility(ctx: Context) = go(ctx, Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))

    fun openAppInfo(ctx: Context) =
        go(ctx, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}")))

    fun openBattery(ctx: Context): Boolean =
        go(ctx, Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${ctx.packageName}")))
            || go(ctx, Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))

    fun openOemManager(ctx: Context): Boolean {
        val pkgs = listOf(
            "com.transsion.phonemaster", "com.samsung.android.lool", "com.miui.securitycenter",
            "com.coloros.safecenter", "com.oplus.battery", "com.huawei.systemmanager",
            "com.iqoo.secure", "com.vivo.permissionmanager"
        )
        for (p in pkgs) {
            val i = ctx.packageManager.getLaunchIntentForPackage(p) ?: continue
            if (go(ctx, i)) return true
        }
        return go(ctx, Intent(Intent.ACTION_POWER_USAGE_SUMMARY))
    }

    fun tip(): String {
        val m = (Build.MANUFACTURER + " " + Build.BRAND).lowercase()
        return when {
            "samsung" in m ->
                "Samsung One UI: Settings → Accessibility → Installed apps → USSD Ninja Helper → ON. " +
                "Then Settings → Battery → Background usage limits → Never sleeping apps → add USSD Ninja. " +
                "Open Recents, tap the app icon → \"Keep open\"."
            "infinix" in m || "tecno" in m || "itel" in m || "transsion" in m ->
                "Infinix/Tecno (XOS/HiOS): Settings → Accessibility → Downloaded apps → USSD Ninja Helper → ON. " +
                "In Phone Master (or Settings → Battery) allow Autostart and set the app to unrestricted / \"no limits\". " +
                "Lock the app card in Recents (pull down or tap the lock). Menu names vary by HiOS/XOS version."
            else ->
                "Settings → Accessibility → Installed/Downloaded apps → USSD Ninja Helper → ON. " +
                "Then set Battery → Unrestricted for this app and allow Autostart if your phone has that option."
        }
    }
}
