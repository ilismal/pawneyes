package com.pawneyes.app

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.launch

/**
 * «Compartir», con un menú para elegir PGN o imagen del tablero. Mientras se prepara la imagen el
 * botón está desactivado; si se sale de la pantalla, ya no se comparte (#61).
 */
@Composable
fun ShareButton(onPgn: () -> Unit, onImage: suspend () -> Unit) {
    var open by remember { mutableStateOf(false) }
    var preparing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    Box {
        OutlinedButton(onClick = { open = true }, enabled = !preparing) { Text(stringResource(R.string.share)) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(text = { Text(stringResource(R.string.share_pgn)) }, onClick = { open = false; onPgn() })
            DropdownMenuItem(text = { Text(stringResource(R.string.share_image)) }, onClick = {
                open = false
                if (!preparing) {  // un doble toque llega antes de que se cierre el menú
                    preparing = true
                    scope.launch { try { onImage() } finally { preparing = false } }
                }
            })
        }
    }
}
