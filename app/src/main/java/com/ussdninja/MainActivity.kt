package com.ussdninja

import android.graphics.Color
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.fragment.app.FragmentActivity

/**
 * FragmentActivity (not plain ComponentActivity) because androidx.biometric needs a
 * FragmentManager to host its system prompt. Compose's setContent works on it the same way.
 */
class MainActivity : FragmentActivity() {
    private var backgroundedAt = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Block screenshots / screen recording and hide app contents from the Recents thumbnail —
        // the dashboard shows reply/last numbers and live USSD strings, worth keeping off-screen.
        window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContent {
            NinjaTheme {
                val unlocked by Auth.unlocked
                if (unlocked) DashboardScreen() else LoginScreen(onUnlocked = {})
            }
        }
    }

    override fun onStop() {
        super.onStop()
        backgroundedAt = System.currentTimeMillis()
    }

    override fun onResume() {
        super.onResume()
        // Auto re-lock after 2 minutes in the background, UNLESS a run is actively dialing
        // (so opening Settings to flip the Accessibility toggle doesn't boot you out mid-task).
        if (backgroundedAt != 0L && System.currentTimeMillis() - backgroundedAt > 2 * 60_000L) {
            if (!RunnerEngine.isBusy()) Auth.lock()
            backgroundedAt = 0L
        }
    }
}
