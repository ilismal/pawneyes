package com.pawneyes.app

import com.pawneyes.chess.Position
import java.time.LocalDate
import org.json.JSONObject

/** La posición sin los relojes: otra pieza, otro turno u otros enroques es otra posición. */
fun Position.key(): String = positionKey(toFen())

fun positionKey(fen: String): String = fen.split(' ').take(4).joinToString(" ")

/**
 * Una vez que se intenta un ejercicio: desde que se empieza hasta que se acierta o se mira la
 * solución. Lo que se juegue después ya no cuenta.
 */
data class Round(
    val attempts: Int = 0,
    val solved: Boolean = false,
    /** La pista se había pedido antes de la última jugada que cuenta. */
    val hint: Boolean = false,
    val gaveUp: Boolean = false,
) {
    val over: Boolean get() = solved || gaveUp

    /** A la primera y sin pista. */
    val clean: Boolean get() = solved && attempts == 1 && !hint

    fun played(good: Boolean, hint: Boolean) =
        if (over) this else copy(attempts = attempts + 1, solved = good, hint = hint)

    fun solutionShown() = if (over) this else copy(gaveUp = true)
}

/**
 * Cómo fue la última vez que se intentó el ejercicio de una entrada del historial y cuándo toca
 * repasarlo (#45).
 */
data class Practice(
    /** La posición que se intentó ([key]): si después se corrige el diagrama, esto ya no vale. */
    val key: String,
    val solved: Boolean,
    val attempts: Int,
    val hint: Boolean,
    /** Repasos seguidos resueltos a la primera y sin pista: cuantos más, más tarda el siguiente. */
    val streak: Int,
    /** Día en que toca repasarlo ([LocalDate.toEpochDay]): por días, no a la hora exacta. */
    val due: Long,
) {
    fun toJson(): JSONObject = JSONObject().put("key", key).put("solved", solved).put("attempts", attempts)
        .put("hint", hint).put("streak", streak).put("due", due)

    companion object {
        /** Días hasta el siguiente repaso según la racha; la última se repite. */
        private val INTERVALS = longArrayOf(1, 3, 7, 16, 35, 90)

        /** `before`: lo que había al empezar el ejercicio, no lo apuntado durante esta misma vez. */
        fun after(before: Practice?, key: String, round: Round, today: LocalDate): Practice {
            val previous = before?.takeIf { it.key == key }
            val day = today.toEpochDay()
            val streak: Int
            val due: Long
            if (round.clean && previous != null && previous.due > day) {
                // Repetido antes de tiempo, con la solución reciente: no retrasa el repaso.
                streak = previous.streak
                due = previous.due
            } else {
                streak = if (round.clean) (previous?.streak ?: 0) + 1 else 0
                due = day + INTERVALS[streak.coerceAtMost(INTERVALS.lastIndex)]
            }
            return Practice(key, round.solved, round.attempts, round.hint, streak, due)
        }

        /** Null si no se entiende: puede venir de un ZIP de fuera. */
        fun parse(o: JSONObject?): Practice? = runCatching {
            o ?: return null
            Practice(o.getString("key"), o.getBoolean("solved"), o.getInt("attempts"), o.getBoolean("hint"),
                o.getInt("streak"), o.getLong("due"))
        }.getOrNull()?.takeIf { it.attempts in 0..9999 && it.streak in 0..9999 && it.due in 0..MAX_DAY }

        private val MAX_DAY = LocalDate.of(2200, 1, 1).toEpochDay()
    }
}

/** Lo apuntado, si es de la posición que tiene ahora la entrada. */
val HistoryEntry.currentPractice: Practice?
    get() = practice?.takeIf { !isGame && it.key == positionKey(fen) }

object Reviews {
    /** Lo que toca repasar: primero lo que no se resolvió, luego lo que costó y al final lo demás. */
    fun due(entries: List<HistoryEntry>, today: LocalDate): List<HistoryEntry> =
        entries.mapNotNull { e -> e.currentPractice?.takeIf { it.due <= today.toEpochDay() }?.let { e to it } }
            .sortedWith(compareBy({ (_, p) -> if (!p.solved) 0 else if (p.streak == 0) 1 else 2 },
                { (_, p) -> p.due }, { (e, _) -> e.createdAt }))
            .map { it.first }

    /** El día del próximo repaso; null si no se ha intentado ningún ejercicio. */
    fun nextDay(entries: List<HistoryEntry>): Long? = entries.mapNotNull { it.currentPractice?.due }.minOrNull()
}
