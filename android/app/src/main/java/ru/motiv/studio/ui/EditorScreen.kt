package ru.motiv.studio.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.motiv.studio.R
import ru.motiv.studio.domain.FaceAnalyzer
import ru.motiv.studio.editor.EditorViewModel
import ru.motiv.studio.model.Adjustments
import ru.motiv.studio.model.BasicsTool
import ru.motiv.studio.model.EditorMode
import ru.motiv.studio.model.EditorPreset
import ru.motiv.studio.model.EditorUiState
import ru.motiv.studio.model.EffectSettings
import ru.motiv.studio.model.EffectTool
import ru.motiv.studio.model.FaceStatus
import ru.motiv.studio.model.RetouchGroup
import ru.motiv.studio.model.RetouchTool
import ru.motiv.studio.model.StickerKind
import ru.motiv.studio.model.amount
import ru.motiv.studio.model.aspectOptions
import ru.motiv.studio.model.description
import ru.motiv.studio.model.effectRecipes
import ru.motiv.studio.model.sliderLabel
import ru.motiv.studio.model.toneIndex
import ru.motiv.studio.model.tonesFor
import ru.motiv.studio.model.toolsFor
import ru.motiv.studio.ui.theme.BlueDark
import ru.motiv.studio.ui.theme.BlueWash
import ru.motiv.studio.ui.theme.Butter
import ru.motiv.studio.ui.theme.Ink
import ru.motiv.studio.ui.theme.InkSoft
import ru.motiv.studio.ui.theme.MotivBlue
import ru.motiv.studio.ui.theme.MotivMotion
import ru.motiv.studio.ui.theme.Muted
import ru.motiv.studio.ui.theme.Paper
import ru.motiv.studio.ui.theme.PaperDeep
import ru.motiv.studio.ui.theme.Success
import ru.motiv.studio.ui.theme.Surface
import ru.motiv.studio.ui.theme.TangerineSoft
import kotlin.math.hypot
import kotlin.math.roundToInt

private val WarnWash = Color(0xFFFFF2D0)
private val WarnInk = Color(0xFF73560A)

@Composable
fun EditorScreen(state: EditorUiState, viewModel: EditorViewModel, snackbar: SnackbarHostState) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val preview = state.preview

    // On-device face mesh: recomputed for a new photo or when the user asks to retry.
    LaunchedEffect(state.original, state.faceRetry) {
        val bitmap = state.original ?: return@LaunchedEffect
        val result = withContext(Dispatchers.Default) { FaceAnalyzer.detect(bitmap) }
        viewModel.setFaceGeometry(result)
    }

    fun exportNow() {
        if (state.exporting) return
        scope.launch {
            viewModel.setExporting(true)
            val exported = runCatching { viewModel.renderExport() }.getOrNull()
            val saved = if (exported != null) {
                withContext(Dispatchers.IO) {
                    val ok = runCatching { saveBitmapToGallery(context, exported) }.getOrDefault(false)
                    exported.recycle()
                    ok
                }
            } else false
            if (saved) {
                val thumbnail = runCatching { preview?.let { it.copy(Bitmap.Config.RGB_565, false) } }.getOrNull()
                if (thumbnail != null) viewModel.addWork(thumbnail)
            }
            viewModel.setExporting(false)
            viewModel.postMessage(if (saved) "Готово: PNG сохранён в галерею, без водяного знака" else "Не удалось сохранить кадр. Попробуйте ещё раз.")
        }
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) exportNow() else viewModel.postMessage("Без разрешения на файлы нельзя сохранить кадр на этом Android.")
    }
    fun requestExport() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q && ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            permissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else exportNow()
    }

    Scaffold(
        containerColor = Paper,
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbar, modifier = Modifier.navigationBarsPadding().padding(bottom = 270.dp, start = 12.dp, end = 12.dp)) }
    ) { inner ->
        Column(Modifier.fillMaxSize().padding(inner).statusBarsPadding()) {
            // Top bar: back, title, export.
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().height(58.dp).padding(horizontal = 8.dp)) {
                IconButton(onClick = { viewModel.closeEditor() }) { MotivGlyph(Glyph.BACK, color = Ink, size = 24.dp) }
                Column(Modifier.weight(1f).padding(start = 2.dp)) {
                    Text(stringResourceBrand(), style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Black, letterSpacing = (-1).sp), color = Ink, maxLines = 1)
                    Text("Фоторедактор · 1.0", style = MaterialTheme.typography.labelSmall, color = Muted, maxLines = 1)
                }
                Button(
                    onClick = { requestExport() }, enabled = preview != null && !state.exporting && !state.rendering,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = MotivBlue, contentColor = Color.White, disabledContainerColor = MotivBlue.copy(alpha = 0.36f), disabledContentColor = Color.White.copy(alpha = 0.85f)),
                    elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                    modifier = Modifier.height(42.dp)
                ) {
                    if (state.exporting) CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                    else MotivGlyph(Glyph.EXPORT, color = Color.White, size = 19.dp)
                    Spacer(Modifier.width(7.dp))
                    Text(if (state.exporting) "Сохраняем…" else "Экспорт", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                }
            }

            // Preview stage.
            Box(
                modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp).clip(RoundedCornerShape(28.dp)).background(PaperDeep),
                contentAlignment = Alignment.Center
            ) {
                val manLiquify = state.mode == EditorMode.RETOUCH && state.retouchTool == RetouchTool.LIQUIFY &&
                    (state.faceStatus == FaceStatus.READY || state.faceStatus == FaceStatus.NONE || state.faceStatus == FaceStatus.ERROR)
                if (preview != null) {
                    val ratio = preview.width.toFloat() / preview.height.toFloat()
                    val frameModifier = if (ratio >= 1f) Modifier.fillMaxWidth(0.94f).aspectRatio(ratio) else Modifier.fillMaxHeight(0.94f).aspectRatio(ratio)
                    Box(
                        modifier = frameModifier.shadow(20.dp, RoundedCornerShape(16.dp), clip = false).clip(RoundedCornerShape(16.dp))
                            .then(
                                if (manLiquify) Modifier.pointerInput(state.original, state.faceRetry, state.brushSize, state.brushStrength, state.aspect) {
                                    var last: Offset? = null
                                    detectDragGestures(
                                        onDragStart = { pos -> last = mapPreviewToSource(pos, size.width.toFloat(), size.height.toFloat(), state.original, state.aspect) },
                                        onDragEnd = { last = null },
                                        onDragCancel = { last = null },
                                        onDrag = { change, _ ->
                                            change.consume()
                                            val from = last
                                            val to = mapPreviewToSource(change.position, size.width.toFloat(), size.height.toFloat(), state.original, state.aspect)
                                            if (from != null && to != null && to != from) {
                                                if (hypot(to.x - from.x, to.y - from.y) > 0.0008f) {
                                                    viewModel.addStroke(ru.motiv.studio.model.LiquifyStroke(from.x, from.y, to.x, to.y, state.brushSize / 100f, state.brushStrength / 100f * 0.85f))
                                                    last = to
                                                }
                                            } else last = to
                                        }
                                    )
                                } else Modifier
                            )
                    ) {
                        Image(bitmap = preview.asImageBitmap(), contentDescription = "Предпросмотр обработанного кадра", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    }
                } else CircularProgressIndicator(color = MotivBlue, strokeWidth = 3.dp)
                // Status pill: face mesh while in retouch / effects.
                if (state.mode == EditorMode.RETOUCH || state.mode == EditorMode.EFFECTS) {
                    when (state.faceStatus) {
                        FaceStatus.LOADING, FaceStatus.IDLE -> StatusPill("Ищем лицо…", BlueWash, BlueDark, true)
                        FaceStatus.READY -> if (state.mode == EditorMode.RETOUCH) StatusPill("Лицо найдено", Color(0xFFE3F4E9), Success, false, Glyph.CHECK)
                        FaceStatus.NONE -> if (state.mode == EditorMode.RETOUCH) StatusPill("Лицо не найдено", WarnWash, WarnInk, false)
                        FaceStatus.ERROR -> StatusPill("Модель недоступна", WarnWash, WarnInk, false)
                    }
                }
                if (state.rendering && preview != null) {
                    Surface(shape = CircleShape, color = Surface.copy(alpha = 0.92f), modifier = Modifier.align(Alignment.TopEnd).padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                            CircularProgressIndicator(color = MotivBlue, strokeWidth = 2.dp, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Обрабатываем", color = InkSoft, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                if (manLiquify && preview != null) {
                    Surface(shape = CircleShape, color = Ink.copy(alpha = 0.84f), modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp)) {
                        Text("Проведите пальцем по кадру · ${state.retouch.strokes.size} штрихов", color = Paper, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp))
                    }
                }
            }

            // Bottom sheet: mode-dependent controls + sub-tools + five-mode bottom bar.
            Surface(
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp), color = Surface,
                shadowElevation = 16.dp, tonalElevation = 0.dp, modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.navigationBarsPadding().padding(horizontal = 14.dp).padding(top = 10.dp, bottom = 8.dp)) {
                    AnimatedContent(
                        targetState = state.mode,
                        transitionSpec = { fadeIn(spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioNoBouncy)) togetherWith fadeOut(spring(dampingRatio = Spring.DampingRatioNoBouncy)) },
                        label = "modeControls"
                    ) { mode ->
                        ModeControls(mode, state, viewModel)
                    }
                    Spacer(Modifier.height(6.dp))
                    SubToolRow(state, viewModel)
                    Spacer(Modifier.height(6.dp))
                    EditorModeBar(state.mode, viewModel::selectMode)
                }
            }
        }
    }
}

@Composable
private fun stringResourceBrand(): String = "мотив."

private fun mapPreviewToSource(pos: Offset, width: Float, height: Float, original: Bitmap?, aspect: Float?): Offset? {
    if (original == null || width <= 0f || height <= 0f) return null
    val u = (pos.x / width).coerceIn(0f, 1f)
    val v = (pos.y / height).coerceIn(0f, 1f)
    var cropX = 0f; var cropY = 0f; var cropW = 1f; var cropH = 1f
    if (aspect != null && aspect > 0f) {
        if (original.width.toFloat() / original.height > aspect) { cropW = aspect * original.height / original.width; cropX = (1 - cropW) / 2f }
        else { cropH = original.width / aspect / original.height; cropY = (1 - cropH) / 2f }
    }
    return Offset(cropX + u * cropW, cropY + v * cropH)
}

@Composable
private fun androidx.compose.foundation.layout.BoxScope.StatusPill(text: String, background: Color, foreground: Color, loading: Boolean, glyph: Glyph? = null) {
    Surface(shape = CircleShape, color = background.copy(alpha = 0.94f), modifier = Modifier.align(Alignment.TopStart).padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
            if (loading) CircularProgressIndicator(color = foreground, strokeWidth = 1.8.dp, modifier = Modifier.size(13.dp))
            else if (glyph != null) MotivGlyph(glyph, color = foreground, size = 14.dp)
            Text(text, color = foreground, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun MiniChip(label: String, selected: Boolean, modifier: Modifier = Modifier, glyph: Glyph? = null, onClick: () -> Unit) {
    val bg by animateColorAsState(if (selected) Ink else PaperDeep, spring(dampingRatio = 1f, stiffness = Spring.StiffnessMedium), label = "chipBg")
    val fg by animateColorAsState(if (selected) Paper else InkSoft, spring(dampingRatio = 1f, stiffness = Spring.StiffnessMedium), label = "chipFg")
    Surface(onClick = onClick, shape = CircleShape, color = bg, contentColor = fg, modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            if (glyph != null) MotivGlyph(glyph, color = if (selected) Butter else fg, size = 16.dp)
            Text(label, style = MaterialTheme.typography.labelMedium, color = fg, maxLines = 1, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
        }
    }
}

@Composable
private fun SubToolRow(state: EditorUiState, viewModel: EditorViewModel) {
    when (state.mode) {
        EditorMode.BASICS -> LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(BasicsTool.entries) { tool -> MiniChip(tool.label, state.basicsTool == tool) { viewModel.selectBasicsTool(tool) } }
        }
        EditorMode.FILTERS -> Unit
        EditorMode.RETOUCH -> LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(RetouchGroup.entries) { group -> MiniChip(group.label, state.retouchGroup == group) { viewModel.selectRetouchGroup(group) } }
        }
        EditorMode.EFFECTS -> LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(EffectTool.entries) { tool -> MiniChip(tool.label, state.effectTool == tool) { viewModel.selectEffectTool(tool) } }
        }
        EditorMode.STICKERS -> LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            item { MiniChip("Без стикера", state.sticker == null) { viewModel.toggleSticker(null) } }
            items(StickerKind.entries) { kind -> MiniChip(kind.label, state.sticker == kind) { viewModel.toggleSticker(kind) } }
        }
    }
}

@Composable
private fun ModeControls(mode: EditorMode, state: EditorUiState, viewModel: EditorViewModel) {
    when (mode) {
        EditorMode.BASICS -> BasicsControls(state, viewModel)
        EditorMode.FILTERS -> FiltersControls(state, viewModel)
        EditorMode.RETOUCH -> RetouchControls(state, viewModel)
        EditorMode.EFFECTS -> EffectsControls(state, viewModel)
        EditorMode.STICKERS -> StickersControls(state, viewModel)
    }
}

@Composable
private fun PanelHint(text: String) {
    Text(text, color = Muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp))
}

@Composable
private fun BasicsControls(state: EditorUiState, viewModel: EditorViewModel) {
    when (state.basicsTool) {
        BasicsTool.LIGHT -> Column(Modifier.fillMaxWidth().heightIn(max = 188.dp).verticalScroll(rememberScrollState())) {
            AdjustmentSlider("Экспозиция", state.adjustments.exposure, -50..50, viewModel::setExposure)
            AdjustmentSlider("Контраст", state.adjustments.contrast, -100..100, viewModel::setContrast)
            AdjustmentSlider("Насыщенность", state.adjustments.saturation, -100..100, viewModel::setSaturation)
            AdjustmentSlider("Теплота", state.adjustments.warmth, -100..100, viewModel::setWarmth)
        }
        BasicsTool.FRAME -> Column(Modifier.fillMaxWidth()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                items(aspectOptions) { option -> MiniChip(option.label, state.aspect == option.ratio) { viewModel.setAspect(option.ratio) } }
            }
            PanelHint("Кадрирование центрируется автоматически. Исходник не меняется.")
        }
        BasicsTool.TEXT -> Column(Modifier.fillMaxWidth()) {
            Surface(shape = RoundedCornerShape(18.dp), color = Paper, modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 14.dp, end = 8.dp, top = 7.dp, bottom = 7.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text("Плашка «твой момент»", style = MaterialTheme.typography.labelLarge, color = Ink)
                        Text("Появится внизу кадра и сохранится с фото", style = MaterialTheme.typography.bodySmall, color = Muted)
                    }
                    Switch(
                        checked = state.captionEnabled, onCheckedChange = viewModel::setCaptionEnabled,
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = MotivBlue, uncheckedThumbColor = Color.White, uncheckedTrackColor = Color(0xFFB8C2BC), uncheckedBorderColor = Color.Transparent)
                    )
                }
            }
        }
    }
}

@Composable
private fun FiltersControls(state: EditorUiState, viewModel: EditorViewModel) {
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text("Настроение кадра", style = MaterialTheme.typography.titleMedium, color = Ink, modifier = Modifier.weight(1f))
            if (state.preset != EditorPreset.ORIGINAL || state.adjustments != Adjustments()) {
                Text("Сбросить", style = MaterialTheme.typography.labelMedium, color = MotivBlue, modifier = Modifier.clip(CircleShape).clickable { viewModel.resetLook() }.padding(horizontal = 10.dp, vertical = 6.dp))
            }
        }
        Spacer(Modifier.height(8.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            items(EditorPreset.entries) { preset -> MiniChip(preset.label, preset == state.preset) { viewModel.selectPreset(preset) } }
        }
        PanelHint("9 авторских настроений цвета. Ручные ползунки — в «Основах → Свет».")
    }
}

@Composable
private fun RetouchControls(state: EditorUiState, viewModel: EditorViewModel) {
    val group = state.retouchGroup
    val tool = state.retouchTool
    Column(Modifier.fillMaxWidth()) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(toolsFor(group)) { item -> MiniChip(item.label, item == tool) { viewModel.selectRetouchTool(item) } }
        }
        Spacer(Modifier.height(7.dp))
        Column(Modifier.fillMaxWidth().heightIn(min = 70.dp, max = 196.dp).verticalScroll(rememberScrollState())) {
            if (tool == RetouchTool.AUTO) {
                Text("Автопортрет: мягкая кожа, свежий взгляд, естественные акценты. Каждый параметр потом можно подстроить.", color = InkSoft, style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = { viewModel.applyAutoPortrait() }, enabled = state.faceStatus == FaceStatus.READY && !state.rendering,
                    shape = CircleShape, colors = ButtonDefaults.buttonColors(containerColor = MotivBlue, contentColor = Color.White, disabledContainerColor = MotivBlue.copy(alpha = 0.36f), disabledContentColor = Color.White),
                    elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp), modifier = Modifier.fillMaxWidth().height(44.dp)
                ) {
                    MotivGlyph(Glyph.MAGIC, color = Color.White, size = 19.dp); Spacer(Modifier.width(7.dp))
                    Text("Применить автопортрет", style = MaterialTheme.typography.labelLarge)
                }
            } else if (tool == RetouchTool.LIQUIFY) {
                Text("Ручная пластика. Проведите пальцем по кадру в любом направлении: небольшие движения дают самый естественный результат. Работает и на фото без лица.", color = InkSoft, style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(4.dp))
                AdjustmentSlider("Кисть", state.brushSize, 3..22, viewModel::setBrushSize, "${state.brushSize}%")
                AdjustmentSlider("Сила", state.brushStrength, 10..100, viewModel::setBrushStrength, "${state.brushStrength}%")
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    OutlinedMiniButton("Отменить штрих", enabled = state.retouch.strokes.isNotEmpty()) { viewModel.undoStroke() }
                    OutlinedMiniButton("Очистить", enabled = state.retouch.strokes.isNotEmpty()) { viewModel.clearStrokes() }
                    Text("${state.retouch.strokes.size}", color = Muted, style = MaterialTheme.typography.labelSmall, modifier = Modifier.align(Alignment.CenterVertically))
                }
            } else if (state.faceStatus != FaceStatus.READY) {
                Surface(shape = RoundedCornerShape(16.dp), color = if (state.faceStatus == FaceStatus.LOADING || state.faceStatus == FaceStatus.IDLE) BlueWash else WarnWash, modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(11.dp), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        if (state.faceStatus == FaceStatus.LOADING || state.faceStatus == FaceStatus.IDLE) CircularProgressIndicator(color = MotivBlue, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                if (state.faceStatus == FaceStatus.LOADING || state.faceStatus == FaceStatus.IDLE) "Ищем лицо на кадре…" else "Здесь не видно лица",
                                color = Ink, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold
                            )
                            Text(
                                if (state.faceStatus == FaceStatus.LOADING || state.faceStatus == FaceStatus.IDLE) "Первый запуск модели занимает пару секунд, дальше — быстрее." else "Ретушь работает с портретами. Для любого фото попробуйте «Эффекты» или ручную пластику.",
                                color = InkSoft, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 2.dp)
                            )
                        }
                        if (state.faceStatus == FaceStatus.NONE || state.faceStatus == FaceStatus.ERROR) {
                            OutlinedMiniButton("Ещё раз") { viewModel.retryFace() }
                        }
                    }
                }
            } else {
                Text(tool.description(), color = InkSoft, style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(3.dp))
                AdjustmentSlider(tool.sliderLabel(), state.retouch.amount(tool), if (tool == RetouchTool.FACE_SLIM) -50..50 else 0..100, viewModel::setRetouchValue, if (tool == RetouchTool.FACE_SLIM) "${if (state.retouch.faceSlim > 0) "+" else ""}${state.retouch.faceSlim}" else "${state.retouch.amount(tool)}%")
                val tones = tonesFor(tool)
                if (tones.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(tones) { tone ->
                            val selected = state.retouch.toneIndex(tool) == tones.indexOf(tone)
                            Surface(onClick = { viewModel.selectTone(tones.indexOf(tone)) }, shape = CircleShape, color = if (selected) BlueWash else Paper, border = if (selected) BorderStroke(1.4.dp, MotivBlue) else null) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.padding(start = 4.dp, end = 9.dp, top = 4.dp, bottom = 4.dp)) {
                                    Box(Modifier.size(21.dp).clip(CircleShape).background(Color(tone.color)).border(1.dp, Color.White.copy(alpha = 0.5f), CircleShape))
                                    Text(tone.name, color = if (selected) BlueDark else InkSoft, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        }
        if (state.retouch.isActive) {
            Text("Сбросить ретушь", color = Muted, style = MaterialTheme.typography.labelSmall, modifier = Modifier.align(Alignment.End).clip(CircleShape).clickable { viewModel.resetRetouch() }.padding(horizontal = 8.dp, vertical = 4.dp))
        }
    }
}

@Composable
private fun OutlinedMiniButton(label: String, enabled: Boolean = true, onClick: () -> Unit) {
    Surface(onClick = onClick, enabled = enabled, shape = CircleShape, color = Color.Transparent, border = BorderStroke(1.dp, if (enabled) Color(0xFFC9D0C8) else Color(0xFFE5E7DF)), contentColor = if (enabled) Ink else Muted) {
        Text(label, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp))
    }
}

@Composable
private fun EffectsControls(state: EditorUiState, viewModel: EditorViewModel) {
    Column(Modifier.fillMaxWidth()) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(effectRecipes.size) { index -> MiniChip(effectRecipes[index].first, false) { viewModel.applyEffectRecipe(index) } }
        }
        Spacer(Modifier.height(3.dp))
        AdjustmentSlider(state.effectTool.label, state.effects.amount(state.effectTool), 0..100, viewModel::setEffectAmount, "${state.effects.amount(state.effectTool)}%")
        if (state.effectTool == EffectTool.LEAK) {
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                listOf("Тёплый" to 0xFFFF8B4A.toInt(), "Розовый" to 0xFFFF6F95.toInt(), "Ледяной" to 0xFF4EA1FF.toInt()).forEach { (name, color) ->
                    val selected = state.effects.leakTone == when (name) { "Тёплый" -> 0; "Розовый" -> 1; else -> 2 }
                    Surface(onClick = { viewModel.setLeakTone(if (name == "Тёплый") 0 else if (name == "Розовый") 1 else 2) }, shape = CircleShape, color = if (selected) BlueWash else Paper) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)) {
                            Box(Modifier.size(16.dp).clip(CircleShape).background(Color(color)))
                            Text(name, color = InkSoft, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        } else if (state.effects.isActive) {
            Text("Сбросить эффекты", color = Muted, style = MaterialTheme.typography.labelSmall, modifier = Modifier.align(Alignment.End).clip(CircleShape).clickable { viewModel.resetEffects() }.padding(horizontal = 8.dp, vertical = 4.dp))
        } else PanelHint("4 оптических приёма и быстрые рецепты света. Работают на любом фото; «Боке» особенно хорош на портретах.")
    }
}

@Composable
private fun StickersControls(state: EditorUiState, viewModel: EditorViewModel) {
    Column(Modifier.fillMaxWidth()) {
        Text(if (state.sticker == null) "Выберите стикер в строке ниже." else "Стикер «${state.sticker?.label}» появится в правом верхнем углу кадра.", color = Ink, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        PanelHint("Стикер входит в экспорт и сохраняется вместе с кадром. Перетаскивание и смена цвета — в следующем обновлении.")
    }
}

@Composable
private fun EditorModeBar(selected: EditorMode, onSelect: (EditorMode) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        EditorMode.entries.forEach { mode ->
            val active = mode == selected
            val bg by animateColorAsState(if (active) BlueWash else Color.Transparent, spring(dampingRatio = 1f, stiffness = Spring.StiffnessMedium), label = "modeBarBg")
            val tint by animateColorAsState(if (active) MotivBlue else Muted, spring(dampingRatio = 1f, stiffness = Spring.StiffnessMedium), label = "modeBarTint")
            val lift by animateFloatAsState(if (active) 1f else 0f, MotivMotion.spatialFast, label = "modeBarLift")
            Box(modifier = Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(bg).clickable { onSelect(mode) }.padding(vertical = 7.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    MotivGlyph(
                        when (mode) {
                            EditorMode.BASICS -> Glyph.LIGHT
                            EditorMode.FILTERS -> Glyph.SPARK
                            EditorMode.RETOUCH -> Glyph.FACE
                            EditorMode.EFFECTS -> Glyph.MAGIC
                            EditorMode.STICKERS -> Glyph.STICKER
                        },
                        color = tint, size = (21 + lift * 2).dp
                    )
                    Text(mode.label, color = tint, style = MaterialTheme.typography.labelSmall, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun AdjustmentSlider(label: String, value: Int, range: IntRange, onChange: (Int) -> Unit, display: String = if (value > 0) "+$value" else "$value") {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth().height(34.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = InkSoft, modifier = Modifier.width(88.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Slider(
            value = value.toFloat(), onValueChange = { onChange(it.roundToInt()) }, valueRange = range.first.toFloat()..range.last.toFloat(),
            colors = SliderDefaults.colors(thumbColor = MotivBlue, activeTrackColor = MotivBlue, inactiveTrackColor = PaperDeep, activeTickColor = Color.Transparent, inactiveTickColor = Color.Transparent),
            modifier = Modifier.weight(1f).height(30.dp)
        )
        Text(display, style = MaterialTheme.typography.labelSmall, color = Ink, textAlign = TextAlign.End, modifier = Modifier.width(44.dp))
    }
}
