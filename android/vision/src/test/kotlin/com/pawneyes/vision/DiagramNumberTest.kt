package com.pawneyes.vision

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DiagramNumberTest {
    private fun below(text: String, distance: Double = 0.5) = TextLine(text, above = false, distance = distance)

    private fun number(vararg lines: TextLine) = DiagramNumber.find(lines.toList())

    @Test
    fun readsTheUsualCaptions() {
        assertEquals(49, number(below("Diagrama 49")))
        assertEquals(49, number(below("Diagrama núm. 49")))
        assertEquals(49, number(below("DIAGRAMA NUM 49")))
        assertEquals(49, number(below("Diagrama nº 49")))
        assertEquals(7, number(below("Diag. 7")))
        assertEquals(49, number(below("Nº 49")))
        assertEquals(49, number(below("N.º 49")))
        assertEquals(49, number(below("N° 49")))
        assertEquals(49, number(below("Núm. 49")))
        assertEquals(49, number(below("Diagram 49")))
        assertEquals(49, number(below("Diagram No. 49")))
        assertEquals(49, number(below("No. 49")))
        // El caso de fixtures-publicos/caption.json.
        assertEquals(12, number(TextLine("Diagrama 12. Juegan negras y dan mate en 3", above = true, distance = 0.5)))
    }

    @Test
    fun ignoresMoveNumbersAndFarText() {
        assertNull(number(below("20. C5A! TxC")))
        assertNull(number(below("Juegan las blancas")))
        assertNull(number(below("Diagrama 49", distance = 5.0)))
        assertNull(number(below("Diagrama 0")))
    }

    @Test
    fun theClosestLineWins() {
        assertEquals(50, number(TextLine("Diagrama 49", above = true, distance = 2.5), below("Diagrama 50", distance = 0.4)))
    }
}
