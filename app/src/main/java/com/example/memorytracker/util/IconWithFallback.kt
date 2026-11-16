package com.example.memorytracker.util

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import coil.ImageLoader
import coil.compose.SubcomposeAsyncImage
import com.example.memorytracker.AppModule

/**
 * Эмодзи-заглушка для игровой иконки по ключу манифеста data/icons.json.
 * Показывается, когда пользователь не скачал иконки (отказался при
 * онбординге / первый запуск оффлайн) -- по смыслу заменяет картинку.
 */
fun iconEmoji(key: String): String = when {
    key.startsWith("stellactrum_ruby") -> "🔴"
    key.startsWith("stellactrum_amber") -> "🟡"
    key.startsWith("stellactrum_emerald") -> "🟢"
    key.startsWith("stellactrum_sapphire") -> "🔵"
    key.startsWith("stellactrum_violet") -> "🟣"
    key.startsWith("stellactrum_pearl") -> "⚪"
    key.startsWith("stellactrum_") -> "●"
    key.startsWith("position_solar") -> "☀️"
    key.startsWith("position_lunar") -> "🌙"
    key == "rarity_5" -> "★★★★★"
    key == "rarity_4" -> "★★★★"
    key == "rarity_3" -> "★★★"
    key.startsWith("rarity_") -> "★"
    key.startsWith("awakening_heart_ssr") -> "💛"
    key.startsWith("awakening_heart_sr") -> "💙"
    key.startsWith("crystal_") -> "💎"
    key.startsWith("exp_bottle_") -> "🧪"
    key == "gold" -> "🪙"
    key == "diamond" -> "💎"
    key == "title" -> "👑"
    key == "medal" -> "🏅"
    key == "bgm" -> "🎵"
    key == "chest" -> "🎁"
    key == "decor_set" -> "🛋️"
    key == "stardust" -> "✨"
    key == "home_coin" -> "🏠"
    key == "lunar_emblem" -> "🌙"
    key == "empyrean_wish" -> "🌠"
    key == "memory_pair_link" -> "🔗"
    key.startsWith("memory_pair_") -> "💞"
    key == "memory_rank_0" -> "○"
    key == "memory_rank_1" -> "★"
    key == "memory_rank_2" -> "★★"
    key == "memory_rank_3" -> "★★★"
    else -> "●"
}

/**
 * Игровая иконка с эмодзи-заглушкой: картинка из IconRepository, а если
 * её файла на диске ещё нет -- эмодзи из iconEmoji(key).
 *
 * Эмодзи рисуется слоем ПОД иконкой, вне её границ: если оставить его
 * внутри SubcomposeAsyncImage (clipToBounds = true по умолчанию), на части
 * устройств верх глифа срезается (см. MemoryImageWithFallback). Заглушка
 * центрируется в боксе и подгоняется под его размер, чтобы не залезать на
 * соседние иконки, текст и рамки чипов; строка из нескольких ★ (редкость)
 * сжимается по ширине, чтобы вся строка влезала.
 */
@Composable
fun IconWithFallback(
    key: String,
    imageLoader: ImageLoader,
    modifier: Modifier = Modifier,
    contentDescription: String? = null
) {
    // key по версии синхронизации: когда иконки докачались, запрос
    // перезапускается вместо показа сохранённого error-состояния
    key(AppModule.apiSyncVersion.intValue) {
        var loaded by remember { mutableStateOf(false) }
        BoxWithConstraints(modifier = modifier, contentAlignment = Alignment.Center) {
            val minDim = minOf(maxWidth, maxHeight)
            val boxDp = if (minDim != Dp.Unspecified && minDim < Dp.Infinity) minDim.value else 16f
            if (!loaded) {
                val text = iconEmoji(key)
                val starCount = text.count { it == '★' }
                val fontSize = if (starCount > 1) {
                    (boxDp / starCount / 0.85f).sp
                } else {
                    minOf(16f, boxDp * 0.9f).sp
                }
                Text(
                    text = text,
                    fontSize = fontSize,
                    lineHeight = fontSize * 1.25f,
                    textAlign = TextAlign.Center,
                    softWrap = false,
                    overflow = TextOverflow.Visible
                )
            }
            SubcomposeAsyncImage(
                model = AppModule.iconRepository.iconUrl(key),
                contentDescription = contentDescription,
                imageLoader = imageLoader,
                modifier = Modifier.matchParentSize(),
                onLoading = { loaded = false },
                onSuccess = { loaded = true },
                onError = { loaded = false }
            )
        }
    }
}
