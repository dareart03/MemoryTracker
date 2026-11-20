package com.example.memorytracker.util

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.materialIcon
import androidx.compose.material.icons.materialPath
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * Иконка фильтра (воронка) -- копия Material Icons Filled.FilterAlt.
 * Полный набор material-icons-extended в проект не подключён (без
 * минимизации он заметно раздувает APK), поэтому нужный вектор
 * определён здесь по канону extended-набора: заливка в materialPath
 * по умолчанию чёрная и тонируется у Icon() текущим цветом.
 */
val Icons.Filled.FilterAlt: ImageVector by lazy {
    materialIcon(name = "Filled.FilterAlt") {
        materialPath {
            moveTo(4.25f, 5.61f)
            curveTo(6.27f, 8.2f, 10.0f, 13.0f, 10.0f, 13.0f)
            verticalLineToRelative(6.0f)
            curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
            horizontalLineToRelative(2.0f)
            curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
            verticalLineToRelative(-6.0f)
            reflectiveCurveToRelative(3.72f, -4.8f, 5.74f, -7.39f)
            curveToRelative(0.51f, -0.66f, 0.04f, -1.61f, -0.79f, -1.61f)
            horizontalLineTo(5.04f)
            curveToRelative(-0.83f, 0.0f, -1.3f, 0.95f, -0.79f, 1.61f)
            close()
        }
    }
}
