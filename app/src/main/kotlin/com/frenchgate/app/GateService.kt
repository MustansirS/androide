package com.frenchgate.app

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import com.frenchgate.core.SECOND

/**
 * Notices when Instagram or YouTube is on the screen and, while they are locked, opens a French session instead.
 * Android tells it about these apps only, and never what they show: see res/xml/gate_service.xml.
 */
class GateService : AccessibilityService() {
    private var lastSent = -SECOND

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (event.packageName?.toString() !in BlockedApp.allPackages) return
        // Scrolling and changing pictures count too, so the gate also closes when time runs out inside the app.
        val now = SystemClock.elapsedRealtime()
        if (now - lastSent < SECOND) return
        val app = application as App
        if (!app.isLocked()) return
        lastSent = now
        startActivity(MainActivity.unlock(this))
    }

    override fun onInterrupt() = Unit

    companion object {
        /** Whether the user has switched it on in Android's settings. */
        fun isOn(context: Context): Boolean {
            val name = ComponentName(context, GateService::class.java)
            val all = Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty()
            return all.split(':').any { ComponentName.unflattenFromString(it) == name }
        }

        fun settings() = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
    }
}
