package com.pawneyes.app

import java.time.LocalDate
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PracticeTest {
    private val today = LocalDate.of(2026, 12, 30)
    private val fen = "8/8/8/8/8/8/8/K6k w - - 0 1"
    private val key = positionKey(fen)
    private val clean = Round().played(true, hint = false)

    private fun days(p: Practice, from: LocalDate = today) = p.due - from.toEpochDay()

    @Test
    fun roundStopsCountingOnceSolvedOrSeen() {
        val failed = Round().played(false, hint = false)
        assertFalse(failed.over)
        val solved = failed.played(true, hint = true)
        assertEquals(Round(attempts = 2, solved = true, hint = true), solved)
        assertEquals(solved, solved.played(false, hint = true).solutionShown())
        // Acertar después de ver la solución no cuenta.
        val seen = failed.solutionShown()
        assertEquals(seen, seen.played(true, hint = false))
        assertFalse(seen.solved)
    }

    @Test
    fun onlyFirstTryWithoutHintIsClean() {
        assertTrue(clean.clean)
        assertFalse(Round().played(true, hint = true).clean)
        assertFalse(Round().played(false, hint = false).played(true, hint = false).clean)
        assertFalse(Round().solutionShown().clean)
    }

    @Test
    fun intervalsGrowWithTheStreakAndResetOnFailure() {
        var day = today
        var p: Practice? = null
        val seen = (1..7).map {
            p = Practice.after(p, key, clean, day)
            days(p!!, day).also { d -> day = day.plusDays(d) }
        }
        assertEquals(listOf(3L, 7L, 16L, 35L, 90L, 90L, 90L), seen)
        val failed = Practice.after(p, key, Round().played(false, false), day)
        assertEquals(0, failed.streak)
        assertEquals(1, days(failed, day))
        assertEquals(1, days(Practice.after(p, key, Round().played(true, hint = true), day), day))
    }

    @Test
    fun repeatingEarlyDoesNotPostponeTheReview() {
        val failed = Practice.after(null, key, Round().solutionShown(), today)
        val again = Practice.after(failed, key, clean, today)
        assertTrue(again.solved)
        assertEquals(0, again.streak)
        assertEquals(1, days(again))
        // Al día siguiente, ya sí.
        assertEquals(1, Practice.after(again, key, clean, today.plusDays(1)).streak)
    }

    @Test
    fun anotherPositionStartsFromScratch() {
        val old = Practice(positionKey("8/8/8/8/8/8/8/k6K w - - 0 1"), true, 1, false, streak = 4, due = today.toEpochDay())
        assertEquals(1, Practice.after(old, key, clean, today).streak)
    }

    private fun entry(id: String, solved: Boolean, streak: Int, due: LocalDate, fen: String = this.fen, moves: List<String> = emptyList()) =
        HistoryEntry(id, id.hashCode().toLong(), fen, moves = moves,
            practice = Practice(key, solved, 1, false, streak, due.toEpochDay()))

    @Test
    fun failedOnesComeFirst() {
        val entries = listOf(
            entry("bien", solved = true, streak = 2, due = today.minusDays(9)),
            entry("costó", solved = true, streak = 0, due = today.minusDays(5)),
            entry("fallado", solved = false, streak = 0, due = today),
            entry("fallado antes", solved = false, streak = 0, due = today.minusDays(3)),
            entry("mañana", solved = false, streak = 0, due = today.plusDays(1)),
            HistoryEntry("sin intentar", 1, fen),
        )
        assertEquals(listOf("fallado antes", "fallado", "costó", "bien"), Reviews.due(entries, today).map { it.id })
    }

    @Test
    fun correctedDiagramsAndGamesAreNotReviewed() {
        val entries = listOf(
            entry("corregido", solved = false, streak = 0, due = today, fen = "8/8/8/8/8/8/8/K5k1 w - - 0 1"),
            entry("partida", solved = false, streak = 0, due = today, moves = listOf("a1a2")),
        )
        assertTrue(Reviews.due(entries, today).isEmpty())
        assertNull(Reviews.nextDay(entries))
        // Los relojes no cambian la posición.
        assertEquals(1, Reviews.due(listOf(entry("a", false, 0, today, fen = "8/8/8/8/8/8/8/K6k w - - 7 30")), today).size)
    }

    @Test
    fun jsonRoundTripAndBadValues() {
        val p = Practice.after(null, key, clean, today)
        assertEquals(p, Practice.parse(JSONObject(p.toJson().toString())))
        assertNull(Practice.parse(null))
        assertNull(Practice.parse(JSONObject("""{"key":"x"}""")))
        assertNull(Practice.parse(p.toJson().put("due", Long.MAX_VALUE)))
        assertNull(Practice.parse(p.toJson().put("attempts", -1)))
    }
}
