package com.pawneyes.app

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.File

/**
 * Las miniaturas del historial. Pueden venir de un ZIP de fuera, y un JPEG de pocos KB puede
 * ocupar cientos de MB al abrirlo: antes de decodificar se miran sus dimensiones (#56).
 */
object Thumbnails {
    /** Lado de las que guarda la app. */
    const val PX = 256

    /** Lado máximo admitido: de sobra, por si algún día se guardan más grandes. */
    const val MAX_PX = 1024

    fun fits(width: Int, height: Int): Boolean = width in 1..MAX_PX && height in 1..MAX_PX

    /** Si es un JPEG de tamaño razonable; solo lee la cabecera. */
    fun isValid(jpeg: ByteArray): Boolean =
        accepts(BitmapFactory.Options().apply { inJustDecodeBounds = true }
            .also { BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size, it) })

    /** null si no está o no vale (las importadas antes de comprobarlo pueden ser enormes). */
    fun load(file: File): Bitmap? {
        if (!file.exists()) return null
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, options)
        if (!accepts(options)) return null
        options.inSampleSize = PhotoLoader.sampleSize(options.outWidth, options.outHeight, PX)
        options.inJustDecodeBounds = false
        return BitmapFactory.decodeFile(file.path, options)
    }

    private fun accepts(bounds: BitmapFactory.Options): Boolean =
        bounds.outMimeType == "image/jpeg" && fits(bounds.outWidth, bounds.outHeight)
}
