package com.pawneyes.board

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min

/**
 * Tablero y panel (#50). En vertical, uno debajo del otro y todo con scroll. En horizontal o
 * en pantallas anchas, el tablero a la izquierda, tan grande como quepa, y el panel a la
 * derecha con su propio scroll: así el tablero se ve entero mientras se usa el panel.
 *
 * `aboveBoard` va encima del tablero en vertical y al principio del panel en horizontal.
 * `board` recibe el modificador que lo dimensiona.
 */
@Composable
fun BoardLayout(
    modifier: Modifier = Modifier,
    aboveBoard: @Composable () -> Unit = {},
    board: @Composable (Modifier) -> Unit,
    panel: @Composable ColumnScope.() -> Unit,
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val side = boardSide(maxWidth, maxHeight)
        if (side == null) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(PADDING),
                verticalArrangement = Arrangement.spacedBy(SPACING),
            ) {
                aboveBoard()
                board(Modifier.fillMaxWidth())
                panel()
            }
        } else {
            Row(Modifier.fillMaxSize().padding(PADDING), horizontalArrangement = Arrangement.spacedBy(PADDING)) {
                // Arriba, a la altura del principio del panel. A lo ancho: con la barra de
                // evaluación, el tablero es algo menor que el hueco y la barra toma su alto.
                Box(Modifier.size(side), contentAlignment = Alignment.TopCenter) { board(Modifier.fillMaxWidth()) }
                Column(
                    Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(SPACING),
                ) {
                    aboveBoard()
                    panel()
                }
            }
        }
    }
}

/**
 * Lado del tablero si van en dos columnas; null si va todo en una. Dos columnas cuando la
 * pantalla es más ancha que alta, o tan ancha que el tablero a lo ancho sería enorme, y
 * siempre que al panel le quede sitio.
 */
internal fun boardSide(width: Dp, height: Dp): Dp? {
    if (width <= height && width < WIDE) return null
    val side = min(height - PADDING * 2, (width - PADDING * 3) * BOARD_SHARE)
    return side.takeIf { width - side - PADDING * 3 >= MIN_PANEL }
}

private val PADDING = 16.dp
private val SPACING = 12.dp

/** Ancho desde el que se usan dos columnas aunque la pantalla esté en vertical (tablets). */
private val WIDE = 840.dp

/** Parte del ancho que se lleva el tablero, como mucho. */
private const val BOARD_SHARE = 0.58f

/** Ancho mínimo del panel: menos que eso, mejor una sola columna. */
private val MIN_PANEL = 280.dp
