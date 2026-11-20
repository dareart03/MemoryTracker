package com.example.memorytracker.ocr

import org.junit.Assert.assertEquals
import org.junit.Test

class RegionRectTest {

    @Test
    fun `toPixels переводит доли в пиксели`() {
        val rect = RegionFractions(0.1f, 0.2f, 0.9f, 0.6f).toPixels(1000, 2000)
        assertEquals(100, rect.left)
        assertEquals(400, rect.top)
        assertEquals(900, rect.right)
        assertEquals(1200, rect.bottom)
    }

    @Test
    fun `перевёрнутый прямоугольник нормализуется по местам`() {
        val n = RegionFractions(0.9f, 0.8f, 0.1f, 0.2f).normalized()
        assertEquals(0.1f, n.left, 0.0001f)
        assertEquals(0.2f, n.top, 0.0001f)
        assertEquals(0.9f, n.right, 0.0001f)
        assertEquals(0.8f, n.bottom, 0.0001f)
    }

    @Test
    fun `значения вне диапазона обрезаются`() {
        val n = RegionFractions(-0.2f, 0f, 1.5f, 1f).normalized()
        assertEquals(0f, n.left, 0.0001f)
        assertEquals(1f, n.right, 0.0001f)
    }

    @Test
    fun `слишком маленькая область заменяется дефолтом`() {
        val n = RegionFractions(0.5f, 0.5f, 0.51f, 0.51f).normalized()
        assertEquals(RegionFractions.DEFAULT, n)
    }

    @Test
    fun `toPixels ограничивается размерами экрана`() {
        val rect = RegionFractions(0f, 0f, 1f, 1f).toPixels(1080, 2400)
        assertEquals(0, rect.left)
        assertEquals(0, rect.top)
        assertEquals(1080, rect.right)
        assertEquals(2400, rect.bottom)
    }
}
