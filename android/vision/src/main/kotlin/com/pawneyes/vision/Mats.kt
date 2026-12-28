package com.pawneyes.vision

import org.opencv.core.Mat

/**
 * Imágenes intermedias de un paso. Un [Mat] ocupa memoria nativa que el recolector no ve: si no
 * se libera a mano, se acumula hasta que pasa, y con la cámara en vivo son varios MB por
 * fotograma (#58).
 */
internal class Mats : AutoCloseable {
    private val all = mutableListOf<Mat>()

    fun <T : Mat> keep(mat: T): T = mat.also { all += it }

    override fun close() = all.forEach { it.release() }
}

/** Ejecuta [block] y libera al salir, también con una excepción, todo lo que haya pasado por `keep`. */
internal inline fun <R> withMats(block: Mats.() -> R): R = Mats().use(block)
