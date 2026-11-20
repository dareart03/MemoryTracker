package com.example.memorytracker.ocr.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import com.example.memorytracker.R

/**
 * Плавающая кнопка сканирования поверх игры (кадр F18): тянуть -- move,
 * тап -- скан. Позиционирует себя сама через [windowManager]/[params],
 * новую позицию отдаёт в [onMoved] (доли экрана считает сервис).
 */
class ScanFabView(
    context: Context,
    private val windowManager: WindowManager,
    private val params: WindowManager.LayoutParams,
    private val onScan: () -> Unit,
    private val onLongPress: () -> Unit = {},
    private val onMoved: () -> Unit = {}
) : FrameLayout(context) {

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private val longPressTimeout = ViewConfiguration.getLongPressTimeout().toLong()
    private var downRawX = 0f
    private var downRawY = 0f
    private var startX = 0
    private var startY = 0
    private var moved = false
    private var longPressFired = false

    private val longPressRunnable = Runnable {
        if (!moved && !longPressFired) {
            longPressFired = true
            onLongPress()
        }
    }

    init {
        val size = (72 * resources.displayMetrics.density).toInt()
        layoutParams = LayoutParams(size, size)
        background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            color = ColorStateList.valueOf(0xF27C4DFF.toInt())
        }
        val icon = ImageView(context).apply {
            setImageResource(R.drawable.ic_launcher_monochrome)
            setColorFilter(0xFFFFFFFF.toInt())
            val pad = (16 * resources.displayMetrics.density).toInt()
            setPadding(pad, pad, pad, pad)
        }
        addView(icon, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        elevation = 8f
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downRawX = event.rawX
                downRawY = event.rawY
                startX = params.x
                startY = params.y
                moved = false
                longPressFired = false
                postDelayed(longPressRunnable, longPressTimeout)
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = (event.rawX - downRawX).toInt()
                val dy = (event.rawY - downRawY).toInt()
                if (!moved && kotlin.math.hypot(dx.toDouble(), dy.toDouble()) > touchSlop) {
                    moved = true
                    removeCallbacks(longPressRunnable)
                }
                if (moved) {
                    params.x = startX + dx
                    params.y = startY + dy
                    params.x = params.x.coerceIn(0, (parentWidth() - width).coerceAtLeast(0))
                    params.y = params.y.coerceIn(0, (parentHeight() - height).coerceAtLeast(0))
                    runCatching { windowManager.updateViewLayout(this, params) }
                    onMoved()
                }
                return true
            }
            MotionEvent.ACTION_UP -> {
                removeCallbacks(longPressRunnable)
                if (!moved && !longPressFired) onScan()
                performClick()
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    private fun parentWidth(): Int = context.resources.displayMetrics.widthPixels

    private fun parentHeight(): Int = context.resources.displayMetrics.heightPixels
}
