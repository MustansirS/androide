package com.frenchgate.app.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.frenchgate.app.App
import com.frenchgate.app.AppModel
import com.frenchgate.app.Heard
import com.frenchgate.app.Speaker
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Listens to the user, one thing at a time. */
class Listener(private val app: App, private val model: AppModel, private val speaker: Speaker, private val scope: CoroutineScope) {
    enum class Phase { READY, PREPARING, LISTENING }

    var phase by mutableStateOf(Phase.READY)
        private set
    private val isStopped = AtomicBoolean()
    private var next: (() -> Unit)? = null
    internal var askPermission = {}

    fun listen(hint: String?, onHeard: (Heard) -> Unit) {
        if (phase != Phase.READY) return
        if (app.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            next = { listen(hint, onHeard) }
            return askPermission()
        }
        speaker.stop()
        isStopped.set(false)
        phase = Phase.PREPARING
        scope.launch {
            try {
                val heard = withContext(Dispatchers.IO) {
                    app.ears.prepare()
                    app.microphone().use { sound ->
                        withContext(Dispatchers.Main) { phase = Phase.LISTENING }
                        app.ears.listen(sound, hint) { isStopped.get() }
                    }
                }
                onHeard(heard)
            } catch (error: IOException) {
                model.errorMessage = error.message
            } finally {
                phase = Phase.READY
            }
        }
    }

    fun stop() = isStopped.set(true)

    internal fun permissionAnswered(isAllowed: Boolean) {
        if (isAllowed) next?.invoke() else model.errorMessage = "French Gate may not use the microphone. You can allow it in Android's settings, under Apps."
        next = null
    }
}

/** @param isWanted whether listening is likely. The first time takes a moment, so it then gets ready ahead of time. */
@Composable
fun rememberListener(model: AppModel, speaker: Speaker, isWanted: Boolean): Listener {
    val app = LocalContext.current.applicationContext as App
    val scope = rememberCoroutineScope()
    val listener = remember { Listener(app, model, speaker, scope) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { listener.permissionAnswered(it) }
    listener.askPermission = { permission.launch(Manifest.permission.RECORD_AUDIO) }
    LaunchedEffect(isWanted) { if (isWanted) withContext(Dispatchers.IO) { runCatching { app.ears.prepare() } } }
    DisposableEffect(Unit) { onDispose { listener.stop() } }
    return listener
}
