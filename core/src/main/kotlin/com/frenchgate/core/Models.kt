package com.frenchgate.core

import kotlinx.serialization.Serializable
import java.util.UUID

/** Times are milliseconds since 1970, as Android gives them. */
const val SECOND = 1_000L
const val MINUTE = 60 * SECOND
const val DAY = 24 * 60 * MINUTE

enum class Language { FRENCH, ENGLISH }

/** A vocabulary entry. Each side can hold several correct answers. */
@Serializable
data class Word(val id: String, val french: List<String>, val english: List<String>) {
    constructor(french: List<String>, english: List<String>) : this(UUID.randomUUID().toString(), french, english)

    fun answers(language: Language) = if (language == Language.FRENCH) french else english

    companion object {
        /** Splits a side on "/", so "car / automobile" gives two answers. */
        fun split(text: String): List<String> = text.split('/').map { it.trim() }.filter { it.isNotEmpty() }
    }
}

@Serializable
enum class Level {
    A1, A2, B1, B2, C1, C2;

    /** From 1. */
    val rank get() = ordinal + 1

    companion object {
        fun named(name: String): Level? = entries.firstOrNull { it.name == name }
    }
}

@Serializable
enum class Section(val key: String) {
    VOCABULARY("vocabulary"), VERBS("verbs"), NOUNS("nouns"), PREPOSITIONS("prepositions"), ADVERBS("adverbs"),
    COGNATES("cognates"), GRAMMAR("grammar"), SENTENCES("sentences"), MIXED("mixed");

    val title get() = if (this == COGNATES) "Cognates and faux amis" else key.firstUpper()

    companion object {
        /** Sections that hold their own exercises, rather than combining others. */
        val withContent = entries.filter { it != MIXED }
    }
}

/** A named, saved set of session options, such as "Quick 5". Options added later take their defaults. */
@Serializable
data class SessionType(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "Standard",
    val section: Section = Section.VOCABULARY,
    val wordCount: Int = 10,
    /** Used by translation exercises. Fill-in exercises have a fixed direction. */
    val direction: Direction = Direction.ENGLISH_TO_FRENCH,
    val checking: CheckingRules = CheckingRules(),
    val repeatMissedWords: Boolean = true,
    val unlockMinutes: Int = 15,
    /** When false this is practice only: finishing it earns no app time. */
    val unlocksApps: Boolean = true,
    val focus: Focus = Focus.BALANCED,
    /** `null` means every topic in the section. */
    val topics: Set<String>? = null,
    val verbs: VerbOptions = VerbOptions(),
    /** The sections combined when `section` is `MIXED`. */
    val mixedSections: Set<Section> = Section.withContent.toSet(),
) {
    @Serializable
    enum class Direction { ENGLISH_TO_FRENCH, FRENCH_TO_ENGLISH, MIXED }

    /** What a session leans towards when it chooses exercises, and the shares kept for due reviews and weak skills. */
    @Serializable
    enum class Focus(val title: String, internal val due: Double, internal val weak: Double) {
        BALANCED("Balanced", 0.5, 0.3),
        WEAK_SPOTS("My weak spots", 0.2, 0.8),
        NEW_MATERIAL("New material", 0.2, 0.1),
        REVIEWS("Reviews first", 1.0, 0.0),
    }

    /** With every number inside its allowed range. */
    fun tidied() = copy(wordCount = wordCount.coerceIn(wordCountRange), unlockMinutes = unlockMinutes.coerceIn(unlockMinutesRange))

    companion object {
        val wordCountRange = 1..50
        val unlockMinutesRange = 5..120
    }
}

@Serializable
data class CheckingRules(
    /** When true, a missing accent makes a French answer wrong. */
    val strictAccents: Boolean = false,
    /** When true, one wrong, missing or extra letter is forgiven in words of 5+ letters. */
    val allowTypos: Boolean = false,
    /** When true, a missing or wrong French article makes the answer wrong. */
    val requireArticle: Boolean = true,
) {
    /** How forgiving the checking is. No setting refuses correct French. */
    enum class Strictness(val title: String) { RELAXED("Relaxed"), NORMAL("Normal"), STRICT("Strict") }

    val strictness
        get() = when {
            strictAccents -> Strictness.STRICT
            allowTypos -> Strictness.RELAXED
            else -> Strictness.NORMAL
        }

    fun with(strictness: Strictness) =
        copy(strictAccents = strictness == Strictness.STRICT, allowTypos = strictness == Strictness.RELAXED)
}

/** One question, ready to show and check. */
@Serializable
data class Exercise(
    /** The same as its entry's, so progress is shared between directions. */
    val id: String,
    val instruction: String,
    val prompt: String,
    /** Small text under the prompt, such as a translation. */
    val detail: String? = null,
    /** The answer as shown to the user. */
    val answer: String,
    val accepted: List<String>,
    val answerLanguage: Language,
    /** Explained after answering. */
    val note: String? = null,
    val precision: Precision = Precision.NORMAL,
    val isSentence: Boolean = false,
) {
    /** How exact the answer must be, whatever the session's own rules say. */
    @Serializable
    enum class Precision {
        NORMAL,
        /** The exact form is the point, so a typo is never forgiven. */
        FORM,
        /** As `FORM`, and a missing accent would make a different form ("parle" for "parlé"). */
        ACCENTS,
    }
}

/** Something to learn. The app remembers progress for each entry by its `id`. */
data class Entry(
    val id: String,
    val section: Section,
    /** What the user can switch on and off within a section. */
    val topic: String,
    /** `null` for the user's own words, which belong to every level. */
    val level: Level?,
    val content: Content,
    val note: String? = null,
    /** What answering this says something about, the main one first. */
    val skills: List<String> = listOf(if (section == Section.GRAMMAR) topic else "${section.title}: $topic"),
    /** New entries take turns between strands. */
    val strand: String = topic,
    /** Shown with the question when answering in French. */
    val hint: String? = null,
) {
    sealed interface Content {
        data class Translation(val french: List<String>, val english: List<String>, val isSentence: Boolean) : Content
        data class Drill(val exercise: Exercise) : Content
    }

    constructor(word: Word, topic: String) : this(
        id = "word/${word.id}", section = Section.VOCABULARY, topic = topic, level = null,
        content = Content.Translation(word.french, word.english, false), skills = emptyList(),
    )

    val isTranslation get() = content is Content.Translation

    fun answers(language: Language): List<String> = when (content) {
        is Content.Translation -> if (language == Language.FRENCH) content.french else content.english
        is Content.Drill -> if (content.exercise.answerLanguage == language) content.exercise.accepted else emptyList()
    }

    fun exercise(toFrench: Boolean): Exercise = when (content) {
        is Content.Drill -> content.exercise
        is Content.Translation -> {
            // One version of a sentence is enough to read; a word shows all its meanings.
            fun shown(texts: List<String>) = if (content.isSentence) texts[0] else texts.joinToString(" / ")
            val answers = if (toFrench) content.french else content.english
            Exercise(
                id = id,
                instruction = if (toFrench) "Translate into French" else "Translate into English",
                prompt = shown(if (toFrench) content.english else content.french),
                detail = if (toFrench) hint else null,
                answer = shown(answers), accepted = if (toFrench && !content.isSentence) WordGender.withOthers(answers) else answers,
                answerLanguage = if (toFrench) Language.FRENCH else Language.ENGLISH, note = note, isSentence = content.isSentence,
            )
        }
    }
}
