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
 * Notices when a blocked app is on the screen and, while it is locked, opens a French session instead.
 * Android tells it about these apps and the home screen only, and never what they show: see res/xml/gate_service.xml.
 */
class GateService : AccessibilityService() {
    private var lastSent = -SECOND
    private var watched = emptySet<String>()
    /** The last one of them to come to the front. */
    private var opened: String? = null

    override fun onServiceConnected() {
        current = this
        watch()
    }

    override fun onDestroy() {
        if (current === this) current = null
        super.onDestroy()
    }

    /** Tells Android which apps to report. */
    private fun watch() {
        val apps = (application as App).blockedApps
        watched = apps.packages - apps.phone.neverBlocked()
        serviceInfo = (serviceInfo ?: return).apply { packageNames = (watched + listOfNotNull(apps.phone.home())).toTypedArray() }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        val name = event.packageName?.toString() ?: return
        // A widget on the home screen changes in the name of its app, which is not open then. A touch always counts:
        // Android 10 doesn't tell when someone comes back from the list of recent apps.
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) opened = name
        if (name != opened || name !in watched) return
        // Scrolling and changing pictures count too, so the gate also closes when time runs out inside the app.
        val now = SystemClock.elapsedRealtime()
        if (now - lastSent < SECOND) return
        if (!(application as App).isLocked()) return
        lastSent = now
        startActivity(MainActivity.unlock(this, name))
    }

    override fun onInterrupt() = Unit

    companion object {
        private var current: GateService? = null

        /** After the choice of apps has changed. */
        fun watchAgain() { current?.watch() }

        /** Whether the user has switched it on in Android's settings. */
        fun isOn(context: Context): Boolean {
            val name = ComponentName(context, GateService::class.java)
            val all = Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty()
            return all.split(':').any { ComponentName.unflattenFromString(it) == name }
        }

        fun settings() = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
    }
}
