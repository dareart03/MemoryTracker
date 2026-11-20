package com.example.memorytracker.ocr

import android.graphics.Bitmap
import android.graphics.Rect
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Обёртка над ML Kit Text Recognition (латиница, модель внутри APK).
 * Результат -- блоки с текстом и координатами: координаты потом
 * понадобятся парсеру строк (группировка по колонкам/рядам).
 */
class OcrTextRecognizer {

    data class OcrBlock(
        val text: String,
        val box: Rect
    )

    private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    suspend fun recognize(bitmap: Bitmap): List<OcrBlock> =
        suspendCancellableCoroutine { cont ->
            recognizer.process(InputImage.fromBitmap(bitmap, 0))
                .addOnSuccessListener { visionText ->
                    cont.resume(
                        visionText.textBlocks.map { block ->
                            OcrBlock(
                                text = block.text,
                                box = block.boundingBox ?: Rect()
                            )
                        }
                    )
                }
                .addOnFailureListener { cont.resumeWithException(it) }
        }
}
