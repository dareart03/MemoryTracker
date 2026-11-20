package com.example.memorytracker.ocr

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Прямоугольник в пикселях (для кропа кадра). */
data class PixelRect(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int
) {
    val width: Int get() = right - left
    val height: Int get() = bottom - top
}

/**
 * Область захвата как доли экрана (0..1), а не пиксели: переживает
 * смену разрешения/плотности. Хранится в DataStore.
 */
data class RegionFractions(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
) {
    /** Приводит к каноническому виду: границы по местам, в пределах 0..1,
     *  минимальный размер. Служит защитой от битых значений в DataStore. */
    fun normalized(): RegionFractions {
        fun c(v: Float) = v.coerceIn(0f, 1f)
        val l = c(min(left, right))
        val r = c(max(left, right))
        val t = c(min(top, bottom))
        val b = c(max(top, bottom))
        return if (r - l < MIN_SIZE || b - t < MIN_SIZE) DEFAULT
        else RegionFractions(l, t, r, b)
    }

    fun toPixels(width: Int, height: Int): PixelRect {
        val n = normalized()
        return PixelRect(
            left = (n.left * width).roundToInt().coerceIn(0, width - 1),
            top = (n.top * height).roundToInt().coerceIn(0, height - 1),
            right = (n.right * width).roundToInt().coerceIn(1, width),
            bottom = (n.bottom * height).roundToInt().coerceIn(1, height)
        )
    }

    companion object {
        private const val MIN_SIZE = 0.05f

        /** Стартовая рамка при первой настройке: центр экрана. */
        val DEFAULT = RegionFractions(0.05f, 0.25f, 0.95f, 0.75f)
    }
}
