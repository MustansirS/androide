package com.frenchgate.core

import java.io.File
import java.security.MessageDigest
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Everything the app knows and decides, some 278,000 lines, was compared with the iPhone app's own and found the same.
 * What is kept here is one fingerprint for each kind of line, so any change in behaviour shows.
 */
class GoldenTest {
    /**
     * After a change made on purpose, write the lines and the new fingerprints down, and compare the lines with older ones:
     * `./gradlew :core:test --tests '*GoldenTest' -Pgolden=/path/to/output.txt`
     */
    @Test fun nothingHasChanged() {
        val path = System.getProperty("golden").orEmpty()
        val marks = if (path.isEmpty()) fingerprints() else File(path).bufferedWriter().use { file -> fingerprints { file.write(it + "\n") } }
        if (path.isNotEmpty()) File("$path.fingerprints").writeText(marks.joinToString("\n", postfix = "\n"))
        assertEquals(checkNotNull(javaClass.getResource("/golden.txt")).readText().trim().lines(), marks)
    }

    companion object {
        private class Mark(var count: Int = 0, val digest: MessageDigest = MessageDigest.getInstance("SHA-256"))

        /** One line at a time, because a phone hasn't the room for all of them. */
        fun fingerprints(alsoDo: (String) -> Unit = {}): List<String> {
            val marks = sortedMapOf<String, Mark>()
            GoldenDump.write { line ->
                marks.getOrPut(line.substringBefore('|')) { Mark() }.let {
                    it.count++
                    it.digest.update((line + "\n").toByteArray())
                }
                alsoDo(line)
            }
            return marks.map { (kind, mark) -> "$kind ${mark.count} " + mark.digest.digest().take(8).joinToString("") { "%02x".format(it) } }
        }

        /** For running on a phone, whose version of Java is a different one. See tools/golden-on-phone.sh. */
        @JvmStatic fun main(args: Array<String>) = println(fingerprints().joinToString("\n"))
    }
}
