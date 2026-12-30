package com.frenchgate.app.ui

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.frenchgate.app.App
import com.frenchgate.app.AppModel
import com.frenchgate.app.BlockedApp
import com.frenchgate.app.GateService
import com.frenchgate.app.Speaker
import com.frenchgate.app.TimeUpNotice
import com.frenchgate.app.art.Look
import com.frenchgate.app.art.Mood
import com.frenchgate.app.art.Theme
import com.frenchgate.app.art.ThemeID
import com.frenchgate.app.art.ThemePack
import com.frenchgate.core.Example
import com.frenchgate.core.Section
import com.frenchgate.core.TatoebaContent
import com.frenchgate.core.WhatsNew
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private fun Context.open(intent: Intent) {
    try {
        startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        // Some phones have no screen of their own for this.
        startActivity(Intent(Settings.ACTION_SETTINGS))
    }
}

@Composable
fun SettingsScreen(model: AppModel, speaker: Speaker, open: (Screen) -> Unit, back: () -> Unit) = Page(back, spacing = 14.dp) {
    val context = LocalContext.current
    PageTitle("Settings")
    FormGroup(footer = "Turn this off to use French Gate just for learning.") {
        ToggleRow("Block ${model.blocked.names}", model.blockingOn) { model.blockingOn = it }
        if (model.blockingOn) FormLink("Choose apps to block", modifier = Modifier.testTag("blocked-apps")) { open(Screen.BlockedApps) }
    }
    if (model.blockingOn) FormGroup {
        val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { isAllowed ->
            model.timeUpNoticeOn = isAllowed
            if (!isAllowed) model.errorMessage = "Notifications are off for French Gate. You can allow them in Android's settings, under Apps."
        }
        model.unlockType?.let { current -> ChoiceRow("Exercise to unlock", current.id, model.unlockTypes.map { it.id to "${it.section.title}: ${it.name}" }) { model.useForUnlocking(it) } }
        ToggleRow("Tell me when time is up", model.timeUpNoticeOn) {
            if (it && !TimeUpNotice.isAllowed(context)) permission.launch(Manifest.permission.POST_NOTIFICATIONS) else model.timeUpNoticeOn = it
        }
        FormLink("Set up blocking") { open(Screen.Setup) }
    }
    FormGroup { FormLink("Theme", Theme.look.name, Modifier.testTag("themes")) { open(Screen.Themes) } }
    if (model.ownAnswers.isNotEmpty()) FormGroup {
        FormLink("Answers you added", "${model.ownAnswers.size}", Modifier.testTag("own-answers")) { open(Screen.OwnAnswers) }
    }
    FormGroup("Verbs", "Adds what a verb takes in brackets, as in “penser (– / à / de)”. A dash means that nothing can go there too. " +
        "After you answer, you also see what each one means. Verbs whose meaning changes are always explained.") {
        ToggleRow("Show à and de after verbs", model.showsVerbLinks) { model.showsVerbLinks = it }
    }
    FormGroup("Pronunciation", (if (speaker.voice == Speaker.Voice.MISSING) "$NO_VOICE\n\n" else "") +
        "Says French questions as they appear, French answers once you have answered, and each word you sort. Nothing is read by itself while your phone is on silent or vibrate. The speaker button always works.") {
        ToggleRow("Read French aloud", model.readsAloud) { model.readsAloud = it }
        FormLink("Choose a voice") {
            speaker.close()
            context.open(Speaker.settings())
        }
    }
    FormGroup("Speaking", "Adds a microphone button wherever the answer is in French. What it hears goes into the answer box, so you can correct it before you check. " +
        "The test shows how well your phone understands you. Vosk, which is free and open source, does that on the phone itself, without sending anything anywhere.") {
        ToggleRow("Answer by speaking", model.answersBySpeaking) { model.answersBySpeaking = it }
        FormLink("Speaking test", modifier = Modifier.testTag("speaking-test")) { open(Screen.SpeakingTest) }
    }
    FormGroup("Sentences", TatoebaContent.CREDIT) {
        fun web(address: String) = Intent(Intent.ACTION_VIEW, Uri.parse(address))
        FormLink("Tatoeba") { context.open(web(TatoebaContent.WEBSITE)) }
        FormLink("Licence: CC BY 2.0 FR") { context.open(web(TatoebaContent.LICENCE)) }
    }
    FormGroup { FormLink("What's new", "Version ${WhatsNew.version}", Modifier.testTag("whats-new-link")) { open(Screen.WhatsNew) } }
}

private const val NO_VOICE = "Your phone has no French voice yet. One free way to get one: install SherpaTTS from F-Droid and download a French voice in it. " +
    "Then choose SherpaTTS as the preferred engine in Android's speech settings. It works without internet from then on."

@Composable
fun SpeakerButton(speaker: Speaker, text: String) {
    val context = LocalContext.current
    var isExplaining by remember { mutableStateOf(false) }
    IconButton(Icons.speaker, "Hear it in French", { if (speaker.voice == Speaker.Voice.MISSING) isExplaining = true else speaker.say(text) }, Modifier.testTag("speak"))
    if (isExplaining) AlertDialog(
        { isExplaining = false }, containerColor = Theme.panel,
        title = { Text("No French voice", style = Theme.heading, color = Theme.text) },
        text = { Text(NO_VOICE, style = Theme.body, color = Theme.muted) },
        confirmButton = {
            TextButton("Speech settings") {
                isExplaining = false
                speaker.close()
                context.open(Speaker.settings())
            }
        },
        dismissButton = { TextButton("Not now") { isExplaining = false } },
    )
}

/** How to let French Gate notice when a blocked app opens. */
@Composable
fun SetupScreen(model: AppModel, isServiceOn: Boolean, back: () -> Unit) {
    val context = LocalContext.current
    val appInfo = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
    Page(back, spacing = 12.dp, bottom = {
        Column(Modifier.padding(20.dp, 12.dp), Arrangement.spacedBy(8.dp)) {
            GateButton("Open accessibility settings", isOutlined = isServiceOn) { context.open(GateService.settings()) }
            if (!isServiceOn) GateButton("Open app info", isOutlined = true) { context.open(appInfo) }
        }
    }) {
        HostView(ThemePack.current.guardian, Modifier.size(110.dp))
        PageTitle("Set up blocking")
        Box(Modifier.fillMaxWidth().testTag("setup-status").panel()) {
            if (isServiceOn) Label("Connected. You now need an exercise to open ${model.blocked.names}.", Icons.right, Theme.good, Theme.body)
            else Label("Not connected yet. It takes about two minutes, once.", Icons.circle, Theme.muted, Theme.body)
        }
        listOf(
            "Try to switch it on" to "Tap Open accessibility settings below. Choose French Gate, under Downloaded apps, and switch it on. If Android asks, tap Allow, and you're done.",
            "If Android says no" to "Android first refuses this to apps that don't come from a store: it shows “Restricted setting” or “App was denied access”. Come back here and tap Open app info.",
            "Allow restricted settings" to "In App info, tap the three dots at the top right, then Allow restricted settings. The dots only appear after Android has refused once.",
            "Switch it on again" to "Go back to the accessibility settings and switch French Gate on.",
            "Try it" to "Open ${model.blocked.firstName}. You should land back here in an exercise.",
        ).forEachIndexed { index, (title, details) ->
            Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.panel(), Arrangement.spacedBy(14.dp)) {
                Text("${index + 1}", Modifier.width(26.dp), style = Theme.title, color = Theme.accent, textAlign = TextAlign.Center)
                Column(Modifier.weight(1f), Arrangement.spacedBy(4.dp)) {
                    Text(title, style = Theme.heading, color = Theme.text)
                    Text(details, style = Theme.body, color = Theme.muted)
                }
            }
        }
        Caption("Android's warning about full control is the same for every such app. French Gate is only told when the apps you block, or your home screen, are on the screen. It can't read what they show, and it has no access to the internet. " +
            "It only sees apps in the same user profile.\n\nTo stop blocking for a while, use the switch in Settings.", Modifier.padding(top = 4.dp), align = TextAlign.Center)
    }
}

/** Every app on the phone, to choose which ones need a session. */
@Composable
fun BlockedAppsScreen(model: AppModel, back: () -> Unit) {
    val phone = model.blocked.phone
    // The chosen ones come first, and stay where they are while the screen is open.
    val apps by produceState<List<BlockedApp>?>(null) {
        val chosen = model.blocked.packages
        value = withContext(Dispatchers.IO) { phone.all().sortedBy { it.packageName !in chosen } }
    }
    ListPage("Apps to block", if (apps == null) "Looking for your apps…" else "These stay closed until you finish an exercise. One exercise opens all of them.",
        apps.orEmpty(), { it.packageName }, back) { app ->
        val isBlocked = app.packageName in model.blocked.packages
        Row(Modifier.fillMaxWidth().panel(), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
            val picture by produceState<ImageBitmap?>(null, app.packageName) { value = withContext(Dispatchers.IO) { phone.picture(app.packageName)?.asImageBitmap() } }
            Box(Modifier.size(40.dp)) { picture?.let { Image(it, null, Modifier.fillMaxSize()) } }
            ToggleRow(app.title, isBlocked, Modifier.testTag("block-${app.packageName}")) {
                if (it || model.blocked.canRemove(app.packageName)) model.blocked.set(app.packageName, it)
                else model.errorMessage = "Keep at least one app here. To stop blocking altogether, use the switch in Settings."
            }
        }
    }
}

/** Chooses a theme, and shows everything in it below. */
@Composable
fun ThemesScreen(model: AppModel, back: () -> Unit) = Page(back, spacing = 14.dp) {
    var isOpen by remember { mutableStateOf(false) }
    var mood by remember { mutableStateOf(Mood.CALM) }
    PageTitle("Themes")
    for (id in ThemeID.entries) ThemeCard(Look.named(id), Theme.look.id == id, Modifier.testTag("theme-${id.name}")) { model.useTheme(id) }
    Caption("The app icon changes once you leave the app.", align = TextAlign.Center)
    SectionLabel("Preview")
    Column(Modifier.panel(), Arrangement.spacedBy(12.dp)) {
        LivingScene(isOpen, Modifier.fillMaxWidth().height(170.dp))
        GateButton(if (isOpen) "Close the gate" else "Open the gate") { isOpen = !isOpen }
    }
    Column(Modifier.panel(), Arrangement.spacedBy(14.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for ((choice, name) in listOf(Mood.CALM to "Calm", Mood.HAPPY to "Happy", Mood.SAD to "Sad")) {
                val isChosen = mood == choice
                Box(Modifier.weight(1f).heightIn(min = 40.dp).selectable(isChosen, role = Role.RadioButton) { mood = choice }
                    .background(if (isChosen) Theme.accent else Theme.panel, PlateShape(7.dp)).border(1.dp, Theme.line.copy(alpha = 0.55f), PlateShape(7.dp)), Alignment.Center) {
                    Text(name, style = Theme.body, color = if (isChosen) Theme.onAction else Theme.text)
                }
            }
        }
        for (row in Section.entries.chunked(3)) Row {
            for (section in row) Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp), Alignment.CenterHorizontally) {
                SectionHostView(section, Modifier.size(88.dp), mood)
                Caption(if (section == Section.COGNATES) "Cognates" else section.title)
            }
        }
    }
    Column(Modifier.fillMaxWidth().cornerFrame(56.dp).padding(24.dp), Arrangement.spacedBy(8.dp)) {
        Text("la grenouille", style = Theme.title, color = Theme.text)
        Text("frog", style = Theme.body, color = Theme.action)
        Label("Correct", Icons.right, Theme.good)
        Label("Not quite", Icons.wrong, Theme.bad)
        Caption("Small print and explanations")
        GateButton("Another button", isOutlined = true) {}
    }
}

/** A theme shown in its own colours and lettering, whichever is in use. */
@Composable
private fun ThemeCard(look: Look, isChosen: Boolean, modifier: Modifier, choose: () -> Unit) {
    val plate = PlateShape(style = look.corners)
    Row(modifier.fillMaxWidth().selectable(isChosen, role = Role.RadioButton, onClick = choose)
        .background(Brush.verticalGradient(listOf(look.background, look.backgroundEnd)), plate)
        .border(if (isChosen) 2.5.dp else 1.5.dp, if (isChosen) look.action else look.line.copy(alpha = 0.6f), plate).padding(16.dp),
        Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Column(Modifier.weight(1f), Arrangement.spacedBy(4.dp)) {
            Text(look.name, style = look.title.copy(fontSize = 24.sp), color = look.text)
            Text(look.summary, style = look.caption, color = look.muted)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (color in listOf(look.action, look.accent, look.good, look.bad)) Box(Modifier.size(14.dp).background(color, CircleShape))
            }
        }
        Icon(if (isChosen) Icons.right else Icons.circle, if (isChosen) look.action else look.muted, 26.dp)
    }
}

/** Every answer added with "I was right", so a mistake can be taken back. */
@Composable
fun OwnAnswersScreen(model: AppModel, back: () -> Unit) {
    ListPage("Answers you added", if (model.ownAnswers.isEmpty()) "Answers you add with “I was right” are listed here."
        else "You said these were right, so they are accepted from now on. Remove any you are no longer sure about.",
        model.ownAnswers, { it.row }, back) { answer -> ListRow(AnnotatedString(answer.text), answer.question, "Remove") { model.removeOwnAnswer(answer) } }
}

/** A long list, drawn only as far as it shows. */
@Composable
fun <T> ListPage(title: String, explanation: String, items: List<T>, key: (T) -> Any, back: () -> Unit, header: (@Composable () -> Unit)? = null, row: @Composable (T) -> Unit) = Page(back, scrolls = false) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        item { PageTitle(title) }
        item { Caption(explanation, Modifier.padding(bottom = 8.dp), align = TextAlign.Center) }
        header?.let { item { it() } }
        items(items, key) { Box(if (Motion.isStill) Modifier else Modifier.animateItem()) { row(it) } }
    }
}

@Composable
fun ListRow(title: AnnotatedString, details: String, action: String, example: Example? = null, onClick: () -> Unit) = Column(Modifier.fillMaxWidth().panel(), Arrangement.spacedBy(4.dp)) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}, Arrangement.spacedBy(2.dp)) {
            Text(title, style = Theme.heading, color = Theme.text)
            Caption(details)
        }
        TextButton(action, label = "$action $title", onClick = onClick)
    }
    example?.let { ExampleText(it) }
}
