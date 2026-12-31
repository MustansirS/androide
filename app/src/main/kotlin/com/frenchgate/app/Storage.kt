package com.frenchgate.app

import android.content.ContentValues
import android.content.Context
import android.content.SharedPreferences
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.frenchgate.core.AnswerRecord
import com.frenchgate.core.Exercise
import com.frenchgate.core.FileGate
import com.frenchgate.core.Language
import com.frenchgate.core.PracticeActivity
import com.frenchgate.core.PracticeTime
import com.frenchgate.core.ReviewRecord
import com.frenchgate.core.SessionType
import com.frenchgate.core.Starters
import com.frenchgate.core.WhatsNew
import com.frenchgate.core.WordDeckStore
import com.frenchgate.core.WordMark
import com.frenchgate.core.json
import java.io.File

/** A translation the app did not know and the user said was right. It is accepted from then on. */
data class OwnAnswer(val row: Long, val exerciseID: String, val language: Language, val question: String, val text: String)

/** Everything the app saves, in one folder. Tests use a folder of their own. */
class Storage(context: Context, name: String = "FrenchGate") {
    private val folder = File(context.filesDir, name)
    val settings: SharedPreferences = context.getSharedPreferences(name, Context.MODE_PRIVATE)
    val gate = FileGate(File(folder, "unlock.json"))
    val sessionFile = File(folder, "current-session.json")
    val widget = WordDeckStore(File(folder, "widget"))
    val progress: Progress

    init {
        folder.mkdirs()
        progress = Progress(context, File(folder, "progress.db"))
        if (!settings.getBoolean(STARTED, false)) {
            // Nothing is new to a new user.
            settings.edit().putString(SEEN_VERSION, WhatsNew.version).apply()
            if (progress.sessionTypes().isEmpty()) progress.change { Starters.all.forEach(::save) }
            settings.edit().putBoolean(STARTED, true).apply()
        }
        if (!settings.getBoolean(VERB_LINKS, false)) {
            val new = Starters.verbLinks
            if (progress.sessionTypes().none { it.section == new.section && it.verbs.practice == new.verbs.practice }) progress.change { save(new) }
            settings.edit().putBoolean(VERB_LINKS, true).apply()
        }
        if (!settings.getBoolean(DE_OR_DU, false)) {
            val new = Starters.deOrDu
            if (progress.sessionTypes().none { it.section == new.section && it.topics == new.topics }) progress.change { save(new) }
            settings.edit().putBoolean(DE_OR_DU, true).apply()
        }
    }

    companion object {
        /** The version whose news the user has seen. */
        const val SEEN_VERSION = "seenVersion"
        private const val STARTED = "addedStarterSessions"
        private const val VERB_LINKS = "addedVerbLinks"
        private const val DE_OR_DU = "addedDeOrDu"
    }
}

/** The database. If it can't be opened the app stops, which is safer than starting empty over saved progress. */
class Progress(context: Context, file: File) : SQLiteOpenHelper(context, file.path, null, 3, { throw IllegalStateException("The saved progress is damaged") }) {
    override fun onCreate(db: SQLiteDatabase) {
        for (table in listOf(
            "review (id TEXT PRIMARY KEY, step INTEGER NOT NULL, due INTEGER NOT NULL, last_seen INTEGER NOT NULL)",
            // First attempts at exercises. Skill scores are worked out from these.
            "answer (row INTEGER PRIMARY KEY, exercise TEXT NOT NULL, date INTEGER NOT NULL, correct INTEGER NOT NULL)",
            "mark (id TEXT PRIMARY KEY, known INTEGER NOT NULL, date INTEGER NOT NULL, check_due INTEGER NOT NULL, from_practice INTEGER NOT NULL DEFAULT 0)",
            "own_answer (row INTEGER PRIMARY KEY, exercise TEXT NOT NULL, language TEXT NOT NULL, question TEXT NOT NULL, text TEXT NOT NULL)",
            // Days on which at least one session was finished.
            "study_day (day TEXT PRIMARY KEY)",
            // Settings are JSON, so new options can be added without changing the database.
            "session_type (id TEXT PRIMARY KEY, position INTEGER NOT NULL, settings TEXT NOT NULL)",
            PRACTICE,
        )) db.execSQL("CREATE TABLE $table")
        db.execSQL("CREATE INDEX answer_by_date ON answer (date)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Marks saved before version 2 were all made by the user, as the default says.
        if (oldVersion < 2) db.execSQL("ALTER TABLE mark ADD COLUMN from_practice INTEGER NOT NULL DEFAULT 0")
        if (oldVersion < 3) db.execSQL("CREATE TABLE $PRACTICE")
    }

    /** Saves everything `work` does, or none of it if something fails. */
    fun <T> change(work: Progress.() -> T): T {
        writableDatabase.beginTransaction()
        try {
            return work().also { writableDatabase.setTransactionSuccessful() }
        } finally {
            writableDatabase.endTransaction()
        }
    }

    private fun <T> read(query: String, row: Cursor.() -> T): List<T> =
        readableDatabase.rawQuery(query, null).use { cursor -> buildList { while (cursor.moveToNext()) add(cursor.row()) } }

    private fun put(table: String, vararg values: Pair<String, Any>): Long =
        writableDatabase.insertWithOnConflict(table, null, ContentValues().apply {
            for ((column, value) in values) when (value) {
                is String -> put(column, value)
                is Long -> put(column, value)
                is Int -> put(column, value)
                is Boolean -> put(column, value)
                else -> error("Unexpected value")
            }
        }, SQLiteDatabase.CONFLICT_REPLACE).also { check(it >= 0) { "Could not save to $table" } }

    fun reviews(): Map<String, ReviewRecord> =
        read("SELECT id, step, due, last_seen FROM review") { getString(0) to ReviewRecord(getInt(1), getLong(2), getLong(3)) }.toMap()

    fun save(id: String, review: ReviewRecord) {
        put("review", "id" to id, "step" to review.step, "due" to review.due, "last_seen" to review.lastSeen)
    }

    /** Older answers have faded to almost nothing in the scores, so a few thousand are plenty. */
    fun recentAnswers(): List<AnswerRecord> =
        read("SELECT exercise, date, correct FROM answer ORDER BY date DESC LIMIT 5000") { AnswerRecord(getString(0), getLong(1), getInt(2) != 0) }

    fun allAnswers(): List<AnswerRecord> = read("SELECT exercise, date, correct FROM answer") { AnswerRecord(getString(0), getLong(1), getInt(2) != 0) }

    fun add(answer: AnswerRecord): Long = put("answer", "exercise" to answer.exerciseID, "date" to answer.date, "correct" to answer.correct)

    fun countAsRight(answer: Long) {
        writableDatabase.execSQL("UPDATE answer SET correct = 1 WHERE row = ?", arrayOf(answer))
    }

    fun marks(): Map<String, WordMark> =
        read("SELECT id, known, date, check_due, from_practice FROM mark") { getString(0) to WordMark(getInt(1) != 0, getLong(2), getLong(3), getInt(4) != 0) }.toMap()

    fun save(id: String, mark: WordMark?) {
        if (mark == null) writableDatabase.delete("mark", "id = ?", arrayOf(id))
        else put("mark", "id" to id, "known" to mark.isKnown, "date" to mark.date, "check_due" to mark.checkDue, "from_practice" to mark.fromPractice)
    }

    /** Newest first. */
    fun ownAnswers(): List<OwnAnswer> = read("SELECT row, exercise, language, question, text FROM own_answer ORDER BY row DESC") {
        OwnAnswer(getLong(0), getString(1), Language.valueOf(getString(2)), getString(3), getString(4))
    }

    fun addOwnAnswer(exercise: Exercise, text: String) {
        put("own_answer", "exercise" to exercise.id, "language" to exercise.answerLanguage.name, "question" to exercise.prompt, "text" to text)
    }

    fun remove(answer: OwnAnswer) {
        writableDatabase.delete("own_answer", "row = ?", arrayOf(answer.row.toString()))
    }

    fun studyDays(): Set<String> = read("SELECT day FROM study_day") { getString(0) }.toSet()

    fun addStudyDay(day: String) {
        put("study_day", "day" to day)
    }

    fun practice(): List<PracticeTime> = read("SELECT day, activity, time, exercises FROM practice") {
        PracticeActivity.named(getString(1))?.let { PracticeTime(getString(0), it, getLong(2), getInt(3)) }
    }.filterNotNull()

    /** Adds to what that day already has. */
    fun add(practice: PracticeTime) {
        writableDatabase.execSQL("INSERT OR IGNORE INTO practice VALUES (?, ?, 0, 0)", arrayOf(practice.day, practice.activity.key))
        writableDatabase.execSQL("UPDATE practice SET time = time + ?, exercises = exercises + ? WHERE day = ? AND activity = ?",
            arrayOf<Any>(practice.time, practice.exercises, practice.day, practice.activity.key))
    }

    /** One that can't be read is left out, but stays saved. */
    fun sessionTypes(): List<SessionType> =
        read("SELECT settings FROM session_type ORDER BY position") { runCatching { json.decodeFromString<SessionType>(getString(0)) }.getOrNull() }.filterNotNull()

    /** A new one goes at the end. */
    fun save(type: SessionType) {
        val position = read("SELECT position FROM session_type WHERE id = '${type.id.replace("'", "''")}'") { getInt(0) }.firstOrNull()
            ?: read("SELECT ifnull(max(position), -1) + 1 FROM session_type") { getInt(0) }.first()
        put("session_type", "id" to type.id, "position" to position, "settings" to json.encodeToString(type))
    }

    fun deleteType(id: String) {
        writableDatabase.delete("session_type", "id = ?", arrayOf(id))
    }

    private companion object {
        /** The time spent on each activity on each day. */
        const val PRACTICE = "practice (day TEXT NOT NULL, activity TEXT NOT NULL, time INTEGER NOT NULL, exercises INTEGER NOT NULL, PRIMARY KEY (day, activity))"
    }
}
