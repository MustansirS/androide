package com.frenchgate.app

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import java.io.File
import java.io.IOException
import java.util.zip.ZipInputStream
import org.json.JSONArray
import org.json.JSONObject
import org.vosk.LibVosk
import org.vosk.LogLevel
import org.vosk.Model
import org.vosk.Recognizer

/** What was understood: with any French word possible, and with the expected answer as a hint if there was one. */
data class Heard(val freely: String, val withHint: String)

/** Sound at 16,000 samples a second. */
interface Sound : AutoCloseable {
    /** Fills the buffer and returns how much of it was used; less than 1 at the end. */
    fun read(buffer: ShortArray): Int
}

/** Turns French speech into text. */
interface Ears {
    /** Gets ready ahead of time. Slow, so not for the main thread. */
    fun prepare()
    /**
     * Listens until the speaker falls silent, the sound ends or `isStopped`. Not for the main thread either.
     * @param hint the expected answer, to listen for it as well. It hides mistakes, so only the speaking test uses it.
     */
    fun listen(sound: Sound, hint: String?, isStopped: () -> Boolean): Heard
}

/** Uses Vosk and its French model, which come with the app: nothing is sent anywhere, and no other app is needed. */
class VoskEars(private val context: Context) : Ears {
    private val model by lazy {
        LibVosk.setLogLevel(LogLevel.WARNINGS)
        Model(unpacked().path)
    }

    override fun prepare() { model }

    /** Vosk reads its model from ordinary files. They can be unpacked again, so they stay out of backups. */
    private fun unpacked(): File {
        val folder = File(context.noBackupFilesDir, MODEL)
        if (folder.exists()) return folder
        // Under another name until it is complete, in case the app is closed halfway.
        val part = File(context.noBackupFilesDir, "unpacking")
        part.deleteRecursively()
        ZipInputStream(context.assets.open("$MODEL.zip")).use { zip ->
            generateSequence { zip.nextEntry }.filter { !it.isDirectory }.forEach { entry ->
                val file = File(part, entry.name)
                file.parentFile!!.mkdirs()
                file.outputStream().use { zip.copyTo(it) }
            }
        }
        if (!File(part, MODEL).renameTo(folder)) throw IOException("Could not unpack the French speech model")
        part.deleteRecursively()
        return folder
    }

    override fun listen(sound: Sound, hint: String?, isStopped: () -> Boolean): Heard {
        val ears = listOfNotNull(Recognizer(model, RATE.toFloat()), hint?.let { Recognizer(model, RATE.toFloat(), JSONArray(hints(it)).toString()) })
        try {
            ears.forEach { it.setEndpointerMode(Recognizer.EndpointerMode.LONG) }
            val heard = ears.map { mutableListOf<String>() }
            val buffer = ShortArray(RATE / 10)
            var left = RATE * MOST_SECONDS
            while (left > 0 && !isStopped() && heard[0].all { it.isEmpty() }) {
                val count = sound.read(buffer)
                if (count < 1) break
                left -= count
                for ((ear, parts) in ears.zip(heard)) if (ear.acceptWaveForm(buffer, count)) parts += text(ear.result)
            }
            val texts = ears.zip(heard) { ear, parts -> (parts + text(ear.finalResult)).filter { it.isNotEmpty() }.joinToString(" ") }
            return Heard(texts[0], texts.getOrElse(1) { "" })
        } finally {
            ears.forEach { it.close() }
        }
    }

    /** "[unk]" stands for something that is none of the hints. */
    private fun text(result: String) = JSONObject(result).getString("text").replace(UNKNOWN, "…").trim()

    companion object {
        const val RATE = 16_000
        private const val MOST_SECONDS = 12
        private const val MODEL = "vosk-model-small-fr-0.22"
        private const val UNKNOWN = "[unk]"

        /** Little words that are easily mixed up. Without them, "la" would pass for an expected "le". */
        private val rivals = "le la les un une des du de je tu il elle on nous vous ils elles ne pas ce est et ai as a ont sont suis va vais à au aux".split(' ')

        internal fun hints(expected: String): List<String> {
            val phrase = expected.lowercase().replace('’', '\'').replace(Regex("[^\\p{L}\\p{N}'-]+"), " ").trim()
            return (listOf(phrase) + phrase.split(' ') + rivals + UNKNOWN).distinct()
        }
    }
}

/** The microphone. Only with permission to use it. */
class Microphone @SuppressLint("MissingPermission") constructor() : Sound {
    private val record = AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, VoskEars.RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT,
        maxOf(VoskEars.RATE, AudioRecord.getMinBufferSize(VoskEars.RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)))

    init {
        if (record.state == AudioRecord.STATE_INITIALIZED) record.startRecording()
        if (record.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
            record.release()
            throw IOException("The microphone is not available")
        }
    }

    override fun read(buffer: ShortArray) = record.read(buffer, 0, buffer.size)

    override fun close() {
        record.stop()
        record.release()
    }
}
