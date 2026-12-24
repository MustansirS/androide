package com.frenchgate.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Switches the right icon on after an update, because the update may have removed the theme in use. */
class AfterUpdate : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val app = context.applicationContext as App
        // Making the model loads the saved theme.
        app.model
        app.matchIconToTheme()
    }
}
