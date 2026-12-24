package com.frenchgate.app

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.Locale

/** Reads French aloud with a speech app on the phone. Android itself may come without a French voice, so that is checked too. */
class Speaker(private val context: Context) {
    enum class Voice { UNKNOWN, READY, MISSING }

    var voice by mutableStateOf(Voice.UNKNOWN)
        private set

    private var engine: TextToSpeech? = null
    private var isStarting = false
    private var waiting: String? = null
    private val main = Handler(Looper.getMainLooper())
    private val audio = context.getSystemService(AudioManager::class.java)
    private val sound = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()
    // Music gets quieter for a moment rather than stopping.
    private val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK).setAudioAttributes(sound).build()

    /** Looks for a French voice, unless one was found before. Call when the app comes to the front: the user may just have installed one. */
    fun prepare() {
        if (voice == Voice.READY || isStarting) return
        close()
        isStarting = true
        engine = TextToSpeech(context) { status -> main.post { started(status) } }
    }

    private fun started(status: Int) {
        isStarting = false
        val engine = engine
        val found = status == TextToSpeech.SUCCESS && engine != null && engine.setLanguage(Locale.FRANCE) >= TextToSpeech.LANG_AVAILABLE
        voice = if (found) Voice.READY else Voice.MISSING
        if (!found) return
        engine.setSpeechRate(0.9f)
        engine.setAudioAttributes(sound)
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) = Unit
            override fun onDone(id: String?) = ended()
            @Deprecated("Android still calls it") override fun onError(id: String?) = ended()
            override fun onError(id: String?, code: Int) = ended()
            private fun ended() { main.post { audio.abandonAudioFocusRequest(focus) } }
        })
        waiting?.let(::speak)
        waiting = null
    }

    /** @param wasAsked a tap is heard even in silent mode; reading automatically respects it. */
    fun say(text: String, wasAsked: Boolean = true) {
        if (!wasAsked && audio.ringerMode != AudioManager.RINGER_MODE_NORMAL) return
        if (voice == Voice.READY) speak(text) else {
            prepare()
            waiting = text
        }
    }

    private fun speak(text: String) {
        audio.requestAudioFocus(focus)
        if (engine?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "french") == TextToSpeech.ERROR) {
            // The speech app was updated or removed meanwhile; look again next time.
            voice = Voice.UNKNOWN
            audio.abandonAudioFocusRequest(focus)
        }
    }

    fun stop() {
        waiting = null
        engine?.stop()
        audio.abandonAudioFocusRequest(focus)
    }

    /** Forgets the voice, so that the next look finds a different one chosen in Android's settings. */
    fun close() {
        engine?.shutdown()
        engine = null
        voice = Voice.UNKNOWN
        isStarting = false
    }

    companion object {
        /** Android's own screen for choosing a speech app and its voices. */
        fun settings() = Intent("com.android.settings.TTS_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}
