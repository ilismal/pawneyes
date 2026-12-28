package com.pawneyes.app

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.pawneyes.board.LocalPieceLetters
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pawneyes.chess.Move
import com.pawneyes.chess.Position
import com.pawneyes.chess.Side
import com.pawneyes.chess.isCheckmate
import com.pawneyes.chess.isLegal
import com.pawneyes.chess.isStalemate
import com.pawneyes.chess.legalMoves
import com.pawneyes.chess.lineToSan
import com.pawneyes.engine.Analysis
import com.pawneyes.engine.EngineLine
import java.util.Locale

/** Mejor jugada del análisis actual, como flecha para el tablero. */
fun Analysis?.bestArrow(position: Position): List<Pair<Int, Int>> {
    if (this == null || this.position != position) return emptyList()
    val move = lines.firstOrNull()?.pv?.firstOrNull()?.let(Move::fromUci) ?: return emptyList()
    return listOf(move.from to move.to)
}

/** Puntuación desde el punto de vista de las blancas: «+0,27», «−1,50», «M3», «−M2». */
fun EngineLine.whiteScore(sideToMove: Side, locale: Locale): String {
    val sign = if (sideToMove == Side.WHITE) 1 else -1
    mate?.let { m ->
        val forWhite = m * sign
        return (if (forWhite > 0) "M" else "−M") + kotlin.math.abs(forWhite)
    }
    val pawns = (cp ?: 0) * sign / 100.0
    val text = String.format(locale, "%.2f", kotlin.math.abs(pawns))
    return (if (pawns >= 0) "+" else "−") + text
}

/**
 * Ventaja de las blancas de 0 a 1, para la barra de evaluación (#46). Con la curva de
 * probabilidad de ganar de Lichess: un peón ya se nota y diez no salen de la barra.
 */
fun EngineLine.whiteShare(sideToMove: Side): Float {
    val sign = if (sideToMove == Side.WHITE) 1 else -1
    mate?.let { return if (it * sign > 0) 1f else 0f }
    val cpWhite = (cp ?: 0) * sign
    val chances = 2 / (1 + kotlin.math.exp(-0.00368208 * cpWhite)) - 1
    return (0.5 + chances / 2).toFloat()
}

@Composable
private fun headline(line: EngineLine, sideToMove: Side): String {
    val mate = line.mate ?: return line.whiteScore(sideToMove, textLocale())
    val winner = if ((mate > 0) == (sideToMove == Side.WHITE)) R.string.side_white_short else R.string.side_black_short
    return stringResource(R.string.analysis_mate, kotlin.math.abs(mate), stringResource(winner))
}

/**
 * Lo que el panel muestra según la posición. Con el motor en marcha se refresca varias veces por
 * segundo sin que la posición cambie: se calcula una sola vez (#59).
 */
private class PositionStatus(position: Position) {
    val legal = position.isLegal()
    val hasMoves = legal && position.legalMoves().isNotEmpty()
    val checkmate = legal && position.isCheckmate()
    val stalemate = legal && position.isStalemate()
}

@Composable
fun AnalysisPanel(
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
    position: Position,
    analysis: Analysis?,
    error: String?,
    onLineClick: (EngineLine) -> Unit = {},
    onExercise: (() -> Unit)? = null,
    onPlay: (() -> Unit)? = null,
    onBookLine: (() -> Unit)? = null,
    exerciseSeen: Boolean = false,
) {
    val status = remember(position) { PositionStatus(position) }
    val letters = LocalPieceLetters.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Switch(checked = enabled, onCheckedChange = onToggle)
            Text(stringResource(R.string.analysis_toggle), style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f))
        }
        // Solo si hay algo que resolver o jugar: posición legal y con jugadas.
        if ((onExercise != null || onPlay != null || onBookLine != null) && status.hasMoves) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                // Si ya se ha visto el análisis de esta posición, el ejercicio no tiene gracia (#19).
                onExercise?.let { TextButton(onClick = it, enabled = !exerciseSeen) { Text(stringResource(R.string.exercise_start)) } }
                onPlay?.let { TextButton(onClick = it) { Text(stringResource(R.string.game_start)) } }
                onBookLine?.let { TextButton(onClick = it) { Text(stringResource(R.string.book_start)) } }
            }
            if (onExercise != null && exerciseSeen) {
                Text(stringResource(R.string.exercise_seen), style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 12.dp))
            }
        }
        if (!enabled) return@Column
        val current = analysis?.takeIf { it.position == position && it.lines.isNotEmpty() }
        when {
            error != null -> Text(stringResource(R.string.analysis_error, error), color = MaterialTheme.colorScheme.error)
            !status.legal -> Text(stringResource(R.string.analysis_illegal), color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall)
            // Partida terminada: no se lanza el motor.
            status.checkmate -> {
                val winner = if (position.sideToMove == Side.WHITE) R.string.side_black_short else R.string.side_white_short
                Text(stringResource(R.string.analysis_checkmate, stringResource(winner)),
                    style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            }
            status.stalemate -> Text(stringResource(R.string.analysis_stalemate),
                style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            current == null -> Text(stringResource(R.string.analysis_thinking), style = MaterialTheme.typography.bodySmall)
            else -> {
                val side = position.sideToMove
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(headline(current.lines.first(), side), style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold)
                    Text(
                        stringResource(if (current.done) R.string.analysis_depth_done else R.string.analysis_depth, current.depth),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                }
                Text(stringResource(R.string.analysis_tap_line), style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                for (line in current.lines) {
                    val pv = line.pv.take(10)
                    val san = remember(position, pv, letters) { position.lineToSan(pv, letters) }
                    Row(
                        Modifier.fillMaxWidth().clickable { onLineClick(line) }.padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(line.whiteScore(side, textLocale()), Modifier.width(56.dp), fontFamily = FontFamily.Monospace,
                            style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                        Text(san, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}
