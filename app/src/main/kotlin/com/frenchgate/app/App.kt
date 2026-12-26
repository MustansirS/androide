package com.frenchgate.app

import android.app.Application
import android.content.ComponentName
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.frenchgate.app.art.ThemeID
import com.frenchgate.app.art.ThemePack
import com.frenchgate.app.widget.WordWidget
import com.frenchgate.core.Catalog
import com.frenchgate.core.Unlock
import java.util.concurrent.ConcurrentHashMap
import kotlin.concurrent.thread

class App : Application() {
    var storage = lazy { Storage(this) }
        private set
    /** The app tests put in their own. */
    var phoneApps: PhoneApps = InstalledApps(this)
    private var lazyBlocked = lazy { BlockedApps(storage.value.settings, phoneApps) }
    val blockedApps get() = lazyBlocked.value
    private var lazyModel = lazy { makeModel() }
    /** Made when a screen or widget first needs it; checking the lock does not. */
    val model get() = lazyModel.value
    val speaker by lazy { Speaker(this) }
    /** The app tests put in their own ears and sound. */
    var ears: Ears = VoskEars(this)
    var microphone: () -> Sound = ::Microphone

    private fun makeModel() = AppModel(storage.value, blockedApps, object : Phone {
        override fun redrawWidgets() = WordWidget.redraw(this@App)
        override fun scheduleTimeUpNotice(unlock: Unlock?) = TimeUpNotice.schedule(this@App, unlock)
    }).also {
        // Reads all content ahead of time, so the first exercise does not have to wait for it.
        thread(priority = Thread.MIN_PRIORITY) { Catalog.warmUp() }
    }

    /** Each app test gets its own empty storage. */
    fun useTestStorage(name: String) {
        storage = lazy { Storage(this, name) }
        lazyBlocked = lazy { BlockedApps(storage.value.settings, phoneApps) }
        lazyModel = lazy { makeModel() }
    }

    fun isLocked() = storage.value.settings.getBoolean(AppModel.BLOCKING, true) && !storage.value.gate.isUnlocked(System.currentTimeMillis())

    /** Only for when the app is out of sight: Android closes an app whose icon is switched off. */
    fun matchIconToTheme() {
        val wanted = ThemePack.current.icon
        val icons = ThemeID.entries.map { ThemePack.named(it).icon }
        // The new one first, so the app is never without an icon.
        for (icon in listOf(wanted) + (icons - wanted)) {
            val name = ComponentName(packageName, "com.frenchgate.app.$icon")
            val state = if (icon == wanted) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            if (packageManager.getComponentEnabledSetting(name) != state) packageManager.setComponentEnabledSetting(name, state, PackageManager.DONT_KILL_APP)
        }
    }

    private val pictures = ConcurrentHashMap<String, Bitmap>()

    /** One of the pictures in res/drawable-nodpi. */
    fun picture(name: String): Bitmap = pictures.getOrPut(name) { BitmapFactory.decodeResource(resources, PICTURES.getValue(name)) }

    private companion object {
        val PICTURES = mapOf(
            "aphrodite" to R.drawable.aphrodite, "apollo" to R.drawable.apollo, "ares" to R.drawable.ares, "hephaestus" to R.drawable.hephaestus,
            "hercules" to R.drawable.hercules, "hermes" to R.drawable.hermes, "medusa" to R.drawable.medusa, "olive_tree" to R.drawable.olive_tree,
            "olympus" to R.drawable.olympus, "owl" to R.drawable.owl, "parthenon" to R.drawable.parthenon, "pegasus" to R.drawable.pegasus,
            "perseus" to R.drawable.perseus, "poseidon" to R.drawable.poseidon, "socrates" to R.drawable.socrates,
            "reader" to R.drawable.reader, "courier" to R.drawable.courier, "shopper" to R.drawable.shopper, "gardener" to R.drawable.gardener, "sprinter" to R.drawable.sprinter, "masked" to R.drawable.masked, "friend" to R.drawable.friend, "tinkerers" to R.drawable.tinkerers, "caller" to R.drawable.caller, "lookout" to R.drawable.lookout, "robo" to R.drawable.robo, "armchair" to R.drawable.armchair,
            "astronomer" to R.drawable.astronomer, "rook" to R.drawable.rook, "wanderer" to R.drawable.wanderer, "devil" to R.drawable.devil,
            "rocketeer" to R.drawable.rocketeer, "cat_king" to R.drawable.cat_king, "hare" to R.drawable.hare, "shaman" to R.drawable.shaman,
            "dreamer" to R.drawable.dreamer, "nail_lord" to R.drawable.nail_lord, "cat" to R.drawable.cat, "wisp" to R.drawable.wisp, "mummy" to R.drawable.mummy,
        )
    }
}
