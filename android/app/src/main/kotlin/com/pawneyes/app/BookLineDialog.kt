package com.pawneyes.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.pawneyes.board.LocalPieceLetters
import com.pawneyes.chess.BookLine
import com.pawneyes.chess.Line
import com.pawneyes.chess.Move
import com.pawneyes.chess.Position
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Lo que se ha entendido del texto, como línea, y dónde se ha parado si no era todo. */
private class Checked(val line: Line, val error: BookLine.Result.Error?)

/**
 * Escribir o pegar jugadas del libro (#5), en descriptiva («1. P4R, P4R 2. C3AR») o en
 * algebraica, y recorrerlas desde la posición del tablero.
 */
@Composable
fun BookLineDialog(start: Position, onLoad: (Line) -> Unit, onDismiss: () -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    // Se guarda si ya se ha intentado cargar, no el resultado: al girar el móvil se vuelve a
    // analizar el texto y el error sigue a la vista (#35).
    var checked by rememberSaveable { mutableStateOf(false) }
    var result by remember(checked, text, start) { mutableStateOf<Checked?>(null) }
    val error = result?.error
    val load by rememberUpdatedState(onLoad)
    val letters = LocalPieceLetters.current
    // Una partida larga tarda: se analiza una sola vez y fuera del hilo principal (#60).
    LaunchedEffect(checked, text, start) {
        if (!checked) return@LaunchedEffect
        val r = withContext(Dispatchers.Default) {
            fun line(moves: List<Move>) = Line(start, moves.map { it.uci })
            when (val parsed = BookLine.parse(start, text, letters)) {
                is BookLine.Result.Ok -> Checked(line(parsed.moves), null)
                is BookLine.Result.Error -> Checked(line(parsed.moves), parsed)
            }
        }
        if (r.error == null && r.line.size > 0) load(r.line) else result = r
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.book_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {  // en horizontal no siempre cabe
                Text(stringResource(R.string.book_hint), style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it; checked = false },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                    placeholder = { Text(stringResource(R.string.book_placeholder)) },
                    isError = error != null,
                )
                error?.let { e ->
                    val n = e.index + 1
                    Text(
                        when (val r = e.reason) {
                            BookLine.Reason.Unknown -> stringResource(R.string.book_unknown, n, e.token)
                            BookLine.Reason.Illegal -> stringResource(R.string.book_illegal, n, e.token)
                            is BookLine.Reason.Ambiguous ->
                                stringResource(R.string.book_ambiguous, n, e.token, r.candidates.joinToString(" / "))
                        },
                        color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            val understood = result?.line
            if (error != null && understood != null && understood.size > 0) {
                // Lo que sí se ha entendido se puede recorrer igualmente.
                TextButton(onClick = { onLoad(understood) }) {
                    Text(pluralStringResource(R.plurals.book_load_partial, understood.size, understood.size))
                }
            } else {
                val checking = checked && result == null
                TextButton(onClick = { checked = true }, enabled = text.isNotBlank() && !checking) {
                    Text(stringResource(R.string.book_load))
                }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.game_cancel)) } },
    )
}
