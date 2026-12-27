package ru.motiv.studio.model

/** An original local template: a preset plus editable text/sticker layers over a demo portrait. */
data class TemplateDefinition(
    val id: String,
    val title: String,
    val subtitle: String,
    val category: String,
    val preset: EditorPreset,
    val layers: List<OverlayLayer>,
    val badge: String
)

private fun textLayer(id: Long, text: String, x: Float, y: Float, size: Float, color: Int, badge: Boolean = false, bg: Int = 0xFFF7E77A.toInt(), font: LayerFont = LayerFont.DISPLAY, rotation: Float = 0f, shadow: Boolean = true) =
    OverlayLayer(id = id, kind = LayerKind.TEXT, name = text.take(18), text = text, x = x, y = y, fontSize = size, font = font, color = color, badge = badge, bgColor = bg, rotation = rotation, shadow = shadow)

private fun stickerLayer(id: Long, kind: StickerKind, x: Float, y: Float, size: Float = 0.16f, color: Int = PhotoRendererColors.colorFor(kind), rotation: Float = 0f) =
    OverlayLayer(id = id, kind = LayerKind.STICKER, name = kind.label, sticker = kind, x = x, y = y, fontSize = size, color = color, rotation = rotation)

/** Colours duplicated here so model/templates stay free of Android graphics imports where possible. */
private object PhotoRendererColors {
    fun colorFor(kind: StickerKind): Int = when (kind) {
        StickerKind.HEART -> 0xFFFF6A3D.toInt()
        StickerKind.LEAF -> 0xFF6DB37F.toInt()
        StickerKind.SUN, StickerKind.LEMON -> 0xFFF7E77A.toInt()
        StickerKind.WAVE, StickerKind.SPARK, StickerKind.BUBBLE -> 0xFF5B72FF.toInt()
        StickerKind.CUP, StickerKind.CROISSANT, StickerKind.BEAN -> 0xFFD9A26C.toInt()
        StickerKind.NOTE, StickerKind.CLOUD, StickerKind.ALERT -> 0xFFF3F4EE.toInt()
        StickerKind.MOON, StickerKind.DIAMOND, StickerKind.RING, StickerKind.PIN -> 0xFFF7E77A.toInt()
        else -> 0xFF2037CD.toInt()
    }
}

val motivationalTemplates: List<TemplateDefinition> = listOf(
    TemplateDefinition("golden", "Золотой час", "тёплый портрет с искрой", "Портрет", EditorPreset.GOLD, listOf(
        stickerLayer(101, StickerKind.SPARK, 0.80f, 0.16f, 0.19f),
        textLayer(102, "золотой час", 0.5f, 0.84f, 0.075f, 0xFF111A16.toInt(), badge = true)
    ), "Тёплый свет"),
    TemplateDefinition("weekend", "Выходные", "лови момент", "Лайфстайл", EditorPreset.MORNING, listOf(
        textLayer(111, "лови момент", 0.44f, 0.82f, 0.088f, 0xFF111A16.toInt(), badge = true, bg = 0xFFF7E77A.toInt(), rotation = -4f),
        stickerLayer(112, StickerKind.SUN, 0.82f, 0.15f, 0.18f)
    ), "Тёплое утро"),
    TemplateDefinition("coffee", "Кофейня", "ещё одну чашку?", "Лайфстайл", EditorPreset.WARM_FILM, listOf(
        stickerLayer(121, StickerKind.CUP, 0.82f, 0.18f, 0.19f, 0xFFD9A26C.toInt(), rotation = 8f),
        textLayer(122, "ещё одну?", 0.5f, 0.83f, 0.082f, 0xFF111A16.toInt(), badge = true, bg = 0xFFF3F4EE.toInt(), rotation = 2f)
    ), "Киноплёнка"),
    TemplateDefinition("sea", "Морской бриз", "солёный ветер", "Путешествия", EditorPreset.COOL, listOf(
        stickerLayer(131, StickerKind.WAVE, 0.5f, 0.17f, 0.24f, 0xFF5B72FF.toInt()),
        textLayer(132, "солёный ветер", 0.5f, 0.83f, 0.076f, 0xFFFCFCF8.toInt(), badge = false)
    ), "Холодный воздух"),
    TemplateDefinition("note", "Заметка", "на память", "Минимал", EditorPreset.PEACH, listOf(
        stickerLayer(141, StickerKind.NOTE, 0.80f, 0.18f, 0.20f, 0xFFF7E77A.toInt(), rotation = -8f),
        textLayer(142, "на память", 0.5f, 0.84f, 0.068f, 0xFF111A16.toInt(), badge = true, bg = 0xFFF3F4EE.toInt())
    ), "Мягкий персик"),
    TemplateDefinition("silence", "Тише.", "минималистичный кадр", "Минимал", EditorPreset.FOG, listOf(
        textLayer(151, "тише.", 0.5f, 0.5f, 0.18f, 0xFFFCFCF8.toInt(), font = LayerFont.SERIF, shadow = true)
    ), "Туманный лес"),
    TemplateDefinition("party", "Праздник", "ура!", "Яркий", EditorPreset.LEMONADE, listOf(
        stickerLayer(161, StickerKind.HEART, 0.22f, 0.2f, 0.14f, 0xFFFF6A3D.toInt(), rotation = -12f),
        stickerLayer(162, StickerKind.STAR, 0.81f, 0.17f, 0.17f, 0xFFF7E77A.toInt(), rotation = 10f),
        textLayer(163, "ура!", 0.5f, 0.82f, 0.12f, 0xFF111A16.toInt(), badge = true, bg = 0xFFF7E77A.toInt(), rotation = -3f)
    ), "Лимонад"),
    TemplateDefinition("film35", "35 мм", "плёночная ностальгия", "Плёнка", EditorPreset.WARM_FILM, listOf(
        stickerLayer(171, StickerKind.TAPE, 0.5f, 0.13f, 0.19f, 0xFFF3E8C9.toInt(), rotation = -5f),
        textLayer(172, "35 мм", 0.5f, 0.85f, 0.095f, 0xFFF7E77A.toInt(), font = LayerFont.DISPLAY)
    ), "Тёплая плёнка"),
    TemplateDefinition("editorial", "Editorial", "холодный журнальный кадр", "Портрет", EditorPreset.EDITORIAL, listOf(
        textLayer(181, "PORTRAIT\n2026", 0.19f, 0.83f, 0.062f, 0xFFFCFCF8.toInt(), font = LayerFont.CONDENSED)
    ), "Холодный редакционный"),
    TemplateDefinition("graphite", "Графит", "контраст и характер", "Плёнка", EditorPreset.GRAPHITE, listOf(
        stickerLayer(191, StickerKind.DIAMOND, 0.82f, 0.17f, 0.16f, 0xFFF7E77A.toInt()),
        textLayer(192, "характер", 0.5f, 0.85f, 0.072f, 0xFFFCFCF8.toInt(), font = LayerFont.MONO)
    ), "Графит")
)
