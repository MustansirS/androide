package com.frenchgate.app.ui

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.frenchgate.app.App
import com.frenchgate.app.AppModel
import com.frenchgate.app.Heard
import com.frenchgate.app.Speaker
import com.frenchgate.app.art.Theme
import com.frenchgate.core.Spoken
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private class Attempt(val line: Spoken.Line, val heard: Heard, val isFirst: Boolean)
private enum class Phase { READY, PREPARING, LISTENING }

/** Twenty things to say, to find out how well the phone understands its user. Nothing here counts as practice. */
@Composable
fun SpeakingTestScreen(model: AppModel, speaker: Speaker, back: () -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext as App
    val scope = rememberCoroutineScope()
    var index by remember { mutableIntStateOf(0) }
    val attempts = remember { mutableStateListOf<Attempt>() }
    var phase by remember { mutableStateOf(Phase.READY) }
    val isStopped = remember { AtomicBoolean() }
    val line = Spoken.lines.getOrNull(index)
    val latest = attempts.lastOrNull { it.line === line }

    // The first time takes a moment, so it starts while the user is still reading.
    LaunchedEffect(Unit) { withContext(Dispatchers.IO) { runCatching { app.ears.prepare() } } }
    DisposableEffect(Unit) { onDispose { isStopped.set(true) } }

    fun listen() {
        if (line == null || phase != Phase.READY) return
        speaker.stop()
        isStopped.set(false)
        phase = Phase.PREPARING
        scope.launch {
            try {
                val heard = withContext(Dispatchers.IO) {
                    app.ears.prepare()
                    app.microphone().use { sound ->
                        withContext(Dispatchers.Main) { phase = Phase.LISTENING }
                        app.ears.listen(sound, line.expected) { isStopped.get() }
                    }
                }
                attempts += Attempt(line, heard, attempts.none { it.line === line })
            } catch (error: java.io.IOException) {
                model.errorMessage = error.message
            } finally {
                phase = Phase.READY
            }
        }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { isAllowed ->
        if (isAllowed) listen() else model.errorMessage = "French Gate may not use the microphone. You can allow it in Android's settings, under Apps."
    }
    fun speak() {
        if (context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) listen()
        else permission.launch(Manifest.permission.RECORD_AUDIO)
    }

    Page(back, spacing = 14.dp, bottom = {
        Column(Modifier.padding(20.dp, 12.dp), Arrangement.spacedBy(8.dp)) {
            if (line == null) {
                GateButton("Copy the results") { context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Speaking test", report(attempts))) }
                GateButton("Start again", isOutlined = true) { attempts.clear(); index = 0 }
            } else {
                if (latest != null && phase == Phase.READY) GateButton("Next") { speaker.stop(); index++ }
                when (phase) {
                    Phase.READY -> GateButton(if (latest == null) "Speak" else "Try again", isOutlined = latest != null, onClick = ::speak)
                    Phase.PREPARING -> GateButton("Getting ready…", isEnabled = false) {}
                    Phase.LISTENING -> GateButton("Listening… tap when done") { isStopped.set(true) }
                }
            }
        }
    }) {
        PageTitle("Speaking test")
        if (line == null) Results(attempts) else {
            if (index == 0) Caption("Say 20 things, to see how well your phone understands you. It all stays on your phone, and none of it counts as practice.", align = TextAlign.Center)
            Caption("${index + 1} of ${Spoken.lines.size}", Modifier.testTag("speaking-progress"))
            Column(Modifier.fillMaxWidth().panel(), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) {
                Caption("Say this")
                Text(line.say, Modifier.testTag("say"), style = Theme.title, color = Theme.text, textAlign = TextAlign.Center)
                SpeakerButton(speaker, line.say)
                if (line.isTrick) Caption("This one is a trick. The app expects “${line.expected}” and should notice the difference.", align = TextAlign.Center)
            }
            if (latest != null && phase == Phase.READY) Column(Modifier.fillMaxWidth().panel(), Arrangement.spacedBy(12.dp)) {
                Ear("Listening freely", latest.heard.freely, line)
                Ear("Knowing the answer", latest.heard.withHint, line)
            }
        }
    }
}

@Composable
private fun Ear(title: String, heard: String, line: Spoken.Line) = Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(2.dp)) {
    val isRight = line.isUnderstood(heard)
    Label(title, if (isRight) Icons.right else Icons.wrong, if (isRight) Theme.good else Theme.bad)
    Text(if (heard.isEmpty()) "Heard nothing" else "Heard “$heard”", style = Theme.body, color = Theme.text)
}

@Composable
private fun Results(attempts: List<Attempt>) {
    Column(Modifier.fillMaxWidth().panel(), Arrangement.spacedBy(8.dp)) {
        Text("Listening freely: ${score(attempts) { it.freely }}", style = Theme.heading, color = Theme.text)
        Text("Knowing the answer: ${score(attempts) { it.withHint }}", style = Theme.heading, color = Theme.text)
        Caption("Counting your first try at each. In a trick, noticing the difference is what counts.")
    }
    for (attempt in attempts.filter { it.isFirst }) Column(Modifier.fillMaxWidth().panel(), Arrangement.spacedBy(8.dp)) {
        Text(attempt.line.say + if (attempt.line.isTrick) " (trick)" else "", style = Theme.heading, color = Theme.text)
        Ear("Listening freely", attempt.heard.freely, attempt.line)
        Ear("Knowing the answer", attempt.heard.withHint, attempt.line)
    }
}

private fun score(attempts: List<Attempt>, heard: (Heard) -> String) =
    "${attempts.count { it.isFirst && it.line.isUnderstood(heard(it.heard)) }} of ${Spoken.lines.size}"

/** Everything that was tried, to paste into a message. */
private fun report(attempts: List<Attempt>) = buildString {
    appendLine("French Gate speaking test, Android")
    appendLine("Freely: ${score(attempts) { it.freely }}. Knowing the answer: ${score(attempts) { it.withHint }}.")
    for (attempt in attempts) {
        fun ear(heard: String) = (if (attempt.line.isUnderstood(heard)) "✓" else "✗") + " “$heard”"
        append(attempt.line.say)
        if (attempt.line.isTrick) append(" (trick, expected: ${attempt.line.expected})")
        if (!attempt.isFirst) append(" (again)")
        appendLine(": freely ${ear(attempt.heard.freely)}, with hint ${ear(attempt.heard.withHint)}")
    }
}
