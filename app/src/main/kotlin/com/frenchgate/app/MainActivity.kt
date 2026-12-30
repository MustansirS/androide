package com.frenchgate.app

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import com.frenchgate.app.art.Theme
import com.frenchgate.app.ui.ArticleGuideScreen
import com.frenchgate.app.ui.BlockedAppsScreen
import com.frenchgate.app.ui.FinishedScreen
import com.frenchgate.app.ui.HomeScreen
import com.frenchgate.app.ui.KnownWordsScreen
import com.frenchgate.app.ui.LearningWordsScreen
import com.frenchgate.app.ui.PracticeScreen
import com.frenchgate.app.ui.RecallScreen
import com.frenchgate.app.ui.Motion
import com.frenchgate.app.ui.OwnAnswersScreen
import com.frenchgate.app.ui.Screen
import com.frenchgate.app.ui.SectionScreen
import com.frenchgate.app.ui.SessionEditor
import com.frenchgate.app.ui.SessionScreen
import com.frenchgate.app.ui.SettingsScreen
import com.frenchgate.app.ui.SetupScreen
import com.frenchgate.app.ui.SkillsScreen
import com.frenchgate.app.ui.SortScreen
import com.frenchgate.app.ui.SpeakingTestScreen
import com.frenchgate.app.ui.TextButton
import com.frenchgate.app.ui.ThemesScreen
import com.frenchgate.app.ui.WhatsNewScreen
import com.frenchgate.app.ui.WhatsNewSheet
import com.frenchgate.app.ui.WordSheet
import com.frenchgate.app.ui.themeBackground
import com.frenchgate.core.json

class MainActivity : ComponentActivity() {
    private val app get() = application as App
    private var isServiceOn by mutableStateOf(true)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) act(intent)
        setContent {
            LaunchedEffect(Theme.look) {
                val clear = android.graphics.Color.TRANSPARENT
                val style = if (Theme.look.isDark) SystemBarStyle.dark(clear) else SystemBarStyle.light(clear, Theme.ink.toArgb())
                enableEdgeToEdge(style, style)
            }
            Root(app, isServiceOn)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        act(intent)
    }

    private fun act(intent: Intent) {
        when (intent.action) {
            UNLOCK -> app.model.startUnlockSession(app.blockedApps.find(intent.getStringExtra(UNLOCK)))
            WORD -> app.model.openWord(intent.getStringExtra(WORD))
        }
    }

    override fun onStart() {
        super.onStart()
        app.model.returnedToFront()
        app.speaker.prepare()
    }

    override fun onResume() {
        super.onResume()
        isServiceOn = GateService.isOn(this)
    }

    override fun onStop() {
        super.onStop()
        if (isChangingConfigurations) return
        app.model.wentToBackground()
        app.matchIconToTheme()
    }

    companion object {
        private const val UNLOCK = "com.frenchgate.app.UNLOCK"
        private const val WORD = "com.frenchgate.app.WORD"

        fun open(context: Context) = Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        /** Straight into the session that earns time, after a blocked app was opened. */
        fun unlock(context: Context, packageName: String) = open(context).setAction(UNLOCK).putExtra(UNLOCK, packageName)
        fun word(context: Context, id: String) = open(context).setAction(WORD).putExtra(WORD, id)
    }
}

@Composable
private fun Root(app: App, isServiceOn: Boolean) {
    val model = app.model
    val speaker = app.speaker
    // Kept here so that leaving a session returns to the section it began in.
    var path by rememberSaveable(stateSaver = Saver({ json.encodeToString(it) }, { json.decodeFromString<List<Screen>>(it) })) { mutableStateOf(listOf<Screen>(Screen.Home)) }
    val places = rememberSaveableStateHolder()
    val open = { screen: Screen -> path = path + screen }
    val back = {
        places.removeState(path.last().toString())
        path = path.dropLast(1).ifEmpty { listOf(Screen.Home) }
    }
    val look = Theme.look
    MaterialTheme((if (look.isDark) darkColorScheme() else lightColorScheme()).copy(
        primary = look.action, onPrimary = look.onAction, surface = look.panel, onSurface = look.text, background = look.background, onSurfaceVariant = look.muted)) {
        val summary = model.summary
        // What fills the screen: a session, its result, or a place in the app.
        val shown: Any = if (model.isInSession) "session" else summary ?: path.last()
        AnimatedContent(shown, Modifier.fillMaxSize().themeBackground(), label = "screen",
            transitionSpec = { if (Motion.isStill) EnterTransition.None togetherWith ExitTransition.None else fadeIn() togetherWith fadeOut() }) { target ->
            when (target) {
                is AppModel.Summary -> FinishedScreen(model, speaker, target)
                is Screen -> places.SaveableStateProvider(target.toString()) {
                    BackHandler(target != Screen.Home) { back() }
                    when (target) {
                        Screen.Home -> HomeScreen(model, isServiceOn, open)
                        Screen.Settings -> SettingsScreen(model, speaker, open, back)
                        Screen.Setup -> SetupScreen(model, isServiceOn, back)
                        Screen.BlockedApps -> BlockedAppsScreen(model, back)
                        Screen.Themes -> ThemesScreen(model, back)
                        Screen.OwnAnswers -> OwnAnswersScreen(model, back)
                        Screen.Skills -> SkillsScreen(model, back)
                        Screen.Practice -> PracticeScreen(model, back)
                        Screen.Sort -> SortScreen(model, speaker, open, back)
                        Screen.KnownWords -> KnownWordsScreen(model, open, back)
                        Screen.ArticleGuide -> ArticleGuideScreen(back)
                        is Screen.Learning -> LearningWordsScreen(model, target.level, back)
                        is Screen.Recall -> RecallScreen(model, speaker, target.type, back)
                        Screen.WhatsNew -> WhatsNewScreen(back)
                        Screen.SpeakingTest -> SpeakingTestScreen(model, speaker, back)
                        is Screen.OfSection -> SectionScreen(model, target.section, open, back)
                        is Screen.Editor -> SessionEditor(model, target.type, back)
                    }
                }
                else -> SessionScreen(model, speaker)
            }
        }
        model.openedWord?.let { WordSheet(model, speaker, it) }
        // Never in the way of an exercise, or of a word opened from the lock screen.
        if (model.news.isNotEmpty() && shown == Screen.Home && model.openedWord == null) WhatsNewSheet(model)
        model.errorMessage?.let { message ->
            AlertDialog({ model.errorMessage = null }, containerColor = Theme.panel,
                title = { Text("Something went wrong", style = Theme.heading, color = Theme.text) },
                text = { Text(message, style = Theme.body, color = Theme.muted) },
                confirmButton = { TextButton("OK") { model.errorMessage = null } })
        }
    }
}
