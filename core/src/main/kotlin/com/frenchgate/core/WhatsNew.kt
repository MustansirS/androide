package com.frenchgate.core

/** One version of the app, and what it brought. */
data class Release(val version: String, val changes: List<Change>) {
    data class Change(val title: String, val details: String)

    /** 1.10.0 comes after 1.9.0. */
    internal val numbers get() = numbers(version)

    internal companion object {
        fun numbers(version: String): List<Int> = version.split('.').map { it.toInt() }.also { require(it.size == 3) { "A version has three numbers: $version" } }
    }
}

/**
 * Reads `whats_new.md`, the only place where a version number is written.
 * The build takes the app's own number from its first line, and GitHub the text of the release.
 */
object WhatsNew {
    /** What had been given out before this page existed. */
    const val FIRST_VERSION = "1.0.0"

    /** The newest first. */
    val releases: List<Release> by lazy { parse(Content.text("whats_new.md")) }
    val version get() = releases.first().version

    /** What a user of this older version hasn't seen yet. */
    fun since(version: String, releases: List<Release> = this.releases): List<Release> =
        releases.filter { compareValuesBy(it.numbers, Release.numbers(version), { n -> n[0] }, { n -> n[1] }, { n -> n[2] }) > 0 }

    /** `# 1.2.3`, then `- **Title.** Details` for each change. */
    internal fun parse(text: String): List<Release> = text.split(Regex("(?m)^# ")).drop(1).map { part ->
        val lines = part.lines().filter { it.isNotBlank() }
        Release(lines[0].trim(), lines.drop(1).map { line ->
            val (title, details) = checkNotNull(Regex("""- \*\*(.+?)\.?\*\* (.+)""").matchEntire(line)) { "Can't read: $line" }.destructured
            Release.Change(title, details.replace("*", ""))
        })
    }
}
