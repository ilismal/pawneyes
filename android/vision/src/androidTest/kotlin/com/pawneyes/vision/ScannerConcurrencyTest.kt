package com.pawneyes.vision

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.util.Collections
import java.util.concurrent.CancellationException
import kotlin.concurrent.thread
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * El clasificador y Tesseract no admiten dos hilos: sin el cerrojo de [Scanner], dos lecturas
 * a la vez fallan o cierran el proceso (#55).
 */
@RunWith(AndroidJUnit4::class)
class ScannerConcurrencyTest {
    private val context = InstrumentationRegistry.getInstrumentation().context

    /** Dos fotos con posiciones distintas: si se mezclan las lecturas, se nota. */
    private val photos: List<Pair<Bitmap, String>> = VisionParityTest.fixtureBoards(context)
        .filter { (dir, b) -> dir == "publicos" && b.getString("name") in setOf("lucena", "gambito-dama") }
        .map { (dir, b) ->
            val bitmap = context.assets.open("$dir/${b.getString("photo")}").use { BitmapFactory.decodeStream(it)!! }
            bitmap to b.getString("placement")
        }

    @Test
    fun simultaneousReadsDoNotMix() {
        assertEquals(2, photos.size)
        Scanner.create(context).use { scanner ->
            val found = photos.map { (photo, _) -> scanner.detectAll(photo).first() }
            val wrong = Collections.synchronizedList(mutableListOf<String>())
            photos.indices.map { k ->
                thread {
                    repeat(5) {
                        val read = runCatching { scanner.read(photos[k].first, found[k]).position.placement() }
                            .getOrElse { it.toString() }
                        if (read != photos[k].second) wrong += read
                    }
                }
            }.forEach { it.join() }
            assertEquals(emptyList<String>(), wrong)
        }
    }

    @Test
    fun closingWaitsForTheReadInProgress() {
        val scanner = Scanner.create(context)
        val (photo, placement) = photos.first()
        val detection = scanner.detectAll(photo).first()
        var read: String? = null
        val reader = thread {
            // Puede llegar antes el cierre: entonces no se lee, pero tampoco se usa memoria liberada.
            read = try {
                scanner.read(photo, detection).position.placement()
            } catch (_: CancellationException) {
                placement
            }
        }
        Thread.sleep(50)
        scanner.close()
        reader.join()
        assertEquals(placement, read)
        assertThrows(CancellationException::class.java) { scanner.read(photo, detection) }
        scanner.close()  // cerrarlo dos veces no hace nada
        assertTrue(scanner.detectAll(photo).isNotEmpty())  // detectar no usa el modelo ni el OCR
    }
}
