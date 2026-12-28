package com.pawneyes.vision

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pawneyes.chess.Side
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Los casos de CaptionTest, en Android: su motor de expresiones regulares (ICU) no es el de la
 * JVM, donde corren los tests normales.
 */
@RunWith(AndroidJUnit4::class)
class CaptionOnDeviceTest {
    @Test
    fun turnMatchesPython() {
        val assets = InstrumentationRegistry.getInstrumentation().context.assets
        val cases = JSONObject(assets.open("publicos/caption.json").bufferedReader().readText()).getJSONArray("turn")
        assertTrue(cases.length() > 50)
        for (i in 0 until cases.length()) {
            val c = cases.getJSONObject(i)
            val ls = c.getJSONArray("lines")
            val lines = (0 until ls.length()).map { ls.getJSONObject(it) }
                .map { TextLine(it.getString("text"), it.getBoolean("above"), it.getDouble("distance")) }
            val want = when (c.opt("side")) {
                "w" -> Side.WHITE
                "b" -> Side.BLACK
                else -> null
            }
            assertEquals(lines.joinToString(" / ") { it.text }, want, TurnRules.sideToMove(lines))
        }
    }
}
