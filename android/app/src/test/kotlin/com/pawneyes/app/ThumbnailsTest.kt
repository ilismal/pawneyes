package com.pawneyes.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThumbnailsTest {
    @Test
    fun onlyReasonableSizesFit() {
        assertTrue(Thumbnails.fits(Thumbnails.PX, Thumbnails.PX))
        assertTrue(Thumbnails.fits(Thumbnails.MAX_PX, Thumbnails.MAX_PX))
        assertFalse(Thumbnails.fits(6000, 6000))
        assertFalse(Thumbnails.fits(1, Thumbnails.MAX_PX + 1))  // basta un lado
        assertFalse(Thumbnails.fits(-1, -1))  // lo que da BitmapFactory si no es una imagen
    }

    @Test
    fun bigOnesAreSampledDownToTheUsualSize() {
        fun sample(w: Int, h: Int) = PhotoLoader.sampleSize(w, h, Thumbnails.PX)
        assertEquals(1, sample(Thumbnails.PX, Thumbnails.PX))
        assertEquals(1, sample(511, 511))
        assertEquals(2, sample(512, 512))
        assertEquals(4, sample(1024, 300))
    }
}
