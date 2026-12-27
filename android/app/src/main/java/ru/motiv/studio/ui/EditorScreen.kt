package ru.motiv.studio.ui

import android.graphics.Bitmap
import android.os.Build
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.motiv.studio.domain.FaceAnalyzer
import ru.motiv.studio.domain.PhotoRenderer
import ru.motiv.studio.editor.EditorViewModel
import ru.motiv.studio.model.*
import ru.motiv.studio.ui.theme.Butter
import ru.motiv.studio.ui.theme.GraphiteButter
import ru.motiv.studio.ui.theme.GraphitePalette
import ru.motiv.studio.ui.theme.MotivPalette
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

private enum class CropHandle { TL, TR, BL, BR, LEFT, RIGHT, TOP, BOTTOM, MOVE, NONE }

/**
 * Root photo editor 2.0: graphite canvas, pinch/double-tap zoom, free crop, layers, live previews,
 * AI sheets and export. One screen, state from EditorViewModel only.
 */
@Composable
fun EditorScreen(state: EditorUiState, vm: EditorViewModel, pal: MotivPalette) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var zoom by remember { mutableFloatStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    var cropEditing by remember { mutableStateOf(false) }
    var showExport by remember { mutableStateOf(false) }
    var showAiChooser by remember { mutableStateOf(false) }
    var compare by remember { mutableStateOf(false) }
    var showRename by remember { mutableStateOf(false) }
    var hintConsumed by remember { mutableStateOf(false) }
    var exportFormat by remember { mutableStateOf(state.settings.defaultExportFormat) }
    var exportQuality by remember { mutableFloatStateOf(94f) }
    var exportScale by remember { mutableIntStateOf(100) }
    var exportError by remember { mutableStateOf<String?>(null) }
    val pickNewPhoto = rememberPhotoPicker { bmp -> cropEditing = false; vm.replacePhoto(bmp) }
    val originalRef = state.original

    BackHandler(enabled = state.aiTool == null) {
        if (cropEditing) cropEditing = false else vm.closeEditor()
    }

    LaunchedEffect(originalRef, state.crop) { zoom = 1f; pan = Offset.Zero }
    LaunchedEffect(originalRef, state.faceRetry) {
        val bmp = originalRef ?: return@LaunchedEffect
        val result = withContext(Dispatchers.Default) { runCatching { FaceAnalyzer.detect(bmp) } }
        if (state.original === bmp) {
            if (result.isSuccess) vm.setFaceGeometry(result.getOrNull()) else vm.faceDetectionFailed()
        }
    }

    Box(Modifier.fillMaxSize().background(pal.bg).statusBarsPadding().navigationBarsPadding()) {
        Column(Modifier.fillMaxSize()) {
            // Top bar
            Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 10.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                IconCircle(Icons.Rounded.ArrowBack, "Закрыть редактор", { if (cropEditing) cropEditing = false else vm.closeEditor() }, palette = pal, container = Color.Transparent, tint = pal.text, size = 38.dp)
                Column(Modifier.weight(1f).clickable(enabled = !cropEditing) { showRename = true }.padding(horizontal = 4.dp)) {
                    Text(if (cropEditing) "Обрезка" else state.title, color = pal.text, fontWeight = FontWeight.Bold, fontSize = 14.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(if (cropEditing) "Свободная рамка · сетка" else "МОТИВ 2.0 · ${if (state.rendering) "рендер…" else "на устройстве"}", color = pal.muted, fontSize = 10.sp, maxLines = 1)
                }
                if (!cropEditing) {
                    IconCircle(Icons.Rounded.AutoAwesome, "AI-инструменты", { showAiChooser = true }, palette = pal, container = pal.blueWash, tint = pal.butter, size = 36.dp)
                    Spacer(Modifier.width(2.dp))
                    IconCircle(Icons.Rounded.Compare, if (compare) "Показать результат" else "Сравнить с исходником", { compare = !compare }, palette = pal, container = if (compare) pal.butter else Color.Transparent, tint = if (compare) Color(0xFF111A16) else pal.text, size = 36.dp)
                    IconButton(onClick = vm::undo, enabled = state.canUndo && state.aiTool == null && !state.exporting, modifier = Modifier.size(36.dp)) { Icon(Icons.Rounded.Undo, "Отменить", tint = if (state.canUndo) pal.text else pal.muted.copy(alpha = 0.35f), modifier = Modifier.size(20.dp)) }
                    IconButton(onClick = vm::redo, enabled = state.canRedo && state.aiTool == null, modifier = Modifier.size(36.dp)) { Icon(Icons.Rounded.Redo, "Повторить", tint = if (state.canRedo) pal.text else pal.muted.copy(alpha = 0.35f), modifier = Modifier.size(20.dp)) }
                }
                Spacer(Modifier.width(3.dp))
                PrimaryButton(if (state.exporting) "…" else "Экспорт", { exportError = null; showExport = true }, small = true, palette = pal, enabled = !state.exporting && !cropEditing, icon = if (state.exporting) null else Icons.Rounded.IosShare)
            }

            if (cropEditing && originalRef != null) {
                CropEditor(state, originalRef, vm, pal, Modifier.weight(1f)) { cropEditing = false }
            } else {
                // ------------------------------ Canvas with gestures ------------------------------
                val stateRef = rememberUpdatedState(state)
                val gestureKey = Triple(state.original?.let { System.identityHashCode(it) }, state.mode to state.basicsTool, state.retouchTool) to (state.selectedLayerId to state.faceStatus)
                Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 8.dp).clip(RoundedCornerShape(26.dp)).background(pal.bgDeep)) {
                    // subtle dot grid behind the photo
                    Canvas(Modifier.fillMaxSize()) {
                        val step = 26.dp.toPx()
                        var yy = step / 2
                        while (yy < size.height) { var xx = step / 2; while (xx < size.width) { drawCircle(Color.White.copy(alpha = 0.045f), radius = 1.dp.toPx(), center = Offset(xx, yy)); xx += step }; yy += step }
                    }
                    val bitmap = if (compare) state.original else state.preview ?: state.original
                    if (bitmap != null) {
                        Box(
                            Modifier.fillMaxSize().pointerInput(gestureKey) {
                                val boxW = size.width.toFloat(); val boxH = size.height.toFloat()
                                val preview = stateRef.value.preview ?: stateRef.value.original ?: return@pointerInput
                                val aspect = preview.width.toFloat() / preview.height.coerceAtLeast(1)
                                val dw: Float; val dh: Float
                                if (boxW / boxH > aspect) { dh = boxH; dw = boxH * aspect } else { dw = boxW; dh = boxW / aspect }
                                val left0 = (boxW - dw) / 2f; val top0 = (boxH - dh) / 2f
                                fun clampPan(p: Offset, z: Float): Offset {
                                    if (z <= 1.001f) return Offset.Zero
                                    val limX = max(0f, (dw * z - boxW) / 2f) + boxW * 0.12f
                                    val limY = max(0f, (dh * z - boxH) / 2f) + boxH * 0.12f
                                    return Offset(p.x.coerceIn(-limX, limX), p.y.coerceIn(-limY, limY))
                                }
                                fun toPreview(pos: Offset): Offset? {
                                    val z = zoom
                                    val bx = (pos.x - boxW / 2f - pan.x) / z + boxW / 2f
                                    val by = (pos.y - boxH / 2f - pan.y) / z + boxH / 2f
                                    val u = (bx - left0) / dw; val v = (by - top0) / dh
                                    return if (u in -0.02f..1.02f && v in -0.02f..1.02f) Offset(u.coerceIn(0f, 1f), v.coerceIn(0f, 1f)) else null
                                }
                                fun toSource(pos: Offset): Offset? { val pv = toPreview(pos) ?: return null; return previewToSourceNormalized(pv.x, pv.y, stateRef.value.crop) }
                                fun layerHit(src: Offset): OverlayLayer? {
                                    val s = stateRef.value
                                    return s.layers.asReversed().firstOrNull { l ->
                                        if (!l.visible) return@firstOrNull false
                                        val rx = if (l.kind == LayerKind.TEXT) max(0.09f, l.text.take(14).length * l.fontSize * 0.26f) else l.fontSize * 0.55f
                                        val ry = if (l.kind == LayerKind.TEXT) max(0.035f, l.fontSize * 0.58f) else l.fontSize * 0.55f
                                        abs(src.x - l.x) < rx && abs(src.y - l.y) < ry
                                    }
                                }
                                var lastTapAt = 0L; var lastTapPos = Offset.Zero
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    val latest = stateRef.value
                                    if (latest.aiTool != null) return@awaitEachGesture
                                    val layerModes = latest.mode == EditorMode.STICKERS || (latest.mode == EditorMode.BASICS && (latest.basicsTool == BasicsTool.TEXT || latest.basicsTool == BasicsTool.LAYERS))
                                    val liquifyActive = latest.mode == EditorMode.RETOUCH && latest.retouchTool == RetouchTool.LIQUIFY && latest.faceStatus != FaceStatus.LOADING
                                    var liquify = liquifyActive
                                    var strokeLast = if (liquify) toSource(down.position) else null
                                    val selected = latest.layers.firstOrNull { it.id == latest.selectedLayerId }
                                    val downSrc = if (layerModes) toSource(down.position) else null
                                    val downHit = if (layerModes && downSrc != null) layerHit(downSrc) else null
                                    var dragging = layerModes && selected != null && !selected.locked && downHit?.id == selected.id
                                    val layerStartX = selected?.x ?: 0f; val layerStartY = selected?.y ?: 0f
                                    val dragStartSrc = downSrc
                                    var transformed = false
                                    var totalMove = 0f
                                    var lastPos = down.position
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val pressed = event.changes.filter { it.pressed }
                                        if (pressed.isEmpty()) break
                                        if (pressed.size >= 2) {
                                            transformed = true; dragging = false; liquify = false; strokeLast = null
                                            val zOld = zoom
                                            val zoomChange = event.calculateZoom()
                                            val prevC = event.calculateCentroid(useCurrent = false)
                                            val curC = event.calculateCentroid(useCurrent = true)
                                            if (prevC.isSpecified && curC.isSpecified && zoomChange > 0f) {
                                                val newZ = (zOld * zoomChange).coerceIn(1f, 8f)
                                                val base = Offset((prevC.x - boxW / 2f - pan.x) / zOld, (prevC.y - boxH / 2f - pan.y) / zOld)
                                                val rawPan = Offset(curC.x - boxW / 2f - base.x * newZ, curC.y - boxH / 2f - base.y * newZ)
                                                zoom = newZ; pan = clampPan(rawPan, newZ)
                                            }
                                            event.changes.forEach { it.consume() }
                                            continue
                                        }
                                        val ch = pressed.first()
                                        val pos = ch.position
                                        totalMove += (pos - lastPos).getDistance()
                                        if (!transformed) {
                                            if (liquify) {
                                                val cur = toSource(pos)
                                                val last = strokeLast
                                                if (cur != null && last != null && (cur - last).getDistance() > 0.0018f) {
                                                    val s = stateRef.value
                                                    vm.addStroke(LiquifyStroke(last.x, last.y, cur.x, cur.y, max(0.015f, s.brushSize / 100f), s.brushStrength / 100f * 0.85f))
                                                    strokeLast = cur
                                                }
                                                ch.consume()
                                            } else if (dragging) {
                                                val cur = toSource(pos)
                                                if (cur != null && dragStartSrc != null) {
                                                    vm.moveSelectedLayer((layerStartX + cur.x - dragStartSrc.x).coerceIn(0f, 1f), (layerStartY + cur.y - dragStartSrc.y).coerceIn(0f, 1f))
                                                }
                                                ch.consume()
                                            } else if (zoom > 1.001f) {
                                                pan = clampPan(pan + (pos - lastPos), zoom); ch.consume()
                                            }
                                        } else ch.consume()
                                        lastPos = pos
                                    }
                                    // Gesture ended. Tap/double-tap?
                                    if (!transformed && totalMove < 26f) {
                                        val now = SystemClock.uptimeMillis()
                                        if (now - lastTapAt in 20..320 && (down.position - lastTapPos).getDistance() < 48f) {
                                            // double tap: fit <-> 2x around the finger
                                            val zOld = zoom
                                            val target = if (zOld > 1.05f) 1f else 2f
                                            if (target == 1f) { zoom = 1f; pan = Offset.Zero } else {
                                                val base = Offset((down.position.x - boxW / 2f - pan.x) / zOld, (down.position.y - boxH / 2f - pan.y) / zOld)
                                                val raw = Offset(down.position.x - boxW / 2f - base.x * target, down.position.y - boxH / 2f - base.y * target)
                                                zoom = target; pan = clampPan(raw, target)
                                            }
                                            lastTapAt = 0L
                                        } else {
                                            lastTapAt = now; lastTapPos = down.position
                                            if (layerModes && downSrc != null) {
                                                val hit = layerHit(downSrc)
                                                vm.selectLayer(hit?.id)
                                            }
                                        }
                                    }
                                }
                            }.graphicsLayer { scaleX = zoom; scaleY = zoom; translationX = pan.x; translationY = pan.y; transformOrigin = androidx.compose.ui.graphics.TransformOrigin.Center }
                        ) {
                            Image(bitmap.asImageBitmap(), null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                        }
                        if (state.rendering) CircularProgressIndicator(Modifier.align(Alignment.Center).size(28.dp), color = pal.blue, strokeWidth = 2.5.dp)
                    }
                    // Floating indicators
                    Row(Modifier.align(Alignment.TopStart).padding(10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (!compare && (state.mode == EditorMode.RETOUCH || state.mode == EditorMode.EFFECTS)) {
                            val ready = state.faceStatus == FaceStatus.READY
                            val loading = state.faceStatus == FaceStatus.LOADING || state.faceStatus == FaceStatus.IDLE
                            Row(Modifier.clip(RoundedCornerShape(50)).background(if (loading) pal.blueWash else if (ready) pal.success.copy(alpha = 0.16f) else pal.warnBg).padding(horizontal = 9.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(when { loading -> Icons.Rounded.Face; ready -> Icons.Rounded.FaceRetouchingNatural; else -> Icons.Rounded.SearchOff }, null, tint = if (ready) pal.success else if (loading) pal.blue else pal.warnText, modifier = Modifier.size(13.dp))
                                Spacer(Modifier.width(4.dp)); Text(when { loading -> "Ищем лицо…"; ready -> "Лицо найдено"; state.faceStatus == FaceStatus.ERROR -> "Модель недоступна"; else -> "Лицо не найдено" }, color = if (ready) pal.success else if (loading) pal.blue else pal.warnText, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        if (compare) Row(Modifier.clip(RoundedCornerShape(50)).background(pal.butter).padding(horizontal = 9.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Rounded.Compare, null, tint = Color(0xFF111A16), modifier = Modifier.size(13.dp)); Spacer(Modifier.width(4.dp)); Text("Исходник", color = Color(0xFF111A16), fontSize = 10.5.sp, fontWeight = FontWeight.Bold) }
                    }
                    if (zoom > 1.01f) {
                        Row(Modifier.align(Alignment.TopEnd).padding(10.dp).clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.55f)).padding(horizontal = 10.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.ZoomIn, null, tint = Color.White, modifier = Modifier.size(13.dp)); Spacer(Modifier.width(4.dp)); Text("%.1f×".format(zoom), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    if (zoom > 1.01f || pan != Offset.Zero) {
                        Row(Modifier.align(Alignment.BottomEnd).padding(10.dp).clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.58f)).clickable { zoom = 1f; pan = Offset.Zero }.padding(horizontal = 11.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Rounded.FitScreen, null, tint = Color.White, modifier = Modifier.size(14.dp)); Spacer(Modifier.width(5.dp)); Text("Вписать", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                    }
                    val hint = when {
                        state.aiTool != null -> null
                        state.mode == EditorMode.RETOUCH && state.retouchTool == RetouchTool.LIQUIFY -> "Проведите пальцем по фото · штрихов: ${state.retouch.strokes.size} · два пальца — масштаб"
                        state.mode == EditorMode.BASICS && state.basicsTool == BasicsTool.TEXT && state.selectedLayerId != null -> "Тяните текст пальцем · два пальца — масштаб фото"
                        state.mode == EditorMode.STICKERS && state.selectedLayerId != null -> "Тяните стикер пальцем · два пальца — масштаб фото"
                        state.selectedHomeMode == EditorMode.RETOUCH && zoom <= 1.01f && state.mode == EditorMode.RETOUCH -> "Разведите два пальца, чтобы увеличить фото"
                        else -> null
                    }
                    if (hint != null && state.aiTool == null) Row(Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp).clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.55f)).padding(horizontal = 11.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) { Icon(if (state.retouchTool == RetouchTool.LIQUIFY) Icons.Rounded.Gesture else Icons.Rounded.ZoomIn, null, tint = pal.butter, modifier = Modifier.size(14.dp)); Spacer(Modifier.width(5.dp)); Text(hint, color = Color.White, fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                }
                // ------------------------------ Bottom sheet ------------------------------
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)).background(pal.surface).border(1.dp, pal.line, RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))) {
                    Column(Modifier.fillMaxWidth().heightIn(max = 340.dp).verticalScroll(rememberScrollState()).padding(horizontal = 15.dp)) {
                        Spacer(Modifier.height(9.dp))
                        EditorControls(state, vm, pal, hintConsumed, { showCrop -> cropEditing = showCrop }, pickNewPhoto) { hintConsumed = true }
                        Spacer(Modifier.height(5.dp))
                    }
                    ModeDock(state, vm, pal)
                }
            }
        }

        if (state.aiTool != null) AiSheetOverlay(state, vm, pal)

        if (showExport) {
            ExportSheet(state, vm, pal, exportFormat, exportQuality, exportScale, exportError, { exportFormat = it }, { exportQuality = it }, { exportScale = it }, onDismiss = { showExport = false }, scope, context)
        }
        if (showAiChooser) AiChooserDialog(state, vm, pal) { showAiChooser = false }
        if (showRename) AlertDialog(onDismissRequest = { showRename = false }, title = { Text("Название проекта", color = pal.text) }, text = { var draft by remember { mutableStateOf(state.title) }; OutlinedTextField(draft, { draft = it.take(60) }, label = { Text("Название") }, singleLine = true); TextButton({ vm.renameCurrentProject(draft); showRename = false }) { Text("Сохранить название") } }, confirmButton = { TextButton({ showRename = false }) { Text("Готово") } }, containerColor = pal.surface)
        if (!state.settings.onboardingDone) {
            AlertDialog(onDismissRequest = {}, title = { Row(verticalAlignment = Alignment.CenterVertically) { BrandMark(size = 30); Spacer(Modifier.width(9.dp)); Text("Добро пожаловать в 2.0", color = pal.text, fontSize = 19.sp) } }, text = {
                Column {
                    listOf(Triple(Icons.Rounded.ZoomIn, "Жесты", "Два пальца — увеличить до 8×, панорамировать и вернуться двойным касанием."), Triple(Icons.Rounded.TouchApp, "Ползунки", "Тяните крупный бегунок, двойное касание — сброс. Подсказка с пальцем появится при первом открытии."), Triple(Icons.Rounded.AutoAwesome, "AI на устройстве", "Фон, умное улучшение, Smart Portrait, OCR и Upscale — в кнопке ✨ сверху и в AI-студии.")).forEach { (icon, title, text) -> Row(Modifier.padding(bottom = 11.dp), verticalAlignment = Alignment.Top) { Icon(icon, null, tint = pal.blue, modifier = Modifier.size(20.dp)); Spacer(Modifier.width(9.dp)); Column { Text(title, color = pal.text, fontWeight = FontWeight.Bold, fontSize = 13.5.sp); Text(text, color = pal.muted, fontSize = 12.sp, lineHeight = 17.sp) } } }
                }
            }, confirmButton = { TextButton({ vm.completeOnboarding() }) { Text("Начать творить", fontWeight = FontWeight.Bold) } }, containerColor = pal.surface)
        }
    }
}

/** Inverse of PhotoRenderer crop+straighten: preview-normalised point -> original-normalised point. */
private fun previewToSourceNormalized(u: Float, v: Float, crop: CropTransform): Offset {
    val c = crop.normalized()
    if (c.isIdentity) return Offset(u, v)
    val sw = c.width; val sh = c.height
    val angle = Math.toRadians(c.angle.toDouble())
    val cA = cos(angle).toFloat(); val sA = sin(angle).toFloat()
    val autoZoom = max(abs(cA) + abs(sA) * sw / sh, abs(sA) * sh / sw + abs(cA))
    val dx = (u - 0.5f) * sw / autoZoom
    val dy = (v - 0.5f) * sh / autoZoom
    val lx = dx * cA + dy * sA + sw / 2f
    val ly = -dx * sA + dy * cA + sh / 2f
    return Offset((c.left + lx).coerceIn(0f, 1f), (c.top + ly).coerceIn(0f, 1f))
}

@Composable
private fun ModeDock(state: EditorUiState, vm: EditorViewModel, pal: MotivPalette) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 5.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
        EditorMode.entries.forEach { mode ->
            val selected = state.mode == mode
            val bg by animateColorAsState(if (selected) pal.blueWash else Color.Transparent, label = "modeBg")
            val fg by animateColorAsState(if (selected) pal.blue else pal.muted, label = "modeFg")
            Column(Modifier.weight(1f).padding(horizontal = 1.dp).clip(RoundedCornerShape(16.dp)).background(bg).clickable { vm.selectMode(mode) }.padding(vertical = 7.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(modeIcon(mode), mode.label, tint = fg, modifier = Modifier.size(22.dp))
                Spacer(Modifier.height(3.dp)); Text(mode.label, color = fg, fontSize = 10.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, maxLines = 1)
            }
        }
    }
}

@Composable
private fun EditorControls(state: EditorUiState, vm: EditorViewModel, pal: MotivPalette, hintConsumed: Boolean, onCrop: (Boolean) -> Unit, pickNewPhoto: () -> Unit, onHintShown: () -> Unit) {
    when (state.mode) {
        EditorMode.BASICS -> BasicsControls(state, vm, pal, hintConsumed, onCrop, pickNewPhoto, onHintShown)
        EditorMode.FILTERS -> FiltersControls(state, vm, pal)
        EditorMode.RETOUCH -> RetouchControls(state, vm, pal, hintConsumed, onCrop, onHintShown)
        EditorMode.EFFECTS -> EffectsControls(state, vm, pal)
        EditorMode.STICKERS -> StickersControls(state, vm, pal)
    }
}

private fun pluralTools(n: Int): String { val m10 = n % 10; val m100 = n % 100; return if (m10 == 1 && m100 != 11) "инструмент" else if (m10 in 2..4 && m100 !in 12..14) "инструмента" else "инструментов" }

private fun retouchMicroHint(tool: RetouchTool): String = when (tool) {
    RetouchTool.AUTO -> "Улучшить всё сразу"; RetouchTool.SMOOTH -> "Мягкая кожа"; RetouchTool.BLEMISH -> "Мелкие дефекты"; RetouchTool.WRINKLES -> "Разгладить линии"
    RetouchTool.MATTE -> "Убрать блеск"; RetouchTool.TAN -> "Тёплый оттенок"; RetouchTool.BLUSH -> "Свежий румянец"; RetouchTool.FACE_SLIM -> "Сузить овал"
    RetouchTool.EYE_ENLARGE -> "Больше глаза"; RetouchTool.NOSE_SLIM -> "Тонкий нос"; RetouchTool.SMILE -> "Уголки губ"; RetouchTool.BROW_LIFT -> "Поднять брови"
    RetouchTool.EYE_BRIGHTEN -> "Ясный взгляд"; RetouchTool.RED_EYE -> "Убрать красноту"; RetouchTool.EYE_COLOR -> "Новый оттенок"; RetouchTool.LIP_COLOR -> "Оттенок губ"
    RetouchTool.TEETH -> "Белее улыбка"; RetouchTool.EYESHADOW -> "Цветная тень"; RetouchTool.EYELINER -> "Линия ресниц"; RetouchTool.MASCARA -> "Густые ресницы"
    RetouchTool.BROW_PENCIL -> "Заполнить брови"; RetouchTool.HAIR_COLOR -> "Смена оттенка"; RetouchTool.LIQUIFY -> "Двигать пальцем"
}

private fun shortRetouchLabel(tool: RetouchTool): String = when (tool) {
    RetouchTool.AUTO -> "Автопортрет"; RetouchTool.SMOOTH -> "Аэрограф"; RetouchTool.BLEMISH -> "Недостатки"; RetouchTool.WRINKLES -> "Морщины"
    RetouchTool.MATTE -> "Матовость"; RetouchTool.TAN -> "Загар"; RetouchTool.BLUSH -> "Румянец"; RetouchTool.FACE_SLIM -> "Похудение"
    RetouchTool.EYE_ENLARGE -> "Глаза"; RetouchTool.NOSE_SLIM -> "Нос"; RetouchTool.SMILE -> "Улыбка"; RetouchTool.BROW_LIFT -> "Брови"
    RetouchTool.EYE_BRIGHTEN -> "Блеск глаз"; RetouchTool.RED_EYE -> "Красные глаза"; RetouchTool.EYE_COLOR -> "Цвет глаз"; RetouchTool.LIP_COLOR -> "Губы"
    RetouchTool.TEETH -> "Зубы"; RetouchTool.EYESHADOW -> "Тени"; RetouchTool.EYELINER -> "Подводка"; RetouchTool.MASCARA -> "Тушь"
    RetouchTool.BROW_PENCIL -> "Карандаш"; RetouchTool.HAIR_COLOR -> "Волосы"; RetouchTool.LIQUIFY -> "Пластика"
}

@Composable
private fun BasicsControls(state: EditorUiState, vm: EditorViewModel, pal: MotivPalette, hintConsumed: Boolean, onCrop: (Boolean) -> Unit, pickNewPhoto: () -> Unit, onHintShown: () -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp), modifier = Modifier.padding(top = 4.dp)) {
        items(BasicsTool.entries) { tool -> Pill(if (tool == BasicsTool.TEXT) "Текст" else tool.label, state.basicsTool == tool, { vm.selectBasicsTool(tool) }, palette = pal, icon = basicsIcon(tool)) }
    }
    Spacer(Modifier.height(7.dp))
    when (state.basicsTool) {
        BasicsTool.LIGHT -> {
            val hint = state.settings.sliderHints && !hintConsumed
            MotivSlider(state.adjustments.exposure.toFloat(), { vm.setExposure(it.roundToInt()) }, "Экспозиция", "%+d".format(state.adjustments.exposure), palette = pal, range = -50f..50f, showHint = hint, onHintShown = onHintShown, resetValue = 0f)
            MotivSlider(state.adjustments.contrast.toFloat(), { vm.setContrast(it.roundToInt()) }, "Контраст", "%+d".format(state.adjustments.contrast), palette = pal, range = -100f..100f, resetValue = 0f)
            MotivSlider(state.adjustments.saturation.toFloat(), { vm.setSaturation(it.roundToInt()) }, "Насыщенность", "%+d".format(state.adjustments.saturation), palette = pal, range = -100f..100f, resetValue = 0f)
            MotivSlider(state.adjustments.warmth.toFloat(), { vm.setWarmth(it.roundToInt()) }, "Теплота", "%+d".format(state.adjustments.warmth), palette = pal, range = -100f..100f, resetValue = 0f)
            MotivSlider(state.adjustments.fade.toFloat(), { vm.setFade(it.roundToInt()) }, "Дымка", "${state.adjustments.fade}%", palette = pal, accent = pal.butter)
            MotivSlider(state.adjustments.vignette.toFloat(), { vm.setVignette(it.roundToInt()) }, "Виньетка", "${state.adjustments.vignette}%", palette = pal)
            MotivSlider(state.adjustments.grain.toFloat(), { vm.setGrain(it.roundToInt()) }, "Зерно", "${state.adjustments.grain}%", palette = pal, accent = pal.warm)
            MotivSlider(state.adjustments.sharpness.toFloat(), { vm.setSharpness(it.roundToInt()) }, "Резкость", "${state.adjustments.sharpness}%", palette = pal)
            MotivSlider(state.adjustments.denoise.toFloat(), { vm.setDenoise(it.roundToInt()) }, "Шумоподавление", "${state.adjustments.denoise}%", palette = pal)
            Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) { PrimaryButton("Сбросить свет", vm::resetAdjustments, outlined = true, small = true, palette = pal, modifier = Modifier.weight(1f)); PrimaryButton("Оригинальный вид", vm::resetLook, small = true, outlined = true, palette = pal, modifier = Modifier.weight(1f)) }
        }
        BasicsTool.FRAME -> {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Text(if (state.crop.isIdentity) "Кадр без изменений" else "Свободная форма · ${"%.0f".format(state.crop.aspect)}:1 · ${"%.1f".format(state.crop.angle)}°", color = pal.text, fontWeight = FontWeight.Bold, fontSize = 13.5.sp); Text("Тяните ручки, выравнивайте горизонт, затем «Применить»", color = pal.muted, fontSize = 11.5.sp) }
                PrimaryButton("Открыть обрезку", { onCrop(true) }, icon = Icons.Rounded.Crop, small = true, palette = pal)
            }
            Row(Modifier.fillMaxWidth().padding(top = 9.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PrimaryButton("Заменить фото", pickNewPhoto, icon = Icons.Rounded.PhotoLibrary, outlined = true, small = true, palette = pal)
                PrimaryButton("Сбросить кадр", vm::resetCrop, icon = Icons.Rounded.RestartAlt, outlined = true, small = true, palette = pal, enabled = !state.crop.isIdentity)
                PrimaryButton("Повернуть 90°", vm::rotateOriginal90, icon = Icons.Rounded.RotateRight, outlined = true, small = true, palette = pal)
            }
        }
        BasicsTool.TEXT -> TextControls(state, vm, pal)
        BasicsTool.LAYERS -> LayersControls(state, vm, pal)
    }
}

@Composable
private fun FiltersControls(state: EditorUiState, vm: EditorViewModel, pal: MotivPalette) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) { Text("Живые превью", color = pal.text, fontWeight = FontWeight.Bold, fontSize = 13.5.sp); Text("15 настроений, отрендеренных на вашем фото", color = pal.muted, fontSize = 11.5.sp) }
        PrimaryButton("Сбросить", vm::resetLook, small = true, outlined = true, palette = pal, enabled = state.preset != EditorPreset.ORIGINAL || state.adjustments != Adjustments())
    }
    val presets = EditorPreset.entries
    LazyRow(horizontalArrangement = Arrangement.spacedBy(9.dp), contentPadding = PaddingValues(top = 9.dp, bottom = 4.dp)) {
        itemsIndexed(presets) { index, preset ->
            val selected = state.preset == preset
            Column(Modifier.width(76.dp).clip(RoundedCornerShape(16.dp)).background(if (selected) pal.blueWash else Color.Transparent).clickable { vm.selectPreset(preset) }.padding(4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.fillMaxWidth().aspectRatio(0.82f).clip(RoundedCornerShape(13.dp)).background(pal.bgDeep).then(if (selected) Modifier.border(2.dp, pal.blue, RoundedCornerShape(13.dp)) else Modifier)) {
                    val thumb = state.filterPreviews.getOrNull(index)
                    if (thumb != null) PhotoImage(thumb, Modifier.fillMaxSize().clip(RoundedCornerShape(11.dp)), contentScale = ContentScale.Crop) else { Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(pal.blue, pal.warm)))) }
                    if (selected) Box(Modifier.align(Alignment.TopEnd).padding(4.dp).size(17.dp).clip(CircleShape).background(pal.blue), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(11.dp)) }
                }
                Text(preset.label, color = if (selected) pal.blue else pal.text, fontSize = 10.5.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 5.dp))
            }
        }
    }
    Row(Modifier.fillMaxWidth().padding(top = 4.dp).clip(RoundedCornerShape(14.dp)).background(pal.bg).padding(horizontal = 11.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.FavoriteBorder, null, tint = pal.muted, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(7.dp)); Text("Выбран «${state.preset.label}» · управляйте интенсивностью через «Основы → Свет»", color = pal.muted, fontSize = 11.sp, lineHeight = 15.sp)
    }
}

@Composable
private fun RetouchControls(state: EditorUiState, vm: EditorViewModel, pal: MotivPalette, hintConsumed: Boolean, onCrop: (Boolean) -> Unit, onHintShown: () -> Unit) {
    var pickerOpen by remember { mutableStateOf(false) }
    val railState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val tools = RetouchTool.entries
    val currentTool = state.retouchTool
    val currentIndex = tools.indexOf(currentTool).coerceAtLeast(0)
    val lastVisible = railState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 2
    val remaining = (tools.size - lastVisible - 1).coerceAtLeast(0)
    val showScrollHint = railState.canScrollForward && remaining > 0
    // Header: left = quick jump to a retouch category; right = a visible swipe hint for the rest.
    Row(Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.clip(RoundedCornerShape(14.dp)).background(pal.blueWash).border(1.dp, pal.blue.copy(alpha = 0.6f), RoundedCornerShape(14.dp)).clickable { pickerOpen = true }.padding(start = 6.dp, end = 9.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(29.dp).clip(RoundedCornerShape(9.dp)).background(pal.blue), contentAlignment = Alignment.Center) { Icon(retouchGroupIcon(currentTool.group), null, tint = Color.White, modifier = Modifier.size(18.dp)) }
            Spacer(Modifier.width(7.dp))
            Column {
                Text("БЫСТРЫЙ ПЕРЕХОД", color = if (pal.dark) Color(0xFF9FB0FF) else pal.blueDeep, fontSize = 7.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.6.sp, lineHeight = 9.sp)
                Text(currentTool.group.label, color = if (pal.dark) Color.White else pal.text, fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 15.sp, modifier = Modifier.padding(top = 1.dp))
            }
            Spacer(Modifier.width(3.dp))
            Icon(Icons.Rounded.KeyboardArrowDown, null, tint = if (pal.dark) Color(0xFF9FB0FF) else pal.blueDeep, modifier = Modifier.size(17.dp))
        }
        Spacer(Modifier.weight(1f))
        if (showScrollHint) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.End) {
                Box(Modifier.size(27.dp).clip(CircleShape).background(if (pal.dark) Color(0xFF26322C) else pal.bgDeep), contentAlignment = Alignment.Center) { Text("↔", color = pal.butter, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold) }
                Spacer(Modifier.width(6.dp))
                Column(horizontalAlignment = Alignment.End) {
                    Text("Листайте в сторону", color = pal.muted, fontSize = 8.6.sp, lineHeight = 11.sp)
                    Text("ещё $remaining ${pluralTools(remaining)} →", color = pal.butter, fontSize = 8.8.sp, fontWeight = FontWeight.Bold, lineHeight = 11.sp, maxLines = 1)
                }
            }
        }
    }
    // One horizontal showcase rail: icon + name + a short benefit, exactly like film previews.
    Box(Modifier.fillMaxWidth()) {
        LazyRow(state = railState, horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(end = 38.dp, bottom = 4.dp)) {
            itemsIndexed(tools) { index, tool ->
                val selected = tool == currentTool
                Column(Modifier.width(98.dp).height(108.dp).clip(RoundedCornerShape(17.dp)).background(if (selected) pal.blueWash else pal.bg).border(1.5.dp, if (selected) pal.blue else pal.line, RoundedCornerShape(17.dp)).clickable {
                    vm.selectRetouchTool(tool)
                }.padding(horizontal = 9.dp, vertical = 10.dp)) {
                    Box(Modifier.size(34.dp).clip(RoundedCornerShape(11.dp)).background(if (selected) pal.blue else Color.White.copy(alpha = 0.055f)), contentAlignment = Alignment.Center) {
                        Icon(retouchToolIcon(tool), null, tint = if (selected) Color.White else pal.textSoft, modifier = Modifier.size(19.dp))
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(shortRetouchLabel(tool), color = if (selected) { if (pal.dark) Color.White else pal.blueDeep } else pal.text, fontSize = 11.2.sp, fontWeight = FontWeight.Bold, lineHeight = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(retouchMicroHint(tool), color = if (selected) { if (pal.dark) Color(0xFFC5D0FF) else pal.blueDeep } else pal.muted, fontSize = 9.2.sp, fontWeight = FontWeight.Medium, lineHeight = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
                }
            }
        }
        // Arrow sits on top of the peeking next card and scrolls by three tools.
        if (railState.canScrollForward) {
            Box(Modifier.align(Alignment.CenterEnd).padding(end = 3.dp, bottom = 2.dp).size(32.dp).clip(CircleShape).background(pal.blue).border(3.dp, pal.blue.copy(alpha = 0.22f), CircleShape).clickable {
                scope.launch { railState.animateScrollToItem((railState.firstVisibleItemIndex + 3).coerceAtMost(tools.lastIndex)) }
            }, contentAlignment = Alignment.Center) { Icon(Icons.Rounded.ArrowForward, "Показать следующие инструменты", tint = Color.White, modifier = Modifier.size(17.dp)) }
        }
    }
    if (pickerOpen) {
        Dialog(onDismissRequest = { pickerOpen = false }) {
            MotivCard(palette = pal, color = pal.surface, border = pal.line, radius = 26, padding = PaddingValues(16.dp), modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Text("Куда перейти?", color = pal.text, style = MaterialTheme.typography.titleLarge); Text("Быстрый переход к категории ретуши", color = pal.muted, fontSize = 11.5.sp) }
                    Text("${RetouchGroup.entries.size} категорий", color = pal.blue, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clip(RoundedCornerShape(50)).background(pal.blueWash).padding(horizontal = 9.dp, vertical = 5.dp))
                }
                Spacer(Modifier.height(12.dp))
                for (row in RetouchGroup.entries.chunked(2)) {
                    Row(Modifier.fillMaxWidth().padding(bottom = 7.dp), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        row.forEach { group ->
                            val selected = currentTool.group == group
                            Row(Modifier.weight(1f).height(46.dp).clip(RoundedCornerShape(14.dp)).background(if (selected) pal.blueWash else pal.bg).border(1.dp, if (selected) pal.blue.copy(alpha = 0.75f) else pal.line, RoundedCornerShape(14.dp)).clickable {
                                val first = toolsFor(group).first()
                                if (currentTool.group != group) vm.selectRetouchTool(first)
                                pickerOpen = false
                                scope.launch { railState.animateScrollToItem(tools.indexOf(first)) }
                            }.padding(horizontal = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(27.dp).clip(RoundedCornerShape(9.dp)).background(if (selected) pal.blue else pal.surfaceHigh), contentAlignment = Alignment.Center) { Icon(retouchGroupIcon(group), null, tint = if (selected) Color.White else pal.textSoft, modifier = Modifier.size(16.dp)) }
                                Spacer(Modifier.width(7.dp))
                                Text(group.label, color = pal.text, fontSize = 12.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold, modifier = Modifier.weight(1f), maxLines = 1)
                                Text(toolsFor(group).size.toString(), color = if (selected) pal.blue else pal.muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
                Text("Выберите категорию — лента сама переедет к её инструментам.", color = pal.muted, fontSize = 10.5.sp, lineHeight = 14.sp, modifier = Modifier.padding(top = 2.dp))
            }
        }
    }
    Spacer(Modifier.height(2.dp))
    val tool = state.retouchTool
    when {
        tool == RetouchTool.AUTO -> {
            Row(Modifier.fillMaxWidth().padding(top = 4.dp).clip(RoundedCornerShape(18.dp)).background(Brush.horizontalGradient(listOf(Color(0xFF111A16), Color(0xFF243843)))).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Text("Живой портрет за один тап", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.5.sp); Text(if (state.faceStatus == FaceStatus.READY) "Мягкая кожа, свежий взгляд, естественные акценты" else "Нужно фото, где лицо хорошо видно", color = Color.White.copy(alpha = 0.62f), fontSize = 11.sp, lineHeight = 15.sp); Row(Modifier.padding(top = 7.dp), horizontalArrangement = Arrangement.spacedBy(7.dp)) { PrimaryButton("Улучшить", vm::applyAutoPortrait, icon = Icons.Rounded.AutoFixHigh, small = true, color = pal.butter, contentColor = Color(0xFF111A16), enabled = state.faceStatus == FaceStatus.READY, palette = pal); PrimaryButton("Smart Portrait", { vm.openAiTool(AITool.PORTRAIT) }, icon = Icons.Rounded.FaceRetouchingNatural, small = true, outlined = false, color = pal.blue, palette = pal) } }
            }
        }
        tool == RetouchTool.LIQUIFY -> {
            Text(tool.description(), color = pal.muted, fontSize = 11.5.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 2.dp, bottom = 2.dp))
            MotivSlider(state.brushSize.toFloat(), { vm.setBrushSize(it.roundToInt()) }, "Размер кисти", "${state.brushSize}%", palette = pal, range = 3f..22f, resetValue = 8f)
            MotivSlider(state.brushStrength.toFloat(), { vm.setBrushStrength(it.roundToInt()) }, "Сила", "${state.brushStrength}%", palette = pal, range = 10f..100f, resetValue = 55f)
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) { PrimaryButton("Отменить штрих", vm::undoStroke, icon = Icons.Rounded.Undo, outlined = true, small = true, palette = pal, enabled = state.retouch.strokes.isNotEmpty(), modifier = Modifier.weight(1f)); PrimaryButton("Очистить (${state.retouch.strokes.size})", vm::clearStrokes, icon = Icons.Rounded.DeleteSweep, outlined = true, small = true, palette = pal, enabled = state.retouch.strokes.isNotEmpty(), modifier = Modifier.weight(1f)) }
        }
        else -> {
            if (state.faceStatus != FaceStatus.READY) {
                Row(Modifier.fillMaxWidth().padding(top = 4.dp).clip(RoundedCornerShape(16.dp)).background(pal.bg).padding(11.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (state.faceStatus == FaceStatus.LOADING || state.faceStatus == FaceStatus.IDLE) CircularProgressIndicator(Modifier.size(18.dp), color = pal.blue, strokeWidth = 2.dp) else Icon(Icons.Rounded.SentimentDissatisfied, null, tint = pal.warnText, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(9.dp)); Column(Modifier.weight(1f)) { Text(when (state.faceStatus) { FaceStatus.LOADING, FaceStatus.IDLE -> "Ищем лицо на устройстве…"; FaceStatus.ERROR -> "Модель недоступна"; else -> "Лицо не найдено" }, color = pal.text, fontWeight = FontWeight.Bold, fontSize = 12.5.sp); Text(if (state.faceStatus == FaceStatus.ERROR) "Проверьте свободное место и повторите" else "Портретные инструменты доступны на кадре, где лицо видно крупно. Эффекты и ручная пластика работают всегда.", color = pal.muted, fontSize = 11.sp, lineHeight = 15.sp) }
                    if (state.faceStatus == FaceStatus.NONE || state.faceStatus == FaceStatus.ERROR) PrimaryButton("Ещё раз", vm::retryFace, small = true, outlined = true, palette = pal)
                }
            } else {
                val value = state.retouch.amount(tool)
                val range = if (tool == RetouchTool.FACE_SLIM) -50f..50f else 0f..100f
                Text(tool.description(), color = pal.muted, fontSize = 11.5.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 1.dp, bottom = 2.dp))
                MotivSlider(value.toFloat(), { vm.setRetouchValue(it.roundToInt()) }, tool.sliderLabel(), if (tool == RetouchTool.FACE_SLIM) "%+d".format(value) else "$value%", palette = pal, range = range, resetValue = if (tool == RetouchTool.FACE_SLIM) 0f else 0f, showHint = state.settings.sliderHints && !hintConsumed, onHintShown = onHintShown, accent = pal.blue)
                val tones = tonesFor(tool)
                if (tones.isNotEmpty()) {
                    val selectedTone = state.retouch.toneIndex(tool)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), contentPadding = PaddingValues(top = 6.dp, bottom = 4.dp)) {
                        itemsIndexed(tones) { index, tone ->
                            val selected = selectedTone == index
                            Row(Modifier.clip(RoundedCornerShape(50)).background(if (selected) pal.blueWash else pal.bg).border(1.dp, if (selected) pal.blue.copy(alpha = 0.7f) else pal.line, RoundedCornerShape(50)).clickable { vm.selectTone(index) }.padding(horizontal = 8.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(18.dp).clip(CircleShape).background(Color(tone.color)).then(if (selected) Modifier.border(1.5.dp, Color.White, CircleShape) else Modifier))
                                Spacer(Modifier.width(5.dp)); Text(tone.name, color = if (selected) pal.text else pal.textSoft, fontSize = 11.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
                            }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (tones.isNotEmpty()) Text("Оттенок", color = pal.muted, fontSize = 10.5.sp, modifier = Modifier.weight(1f))
                    else Spacer(Modifier.weight(1f))
                    TextButton(onClick = { vm.resetRetouch() }) { Text("Сбросить ретушь", color = pal.muted, fontSize = 11.5.sp) }
                }
            }
        }
    }
}

@Composable
private fun TextControls(state: EditorUiState, vm: EditorViewModel, pal: MotivPalette) {
    val selected = state.layers.firstOrNull { it.id == state.selectedLayerId && it.kind == LayerKind.TEXT }
    Row(Modifier.fillMaxWidth().padding(top = 3.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PrimaryButton("Добавить текст", { vm.addTextLayer() }, icon = Icons.Rounded.Add, small = true, palette = pal)
        if (state.layers.any { it.kind == LayerKind.TEXT }) Text("Выберите текст на фото или в «Слоях»", color = pal.muted, fontSize = 11.sp)
    }
    if (selected != null) {
        OutlinedTextField(value = selected.text, onValueChange = { v -> vm.updateLayer(selected.id, "text-${selected.id}") { it.copy(text = v.take(280), name = v.take(20).ifBlank { "Текст" }) } }, label = { Text("Текст на фото", color = pal.muted) }, modifier = Modifier.fillMaxWidth().padding(top = 7.dp), maxLines = 3, textStyle = MaterialTheme.typography.bodyMedium.copy(color = pal.text))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 7.dp)) { items(LayerFont.entries) { font -> Pill(font.label, selected.font == font, { vm.updateLayer(selected.id, "layer-font-${selected.id}") { it.copy(font = font) } }, palette = pal) } }
        Row(Modifier.padding(top = 7.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.clip(RoundedCornerShape(50)).background(if (selected.bold) pal.blueWash else pal.bg).border(1.dp, pal.line, RoundedCornerShape(50)).clickable { vm.updateLayer(selected.id, "layer-bold-${selected.id}") { it.copy(bold = !it.bold) } }.padding(horizontal = 11.dp, vertical = 7.dp)) { Text("Жирный", color = if (selected.bold) pal.blue else pal.text, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
            Box(Modifier.clip(RoundedCornerShape(50)).background(if (selected.badge) pal.blueWash else pal.bg).border(1.dp, pal.line, RoundedCornerShape(50)).clickable { vm.updateLayer(selected.id, "layer-badge-${selected.id}") { it.copy(badge = !it.badge) } }.padding(horizontal = 11.dp, vertical = 7.dp)) { Text("Подложка", color = if (selected.badge) pal.blue else pal.text, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
            Box(Modifier.clip(RoundedCornerShape(50)).background(if (selected.shadow) pal.blueWash else pal.bg).border(1.dp, pal.line, RoundedCornerShape(50)).clickable { vm.updateLayer(selected.id, "layer-shadow-${selected.id}") { it.copy(shadow = !it.shadow) } }.padding(horizontal = 11.dp, vertical = 7.dp)) { Text("Тень", color = if (selected.shadow) pal.blue else pal.text, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp), modifier = Modifier.padding(top = 8.dp)) {
            val colors = listOf(0xFFFFFFFF.toInt(), 0xFF111A16.toInt(), 0xFFF7E77A.toInt(), 0xFFFF6A3D.toInt(), 0xFF2F49F5.toInt(), 0xFFCDEBDA.toInt(), 0xFFFF8FB1.toInt(), 0xFFA48BC4.toInt())
            items(colors) { color -> val sel = selected.color == color; Box(Modifier.size(30.dp).clip(CircleShape).background(Color(color)).border(if (sel) 2.dp else 1.dp, if (sel) pal.blue else pal.line, CircleShape).clickable { vm.updateLayer(selected.id, "layer-color-${selected.id}") { it.copy(color = color) } }) }
        }
        MotivSlider((selected.fontSize * 1000f).coerceIn(35f, 220f), { v -> vm.updateLayer(selected.id, "layer-size-${selected.id}") { it.copy(fontSize = v / 1000f) } }, "Размер", "${(selected.fontSize * 1000).roundToInt()}", palette = pal, range = 35f..220f, resetValue = 100f, ticks = 4)
        MotivSlider((selected.opacity * 100f), { v -> vm.updateLayer(selected.id, "layer-opacity-${selected.id}") { it.copy(opacity = v / 100f) } }, "Прозрачность", "${(selected.opacity * 100).roundToInt()}%", palette = pal, range = 10f..100f, resetValue = 100f)
        MotivSlider(selected.rotation, { v -> vm.updateLayer(selected.id, "layer-rotation-${selected.id}") { it.copy(rotation = v) } }, "Поворот", "%+d°".format(selected.rotation.roundToInt()), palette = pal, range = -180f..180f, resetValue = 0f)
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            PrimaryButton("Дублировать", { vm.duplicateLayer(selected.id) }, icon = Icons.Rounded.ContentCopy, small = true, outlined = true, palette = pal)
            Spacer(Modifier.width(7.dp)); PrimaryButton("Удалить", { vm.deleteLayer(selected.id) }, icon = Icons.Rounded.Delete, small = true, outlined = true, palette = pal)
            Spacer(Modifier.weight(1f)); Text("Слой: ${selected.name.ifBlank { "Текст" }}", color = pal.muted, fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    } else if (state.layers.none { it.kind == LayerKind.TEXT }) {
        Text("Добавьте заголовок, подпись или цитату. Текст остаётся редактируемым слоем и попадает в экспорт.", color = pal.muted, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 8.dp))
    }
}

@Composable
private fun LayersControls(state: EditorUiState, vm: EditorViewModel, pal: MotivPalette) {
    Row(Modifier.fillMaxWidth().padding(top = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Слои (${state.layers.size})", color = pal.text, fontWeight = FontWeight.Bold, fontSize = 13.5.sp, modifier = Modifier.weight(1f))
        PrimaryButton("Текст", { vm.addTextLayer() }, icon = Icons.Rounded.TextFields, small = true, outlined = true, palette = pal)
        Spacer(Modifier.width(6.dp)); PrimaryButton("Стикер", { vm.selectMode(EditorMode.STICKERS) }, icon = Icons.Rounded.EmojiEmotions, small = true, outlined = true, palette = pal)
    }
    if (state.layers.isEmpty()) {
        Text("Слоёв пока нет. Добавьте текст или стикер — они появятся здесь, и их можно будет двигать, скрывать, блокировать и менять местами.", color = pal.muted, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 8.dp))
    }
    state.layers.asReversed().forEachIndexed { indexFromTop, layer ->
        val selected = layer.id == state.selectedLayerId
        Row(Modifier.fillMaxWidth().padding(top = 6.dp).clip(RoundedCornerShape(14.dp)).background(if (selected) pal.blueWash else pal.bg).border(1.dp, if (selected) pal.blue.copy(alpha = 0.6f) else pal.line, RoundedCornerShape(14.dp)).clickable { vm.selectLayer(layer.id) }.padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(layerIcon(layer), null, tint = if (selected) pal.blue else pal.muted, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(7.dp))
            Text(layer.text.lineSequence().firstOrNull()?.take(22).orEmpty().ifBlank { layer.sticker.label }, color = if (layer.visible) pal.text else pal.muted, fontSize = 12.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            IconButton(onClick = { vm.toggleLayerVisibility(layer.id) }, modifier = Modifier.size(30.dp)) { Icon(if (layer.visible) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff, "Видимость", tint = pal.muted, modifier = Modifier.size(16.dp)) }
            IconButton(onClick = { vm.toggleLayerLock(layer.id) }, modifier = Modifier.size(30.dp)) { Icon(if (layer.locked) Icons.Rounded.Lock else Icons.Rounded.LockOpen, "Блокировка", tint = if (layer.locked) pal.warm else pal.muted, modifier = Modifier.size(16.dp)) }
            IconButton(onClick = { vm.moveLayer(layer.id, 1) }, modifier = Modifier.size(28.dp), enabled = layer.id != state.layers.last().id) { Icon(Icons.Rounded.KeyboardArrowUp, "Выше", tint = pal.muted, modifier = Modifier.size(17.dp)) }
            IconButton(onClick = { vm.moveLayer(layer.id, -1) }, modifier = Modifier.size(28.dp), enabled = layer.id != state.layers.first().id) { Icon(Icons.Rounded.KeyboardArrowDown, "Ниже", tint = pal.muted, modifier = Modifier.size(17.dp)) }
            IconButton(onClick = { vm.deleteLayer(layer.id) }, modifier = Modifier.size(28.dp)) { Icon(Icons.Rounded.Delete, "Удалить", tint = pal.muted, modifier = Modifier.size(16.dp)) }
        }
    }
}

@Composable
private fun EffectsControls(state: EditorUiState, vm: EditorViewModel, pal: MotivPalette) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(9.dp), contentPadding = PaddingValues(bottom = 4.dp)) {
        itemsIndexed(EffectTool.entries) { index, tool ->
            val selected = state.effectTool == tool
            Column(Modifier.width(94.dp).clip(RoundedCornerShape(16.dp)).background(if (selected) pal.blueWash else Color.Transparent).clickable { vm.selectEffectTool(tool) }.padding(4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.fillMaxWidth().aspectRatio(1.12f).clip(RoundedCornerShape(13.dp)).background(pal.bgDeep).then(if (selected) Modifier.border(2.dp, pal.blue, RoundedCornerShape(13.dp)) else Modifier)) {
                    val thumb = state.effectPreviews.getOrNull(index); if (thumb != null) PhotoImage(thumb, Modifier.fillMaxSize().clip(RoundedCornerShape(11.dp)), contentScale = ContentScale.Crop)
                    Box(Modifier.align(Alignment.BottomStart).padding(5.dp).size(24.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.55f)), contentAlignment = Alignment.Center) { Icon(effectIcon(tool), null, tint = Color.White, modifier = Modifier.size(14.dp)) }
                }
                Text(tool.label, color = if (selected) pal.blue else pal.text, fontSize = 11.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 5.dp))
            }
        }
    }
    val value = state.effects.amount(state.effectTool)
    MotivSlider(value.toFloat(), { vm.setEffectAmount(it.roundToInt()) }, state.effectTool.label, "$value%", palette = pal, accent = pal.warm, resetValue = 0f)
    if (state.effectTool == EffectTool.LEAK) {
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Тон блика", color = pal.muted, fontSize = 11.sp, modifier = Modifier.weight(1f))
            listOf("Тёплый", "Розовый", "Ледяной").forEachIndexed { i, name -> Pill(name, state.effects.leakTone == i, { vm.setLeakTone(i) }, palette = pal, modifier = Modifier.padding(start = 5.dp)) }
        }
    }
    Row(Modifier.fillMaxWidth().padding(top = 5.dp), verticalAlignment = Alignment.CenterVertically) { Text("Живые превью на вашем фото · локально", color = pal.muted, fontSize = 11.sp, modifier = Modifier.weight(1f)); TextButton(onClick = { vm.resetEffects() }) { Text("Сбросить эффекты", color = pal.muted, fontSize = 11.5.sp) } }
}

@Composable
private fun StickersControls(state: EditorUiState, vm: EditorViewModel, pal: MotivPalette) {
    val selected = state.layers.firstOrNull { it.id == state.selectedLayerId && it.kind == LayerKind.STICKER }
    // Single rail with tiny pack captions — no second row of pack chips.
    val kinds = StickerKind.entries
    val stickers = remember(pal.dark) {
        kinds.map { kind ->
            val bmp = Bitmap.createBitmap(112, 112, Bitmap.Config.ARGB_8888)
            val c = android.graphics.Canvas(bmp)
            val color = PhotoRenderer.defaultStickerColorColor(kind, pal).toArgb()
            PhotoRenderer.drawSticker(c, kind, 56f, 56f, 38f, color, 1f)
            kind to bmp
        }
    }
    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), contentPadding = PaddingValues(bottom = 3.dp)) {
        itemsIndexed(stickers) { index, (kind, bmp) ->
            val firstOfPack = index == 0 || kinds[index - 1].pack != kind.pack
            val isSelected = selected?.sticker == kind
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(62.dp)) {
                Text(if (firstOfPack) kind.pack.label else "", color = pal.muted, fontSize = 8.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, letterSpacing = 0.4.sp, modifier = Modifier.height(13.dp))
                Box(Modifier.size(58.dp).clip(RoundedCornerShape(16.dp)).background(if (isSelected) pal.blueWash else pal.bg).border(1.dp, if (isSelected) pal.blue else pal.line, RoundedCornerShape(16.dp)).clickable { vm.addSticker(kind) }, contentAlignment = Alignment.Center) { Image(bmp.asImageBitmap(), kind.label, modifier = Modifier.size(45.dp)) }
                Text(kind.label, color = pal.muted, fontSize = 9.sp, lineHeight = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 3.dp))
            }
        }
    }
    if (selected != null) {
        val layer = selected
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Стикер · ${layer.sticker.label}", color = pal.text, fontWeight = FontWeight.Bold, fontSize = 12.5.sp, modifier = Modifier.weight(1f))
            val colors = listOf(0xFFFF6A3D.toInt(), 0xFFF7E77A.toInt(), 0xFF5B72FF.toInt(), 0xFFF3F4EE.toInt(), 0xFF6DB37F.toInt(), 0xFFFF8FB1.toInt())
            colors.forEach { color -> Box(Modifier.padding(start = 5.dp).size(25.dp).clip(CircleShape).background(Color(color)).border(if (layer.color == color) 2.dp else 1.dp, if (layer.color == color) pal.blue else pal.line, CircleShape).clickable { vm.updateLayer(layer.id, "sticker-color-${layer.id}") { it.copy(color = color) } }) }
        }
        MotivSlider((layer.fontSize * 1000f).coerceIn(60f, 320f), { v -> vm.updateLayer(layer.id, "sticker-size-${layer.id}") { it.copy(fontSize = v / 1000f) } }, "Размер стикера", "${(layer.fontSize * 1000).roundToInt()}", palette = pal, range = 60f..320f, resetValue = 170f)
        MotivSlider(layer.rotation.coerceIn(-180f, 180f), { v -> vm.updateLayer(layer.id, "sticker-rotation-${layer.id}") { it.copy(rotation = v) } }, "Поворот", "%+d°".format(layer.rotation.roundToInt()), palette = pal, range = -180f..180f, resetValue = 0f)
        Row(Modifier.padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            PrimaryButton("Дублировать", { vm.duplicateLayer(layer.id) }, icon = Icons.Rounded.ContentCopy, small = true, outlined = true, palette = pal)
            PrimaryButton("Удалить", { vm.deleteLayer(layer.id) }, icon = Icons.Rounded.Delete, small = true, outlined = true, palette = pal)
        }
    } else {
        Text("Нажмите на стикер, чтобы добавить его на фото. Потяните одним пальцем, чтобы двигать; точный размер, поворот и цвет появятся ниже.", color = pal.muted, fontSize = 11.5.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 5.dp))
    }
}

/** Palettes for vector stickers; uses the renderer's semantic defaults independent of brightness. */
private fun PhotoRenderer.defaultStickerColorColor(kind: StickerKind, pal: MotivPalette): Color {
    val c = defaultStickerColor(kind)
    // Light paper-colored stickers become dark ink on a light theme so they remain visible.
    return if (!pal.dark && (c == 0xFFF3F4EE.toInt() || c == 0xFFF7F77A.toInt())) Color(0xFF111A16) else Color(c)
}

// -------------------------------------------------------------------------------------------------
// Crop editor: free frame + eight handles + rule of thirds + straighten + presets
// -------------------------------------------------------------------------------------------------
@Composable
private fun CropEditor(state: EditorUiState, original: Bitmap, vm: EditorViewModel, pal: MotivPalette, modifier: Modifier = Modifier, onDone: () -> Unit) {
    var crop by remember(state.original, state.crop) { mutableStateOf(state.crop) }
    var ratioLabel by remember { mutableStateOf("Свободно") }
    val ratios = listOf("Свободно" to null, "Исходный" to (original.width.toFloat() / original.height), "1:1" to 1f, "4:5" to 0.8f, "3:4" to 0.75f, "4:3" to 1.3333f, "3:2" to 1.5f, "2:3" to 0.6667f, "16:9" to 1.7778f, "9:16" to 0.5625f, "5:4" to 1.25f)
    var size by remember { mutableStateOf(IntSize.Zero) }
    Column(modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(bottom = 6.dp)) {
            items(ratios) { (label, ratio) -> Pill(label, ratioLabel == label, {
                ratioLabel = label
                if (ratio != null) {
                    val imgAspect = original.width.toFloat() / original.height
                    val cw: Float; val ch: Float
                    if (imgAspect > ratio) { ch = 1f; cw = ratio / imgAspect } else { cw = 1f; ch = imgAspect / ratio }
                    crop = CropTransform((1f - cw) / 2f, (1f - ch) / 2f, (1f + cw) / 2f, (1f + ch) / 2f, crop.angle)
                }
            }, palette = pal) }
        }
        Box(Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(pal.bgDeep).onSizeChanged { size = it }) {
            Canvas(
                Modifier.fillMaxSize().pointerInput(original, size) {
                    val boxW = size.width.toFloat(); val boxH = size.height.toFloat()
                    val aspect = original.width.toFloat() / original.height
                    val dw: Float; val dh: Float
                    if (boxW / boxH > aspect) { dh = boxH; dw = boxH * aspect } else { dw = boxW; dh = boxW / aspect }
                    val left0 = (boxW - dw) / 2f; val top0 = (boxH - dh) / 2f
                    fun handleAt(pos: Offset, c: CropTransform): CropHandle {
                        val l = left0 + c.left * dw; val r = left0 + c.right * dw; val t = top0 + c.top * dh; val b = top0 + c.bottom * dh
                        val mx = (l + r) / 2f; val my = (t + b) / 2f; val tol = 34.dp.toPx()
                        val pts = listOf(CropHandle.TL to Offset(l, t), CropHandle.TR to Offset(r, t), CropHandle.BL to Offset(l, b), CropHandle.BR to Offset(r, b), CropHandle.LEFT to Offset(l, my), CropHandle.RIGHT to Offset(r, my), CropHandle.TOP to Offset(mx, t), CropHandle.BOTTOM to Offset(mx, b))
                        val nearest = pts.minByOrNull { (it.second - pos).getDistance() }
                        if (nearest != null && (nearest.second - pos).getDistance() < tol) return nearest.first
                        return if (pos.x in l..r && pos.y in t..b) CropHandle.MOVE else CropHandle.NONE
                    }
                    detectDragGestures(
                        onDragStart = { pos -> val h = handleAt(pos, crop); currentHandle = h; if (h != CropHandle.NONE) { ratioLabel = "Свободно" } },
                        onDrag = { change, drag ->
                            val c = crop; val dx = drag.x / dw; val dy = drag.y / dh
                            fun adjust(handle: CropHandle, c0: CropTransform): CropTransform {
                                val minSize = 0.06f
                                var l = c0.left; var r = c0.right; var t = c0.top; var b = c0.bottom
                                if (handle == CropHandle.MOVE) {
                                    val nl = (l + dx).coerceIn(0f, 1f - (r - l)); val nt = (t + dy).coerceIn(0f, 1f - (b - t)); return c0.copy(left = nl, top = nt, right = nl + (r - l), bottom = nt + (b - t))
                                }
                                if (handle in listOf(CropHandle.LEFT, CropHandle.TL, CropHandle.BL)) l = (l + dx).coerceIn(0f, r - minSize)
                                if (handle in listOf(CropHandle.RIGHT, CropHandle.TR, CropHandle.BR)) r = (r + dx).coerceIn(l + minSize, 1f)
                                if (handle in listOf(CropHandle.TOP, CropHandle.TL, CropHandle.TR)) t = (t + dy).coerceIn(0f, b - minSize)
                                if (handle in listOf(CropHandle.BOTTOM, CropHandle.BL, CropHandle.BR)) b = (b + dy).coerceIn(t + minSize, 1f)
                                return c0.copy(left = l, top = t, right = r, bottom = b)
                            }
                            if (currentHandle != CropHandle.NONE) { crop = adjust(currentHandle, c); change.consume() }
                        }
                    )
                }
            ) {
                val aspect = original.width.toFloat() / original.height
                val dw: Float; val dh: Float
                if (size.width.toFloat() / size.height > aspect) { dh = size.height.toFloat(); dw = size.height * aspect } else { dw = size.width.toFloat(); dh = size.width / aspect }
                val ox = (size.width - dw) / 2f; val oy = (size.height - dh) / 2f
                drawImage(original.asImageBitmap(), dstOffset = IntOffset(ox.roundToInt(), oy.roundToInt()), dstSize = IntSize(dw.roundToInt(), dh.roundToInt()), filterQuality = FilterQuality.High)
                val cw = size.width.toFloat(); val ch = size.height.toFloat()
                val l = ox + crop.left * dw; val r = ox + crop.right * dw; val t = oy + crop.top * dh; val b = oy + crop.bottom * dh
                val scrim = Color.Black.copy(alpha = 0.62f)
                drawRect(scrim, topLeft = Offset.Zero, size = Size(cw, t))
                drawRect(scrim, topLeft = Offset(0f, b), size = Size(cw, ch - b))
                drawRect(scrim, topLeft = Offset(0f, t), size = Size(l, b - t))
                drawRect(scrim, topLeft = Offset(r, t), size = Size(cw - r, b - t))
                // rule of thirds
                for (i in 1..2) { drawLine(Color.White.copy(alpha = 0.42f), Offset(l + (r - l) * i / 3f, t), Offset(l + (r - l) * i / 3f, b), 1.dp.toPx()); drawLine(Color.White.copy(alpha = 0.42f), Offset(l, t + (b - t) * i / 3f), Offset(r, t + (b - t) * i / 3f), 1.dp.toPx()) }
                // frame + handles
                val white = Color.White
                drawRect(white, topLeft = Offset(l, t), size = Size(r - l, b - t), style = Stroke(2.dp.toPx()))
                val hl = 22.dp.toPx()
                val sw = 5.dp.toPx()
                // corner L-shapes
                fun corner(x: Float, y: Float, sx: Float, sy: Float) {
                    drawLine(white, Offset(x, y), Offset(x + sx * hl, y), strokeWidth = sw, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                    drawLine(white, Offset(x, y), Offset(x, y + sy * hl), strokeWidth = sw, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                }
                corner(l, t, 1f, 1f); corner(r, t, -1f, 1f); corner(l, b, 1f, -1f); corner(r, b, -1f, -1f)
                for (p in listOf(Offset((l + r) / 2, t), Offset((l + r) / 2, b), Offset(l, (t + b) / 2), Offset(r, (t + b) / 2))) { drawCircle(Color.White, 5.dp.toPx(), p); drawCircle(Color(0xFF17211C), 2.dp.toPx(), p) }
                drawRect(if (crop.angle != 0f) Color(0xFFFFD479) else Color.White.copy(alpha = 0.8f), topLeft = Offset(l + 8.dp.toPx(), t + 8.dp.toPx()), size = Size(86.dp.toPx(), 20.dp.toPx()), style = Stroke(1.dp.toPx()))
                drawContext.canvas.nativeCanvas.apply {
                    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = if (crop.angle != 0f) 0xFFFFD479.toInt() else android.graphics.Color.WHITE; textSize = 11.dp.toPx(); typeface = android.graphics.Typeface.DEFAULT_BOLD }
                    drawText("${(crop.width * original.width).roundToInt()} × ${(crop.height * original.height).roundToInt()}", l + 14.dp.toPx(), t + 22.dp.toPx(), paint)
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        MotivSlider(crop.angle, { crop = crop.copy(angle = it) }, "Выравнивание горизонта", "%+.1f°".format(crop.angle), palette = pal, range = -45f..45f, resetValue = 0f, ticks = 5)
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            PrimaryButton("90°", { vm.rotateOriginal90(); crop = CropTransform.FULL; ratioLabel = "Свободно" }, icon = Icons.Rounded.RotateRight, small = true, outlined = true, palette = pal)
            PrimaryButton("Сброс", { crop = CropTransform.FULL; ratioLabel = "Свободно" }, icon = Icons.Rounded.RestartAlt, small = true, outlined = true, palette = pal)
            Spacer(Modifier.weight(1f))
            PrimaryButton("Отмена", { onDone() }, small = true, outlined = true, palette = pal)
            PrimaryButton("Применить", { vm.applyCrop(crop); onDone() }, small = true, palette = pal, icon = Icons.Rounded.Check)
        }
    }
}
private var currentHandle: CropHandle = CropHandle.NONE

// -------------------------------------------------------------------------------------------------
// Export bottom sheet and AI chooser
// -------------------------------------------------------------------------------------------------
@Composable
private fun ExportSheet(state: EditorUiState, vm: EditorViewModel, pal: MotivPalette, format: ExportFormat, quality: Float, scale: Int, error: String?, onFormat: (ExportFormat) -> Unit, onQuality: (Float) -> Unit, onScale: (Int) -> Unit, onDismiss: () -> Unit, scope: kotlinx.coroutines.CoroutineScope, context: android.content.Context) {
    val original = state.original ?: return
    var localError by remember { mutableStateOf<String?>(null) }
    val outW = (original.width * state.crop.width * scale / 100f).roundToInt()
    val outH = (original.height * state.crop.height * scale / 100f).roundToInt()
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)).clickable { if (!state.exporting) onDismiss() })
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().heightIn(max = 520.dp).clip(RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)).background(pal.surface).navigationBarsPadding().padding(horizontal = 18.dp).verticalScroll(rememberScrollState())) {
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(40.dp).clip(RoundedCornerShape(13.dp)).background(pal.blueWash), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.IosShare, null, tint = pal.blue, modifier = Modifier.size(21.dp)) }
                Spacer(Modifier.width(10.dp)); Column(Modifier.weight(1f)) { Text("Экспорт кадра", color = pal.text, style = MaterialTheme.typography.titleLarge); Text("$outW × $outH px · без водяных знаков · оригинал не меняется", color = pal.muted, fontSize = 11.5.sp) }
                IconCircle(Icons.Rounded.Close, "Закрыть", { if (!state.exporting) onDismiss() }, palette = pal, container = pal.bg, tint = pal.text, border = true, size = 36.dp)
            }
            Spacer(Modifier.height(14.dp))
            Text("Формат", color = pal.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
            Row(Modifier.fillMaxWidth().padding(top = 7.dp), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                ExportFormat.entries.filter { isFormatSupported(it) }.forEach { f -> Pill(f.label, format == f, { onFormat(f) }, palette = pal, modifier = Modifier.weight(1f)) }
            }
            Text(when (format) { ExportFormat.PNG -> "PNG · без потерь, поддерживает прозрачность фона"; ExportFormat.JPEG -> "JPEG · универсально, прозрачные места станут бумажными"; ExportFormat.WEBP -> "WebP · компактный современный формат"; ExportFormat.HEIF -> "HEIF · эффективное сжатие на Android 9+" }, color = pal.muted, fontSize = 11.5.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 8.dp))
            if (format != ExportFormat.PNG) {
                MotivSlider(quality, { onQuality(it) }, "Качество", "${quality.roundToInt()}%", palette = pal, range = 50f..100f, resetValue = 94f, ticks = 5)
            }
            Text("Размер", color = pal.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp, modifier = Modifier.padding(top = 10.dp))
            Row(Modifier.fillMaxWidth().padding(top = 7.dp), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                listOf(100, 75, 50).forEach { p -> Pill(if (p == 100) "Оригинал" else "$p%", scale == p, { onScale(p) }, palette = pal, modifier = Modifier.weight(1f)) }
            }
            Row(Modifier.fillMaxWidth().padding(top = 9.dp).clip(RoundedCornerShape(14.dp)).background(pal.bg).padding(10.dp), verticalAlignment = Alignment.Top) {
                Icon(Icons.Rounded.Lock, null, tint = pal.success, modifier = Modifier.size(15.dp)); Spacer(Modifier.width(6.dp)); Text("Геоданные и EXIF не записываются. Файл создаётся на устройстве и попадает в Pictures/MOTIV.", color = pal.muted, fontSize = 11.sp, lineHeight = 15.sp)
            }
            (localError ?: error)?.let { Spacer(Modifier.height(8.dp)); Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(pal.warnBg).padding(10.dp)) { Text(it, color = pal.warnText, fontSize = 12.sp) } }
            Spacer(Modifier.height(11.dp))
            PrimaryButton(if (state.exporting) "Готовим экспорт…" else "Сохранить в галерею", {
                if (!state.exporting) scope.launch {
                    localError = null
                    val bmp = vm.renderExport(scale)
                    if (bmp == null) { localError = "Не удалось подготовить изображение. Попробуйте ещё раз."; return@launch }
                    val ok = withContext(Dispatchers.IO) { runCatching { saveBitmapToGallery(context, bmp, format, quality.roundToInt()) }.getOrDefault(false) }
                    bmp.recycle()
                    if (ok) { vm.registerExport(); vm.postMessage("Сохранено: Pictures/MOTIV (${format.label})"); onDismiss() } else localError = "Не удалось сохранить в галерею. Проверьте свободное место и разрешение."
                }
            }, icon = Icons.Rounded.Download, palette = pal, modifier = Modifier.fillMaxWidth(), enabled = !state.exporting)
            Spacer(Modifier.height(8.dp))
            PrimaryButton("Поделиться", {
                if (!state.exporting) scope.launch {
                    localError = null
                    val bmp = vm.renderExport(scale)
                    if (bmp == null) { localError = "Не удалось подготовить изображение."; return@launch }
                    val ok = withContext(Dispatchers.IO) { runCatching { shareBitmap(context, bmp, format, quality.roundToInt()) }.getOrDefault(false) }
                    bmp.recycle()
                    if (ok) { vm.registerExport(); onDismiss() } else localError = "На устройстве не нашлось приложения для отправки файла."
                }
            }, icon = Icons.Rounded.Share, palette = pal, modifier = Modifier.fillMaxWidth(), outlined = true, enabled = !state.exporting)
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun AiChooserDialog(state: EditorUiState, vm: EditorViewModel, pal: MotivPalette, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        MotivCard(palette = pal, color = pal.surface, border = pal.line, radius = 26, padding = PaddingValues(18.dp), modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(40.dp).clip(RoundedCornerShape(13.dp)).background(pal.blueWash), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.AutoAwesome, null, tint = pal.blue, modifier = Modifier.size(22.dp)) }
                Spacer(Modifier.width(10.dp)); Column(Modifier.weight(1f)) { Text("AI-инструменты", color = pal.text, style = MaterialTheme.typography.titleLarge); Text("Всё считается на устройстве", color = pal.success, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
                IconCircle(Icons.Rounded.Close, "Закрыть", onDismiss, palette = pal, container = pal.bg, tint = pal.text, border = true, size = 36.dp)
            }
            Spacer(Modifier.height(10.dp))
            AITool.entries.forEach { tool ->
                Row(Modifier.fillMaxWidth().padding(top = 6.dp).clip(RoundedCornerShape(16.dp)).background(pal.bg).border(1.dp, pal.line, RoundedCornerShape(16.dp)).clickable { onDismiss(); vm.openAiTool(tool) }.padding(11.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(36.dp).clip(RoundedCornerShape(12.dp)).background(pal.blueWash), contentAlignment = Alignment.Center) { Icon(aiIcon(tool), null, tint = pal.blue, modifier = Modifier.size(19.dp)) }
                    Spacer(Modifier.width(10.dp)); Column(Modifier.weight(1f)) { Text(tool.title, color = pal.text, fontWeight = FontWeight.Bold, fontSize = 13.5.sp); Text(tool.subtitle, color = pal.muted, fontSize = 11.sp, lineHeight = 15.sp) }
                    Icon(Icons.Rounded.ArrowForward, null, tint = pal.muted, modifier = Modifier.size(17.dp))
                }
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}
