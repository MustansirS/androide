package com.frenchgate.app.ui

import com.frenchgate.core.Level
import com.frenchgate.core.Section
import com.frenchgate.core.SessionType
import kotlinx.serialization.Serializable

/** A place in the app. Sessions and their results come on top of these. */
@Serializable
sealed interface Screen {
    @Serializable data object Home : Screen
    @Serializable data object Settings : Screen
    @Serializable data object Setup : Screen
    @Serializable data object BlockedApps : Screen
    @Serializable data object Themes : Screen
    @Serializable data object OwnAnswers : Screen
    @Serializable data object Skills : Screen
    @Serializable data object Practice : Screen
    @Serializable data object Sort : Screen
    @Serializable data object KnownWords : Screen
    @Serializable data class Learning(val level: Level?) : Screen
    @Serializable data class Recall(val type: SessionType) : Screen
    @Serializable data object ArticleGuide : Screen
    @Serializable data object WhatsNew : Screen
    @Serializable data object SpeakingTest : Screen
    @Serializable data class OfSection(val section: Section) : Screen
    @Serializable data class Editor(val type: SessionType) : Screen
}
