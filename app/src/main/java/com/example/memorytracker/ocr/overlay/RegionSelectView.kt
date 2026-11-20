package com.example.memorytracker.ocr.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.view.MotionEvent
import android.view.View
import com.example.memorytracker.ocr.RegionFractions
import kotlin.math.abs

/**
 * Рамка выделения области захвата поверх игры (кадр F3): затемнение вокруг,
 * зелёная рамка с угловыми ручками. Тянуть внутри -- двигать, за углы --
 * менять размер. Всё в одной полноэкранной вью и её локальных
 * координатах: окно не двигается во время жеста, поэтому рамка стабильна
 * и не «трясётся». Результат -- [fractions].
 */
class RegionSelectView(
    context: Context,
    private val initial: RegionFractions
) : View(context) {

    companion object {
        private const val HANDLE_RADIUS = 56f
        private const val MIN_SIZE_PX = 160f
    }

    private val region = RectF()
    private var initialized = false
    private var mode = DragMode.NONE
    private var lastX = 0f
    private var lastY = 0f

    private val scrimPaint = Paint().apply {
        color = 0xA6000000.toInt()
    }
    private val clearPaint = Paint().apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
    }
    private val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF4AFF8C.toInt()
        style = Paint.Style.STROKE
        strokeWidth = 5f
    }
    private val handlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF4AFF8C.toInt()
        style = Paint.Style.STROKE
        strokeWidth = 9f
        strokeCap = Paint.Cap.ROUND
    }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF4AFF8C.toInt()
        textSize = 38f
        textAlign = Paint.Align.CENTER
    }

    private enum class DragMode { NONE, MOVE, RESIZE_TL, RESIZE_TR, RESIZE_BL, RESIZE_BR }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (!initialized && w > 0 && h > 0) {
            val n = initial.normalized()
            region.set(
                n.left * w, n.top * h, n.right * w, n.bottom * h
            )
            initialized = true
            invalidate()
        }
    }

    fun fractions(): RegionFractions {
        val w = width.coerceAtLeast(1).toFloat()
        val h = height.coerceAtLeast(1).toFloat()
        return RegionFractions(
            left = region.left / w,
            top = region.top / h,
            right = region.right / w,
            bottom = region.bottom / h
        ).normalized()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (!initialized) return

        val save = canvas.saveLayer(0f, 0f, width.toFloat(), height.toFloat(), null)
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), scrimPaint)
        canvas.drawRoundRect(region, 14f, 14f, clearPaint)
        canvas.restoreToCount(save)

        canvas.drawRoundRect(region, 14f, 14f, framePaint)

        val handle = HANDLE_RADIUS * 0.7f
        // Левый верхний
        canvas.drawLine(region.left, region.top, region.left + handle, region.top, handlePaint)
        canvas.drawLine(region.left, region.top, region.left, region.top + handle, handlePaint)
        // Правый верхний
        canvas.drawLine(region.right, region.top, region.right - handle, region.top, handlePaint)
        canvas.drawLine(region.right, region.top, region.right, region.top + handle, handlePaint)
        // Левый нижний
        canvas.drawLine(region.left, region.bottom, region.left + handle, region.bottom, handlePaint)
        canvas.drawLine(region.left, region.bottom, region.left, region.bottom - handle, handlePaint)
        // Правый нижний
        canvas.drawLine(region.right, region.bottom, region.right - handle, region.bottom, handlePaint)
        canvas.drawLine(region.right, region.bottom, region.right, region.bottom - handle, handlePaint)

        val labelY = if (region.top > 70f) region.top - 22f else region.top + 54f
        canvas.drawText("Область захвата", region.centerX(), labelY, labelPaint)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val x = event.x
                val y = event.y
                mode = when {
                    near(x, y, region.left, region.top) -> DragMode.RESIZE_TL
                    near(x, y, region.right, region.top) -> DragMode.RESIZE_TR
                    near(x, y, region.left, region.bottom) -> DragMode.RESIZE_BL
                    near(x, y, region.right, region.bottom) -> DragMode.RESIZE_BR
                    region.contains(x, y) -> DragMode.MOVE
                    else -> DragMode.NONE
                }
                if (mode == DragMode.NONE) return false
                lastX = x
                lastY = y
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val x = event.x
                val y = event.y
                when (mode) {
                    DragMode.MOVE -> {
                        val dx = x - lastX
                        val dy = y - lastY
                        region.offset(dx, dy)
                        if (region.left < 0f) region.offset(-region.left, 0f)
                        if (region.top < 0f) region.offset(0f, -region.top)
                        if (region.right > width) region.offset(width - region.right, 0f)
                        if (region.bottom > height) region.offset(0f, height - region.bottom)
                    }
                    DragMode.RESIZE_TL -> {
                        region.left = x.coerceIn(0f, region.right - MIN_SIZE_PX)
                        region.top = y.coerceIn(0f, region.bottom - MIN_SIZE_PX)
                    }
                    DragMode.RESIZE_TR -> {
                        region.right = x.coerceIn(region.left + MIN_SIZE_PX, width.toFloat())
                        region.top = y.coerceIn(0f, region.bottom - MIN_SIZE_PX)
                    }
                    DragMode.RESIZE_BL -> {
                        region.left = x.coerceIn(0f, region.right - MIN_SIZE_PX)
                        region.bottom = y.coerceIn(region.top + MIN_SIZE_PX, height.toFloat())
                    }
                    DragMode.RESIZE_BR -> {
                        region.right = x.coerceIn(region.left + MIN_SIZE_PX, width.toFloat())
                        region.bottom = y.coerceIn(region.top + MIN_SIZE_PX, height.toFloat())
                    }
                    DragMode.NONE -> Unit
                }
                lastX = x
                lastY = y
                invalidate()
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                mode = DragMode.NONE
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    private fun near(x: Float, y: Float, cx: Float, cy: Float): Boolean =
        abs(x - cx) <= HANDLE_RADIUS && abs(y - cy) <= HANDLE_RADIUS
}
