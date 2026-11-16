package com.example.memorytracker.util

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import coil.ImageLoader
import coil.compose.SubcomposeAsyncImage

/**
 * Картинка карточки (арт/портрет) с эмодзи-заглушкой персонажа, когда
 * файла на диске ещё нет (см. MemoryRepository.getEmojiForCharacter).
 *
 * Заглушка рисуется слоем ПОД картинкой, вне её границ, и только пока
 * картинка не загрузилась: на части устройств цветной эмодзи-глиф рисуется
 * выше метрик строки шрифта, и если заглушка внутри SubcomposeAsyncImage
 * (у него clipToBounds = true по умолчанию) или под Modifier.clip() картинки,
 * её верх срезается. После загрузки слой убирается, поэтому вокруг самой
 * картинки серый фон карточки не остаётся (картинка занимает весь свой размер,
 * максимальный масштаб без рамок).
 *
 * [placeholderModifier] задаёт размер слоя-заглушки: null -- как бокс
 * картинки, или фиксированный размер (например высоту), чтобы область
 * не схлопывалась, пока картинка грузится.
 */
@Composable
fun MemoryImageWithFallback(
    model: String,
    emoji: String,
    imageLoader: ImageLoader,
    modifier: Modifier = Modifier,
    shape: Shape,
    contentScale: ContentScale = ContentScale.Fit,
    emojiFontSize: TextUnit,
    contentDescription: String? = null,
    placeholderModifier: Modifier? = null
) {
    var loaded by remember { mutableStateOf(false) }
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        if (!loaded) {
            val phModifier = placeholderModifier ?: Modifier.matchParentSize()
            Box(modifier = phModifier, contentAlignment = Alignment.Center) {
                Text(
                    text = emoji,
                    fontSize = emojiFontSize,
                    lineHeight = emojiFontSize * 1.3f,
                    textAlign = TextAlign.Center,
                    softWrap = false,
                    overflow = TextOverflow.Visible
                )
            }
        }
        SubcomposeAsyncImage(
            model = model,
            contentDescription = contentDescription,
            imageLoader = imageLoader,
            modifier = Modifier.clip(shape),
            contentScale = contentScale,
            onLoading = { loaded = false },
            onSuccess = { loaded = true },
            onError = { loaded = false }
        )
    }
}
