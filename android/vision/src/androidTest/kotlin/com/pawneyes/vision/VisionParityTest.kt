package com.pawneyes.vision

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlin.math.abs
import kotlin.math.hypot
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.BeforeClass
import org.junit.Test
import org.junit.runner.RunWith
import org.opencv.android.OpenCVLoader
import org.opencv.android.Utils
import org.opencv.core.Mat
import org.opencv.imgproc.Imgproc

/**
 * Compara cada paso del pipeline en Android con lo que dio Python (fixtures/,
 * generados por ml/export/fixtures.py).
 */
@RunWith(AndroidJUnit4::class)
class VisionParityTest {
    private val context = InstrumentationRegistry.getInstrumentation().context
    /** (carpeta, tablero) de los fixtures públicos y, si se incluyeron, los privados. */
    private val boards: List<Pair<String, JSONObject>> = fixtureBoards(context)

    @Before
    fun requireFixtures() = assertTrue("faltan fixtures-publicos/", boards.isNotEmpty())

    private fun bitmap(asset: String): Bitmap = context.assets.open(asset).use {
        BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inScaled = false })!!
    }

    private fun rgba(asset: String): Mat = Mat().also { Utils.bitmapToMat(bitmap(asset), it) }

    private fun gray(asset: String): Mat =
        Mat().also { Imgproc.cvtColor(rgba(asset), it, Imgproc.COLOR_RGBA2GRAY) }

    private fun bytes(asset: String) = context.assets.open(asset).use { it.readBytes() }

    private fun log(msg: String) = Log.i(TAG, msg)

    @Test
    fun cropMatchesPython() {
        var worst = 0
        var differing = 0
        for ((dir, b) in boards) {
            val mine = SquareCropper.crop(gray("$dir/${b.getString("board")}"))
            val theirs = bytes("$dir/${b.getString("squares")}")
            assertEquals(theirs.size, mine.size)
            for (i in mine.indices) {
                val d = abs((mine[i].toInt() and 0xFF) - (theirs[i].toInt() and 0xFF))
                if (d > 0) differing++
                if (d > worst) worst = d
            }
        }
        log("recorte: diferencia máxima $worst, bytes distintos $differing")
        assertTrue("diferencia máxima $worst", worst <= 1)
    }

    @Test
    fun rotatedSquaresMatchRotatedBoard() {
        // #13: girar los recortes da lo mismo que recortar el tablero girado, byte a byte.
        for ((dir, b) in boards) {
            val board = gray("$dir/${b.getString("board")}")
            val squares = SquareCropper.crop(board)
            for (k in 1 until 4) {
                val turned = SquareCropper.rotate(board, k)
                assertTrue("${b.getString("name")} k=$k",
                    SquareCropper.crop(turned).contentEquals(SquareRotation.rotateSquares(squares, k)))
                turned.release()
            }
            board.release()
        }
    }

    @Test
    fun classifierMatchesPython() {
        SquareClassifier.fromAssets(context).use { model ->
            var worst = 0.0
            for ((dir, b) in boards) {
                val logits = model.logits(bytes("$dir/${b.getString("squares")}"))
                val expected = b.getJSONArray("logits").getJSONArray(0)
                for (sq in 0 until 64) for (c in 0 until 13) {
                    worst = maxOf(worst, abs(logits[sq][c] - expected.getJSONArray(sq).getDouble(c)))
                }
            }
            log("modelo: diferencia máxima de logits $worst")
            // Con los pesos en int8 (#13), las activaciones se cuantizan al vuelo y el redondeo
            // cambia un poco entre el Mac y el móvil (~0,01); la lectura sigue siendo la misma.
            assertTrue("diferencia máxima $worst", worst < 0.05)
        }
    }

    @Test
    fun detectorMatchesPython() {
        var worst = 0.0
        for ((dir, b) in boards) {
            val name = "$dir/${b.getString("name")}"
            val detection = BoardDetector.detect(rgba("$dir/${b.getString("photo")}"))
            assertNotNull("$name: sin tablero", detection)
            val expected = b.getJSONArray("quad")
            var dist = 0.0
            for (i in 0 until 4) {
                val p = expected.getJSONArray(i)
                dist = maxOf(dist, hypot(detection!!.quad[2 * i] - p.getDouble(0), detection.quad[2 * i + 1] - p.getDouble(1)))
            }
            log("detector $name: esquina más alejada a ${"%.2f".format(dist)} px")
            worst = maxOf(worst, dist)
        }
        assertTrue("esquina a $worst px", worst < 3.0)
    }

    /** #10: los mismos tableros que Python, en el mismo orden (el mejor primero). */
    @Test
    fun allBoardsMatchPython() {
        var worst = 0.0
        for ((dir, b) in boards) {
            val name = "$dir/${b.getString("name")}"
            val found = BoardDetector.detectAll(rgba("$dir/${b.getString("photo")}"))
            val expected = b.getJSONArray("quads")
            assertEquals("$name: número de tableros", expected.length(), found.size)
            for (k in found.indices) {
                val e = expected.getJSONArray(k)
                for (i in 0 until 4) {
                    val p = e.getJSONArray(i)
                    worst = maxOf(worst, hypot(found[k].quad[2 * i] - p.getDouble(0), found[k].quad[2 * i + 1] - p.getDouble(1)))
                }
            }
            if (found.size > 1) log("detector $name: ${found.size} tableros")
        }
        log("detector (todos): esquina más alejada a ${"%.2f".format(worst)} px")
        assertTrue("esquina a $worst px", worst < 3.0)
    }

    @Test
    fun scanMatchesPython() {
        Scanner(SquareClassifier.fromAssets(context), TextReader.create(context)).use { scanner ->
            var same = 0
            for ((dir, b) in boards) {
                val name = "$dir/${b.getString("name")}"
                val start = System.currentTimeMillis()
                // Como la app: detectar y luego leer. Python lee el mejor, el de las esquinas de «quad».
                val photo = bitmap("$dir/${b.getString("photo")}")
                val corner = b.getJSONArray("quad").getJSONArray(0)
                val best = scanner.detectAll(photo)
                    .minByOrNull { hypot(it.quad[0] - corner.getDouble(0), it.quad[1] - corner.getDouble(1)) }
                assertNotNull("$name: sin tablero", best)
                val result = scanner.read(photo, best!!)
                val millis = System.currentTimeMillis() - start
                // La posición ya va girada si el texto dice que está impresa desde las negras.
                val placement = result.position.placement()
                val ctx = result.context!!
                val side = when (ctx.side) {
                    com.pawneyes.chess.Side.WHITE -> "w"
                    com.pawneyes.chess.Side.BLACK -> "b"
                    null -> null
                }
                val ok = placement == b.getString("placement") && result.reading.rotation == b.getInt("rotation") &&
                    ctx.flipped == b.optBoolean("flipped") && ctx.flippedBy == b.opt("flipped_by").takeIf { it is String } &&
                    side == b.opt("side").takeIf { it is String }
                if (ok) same++
                log("escaneo $name: ${if (ok) "igual" else "DISTINTO"}  $placement  dudosas ${result.doubtful.size}  " +
                    "negras abajo ${ctx.flipped} (${ctx.flippedBy}, Python ${b.opt("flipped_by")})  " +
                    "turno $side (Python ${b.opt("side")})  $millis ms")
            }
            assertEquals(boards.size, same)
        }
    }

    companion object {
        private const val TAG = "VisionParity"

        fun fixtureBoards(context: android.content.Context): List<Pair<String, JSONObject>> =
            listOf("publicos", "privados").filter { it in context.assets.list("").orEmpty() }.flatMap { dir ->
                val m = JSONObject(context.assets.open("$dir/manifest.json").bufferedReader().readText())
                m.getJSONArray("boards").let { a -> (0 until a.length()).map { dir to a.getJSONObject(it) } }
            }

        @BeforeClass
        @JvmStatic
        fun loadOpenCv() {
            check(OpenCVLoader.initLocal())
        }
    }
}
