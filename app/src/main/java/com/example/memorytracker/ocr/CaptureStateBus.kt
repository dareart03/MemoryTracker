package com.example.memorytracker.ocr

import android.graphics.Bitmap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Состояние одного захвата кадра; сервис публикует, экран наблюдает. */
sealed interface CaptureState {
    data object Idle : CaptureState
    data class Countdown(val secondsLeft: Int) : CaptureState
    data object Capturing : CaptureState
    data class Ready(val bitmap: Bitmap) : CaptureState
    data class Failed(val message: String) : CaptureState
}

object CaptureStateBus {
    private val _state = MutableStateFlow<CaptureState>(CaptureState.Idle)
    val state: StateFlow<CaptureState> = _state.asStateFlow()

    fun publish(state: CaptureState) {
        _state.value = state
    }

    fun reset() {
        _state.value = CaptureState.Idle
    }
}
