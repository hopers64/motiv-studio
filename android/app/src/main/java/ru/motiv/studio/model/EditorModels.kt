package ru.motiv.studio.model

import android.graphics.Bitmap
import kotlin.math.max

enum class EditorPreset(val label: String) {
    ORIGINAL("Оригинал"),
    MORNING("Утро"),
    GOLD("Золотой час"),
    FILM("Плёнка 35"),
    MONO("Ч/Б"),
    COOL("Холодный воздух"),
    NEON("Неон"),
    DREAM("Сон"),
    CLEAN("Чистый")
}

enum class EditorTool(val label: String) {
    FILTERS("Пресеты"),
    LIGHT("Свет"),
    TEXT("Текст"),
    FRAME("Формат")
}

data class Adjustments(
    val exposure: Int = 0,
    val contrast: Int = 0,
    val saturation: Int = 0,
    val warmth: Int = 0
) {
    fun withExposure(value: Int) = copy(exposure = value.coerceIn(-50, 50))
    fun withContrast(value: Int) = copy(contrast = value.coerceIn(-100, 100))
    fun withSaturation(value: Int) = copy(saturation = value.coerceIn(-100, 100))
    fun withWarmth(value: Int) = copy(warmth = value.coerceIn(-100, 100))
}

data class AspectOption(val label: String, val ratio: Float?)

val aspectOptions = listOf(
    AspectOption("Исходный", null),
    AspectOption("1:1", 1f),
    AspectOption("4:5", 0.8f),
    AspectOption("3:2", 1.5f),
    AspectOption("9:16", 9f / 16f)
)

data class EditorUiState(
    val original: Bitmap? = null,
    val preview: Bitmap? = null,
    val rendering: Boolean = false,
    val exporting: Boolean = false,
    val preset: EditorPreset = EditorPreset.ORIGINAL,
    val adjustments: Adjustments = Adjustments(),
    val tool: EditorTool = EditorTool.FILTERS,
    val captionEnabled: Boolean = false,
    val aspect: Float? = null,
    val title: String = "Мой кадр",
    val message: String? = null
)

fun bitmapLongestSide(bitmap: Bitmap): Int = max(bitmap.width, bitmap.height)
