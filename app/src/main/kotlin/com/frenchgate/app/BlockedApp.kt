package com.frenchgate.app

import android.content.Context
import android.content.Intent

/**
 * The apps that need a finished session. One unlock covers all of them.
 * @property packages the app itself first, then its variants. Also listed in res/xml/gate_service.xml and the manifest.
 */
enum class BlockedApp(val title: String, val packages: List<String>) {
    INSTAGRAM("Instagram", listOf("com.instagram.android", "com.instagram.lite")),
    YOUTUBE("YouTube", listOf("com.google.android.youtube", "app.revanced.android.youtube"));

    /** `null` if it isn't installed. */
    fun launcher(context: Context): Intent? = packages.firstNotNullOfOrNull { context.packageManager.getLaunchIntentForPackage(it) }

    companion object {
        val allNames = entries.joinToString(" and ") { it.title }
        val allPackages = entries.flatMap { it.packages }.toSet()
    }
}
