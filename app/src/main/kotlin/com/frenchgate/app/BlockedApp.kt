package com.frenchgate.app

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.provider.Settings
import android.telecom.TelecomManager
import android.view.inputmethod.InputMethodManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.graphics.drawable.toBitmap

data class BlockedApp(val packageName: String, val title: String)

/** What the phone knows about its apps. The app tests put in their own. */
interface PhoneApps {
    /** Every app that can be blocked, by name. Slow, so not for the main thread. */
    fun all(): List<BlockedApp>
    /** `null` if it isn't installed. */
    fun title(packageName: String): String?
    fun picture(packageName: String): Bitmap?
    fun launcher(packageName: String): Intent?
    /** Blocking these could lock the user out of the phone, or stop calls and typing. */
    fun neverBlocked(): Set<String>
    /** The home screen in use. */
    fun home(): String?
}

class InstalledApps(private val context: Context) : PhoneApps {
    // The app itself makes this before Android has set it up.
    private val packages by lazy { context.packageManager }
    private val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)

    override fun all(): List<BlockedApp> {
        val never = neverBlocked()
        return packages.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .map { it.activityInfo.packageName }.distinct().filter { it !in never }
            .mapNotNull { name -> title(name)?.let { BlockedApp(name, it) } }
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.title })
    }

    override fun title(packageName: String) = runCatching { packages.getApplicationLabel(packages.getApplicationInfo(packageName, 0)).toString() }.getOrNull()
    override fun picture(packageName: String) = runCatching { packages.getApplicationIcon(packageName).toBitmap(128, 128) }.getOrNull()
    override fun launcher(packageName: String) = packages.getLaunchIntentForPackage(packageName)

    override fun neverBlocked() = buildSet {
        add(context.packageName)
        add("com.android.settings")
        Intent(Settings.ACTION_SETTINGS).resolveActivity(packages)?.let { add(it.packageName) }
        packages.queryIntentActivities(homeIntent, 0).forEach { add(it.activityInfo.packageName) }
        context.getSystemService(TelecomManager::class.java)?.defaultDialerPackage?.let(::add)
        context.getSystemService(InputMethodManager::class.java)?.inputMethodList?.forEach { add(it.packageName) }
    }

    override fun home() = homeIntent.resolveActivity(packages)?.packageName
}

/** The apps that need a finished session, as chosen by the user. One unlock covers all of them. */
class BlockedApps(private val settings: SharedPreferences, val phone: PhoneApps) {
    var packages by mutableStateOf(settings.getStringSet(KEY, null)?.toSet() ?: STANDARD.map { it.packageName }.toSet())
        private set
    private var titles by mutableStateOf(findTitles())

    /** Such as "Instagram and YouTube", or "Instagram, TikTok and 3 more apps". */
    val names get() = when (titles.size) {
        0 -> "your apps"
        1, 2 -> titles.joinToString(" and ")
        3 -> "${titles[0]}, ${titles[1]} and ${titles[2]}"
        else -> "${titles[0]}, ${titles[1]} and ${titles.size - 2} more apps"
    }
    /** "is" or "are", to follow the names. */
    val verb get() = if (titles.size == 1) "is" else "are"
    val firstName get() = titles.firstOrNull() ?: "one of your apps"

    fun find(packageName: String?): BlockedApp? = packageName?.takeIf { it in packages }?.let { name -> phone.title(name)?.let { BlockedApp(name, it) } }

    /** At least one app stays blocked: the switch in Settings turns blocking off. */
    fun canRemove(packageName: String) = packages.any { it != packageName && phone.title(it) != null }

    fun set(packageName: String, isBlocked: Boolean) {
        packages = if (isBlocked) packages + packageName else packages - packageName
        settings.edit().putStringSet(KEY, packages).apply()
        refresh()
    }

    /** Apps come and go. */
    fun refresh() {
        titles = findTitles()
        GateService.watchAgain()
    }

    /** Before any of them is installed, the ones that would be blocked. */
    private fun findTitles() = packages.mapNotNull(phone::title).ifEmpty { STANDARD.filter { it.packageName in packages }.map { it.title } }
        .distinct().sortedWith(String.CASE_INSENSITIVE_ORDER)

    private companion object {
        const val KEY = "blockedApps"
        /** Until the user chooses. Also in res/xml/gate_service.xml. */
        val STANDARD = listOf(
            BlockedApp("com.instagram.android", "Instagram"), BlockedApp("com.instagram.lite", "Instagram"),
            BlockedApp("com.google.android.youtube", "YouTube"), BlockedApp("app.revanced.android.youtube", "YouTube"))
    }
}
