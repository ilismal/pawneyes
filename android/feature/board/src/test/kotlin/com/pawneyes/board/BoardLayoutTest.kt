package com.pawneyes.board

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BoardLayoutTest {
    @Test
    fun phoneInPortraitUsesOneColumn() {
        assertNull(boardSide(411.dp, 780.dp))
    }

    @Test
    fun phoneInLandscapeFitsTheBoardToTheHeight() {
        // Alto menos los márgenes: el tablero se ve entero.
        assertEquals(288.dp, boardSide(860.dp, 320.dp))
    }

    @Test
    fun wideTabletInPortraitUsesTwoColumns() {
        val side = boardSide(900.dp, 1200.dp)!!
        assertEquals((900.dp - 48.dp) * 0.58f, side)
    }

    @Test
    fun narrowWindowKeepsOneColumnWhenThePanelWouldNotFit() {
        // Más ancha que alta, pero al panel le quedarían menos de 280 dp.
        assertNull(boardSide(500.dp, 400.dp))
    }
}
