package ru.motiv.studio.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import org.json.JSONArray
import org.json.JSONObject
import ru.motiv.studio.model.Adjustments
import ru.motiv.studio.model.CropTransform
import ru.motiv.studio.model.EditorPreset
import ru.motiv.studio.model.EditorUiState
import ru.motiv.studio.model.EffectSettings
import ru.motiv.studio.model.LayerFont
import ru.motiv.studio.model.LayerKind
import ru.motiv.studio.model.LiquifyStroke
import ru.motiv.studio.model.OverlayLayer
import ru.motiv.studio.model.ProjectSummary
import ru.motiv.studio.model.RetouchSettings
import ru.motiv.studio.model.StickerKind
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

/** Plain document state that is persisted; transient bitmaps and UI-only fields are not included. */
data class EditorSnapshot(
    val preset: EditorPreset = EditorPreset.ORIGINAL,
    val adjustments: Adjustments = Adjustments(),
    val retouch: RetouchSettings = RetouchSettings(),
    val effects: EffectSettings = EffectSettings(),
    val layers: List<OverlayLayer> = emptyList(),
    val crop: CropTransform = CropTransform(),
    val title: String = "Мой кадр"
)

fun EditorUiState.toSnapshot(): EditorSnapshot = EditorSnapshot(preset, adjustments, retouch, effects, layers, crop, title)

fun EditorSnapshot.applyTo(state: EditorUiState): EditorUiState = state.copy(
    preset = preset, adjustments = adjustments, retouch = retouch, effects = effects,
    layers = layers, crop = crop, title = title
)

/**
 * Local-first project repository. Each project is a folder with its source PNG, RGB-565/ARGB
 * thumbnail and a versioned JSON document. Writes are atomic (temp file + rename).
 * Not using Room is a deliberate 2.0 implementation choice: the document is already a JSON tree and
 * keeping it as files avoids a schema migration layer while remaining fully offline.
 */
class ProjectStore(context: Context) {
    private val root = File(context.filesDir, "projects").apply { mkdirs() }

    fun list(): List<ProjectSummary> {
        val dirs = root.listFiles { f -> f.isDirectory } ?: return emptyList()
        return dirs.mapNotNull { runCatching { readSummary(it) }.getOrNull() }.sortedByDescending { it.updatedAt }
    }

    fun load(id: String): LoadedProject? = runCatching {
        val dir = File(root, id)
        val json = JSONObject(File(dir, "project.json").readText())
        val bitmap = BitmapFactory.decodeFile(File(dir, "source.png").absolutePath) ?: return null
        val snapshot = readSnapshot(json)
        LoadedProject(ProjectSummary(id, json.optString("title", "Мой кадр"), json.optLong("updatedAt"), bitmap.width, bitmap.height, readThumb(dir)), bitmap, snapshot, json.optLong("createdAt", System.currentTimeMillis()))
    }.getOrNull()

    fun save(
        id: String?, title: String, createdAt: Long, original: Bitmap, preview: Bitmap,
        snapshot: EditorSnapshot, writeOriginal: Boolean
    ): ProjectSummary {
        val now = System.currentTimeMillis()
        val projectId = id ?: (now.toString(36) + "-" + UUID.randomUUID().toString().take(6))
        val dir = File(root, projectId).apply { mkdirs() }
        if (writeOriginal) {
            val tmp = File(dir, "source.png.tmp")
            FileOutputStream(tmp).use { out -> original.compress(Bitmap.CompressFormat.PNG, 100, out) }
            val target = File(dir, "source.png")
            if (target.exists()) target.delete()
            if (!tmp.renameTo(target)) { tmp.copyTo(target, overwrite = true); tmp.delete() }
        }
        val thumb = makeThumbnail(preview)
        FileOutputStream(File(dir, "thumb.jpg")).use { out -> thumb.compress(Bitmap.CompressFormat.JPEG, 84, out) }
        if (thumb !== preview) thumb.recycle()
        val json = snapshotToJson(snapshot).apply {
            put("schema", 2)
            put("id", projectId)
            put("title", title)
            put("createdAt", createdAt)
            put("updatedAt", now)
            put("width", original.width)
            put("height", original.height)
        }
        val target = File(dir, "project.json")
        val tmp = File(dir, "project.json.tmp")
        tmp.writeText(json.toString())
        if (target.exists()) target.delete()
        if (!tmp.renameTo(target)) { tmp.copyTo(target, overwrite = true); tmp.delete() }
        return ProjectSummary(projectId, title, now, original.width, original.height, readThumb(dir))
    }

    fun rename(id: String, title: String): Boolean = runCatching {
        val file = File(File(root, id), "project.json")
        val json = JSONObject(file.readText()).put("title", title).put("updatedAt", System.currentTimeMillis())
        file.writeText(json.toString()); true
    }.getOrDefault(false)

    fun delete(id: String): Boolean {
        val dir = File(root, id)
        return dir.exists() && dir.canonicalPath.startsWith(root.canonicalPath) && dir.deleteRecursively()
    }

    fun storageBytes(): Long = root.walkTopDown().filter { it.isFile }.sumOf { it.length() }

    private fun readSummary(dir: File): ProjectSummary {
        val json = JSONObject(File(dir, "project.json").readText())
        return ProjectSummary(json.optString("id", dir.name), json.optString("title", "Мой кадр"), json.optLong("updatedAt"), json.optInt("width"), json.optInt("height"), readThumb(dir))
    }

    private fun readThumb(dir: File): Bitmap? = runCatching { BitmapFactory.decodeFile(File(dir, "thumb.jpg").absolutePath) }.getOrNull()

    private fun makeThumbnail(preview: Bitmap): Bitmap {
        val maxSide = maxOf(preview.width, preview.height)
        if (maxSide <= 360) return preview
        val k = 360f / maxSide
        return Bitmap.createScaledBitmap(preview, maxOf(1, (preview.width * k).toInt()), maxOf(1, (preview.height * k).toInt()), true)
    }

    private fun snapshotToJson(s: EditorSnapshot): JSONObject {
        val json = JSONObject()
        json.put("preset", s.preset.name)
        json.put("adjustments", JSONObject().apply {
            val a = s.adjustments
            put("exposure", a.exposure); put("contrast", a.contrast); put("saturation", a.saturation); put("warmth", a.warmth)
            put("fade", a.fade); put("vignette", a.vignette); put("grain", a.grain); put("sharpness", a.sharpness); put("denoise", a.denoise)
        })
        json.put("retouch", JSONObject().apply {
            val r = s.retouch
            put("smooth", r.smooth); put("blemish", r.blemish); put("wrinkles", r.wrinkles); put("matte", r.matte)
            put("tan", r.tan); put("tanTone", r.tanTone); put("blush", r.blush); put("blushTone", r.blushTone)
            put("faceSlim", r.faceSlim); put("eyeEnlarge", r.eyeEnlarge); put("noseSlim", r.noseSlim); put("smile", r.smile); put("browLift", r.browLift)
            put("eyeBrighten", r.eyeBrighten); put("redEye", r.redEye); put("eyeColor", r.eyeColor); put("eyeColorTone", r.eyeColorTone)
            put("lipAmount", r.lipAmount); put("lipTone", r.lipTone); put("teeth", r.teeth)
            put("eyeshadow", r.eyeshadow); put("eyeshadowTone", r.eyeshadowTone); put("eyeliner", r.eyeliner); put("mascara", r.mascara)
            put("browPencil", r.browPencil); put("browPencilTone", r.browPencilTone); put("hairColor", r.hairColor); put("hairTone", r.hairTone)
            put("strokes", JSONArray().apply { r.strokes.forEach { st -> put(JSONArray().put(st.x0.toDouble()).put(st.y0.toDouble()).put(st.x1.toDouble()).put(st.y1.toDouble()).put(st.radius.toDouble()).put(st.strength.toDouble())) } })
        })
        json.put("effects", JSONObject().apply {
            put("glow", s.effects.glow); put("bokeh", s.effects.bokeh); put("leak", s.effects.leak); put("leakTone", s.effects.leakTone); put("prism", s.effects.prism)
        })
        json.put("crop", JSONObject().apply {
            val c = s.crop; put("left", c.left.toDouble()); put("top", c.top.toDouble()); put("right", c.right.toDouble()); put("bottom", c.bottom.toDouble()); put("angle", c.angle.toDouble())
        })
        json.put("layers", JSONArray().apply {
            s.layers.forEach { l ->
                put(JSONObject().apply {
                    put("id", l.id); put("kind", l.kind.name); put("name", l.name); put("text", l.text)
                    put("x", l.x.toDouble()); put("y", l.y.toDouble()); put("rotation", l.rotation.toDouble()); put("opacity", l.opacity.toDouble())
                    put("visible", l.visible); put("locked", l.locked); put("fontSize", l.fontSize.toDouble()); put("font", l.font.name)
                    put("color", l.color); put("bold", l.bold); put("badge", l.badge); put("bgColor", l.bgColor)
                    put("sticker", l.sticker.name); put("shadow", l.shadow)
                })
            }
        })
        return json
    }

    private fun readSnapshot(json: JSONObject): EditorSnapshot {
        val a = json.optJSONObject("adjustments") ?: JSONObject()
        val r = json.optJSONObject("retouch") ?: JSONObject()
        val e = json.optJSONObject("effects") ?: JSONObject()
        val c = json.optJSONObject("crop") ?: JSONObject()
        val strokes = mutableListOf<LiquifyStroke>()
        r.optJSONArray("strokes")?.let { arr ->
            for (i in 0 until arr.length()) {
                val row = arr.optJSONArray(i) ?: continue
                if (row.length() >= 6) strokes += LiquifyStroke(row.getDouble(0).toFloat(), row.getDouble(1).toFloat(), row.getDouble(2).toFloat(), row.getDouble(3).toFloat(), row.getDouble(4).toFloat(), row.getDouble(5).toFloat())
            }
        }
        val retouch = RetouchSettings(
            smooth = r.optInt("smooth"), blemish = r.optInt("blemish"), wrinkles = r.optInt("wrinkles"), matte = r.optInt("matte"),
            tan = r.optInt("tan"), tanTone = r.optInt("tanTone", 1), blush = r.optInt("blush"), blushTone = r.optInt("blushTone"),
            faceSlim = r.optInt("faceSlim"), eyeEnlarge = r.optInt("eyeEnlarge"), noseSlim = r.optInt("noseSlim"), smile = r.optInt("smile"), browLift = r.optInt("browLift"),
            eyeBrighten = r.optInt("eyeBrighten"), redEye = r.optInt("redEye"), eyeColor = r.optInt("eyeColor"), eyeColorTone = r.optInt("eyeColorTone", 1),
            lipAmount = r.optInt("lipAmount"), lipTone = r.optInt("lipTone", 1), teeth = r.optInt("teeth"),
            eyeshadow = r.optInt("eyeshadow"), eyeshadowTone = r.optInt("eyeshadowTone", 2), eyeliner = r.optInt("eyeliner"), mascara = r.optInt("mascara"),
            browPencil = r.optInt("browPencil"), browPencilTone = r.optInt("browPencilTone", 2), hairColor = r.optInt("hairColor"), hairTone = r.optInt("hairTone", 1), strokes = strokes
        )
        val layers = mutableListOf<OverlayLayer>()
        json.optJSONArray("layers")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                layers += OverlayLayer(
                    id = o.optLong("id", i + 1L),
                    kind = runCatching { LayerKind.valueOf(o.optString("kind", "TEXT")) }.getOrDefault(LayerKind.TEXT),
                    name = o.optString("name"), text = o.optString("text", "Твой текст"), x = o.optDouble("x", 0.5).toFloat(), y = o.optDouble("y", 0.5).toFloat(),
                    rotation = o.optDouble("rotation", 0.0).toFloat(), opacity = o.optDouble("opacity", 1.0).toFloat(), visible = o.optBoolean("visible", true), locked = o.optBoolean("locked", false),
                    fontSize = o.optDouble("fontSize", 0.09).toFloat(), font = runCatching { LayerFont.valueOf(o.optString("font", "SANS")) }.getOrDefault(LayerFont.SANS),
                    color = o.optInt("color", 0xFFFFFFFF.toInt()), bold = o.optBoolean("bold", true), badge = o.optBoolean("badge", false), bgColor = o.optInt("bgColor", 0xFFF7E77A.toInt()),
                    sticker = runCatching { StickerKind.valueOf(o.optString("sticker", "SPARK")) }.getOrDefault(StickerKind.SPARK), shadow = o.optBoolean("shadow", true)
                )
            }
        }
        return EditorSnapshot(
            preset = runCatching { EditorPreset.valueOf(json.optString("preset", "ORIGINAL")) }.getOrDefault(EditorPreset.ORIGINAL),
            adjustments = Adjustments(a.optInt("exposure"), a.optInt("contrast"), a.optInt("saturation"), a.optInt("warmth"), a.optInt("fade"), a.optInt("vignette"), a.optInt("grain"), a.optInt("sharpness"), a.optInt("denoise")),
            retouch = retouch,
            effects = EffectSettings(e.optInt("glow"), e.optInt("bokeh"), e.optInt("leak"), e.optInt("leakTone"), e.optInt("prism")),
            layers = layers,
            crop = CropTransform(c.optDouble("left", 0.0).toFloat(), c.optDouble("top", 0.0).toFloat(), c.optDouble("right", 1.0).toFloat(), c.optDouble("bottom", 1.0).toFloat(), c.optDouble("angle", 0.0).toFloat()),
            title = json.optString("title", "Мой кадр")
        )
    }
}

data class LoadedProject(val summary: ProjectSummary, val original: Bitmap, val snapshot: EditorSnapshot, val createdAt: Long)
