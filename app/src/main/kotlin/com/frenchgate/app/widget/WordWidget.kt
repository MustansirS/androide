package com.frenchgate.app.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.view.View
import android.widget.RemoteViews
import com.frenchgate.app.App
import com.frenchgate.app.MainActivity
import com.frenchgate.app.R
import com.frenchgate.core.WordTurn

/**
 * Words the user doesn't know well yet, with a new one every ten minutes.
 * A tap shows the next word, and the tick takes one out. On a lock screen a tap opens the word in the app.
 */
class WordWidget : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        val store = (context.applicationContext as App).storage.value.widget
        val now = System.currentTimeMillis()
        when (intent.action) {
            NEXT -> runCatching { store.save((store.turn ?: WordTurn(since = now)).tapped(now)) }
            // The app moves it to the known words when it next opens.
            KNOWN -> intent.getStringExtra(KNOWN)?.let { runCatching { store.markKnown(it, now) } }
            TICK -> Unit
            else -> return super.onReceive(context, intent)
        }
        redraw(context)
    }

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = redraw(context)
    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle?) = redraw(context)
    override fun onDisabled(context: Context) = context.getSystemService(AlarmManager::class.java).cancel(broadcast(context, TICK))

    companion object {
        private const val NEXT = "com.frenchgate.app.NEXT_WORD"
        private const val KNOWN = "com.frenchgate.app.KNOWN_WORD"
        private const val TICK = "com.frenchgate.app.TEN_MINUTES"

        private fun broadcast(context: Context, action: String, word: String? = null): PendingIntent =
            PendingIntent.getBroadcast(context, 0, Intent(context, WordWidget::class.java).setAction(action).putExtra(action, word),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

        /** Draws every widget again, and once more when the next word is due. */
        fun redraw(context: Context) {
            val app = context.applicationContext as App
            val manager = AppWidgetManager.getInstance(app) ?: return
            val ids = manager.getAppWidgetIds(ComponentName(app, WordWidget::class.java))
            if (ids.isEmpty()) return
            // Making the model sets the theme, and picks the first words if the app has never been opened.
            app.model
            val store = app.storage.value.widget
            val now = System.currentTimeMillis()
            val deck = store.currentDeck ?: return
            val turn = (store.turn ?: WordTurn(since = deck.made)).advanced(now)
            val card = turn.card(deck) ?: return
            // The mascot naps through every other word, so each change is easy to see.
            val isAwake = turn.position % 2 == 0

            for (id in ids) {
                val options = manager.getAppWidgetOptions(id)
                val isOnLockScreen = options.getInt(AppWidgetManager.OPTION_APPWIDGET_HOST_CATEGORY) == AppWidgetProviderInfo.WIDGET_CATEGORY_KEYGUARD
                fun views(width: Float, height: Float): RemoteViews {
                    val drawing = WidgetArt(app, width.toDouble(), height.toDouble())
                    return RemoteViews(app.packageName, R.layout.word_widget).apply {
                        setImageViewBitmap(R.id.picture, drawing.draw(card, isAwake, showsTick = !isOnLockScreen))
                        setContentDescription(R.id.picture, "${card.french}: ${card.english}. ${if (isOnLockScreen) "Open the word" else "Next word"}")
                        setOnClickPendingIntent(R.id.picture, if (isOnLockScreen)
                            PendingIntent.getActivity(app, 0, MainActivity.word(app, card.id), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
                            else broadcast(app, NEXT))
                        setViewVisibility(R.id.known, if (isOnLockScreen) View.GONE else View.VISIBLE)
                        setOnClickPendingIntent(R.id.known, broadcast(app, KNOWN, card.id))
                    }
                }
                @Suppress("DEPRECATION")
                val sizes = if (Build.VERSION.SDK_INT >= 31) options.getParcelableArrayList<SizeF>(AppWidgetManager.OPTION_APPWIDGET_SIZES) else null
                manager.updateAppWidget(id, if (Build.VERSION.SDK_INT >= 31 && !sizes.isNullOrEmpty()) RemoteViews(sizes.associateWith { views(it.width, it.height) })
                    else views(options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 160).toFloat(), options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 160).toFloat()))
            }
            // Waits for the screen to be on anyway, so it costs no battery.
            app.getSystemService(AlarmManager::class.java).setWindow(AlarmManager.RTC, turn.since + WordTurn.INTERVAL, 10 * 60_000L, broadcast(app, TICK))
        }
    }
}
