package com.example.memorytracker.ocr

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class OcrServiceMode {
    STOPPED,
    REGION_SETUP,
    ACTIVE
}

/** Режим OCR-сервиса; экран читает, чтобы показать верные кнопки. */
object ServiceStateBus {
    private val _mode = MutableStateFlow(OcrServiceMode.STOPPED)
    val mode: StateFlow<OcrServiceMode> = _mode.asStateFlow()

    fun publish(mode: OcrServiceMode) {
        _mode.value = mode
    }
}
