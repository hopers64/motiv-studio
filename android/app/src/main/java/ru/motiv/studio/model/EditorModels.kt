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
    CLEAN("Чистый"),
    FOG("Туманный лес"),
    WARM_FILM("Тёплая плёнка"),
    EDITORIAL("Холодный редакционный"),
    PEACH("Мягкий персик"),
    GRAPHITE("Графит"),
    LEMONADE("Лимонад")
}

enum class AppScreen { MAIN, PROFILE, ACCOUNT, WORKS, TEMPLATES, AI_STUDIO, SETTINGS, HELP, ABOUT, UPDATES, EDITOR }
enum class AITool(val title: String, val subtitle: String) {
    BACKGROUND("Фон", "Удалить, заменить или размыть фон на устройстве"),
    ENHANCE("Умное улучшение", "Свет, цвет, резкость и шумоподавление одним нажатием"),
    PORTRAIT("Умный портрет", "Анализ освещения и персональные рекомендации по ретуши"),
    OCR("Текст с фото", "Распознать текст и превратить его в надпись"),
    UPSCALE("AI Upscale", "Увеличить разрешение и вернуть детали на устройстве")
}
enum class ThemeMode(val label: String) { HYBRID("Sunlit + Graphite"), DARK("Всегда тёмная"), LIGHT("Всегда светлая") }
enum class AppLanguage(val code: String) { RU("ru"), EN("en") }
enum class ExportFormat(val label: String, val mime: String, val ext: String) { PNG("PNG", "image/png", "png"), JPEG("JPEG", "image/jpeg", "jpg"), WEBP("WebP", "image/webp", "webp"), HEIF("HEIF", "image/heif", "heic") }
enum class BackgroundMode(val label: String) { REMOVE("Прозрачный"), COLOR("Цвет"), GRADIENT("Градиент"), BLUR("Размытие"), IMAGE("Своё фото") }
enum class StickerPack(val label: String) { BASIC("Базовые"), SUMMER("Лето"), COFFEE("Кофейня"), NOTES("Заметки"), GEOMETRY("Геометрия") }
enum class EditorMode(val label: String) { BASICS("Основы"), FILTERS("Фильтры"), RETOUCH("Ретушь"), EFFECTS("Эффекты"), STICKERS("Стикеры") }
enum class BasicsTool(val label: String) { LIGHT("Свет"), FRAME("Кадр"), TEXT("Текст"), LAYERS("Слои") }
enum class FaceStatus { IDLE, LOADING, READY, NONE, ERROR }

enum class RetouchGroup(val label: String) {
    SKIN("Кожа"), SHAPE("Форма"), EYES("Взгляд"), LIPS("Губы"), MAKEUP("Макияж"), HAIR("Волосы"), ART("Пластика")
}

enum class RetouchTool(val label: String, val group: RetouchGroup) {
    AUTO("Автопортрет", RetouchGroup.SKIN),
    SMOOTH("Аэрограф", RetouchGroup.SKIN),
    BLEMISH("Недостатки", RetouchGroup.SKIN),
    WRINKLES("Морщины", RetouchGroup.SKIN),
    MATTE("Матовость", RetouchGroup.SKIN),
    TAN("Загар", RetouchGroup.SKIN),
    BLUSH("Румянец", RetouchGroup.SKIN),
    FACE_SLIM("Похудение", RetouchGroup.SHAPE),
    EYE_ENLARGE("Глаза", RetouchGroup.SHAPE),
    NOSE_SLIM("Нос", RetouchGroup.SHAPE),
    SMILE("Рот", RetouchGroup.SHAPE),
    BROW_LIFT("Брови", RetouchGroup.SHAPE),
    EYE_BRIGHTEN("Яркость глаз", RetouchGroup.EYES),
    RED_EYE("Красные глаза", RetouchGroup.EYES),
    EYE_COLOR("Цвет глаз", RetouchGroup.EYES),
    LIP_COLOR("Цвет губ", RetouchGroup.LIPS),
    TEETH("Зубы", RetouchGroup.LIPS),
    EYESHADOW("Тени для век", RetouchGroup.MAKEUP),
    EYELINER("Подводка", RetouchGroup.MAKEUP),
    MASCARA("Тушь", RetouchGroup.MAKEUP),
    BROW_PENCIL("Карандаш", RetouchGroup.MAKEUP),
    HAIR_COLOR("Цвет волос", RetouchGroup.HAIR),
    LIQUIFY("Ручная пластика", RetouchGroup.ART)
}

fun toolsFor(group: RetouchGroup): List<RetouchTool> = RetouchTool.entries.filter { it.group == group && it != RetouchTool.AUTO }

enum class EffectTool(val label: String) { GLOW("Сияние"), BOKEH("Боке"), LEAK("Световой блик"), PRISM("Призма") }
enum class StickerKind(val label: String, val pack: StickerPack = StickerPack.BASIC) {
    SPARK("Искра"), HEART("Сердце"), STAR("Звезда"), TAPE("Лента"), BUBBLE("Облачко"),
    LEAF("Лист", StickerPack.SUMMER), SUN("Солнце", StickerPack.SUMMER), WAVE("Волна", StickerPack.SUMMER), LEMON("Лимон", StickerPack.SUMMER),
    CUP("Стакан", StickerPack.COFFEE), BEAN("Зерно", StickerPack.COFFEE), STEAM("Пар", StickerPack.COFFEE), CROISSANT("Круассан", StickerPack.COFFEE),
    NOTE("Заметка", StickerPack.NOTES), PIN("Булавка", StickerPack.NOTES), PEN("Перо", StickerPack.NOTES), ALERT("Восклицание", StickerPack.NOTES),
    DIAMOND("Ромб", StickerPack.GEOMETRY), RING("Кольцо", StickerPack.GEOMETRY), TRIANGLE("Треугольник", StickerPack.GEOMETRY), CROSS("Плюс", StickerPack.GEOMETRY),
    MOON("Луна"), CLOUD("Облако"), FLOWER("Цветок")
}

enum class UpdateStatus { IDLE, CHECKING, UP_TO_DATE, AVAILABLE, DOWNLOADING, VERIFYING, READY, ERROR }

data class UpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val apkUrl: String,
    val sha256: String,
    val sizeBytes: Long,
    val releasedAt: String,
    val notes: List<String>,
    val mandatory: Boolean
)

data class SavedWork(val title: String, val thumbnail: Bitmap, val timestamp: Long)

data class Adjustments(
    val exposure: Int = 0,
    val contrast: Int = 0,
    val saturation: Int = 0,
    val warmth: Int = 0,
    val fade: Int = 0,
    val vignette: Int = 0,
    val grain: Int = 0,
    val sharpness: Int = 0,
    val denoise: Int = 0
) {
    fun withExposure(value: Int) = copy(exposure = value.coerceIn(-50, 50))
    fun withContrast(value: Int) = copy(contrast = value.coerceIn(-100, 100))
    fun withSaturation(value: Int) = copy(saturation = value.coerceIn(-100, 100))
    fun withWarmth(value: Int) = copy(warmth = value.coerceIn(-100, 100))
    fun withFade(value: Int) = copy(fade = value.coerceIn(0, 100))
    fun withVignette(value: Int) = copy(vignette = value.coerceIn(0, 100))
    fun withGrain(value: Int) = copy(grain = value.coerceIn(0, 100))
    fun withSharpness(value: Int) = copy(sharpness = value.coerceIn(0, 100))
    fun withDenoise(value: Int) = copy(denoise = value.coerceIn(0, 100))
    /** Adds enhancements to the four base channels, clamping to their legal ranges. */
    fun enhancedBy(exposureDelta: Float, contrastDelta: Float, saturationDelta: Float, warmthDelta: Float, sharpnessDelta: Float, denoiseDelta: Float): Adjustments = copy(
        exposure = (exposure + exposureDelta).toInt().coerceIn(-50, 50),
        contrast = (contrast + contrastDelta).toInt().coerceIn(-100, 100),
        saturation = (saturation + saturationDelta).toInt().coerceIn(-100, 100),
        warmth = (warmth + warmthDelta).toInt().coerceIn(-100, 100),
        sharpness = (sharpness + sharpnessDelta).toInt().coerceIn(0, 100),
        denoise = (denoise + denoiseDelta).toInt().coerceIn(0, 100)
    )
}

data class AspectOption(val label: String, val ratio: Float?)

val aspectOptions = listOf(
    AspectOption("Исходный", null),
    AspectOption("1:1", 1f),
    AspectOption("4:5", 0.8f),
    AspectOption("3:2", 1.5f),
    AspectOption("9:16", 9f / 16f)
)

/** Tones are ARGB colours; indices in RetouchSettings point into these palettes. */
data class Tone(val name: String, val color: Int)

val tanTones = listOf(Tone("Светлый", 0xFFE8B98D.toInt()), Tone("Золотистый", 0xFFCF9B6A.toInt()), Tone("Бронзовый", 0xFFB57B52.toInt()), Tone("Глубокий", 0xFF8F5D3F.toInt()))
val blushTones = listOf(Tone("Розовый", 0xFFF58F9A.toInt()), Tone("Персиковый", 0xFFF6A07A.toInt()), Tone("Ягодный", 0xFFD96683.toInt()), Tone("Терракотовый", 0xFFD87B63.toInt()))
val eyeTones = listOf(Tone("Карий", 0xFF7A4A2B.toInt()), Tone("Голубой", 0xFF6DA6D9.toInt()), Tone("Зелёный", 0xFF5F9A78.toInt()), Tone("Серый", 0xFF8794A0.toInt()), Tone("Янтарный", 0xFFC48A3A.toInt()), Tone("Фиалковый", 0xFF8A6DB8.toInt()))
val lipTones = listOf(
    Tone("Нюд", 0xFFC88477.toInt()), Tone("Розовая", 0xFFD76A7E.toInt()), Tone("Коралл", 0xFFE8685A.toInt()), Tone("Ягодная", 0xFFB13D65.toInt()),
    Tone("Красная", 0xFFC92835.toInt()), Tone("Вино", 0xFF7D263D.toInt()), Tone("Слива", 0xFF6C3F75.toInt()), Tone("Персик", 0xFFE08C72.toInt()),
    Tone("Фуксия", 0xFFC83788.toInt()), Tone("Карамель", 0xFFA86A4A.toInt()), Tone("Вишня", 0xFFA0223C.toInt()), Tone("Тюльпан", 0xFFE15A75.toInt())
)
val eyeshadowTones = listOf(Tone("Тон", 0xFFB78B6F.toInt()), Tone("Золото", 0xFFC9A24B.toInt()), Tone("Роза", 0xFFC68291.toInt()), Tone("Слива", 0xFF845B8D.toInt()), Tone("Изумруд", 0xFF4D8A78.toInt()), Tone("Сапфир", 0xFF4F78B7.toInt()), Tone("Медь", 0xFFB66F45.toInt()), Tone("Сирень", 0xFFA48BC4.toInt()))
val browTones = listOf(Tone("Графит", 0xFF3D3B3A.toInt()), Tone("Каштан", 0xFF5A3A2A.toInt()), Tone("Шоколад", 0xFF6D4A36.toInt()), Tone("Русый", 0xFF8A6A4E.toInt()), Tone("Рыжий", 0xFF9A5D3B.toInt()))
val hairTones = listOf(Tone("Блонд", 0xFFD9B87C.toInt()), Tone("Карамель", 0xFFB97D4E.toInt()), Tone("Медь", 0xFFBB5D3B.toInt()), Tone("Каштан", 0xFF7C4B33.toInt()), Tone("Смоль", 0xFF2F2A2A.toInt()), Tone("Роза", 0xFFCF7AA0.toInt()), Tone("Лаванда", 0xFF9B86D4.toInt()))

fun tonesFor(tool: RetouchTool): List<Tone> = when (tool) {
    RetouchTool.TAN -> tanTones
    RetouchTool.BLUSH -> blushTones
    RetouchTool.EYE_COLOR -> eyeTones
    RetouchTool.LIP_COLOR -> lipTones
    RetouchTool.EYESHADOW -> eyeshadowTones
    RetouchTool.BROW_PENCIL -> browTones
    RetouchTool.HAIR_COLOR -> hairTones
    else -> emptyList()
}

data class LiquifyStroke(
    val x0: Float, val y0: Float, val x1: Float, val y1: Float,
    val radius: Float, val strength: Float
)

data class RetouchSettings(
    val smooth: Int = 0, val blemish: Int = 0, val wrinkles: Int = 0, val matte: Int = 0,
    val tan: Int = 0, val tanTone: Int = 1, val blush: Int = 0, val blushTone: Int = 0,
    val faceSlim: Int = 0, val eyeEnlarge: Int = 0, val noseSlim: Int = 0, val smile: Int = 0, val browLift: Int = 0,
    val eyeBrighten: Int = 0, val redEye: Int = 0, val eyeColor: Int = 0, val eyeColorTone: Int = 1,
    val lipAmount: Int = 0, val lipTone: Int = 1, val teeth: Int = 0,
    val eyeshadow: Int = 0, val eyeshadowTone: Int = 2, val eyeliner: Int = 0, val mascara: Int = 0,
    val browPencil: Int = 0, val browPencilTone: Int = 2, val hairColor: Int = 0, val hairTone: Int = 1,
    val strokes: List<LiquifyStroke> = emptyList()
) {
    val isActive: Boolean
        get() = smooth > 0 || blemish > 0 || wrinkles > 0 || matte > 0 || tan > 0 || blush > 0 || faceSlim != 0 ||
            eyeEnlarge > 0 || noseSlim > 0 || smile > 0 || browLift > 0 || eyeBrighten > 0 || redEye > 0 ||
            eyeColor > 0 || lipAmount > 0 || teeth > 0 || eyeshadow > 0 || eyeliner > 0 || mascara > 0 ||
            browPencil > 0 || hairColor > 0 || strokes.isNotEmpty()
}

fun autoPortrait(): RetouchSettings = RetouchSettings(
    smooth = 28, blemish = 34, wrinkles = 20, matte = 24, tan = 8, blush = 12, faceSlim = 6, eyeEnlarge = 10,
    noseSlim = 8, smile = 6, eyeBrighten = 26, redEye = 16, lipAmount = 18, teeth = 25, eyeshadow = 10,
    mascara = 8, browPencil = 12
)

/** Returns the current numeric amount, clamped, for a tool. */
fun RetouchSettings.amount(tool: RetouchTool): Int = when (tool) {
    RetouchTool.SMOOTH -> smooth
    RetouchTool.BLEMISH -> blemish
    RetouchTool.WRINKLES -> wrinkles
    RetouchTool.MATTE -> matte
    RetouchTool.TAN -> tan
    RetouchTool.BLUSH -> blush
    RetouchTool.FACE_SLIM -> faceSlim
    RetouchTool.EYE_ENLARGE -> eyeEnlarge
    RetouchTool.NOSE_SLIM -> noseSlim
    RetouchTool.SMILE -> smile
    RetouchTool.BROW_LIFT -> browLift
    RetouchTool.EYE_BRIGHTEN -> eyeBrighten
    RetouchTool.RED_EYE -> redEye
    RetouchTool.EYE_COLOR -> eyeColor
    RetouchTool.LIP_COLOR -> lipAmount
    RetouchTool.TEETH -> teeth
    RetouchTool.EYESHADOW -> eyeshadow
    RetouchTool.EYELINER -> eyeliner
    RetouchTool.MASCARA -> mascara
    RetouchTool.BROW_PENCIL -> browPencil
    RetouchTool.HAIR_COLOR -> hairColor
    RetouchTool.AUTO, RetouchTool.LIQUIFY -> 0
}

fun RetouchSettings.withAmount(tool: RetouchTool, value: Int): RetouchSettings {
    val v = if (tool == RetouchTool.FACE_SLIM) value.coerceIn(-50, 50) else value.coerceIn(0, 100)
    return when (tool) {
        RetouchTool.SMOOTH -> copy(smooth = v)
        RetouchTool.BLEMISH -> copy(blemish = v)
        RetouchTool.WRINKLES -> copy(wrinkles = v)
        RetouchTool.MATTE -> copy(matte = v)
        RetouchTool.TAN -> copy(tan = v)
        RetouchTool.BLUSH -> copy(blush = v)
        RetouchTool.FACE_SLIM -> copy(faceSlim = v)
        RetouchTool.EYE_ENLARGE -> copy(eyeEnlarge = v)
        RetouchTool.NOSE_SLIM -> copy(noseSlim = v)
        RetouchTool.SMILE -> copy(smile = v)
        RetouchTool.BROW_LIFT -> copy(browLift = v)
        RetouchTool.EYE_BRIGHTEN -> copy(eyeBrighten = v)
        RetouchTool.RED_EYE -> copy(redEye = v)
        RetouchTool.EYE_COLOR -> copy(eyeColor = v)
        RetouchTool.LIP_COLOR -> copy(lipAmount = v)
        RetouchTool.TEETH -> copy(teeth = v)
        RetouchTool.EYESHADOW -> copy(eyeshadow = v)
        RetouchTool.EYELINER -> copy(eyeliner = v)
        RetouchTool.MASCARA -> copy(mascara = v)
        RetouchTool.BROW_PENCIL -> copy(browPencil = v)
        RetouchTool.HAIR_COLOR -> copy(hairColor = v)
        RetouchTool.AUTO, RetouchTool.LIQUIFY -> this
    }
}

fun RetouchSettings.withTone(tool: RetouchTool, index: Int): RetouchSettings = when (tool) {
    RetouchTool.TAN -> copy(tanTone = index)
    RetouchTool.BLUSH -> copy(blushTone = index)
    RetouchTool.EYE_COLOR -> copy(eyeColorTone = index)
    RetouchTool.LIP_COLOR -> copy(lipTone = index)
    RetouchTool.EYESHADOW -> copy(eyeshadowTone = index)
    RetouchTool.BROW_PENCIL -> copy(browPencilTone = index)
    RetouchTool.HAIR_COLOR -> copy(hairTone = index)
    else -> this
}

fun RetouchSettings.toneIndex(tool: RetouchTool): Int = when (tool) {
    RetouchTool.TAN -> tanTone
    RetouchTool.BLUSH -> blushTone
    RetouchTool.EYE_COLOR -> eyeColorTone
    RetouchTool.LIP_COLOR -> lipTone
    RetouchTool.EYESHADOW -> eyeshadowTone
    RetouchTool.BROW_PENCIL -> browPencilTone
    RetouchTool.HAIR_COLOR -> hairTone
    else -> 0
}

fun RetouchTool.defaultToneAmount(): Int = when (this) {
    RetouchTool.EYE_COLOR, RetouchTool.LIP_COLOR, RetouchTool.HAIR_COLOR -> 55
    RetouchTool.EYESHADOW -> 30
    RetouchTool.BROW_PENCIL -> 45
    RetouchTool.TAN -> 35
    RetouchTool.BLUSH -> 22
    else -> 40
}

fun RetouchTool.sliderLabel(): String = when (this) {
    RetouchTool.SMOOTH -> "Гладкость кожи"
    RetouchTool.BLEMISH -> "Устранение недостатков"
    RetouchTool.WRINKLES -> "Разглаживание"
    RetouchTool.MATTE -> "Матовая кожа"
    RetouchTool.TAN -> "Интенсивность"
    RetouchTool.BLUSH -> "Румянец"
    RetouchTool.FACE_SLIM -> "Похудение"
    RetouchTool.EYE_ENLARGE -> "Выразительность"
    RetouchTool.NOSE_SLIM -> "Изящность"
    RetouchTool.SMILE -> "Улыбка"
    RetouchTool.BROW_LIFT -> "Подъём бровей"
    RetouchTool.EYE_BRIGHTEN -> "Яркость взгляда"
    RetouchTool.RED_EYE -> "Удаление красноты"
    RetouchTool.EYE_COLOR -> "Новый оттенок"
    RetouchTool.LIP_COLOR -> "Плотность цвета"
    RetouchTool.TEETH -> "Отбеливание"
    RetouchTool.EYESHADOW -> "Насыщенность"
    RetouchTool.EYELINER -> "Выразительность"
    RetouchTool.MASCARA -> "Объём ресниц"
    RetouchTool.BROW_PENCIL -> "Плотность"
    RetouchTool.HAIR_COLOR -> "Пигмент"
    RetouchTool.AUTO, RetouchTool.LIQUIFY -> ""
}

fun RetouchTool.description(): String = when (this) {
    RetouchTool.AUTO -> "Мягко выровняет тон, освежит взгляд и добавит естественный акцент. Каждый параметр потом можно довести вручную."
    RetouchTool.SMOOTH -> "Деликатно смягчает текстуру кожи, сохраняя поры и объём лица."
    RetouchTool.BLEMISH -> "Находит мелкие несовершенства и выравнивает тон вокруг них."
    RetouchTool.WRINKLES -> "Смягчает мелкие заломы на лбу и вокруг рта, не стирая мимику."
    RetouchTool.MATTE -> "Приглушает блики на лбу, носу и щеках, сохраняя светотень."
    RetouchTool.TAN -> "Добавляет коже тёплый оттенок: от лёгкого золота до глубокой бронзы."
    RetouchTool.BLUSH -> "Мягко подчёркивает скулы румянцем. Начните с 10–20%."
    RetouchTool.FACE_SLIM -> "Плавно сужает овал лица. Отрицательное значение расширяет его."
    RetouchTool.EYE_ENLARGE -> "Немного увеличивает глаза, сохраняя взгляд естественным."
    RetouchTool.NOSE_SLIM -> "Аккуратно сужает переносицу и крылья носа."
    RetouchTool.SMILE -> "Слегка приподнимает уголки губ — мягкая улыбка без искажений."
    RetouchTool.BROW_LIFT -> "Приподнимает дуги бровей для более открытого взгляда."
    RetouchTool.EYE_BRIGHTEN -> "Осветляет белки и добавляет глубины радужке."
    RetouchTool.RED_EYE -> "Нейтрализует красный оттенок вспышки в области зрачка."
    RetouchTool.EYE_COLOR -> "Меняет оттенок радужки, сохраняя её рисунок и блики."
    RetouchTool.LIP_COLOR -> "Подбирает помаду и сохраняет естественную текстуру губ."
    RetouchTool.TEETH -> "Убирает желтизну и делает улыбку светлее. Лучше всего работает на открытой улыбке."
    RetouchTool.EYESHADOW -> "Растушёвывает оттенок на подвижном веке. Начните с 20–35%."
    RetouchTool.EYELINER -> "Рисует выразительную стрелку по линии верхних ресниц."
    RetouchTool.MASCARA -> "Добавляет объём и изгиб верхним ресницам."
    RetouchTool.BROW_PENCIL -> "Заполняет редкие места и подчёркивает дугу брови."
    RetouchTool.HAIR_COLOR -> "Тонирует волосы выбранным оттенком. Точнее работает на однотонном фоне."
    RetouchTool.LIQUIFY -> "Проведите пальцем по кадру, чтобы мягко подвинуть детали. Каждый штрих хранится в истории."
}

data class EffectSettings(
    val glow: Int = 0, val bokeh: Int = 0, val leak: Int = 0, val leakTone: Int = 0, val prism: Int = 0
) {
    val isActive: Boolean get() = glow > 0 || bokeh > 0 || leak > 0 || prism > 0
    fun amount(tool: EffectTool): Int = when (tool) { EffectTool.GLOW -> glow; EffectTool.BOKEH -> bokeh; EffectTool.LEAK -> leak; EffectTool.PRISM -> prism }
    fun withAmount(tool: EffectTool, value: Int): EffectSettings {
        val v = value.coerceIn(0, 100)
        return when (tool) { EffectTool.GLOW -> copy(glow = v); EffectTool.BOKEH -> copy(bokeh = v); EffectTool.LEAK -> copy(leak = v); EffectTool.PRISM -> copy(prism = v) }
    }
}

val effectRecipes = listOf(
    Triple("Киноплёнка", EffectSettings(glow = 34, bokeh = 0, leak = 28, leakTone = 0, prism = 8), "мягкий свет и тёплый засвет"),
    Triple("Портрет", EffectSettings(glow = 16, bokeh = 52, leak = 0, leakTone = 0, prism = 0), "боке и лёгкое сияние"),
    Triple("Неон", EffectSettings(glow = 22, bokeh = 0, leak = 34, leakTone = 1, prism = 26), "розовый блик и призма"),
    Triple("Лёд", EffectSettings(glow = 18, bokeh = 0, leak = 26, leakTone = 2, prism = 18), "холодный засвет и кристалл")
)

/** Free-form crop area (normalised to the original bitmap) plus straighten angle. */
data class CropTransform(
    val left: Float = 0f,
    val top: Float = 0f,
    val right: Float = 1f,
    val bottom: Float = 1f,
    val angle: Float = 0f
) {
    val width: Float get() = (right - left).coerceAtLeast(0.001f)
    val height: Float get() = (bottom - top).coerceAtLeast(0.001f)
    val aspect: Float get() = width / height
    val isIdentity: Boolean get() = left <= 0.0001f && top <= 0.0001f && right >= 0.9999f && bottom >= 0.9999f && kotlin.math.abs(angle) < 0.01f

    fun normalized(): CropTransform {
        var l = left.coerceIn(0f, 1f); var r = right.coerceIn(0f, 1f)
        var t = top.coerceIn(0f, 1f); var b = bottom.coerceIn(0f, 1f)
        if (r - l < 0.04f) { if (l > 0.96f - 0.04f) l = 0.96f - 0.04f; r = (l + 0.04f).coerceAtMost(1f) }
        if (b - t < 0.04f) { if (t > 0.96f - 0.04f) t = 0.96f - 0.04f; b = (t + 0.04f).coerceAtMost(1f) }
        return copy(left = l, top = t, right = r, bottom = b, angle = angle.coerceIn(-45f, 45f))
    }
    companion object { val FULL = CropTransform() }
}

enum class LayerFont(val label: String) { SANS("Onest"), SERIF("Serif"), DISPLAY("Display"), MONO("Mono"), CONDENSED("Condensed") }

/** An editable object placed on the full, untransformed photo. */
data class OverlayLayer(
    val id: Long,
    val kind: LayerKind,
    val name: String = "",
    val text: String = "Твой текст",
    val x: Float = 0.5f,
    val y: Float = 0.5f,
    val rotation: Float = 0f,
    val opacity: Float = 1f,
    val visible: Boolean = true,
    val locked: Boolean = false,
    val fontSize: Float = 0.09f,
    val font: LayerFont = LayerFont.SANS,
    val color: Int = 0xFFFFFFFF.toInt(),
    val bold: Boolean = true,
    val badge: Boolean = false,
    val bgColor: Int = 0xFFF7E77A.toInt(),
    val sticker: StickerKind = StickerKind.SPARK,
    val shadow: Boolean = true
)
enum class LayerKind { TEXT, STICKER }

data class EnhanceSuggestion(
    val exposure: Float = 0f,
    val contrast: Float = 0f,
    val saturation: Float = 0f,
    val warmth: Float = 0f,
    val sharpness: Float = 0f,
    val denoise: Float = 0f,
    val summary: String = ""
)

data class PortraitAdvice(val title: String, val detail: String, val icon: Int = 0)

data class UserSettings(
    val themeMode: ThemeMode = ThemeMode.HYBRID,
    val language: AppLanguage = AppLanguage.RU,
    val haptics: Boolean = true,
    val sliderHints: Boolean = true,
    val autoCheckUpdates: Boolean = true,
    val defaultExportFormat: ExportFormat = ExportFormat.PNG,
    val saveOriginals: Boolean = true,
    val gridDefault: Boolean = false,
    val onboardingDone: Boolean = false,
    val name: String = "Творец",
    val avatarId: Int = 0,
    val memberSince: Long = System.currentTimeMillis()
)

data class UserProfile(
    val photosOpened: Int = 0,
    val exports: Int = 0,
    val projectsCreated: Int = 0,
    val aiOps: Int = 0,
    val filtersUsed: Int = 0,
    val retouchesApplied: Int = 0,
    val favoriteTool: String = "—",
    val aiToolUses: Int = 0
) {
    val achievements: List<Pair<String, Boolean>>
        get() = listOf(
            "Первый кадр" to (photosOpened >= 1),
            "Портретист" to (retouchesApplied >= 5),
            "Маэстро света" to (filtersUsed >= 10),
            "Хранитель моментов" to (projectsCreated >= 3),
            "AI-исследователь" to (aiOps >= 3),
            "Экспорт-мастер" to (exports >= 5)
        )
}

data class ProjectSummary(
    val id: String,
    val title: String,
    val updatedAt: Long,
    val width: Int,
    val height: Int,
    val thumbnail: Bitmap? = null,
    val hasPhoto: Boolean = true
)

data class EditorUiState(
    val screen: AppScreen = AppScreen.MAIN,
    val previousScreen: AppScreen? = null,
    val bootVisible: Boolean = true,
    val selectedHomeMode: EditorMode = EditorMode.RETOUCH,
    val original: Bitmap? = null,
    val preview: Bitmap? = null,
    val rendering: Boolean = false,
    val exporting: Boolean = false,
    val projectId: String? = null,
    val title: String = "Мой кадр",
    val createdAt: Long? = null,
    val preset: EditorPreset = EditorPreset.ORIGINAL,
    val adjustments: Adjustments = Adjustments(),
    val mode: EditorMode = EditorMode.RETOUCH,
    val basicsTool: BasicsTool = BasicsTool.LIGHT,
    val retouchGroup: RetouchGroup = RetouchGroup.SKIN,
    val retouchTool: RetouchTool = RetouchTool.SMOOTH,
    val brushSize: Int = 8,
    val brushStrength: Int = 55,
    val retouch: RetouchSettings = RetouchSettings(),
    val effectTool: EffectTool = EffectTool.GLOW,
    val effects: EffectSettings = EffectSettings(),
    val layers: List<OverlayLayer> = emptyList(),
    val selectedLayerId: Long? = null,
    val crop: CropTransform = CropTransform(),
    val faceStatus: FaceStatus = FaceStatus.IDLE,
    val faceRetry: Int = 0,
    val message: String? = null,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val filterPreviews: List<Bitmap> = emptyList(),
    val effectPreviews: List<Bitmap> = emptyList(),
    val works: List<ProjectSummary> = emptyList(),
    val worksLoading: Boolean = true,
    val templatePreviews: Map<String, Bitmap> = emptyMap(),
    val updateStatus: UpdateStatus = UpdateStatus.IDLE,
    val updateInfo: UpdateInfo? = null,
    val updateProgress: Float = 0f,
    val updateError: String? = null,
    val updateCheckedAt: Long? = null,
    val settings: UserSettings = UserSettings(),
    val profile: UserProfile = UserProfile(),
    val aiTool: AITool? = null,
    val aiBusy: Boolean = false,
    val aiError: String? = null,
    val enhanceSuggestion: EnhanceSuggestion? = null,
    val enhanceStrength: Int = 75,
    val portraitAdvice: List<PortraitAdvice> = emptyList(),
    val portraitSuggested: RetouchSettings? = null,
    val ocrText: String = "",
    val ocrLines: List<String> = emptyList(),
    val ocrDone: Boolean = false,
    val backgroundCutout: Bitmap? = null,
    val backgroundPreview: Bitmap? = null,
    val backgroundMode: BackgroundMode = BackgroundMode.REMOVE,
    val backgroundColor: Int = 0xFFF3F4EE.toInt(),
    val backgroundGradient: Int = 0,
    val backgroundBlur: Int = 55,
    val backgroundCustom: Bitmap? = null,
    val upscaleProgress: Float = 0f,
    val upscaleResult: Bitmap? = null,
    val upscaleDone: Boolean = false,
    val upscaleError: String? = null
)

fun bitmapLongestSide(bitmap: Bitmap): Int = max(bitmap.width, bitmap.height)
