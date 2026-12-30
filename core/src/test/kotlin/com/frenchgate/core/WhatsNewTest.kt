package com.frenchgate.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class WhatsNewTest {
    @Test fun everyVersionHasNotes() {
        val releases = WhatsNew.releases
        assertTrue(releases.all { release -> release.changes.isNotEmpty() && release.changes.none { "*" in it.title + it.details } })
        for ((newer, older) in releases.zipWithNext()) assertEquals(listOf(newer), WhatsNew.since(older.version, listOf(newer, older)), "the newest comes first")
    }

    @Test fun onlyWhatWasMissedIsShown() {
        val releases = WhatsNew.parse("# 1.10.0\n\n- **C.** c\n\n# 1.9.1\n- **B.** b\n- **B2.** *b2*\n\n# 1.9.0\n- **A.** a\n")
        fun since(version: String) = WhatsNew.since(version, releases).map { it.version }
        assertEquals(listOf("1.10.0", "1.9.1", "1.9.0"), since("1.0.0"))
        assertEquals(listOf("1.10.0"), since("1.9.1"))
        assertEquals(emptyList(), since("1.10.0"))
        assertEquals(emptyList(), since("2.0.0"))
        assertEquals(listOf(Release.Change("B", "b"), Release.Change("B2", "b2")), releases[1].changes)
        assertEquals(WhatsNew.releases, WhatsNew.since(WhatsNew.FIRST_VERSION))
    }
}
