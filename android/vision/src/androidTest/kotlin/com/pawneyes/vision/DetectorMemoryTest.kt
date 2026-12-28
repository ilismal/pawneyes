package com.pawneyes.vision

import android.graphics.BitmapFactory
import android.os.Debug
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.opencv.android.OpenCVLoader
import org.opencv.android.Utils
import org.opencv.core.Mat

/** La cámara en vivo detecta en cada fotograma: nada de lo intermedio puede quedar en memoria nativa (#58). */
@RunWith(AndroidJUnit4::class)
class DetectorMemoryTest {
    private val context = InstrumentationRegistry.getInstrumentation().context

    @Test
    fun detectReleasesIntermediateImages() {
        check(OpenCVLoader.initLocal())
        val photo = Mat()
        context.assets.open("publicos/lucena.photo.png").use { Utils.bitmapToMat(BitmapFactory.decodeStream(it)!!, photo) }
        for (refine in listOf(false, true)) {
            BoardDetector.detect(photo, refine)  // la primera vez OpenCV reserva sus propios búferes
            // Si el recolector pasa entre medias, solo puede bajar: el mayor aumento es el que cuenta.
            val left = (1..5).maxOf {
                val before = Debug.getNativeHeapAllocatedSize()
                BoardDetector.detect(photo, refine)
                Debug.getNativeHeapAllocatedSize() - before
            }
            assertTrue("refine=$refine: quedan ${left / 1024} KB", left < 2_000_000)
        }
        photo.release()
    }
}
