package com.pawneyes.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LabelsTest {
    @Test
    fun bookDropsThePositionInTheBook() {
        assertEquals("Kubbel", Labels.book("Kubbel, diagrama 48"))
        assertEquals("Capablanca", Labels.book("Capablanca, pág. 37"))
        assertEquals("Capablanca", Labels.book("Capablanca p. 37"))
        assertEquals("Fundamentos", Labels.book("Fundamentos nº 12"))
        assertEquals("Mi sistema", Labels.book("Mi sistema - 5"))
        assertEquals("Kubbel", Labels.book("Kubbel"))
        assertEquals("", Labels.book("Diagrama 48"))
        assertEquals("1001 combinaciones", Labels.book("1001 combinaciones, ejercicio 7"))
    }

    private fun entry(label: String, at: Long, moves: List<String> = emptyList()) =
        HistoryEntry("id$at", at, "8/8/8/8/8/8/8/K6k w - - 0 1", label, false, moves)

    @Test
    fun lastUsedSkipsGamesAndBlankLabels() {
        val entries = listOf(
            entry("", 4),
            entry("Contra Maia 1500 · 1-0", 3, moves = listOf("a1a2")),
            entry("Kubbel, diagrama 48", 2),
            entry("Capablanca, pág. 37", 1),
        )
        assertEquals("Kubbel, diagrama 48", Labels.lastUsed(entries))
        assertNull(Labels.lastUsed(listOf(entry("", 1))))
    }
}
