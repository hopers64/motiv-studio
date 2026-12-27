package ru.motiv.studio.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.motiv.studio.domain.BackgroundEngine
import ru.motiv.studio.editor.EditorViewModel
import ru.motiv.studio.model.AITool
import ru.motiv.studio.model.BackgroundMode
import ru.motiv.studio.model.EditorMode
import ru.motiv.studio.model.EditorUiState
import ru.motiv.studio.model.FaceStatus
import ru.motiv.studio.ui.theme.MotivPalette
import kotlinx.coroutines.launch

@Composable
fun AiSheetOverlay(state: EditorUiState, vm: EditorViewModel, pal: MotivPalette) {
    val tool = state.aiTool ?: return
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val pickBackground = rememberPhotoPicker { bmp -> vm.setBackgroundCustom(bmp) }
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f)).clickable { vm.cancelAi() })
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().heightIn(max = 610.dp).clip(RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)).background(pal.surface).navigationBarsPadding().padding(horizontal = 18.dp)) {
            Spacer(Modifier.height(10.dp))
            Box(Modifier.align(Alignment.CenterHorizontally).width(42.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(pal.line))
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(42.dp).clip(RoundedCornerShape(14.dp)).background(pal.blueWash), contentAlignment = Alignment.Center) { Icon(aiIcon(tool), null, tint = pal.blue, modifier = Modifier.size(23.dp)) }
                Spacer(Modifier.width(11.dp))
                Column(Modifier.weight(1f)) {
                    Text(tool.title, color = pal.text, style = MaterialTheme.typography.titleLarge)
                    Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Rounded.Lock, null, tint = pal.success, modifier = Modifier.size(11.dp)); Spacer(Modifier.width(3.dp)); Text("на устройстве · без облака", color = pal.success, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold) }
                }
                IconCircle(Icons.Rounded.Close, "Закрыть", { vm.cancelAi() }, palette = pal, container = pal.bg, tint = pal.text, border = true, size = 36.dp)
            }
            Spacer(Modifier.height(12.dp))
            Column(Modifier.fillMaxWidth().weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                when (tool) {
                    AITool.BACKGROUND -> BackgroundSheetContent(state, vm, pal, pickBackground)
                    AITool.ENHANCE -> EnhanceSheetContent(state, vm, pal)
                    AITool.PORTRAIT -> PortraitSheetContent(state, vm, pal)
                    AITool.OCR -> OcrSheetContent(state, vm, pal) { text -> clipboard.setText(AnnotatedString(text)); vm.postMessage("Текст скопирован") }
                    AITool.UPSCALE -> UpscaleSheetContent(state, vm, pal)
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun LoadingBlock(title: String, pal: MotivPalette) {
    Column(Modifier.fillMaxWidth().padding(vertical = 26.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        CircularProgressIndicator(color = pal.blue, strokeWidth = 3.dp, modifier = Modifier.size(34.dp))
        Spacer(Modifier.height(12.dp))
        Text(title, color = pal.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
    }
}

@Composable
private fun ErrorBlock(text: String, pal: MotivPalette) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(pal.warnBg).padding(13.dp), verticalAlignment = Alignment.Top) {
        Icon(Icons.Rounded.Info, null, tint = pal.warnText, modifier = Modifier.size(19.dp)); Spacer(Modifier.width(8.dp))
        Text(text, color = pal.warnText, fontSize = 12.5.sp, lineHeight = 18.sp)
    }
}

@Composable
private fun SheetActions(pal: MotivPalette, cancelText: String = "Отмена", applyText: String = "Применить", enabled: Boolean = true, onCancel: () -> Unit, onApply: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
        PrimaryButton(cancelText, onCancel, modifier = Modifier.weight(0.8f), outlined = true, palette = pal)
        PrimaryButton(applyText, onApply, modifier = Modifier.weight(1.2f), palette = pal, enabled = enabled)
    }
}

@Composable
private fun BackgroundSheetContent(state: EditorUiState, vm: EditorViewModel, pal: MotivPalette, pickBackground: () -> Unit) {
    val preview = state.backgroundPreview
    if (state.aiBusy) {
        LoadingBlock("ML Kit выделяет человека на устройстве…", pal)
        Text("Модель работает локально. Это занимает несколько секунд.", color = pal.muted, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        return
    }
    if (preview != null) {
        Box(Modifier.fillMaxWidth().height(250.dp).clip(RoundedCornerShape(22.dp)).then(if (state.backgroundMode == BackgroundMode.REMOVE) Modifier.background(checkerboardBrush()) else Modifier.background(pal.bgDeep)).border(1.dp, pal.line, RoundedCornerShape(22.dp)), contentAlignment = Alignment.Center) {
            Image(preview.asImageBitmap(), null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
        }
    }
    state.aiError?.let { ErrorBlock(it, pal); Spacer(Modifier.height(10.dp)) }
    if (state.backgroundCutout != null) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp), modifier = Modifier.padding(top = 12.dp)) {
            itemsIndexed(BackgroundMode.entries) { _, mode -> Pill(mode.label, state.backgroundMode == mode, { vm.setBackgroundMode(mode) }, palette = pal) }
        }
        when (state.backgroundMode) {
            BackgroundMode.COLOR -> Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 11.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BackgroundEngine.colors.forEach { (name, color) ->
                    val selected = state.backgroundColor == color
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { vm.setBackgroundColor(BackgroundEngine.colors.indexOfFirst { it.second == color }) }) {
                        Box(Modifier.size(38.dp).clip(CircleShape).background(Color(color)).then(if (selected) Modifier.border(2.dp, pal.blue, CircleShape) else Modifier.border(1.dp, pal.line, CircleShape)))
                        Text(name, color = if (selected) pal.text else pal.muted, fontSize = 10.sp, modifier = Modifier.padding(top = 4.dp))
                    }
                }
            }
            BackgroundMode.GRADIENT -> LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 11.dp)) {
                itemsIndexed(BackgroundEngine.gradients) { index, (name, arr) ->
                    Row(Modifier.clip(RoundedCornerShape(50)).background(Brush.horizontalGradient(arr.map { Color(it) }.let { l -> if (l.size >= 3) listOf(l[0], l[1], l[2]) else l })).then(if (state.backgroundGradient == index) Modifier.border(2.dp, pal.blue, RoundedCornerShape(50)) else Modifier).clickable { vm.setBackgroundGradient(index) }.padding(horizontal = 12.dp, vertical = 8.dp)) { Text(name, color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.Bold) }
                }
            }
            BackgroundMode.BLUR -> MotivSlider(value = state.backgroundBlur.toFloat(), onValueChange = { vm.setBackgroundBlur(it.toInt()) }, label = "Глубина размытия", valueText = "${state.backgroundBlur}%", palette = pal, accent = pal.blue, modifier = Modifier.padding(top = 6.dp))
            BackgroundMode.IMAGE -> Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                PrimaryButton("Выбрать фон из галереи", pickBackground, icon = Icons.Rounded.PhotoLibrary, outlined = true, small = true, palette = pal)
                Spacer(Modifier.width(9.dp)); Text(if (state.backgroundCustom != null) "Фон выбран" else "второе фото", color = pal.muted, fontSize = 11.5.sp)
            }
            BackgroundMode.REMOVE -> Text("Фон станет прозрачным. Сохраните результат в PNG, чтобы прозрачность не потерялась.", color = pal.muted, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 10.dp))
        }
        Text("Background Lab лучше всего работает на людях: модель ML Kit обучена на портретах. Края волос могут требовать аккуратной силы размытия.", color = pal.muted, fontSize = 11.sp, lineHeight = 15.sp, modifier = Modifier.padding(top = 9.dp))
        SheetActions(pal, applyText = "Применить фон", onCancel = { vm.cancelAi() }, onApply = { vm.finishAi() })
    } else if (!state.aiBusy) {
        if (state.aiError == null) ErrorBlock("Выберите фото с человеком, чтобы попробовать Background Lab.", pal)
        SheetActions(pal, applyText = "Повторить", enabled = true, onCancel = { vm.cancelAi() }, onApply = { vm.openAiTool(AITool.BACKGROUND) })
    }
}

@Composable
private fun EnhanceSheetContent(state: EditorUiState, vm: EditorViewModel, pal: MotivPalette) {
    val suggestion = state.enhanceSuggestion
    if (suggestion == null) {
        if (state.aiBusy) LoadingBlock("Анализируем свет, цвет и детали…", pal) else ErrorBlock(state.aiError ?: "Не удалось проанализировать фото", pal)
        if (!state.aiBusy) SheetActions(pal, applyText = "Повторить", onCancel = { vm.cancelAi() }, onApply = { vm.openAiTool(AITool.ENHANCE) })
        return
    }
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(pal.bg).padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(36.dp).clip(RoundedCornerShape(12.dp)).background(pal.blueWash), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.AutoFixHigh, null, tint = pal.blue, modifier = Modifier.size(20.dp)) }
        Spacer(Modifier.width(10.dp)); Text(suggestion.summary, color = pal.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, lineHeight = 18.sp)
    }
    MotivSlider(value = state.enhanceStrength.toFloat(), onValueChange = { vm.setEnhanceStrength(it.toInt()) }, label = "Сила улучшения", valueText = "${state.enhanceStrength}%", palette = pal, modifier = Modifier.padding(top = 8.dp), accent = pal.blue)
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        listOf("Свет" to suggestion.exposure, "Контраст" to suggestion.contrast, "Цвет" to suggestion.saturation, "Резкость" to suggestion.sharpness).forEach { (name, value) ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) { Text((if (value >= 0) "+" else "") + "${value.toInt()}", color = pal.blue, fontSize = 13.sp, fontWeight = FontWeight.Bold); Text(name, color = pal.muted, fontSize = 10.5.sp) }
        }
    }
    Text("Smart Enhance — адаптивный вычислительный конвейер: гистограмма, баланс белого, локальный контраст, бережная резкость и шумоподавление. Это не генеративная сеть.", color = pal.muted, fontSize = 11.sp, lineHeight = 15.sp, modifier = Modifier.padding(top = 11.dp))
    SheetActions(pal, applyText = "Оставить улучшение", onCancel = { vm.cancelAi() }, onApply = { vm.finishAi() })
}

@Composable
private fun PortraitSheetContent(state: EditorUiState, vm: EditorViewModel, pal: MotivPalette) {
    when {
        state.faceStatus == FaceStatus.LOADING || state.aiBusy -> {
            LoadingBlock("Ищем лицо и анализируем освещение…", pal)
            Text("Совет: держите кадр крупнее, лицо — в фокусе.", color = pal.muted, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        }
        state.aiError != null -> { ErrorBlock(state.aiError, pal); SheetActions(pal, applyText = "Повторить", onCancel = { vm.cancelAi() }, onApply = { vm.openAiTool(AITool.PORTRAIT) }) }
        state.portraitSuggested == null -> { LoadingBlock("Анализируем портрет…", pal) }
        else -> {
            Text("Персональные рекомендации", color = pal.text, style = MaterialTheme.typography.titleMedium)
            Text("Основаны на яркости, блеске и текстуре кожи именно этого фото. Всё можно поправить вручную.", color = pal.muted, fontSize = 11.5.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 3.dp, bottom = 8.dp))
            state.portraitAdvice.forEachIndexed { index, advice ->
                Row(Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(RoundedCornerShape(16.dp)).background(pal.bg).padding(11.dp), verticalAlignment = Alignment.Top) {
                    Box(Modifier.size(30.dp).clip(RoundedCornerShape(10.dp)).background(pal.blueWash), contentAlignment = Alignment.Center) { Icon(when (index % 4) { 0 -> Icons.Rounded.FaceRetouchingNatural; 1 -> Icons.Rounded.WbSunny; 2 -> Icons.Rounded.Brush; else -> Icons.Rounded.AutoAwesome }, null, tint = pal.blue, modifier = Modifier.size(16.dp)) }
                    Spacer(Modifier.width(9.dp)); Column { Text(advice.title, color = pal.text, fontWeight = FontWeight.SemiBold, fontSize = 13.sp); Text(advice.detail, color = pal.muted, fontSize = 11.5.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 2.dp)) }
                }
            }
            Text("«Применить» добавит рекомендованные значения к текущей ретуши и не тронет ваши ручные штрихи.", color = pal.muted, fontSize = 11.sp, lineHeight = 15.sp, modifier = Modifier.padding(top = 2.dp))
            SheetActions(pal, applyText = "Применить рекомендации", enabled = state.portraitSuggested != null, onCancel = { vm.cancelAi() }, onApply = { vm.applyPortraitAdvice() })
        }
    }
}

@Composable
private fun OcrSheetContent(state: EditorUiState, vm: EditorViewModel, pal: MotivPalette, onCopy: (String) -> Unit) {
    if (state.aiBusy) {
        LoadingBlock("Читаем текст на фото…", pal)
        Text("Tesseract 4 · русский + английский · встроенные модели, без интернета.", color = pal.muted, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        return
    }
    if (!state.ocrDone) {
        ErrorBlock(state.aiError ?: "Не удалось распознать текст", pal)
        SheetActions(pal, applyText = "Повторить", onCancel = { vm.cancelAi() }, onApply = { vm.openAiTool(AITool.OCR) })
        return
    }
    if (state.ocrLines.isEmpty()) {
        ErrorBlock(state.aiError ?: "Текст не найден. Попробуйте фото чётче и крупнее.", pal)
        SheetActions(pal, applyText = "Повторить", onCancel = { vm.cancelAi() }, onApply = { vm.openAiTool(AITool.OCR) })
        return
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("Распознано строк: ${state.ocrLines.size}", color = pal.text, fontWeight = FontWeight.Bold, fontSize = 13.5.sp, modifier = Modifier.weight(1f))
        PrimaryButton("Копировать всё", { onCopy(state.ocrText) }, icon = Icons.Rounded.ContentCopy, small = true, outlined = true, palette = pal)
    }
    SelectionContainer {
        Column(Modifier.fillMaxWidth().padding(top = 9.dp).heightIn(max = 190.dp).verticalScroll(rememberScrollState()).clip(RoundedCornerShape(18.dp)).background(pal.bg).border(1.dp, pal.line, RoundedCornerShape(18.dp)).padding(13.dp)) {
            Text(state.ocrText, color = pal.text, fontSize = 13.5.sp, lineHeight = 20.sp)
        }
    }
    Text("Выделите фрагмент пальцем и скопируйте или превратите весь текст в редактируемый слой на фото.", color = pal.muted, fontSize = 11.5.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 8.dp))
    SheetActions(pal, cancelText = "Закрыть", applyText = "Текстом на фото", onCancel = { vm.cancelAi() }, onApply = { vm.addOcrAsLayer() })
}

@Composable
private fun UpscaleSheetContent(state: EditorUiState, vm: EditorViewModel, pal: MotivPalette) {
    if (state.aiBusy) {
        Text("AI Upscale · Real-ESRGAN x4v3 → 2×", color = pal.text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        Spacer(Modifier.height(10.dp))
        LinearProgressIndicator(progress = { state.upscaleProgress }, modifier = Modifier.fillMaxWidth().height(9.dp).clip(RoundedCornerShape(6.dp)), color = pal.blue, trackColor = pal.blueWash)
        Text("Обработано ${(state.upscaleProgress * 100).toInt()}% · инференс на CPU телефона", color = pal.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 9.dp))
        Spacer(Modifier.height(10.dp))
        ErrorBlock("Это самая тяжёлая AI-операция. Не сворачивайте приложение и держите телефон подключённым к зарядке. Большие фото масштабируются до 1280 px по длинной стороне перед инференсом; возможны нагрев и задержка.", pal)
        PrimaryButton("Отменить", { vm.cancelAi() }, outlined = true, palette = pal, modifier = Modifier.fillMaxWidth().padding(top = 11.dp))
        return
    }
    if (state.aiError != null && state.upscaleResult == null) {
        ErrorBlock(state.aiError, pal)
        SheetActions(pal, applyText = "Повторить", onCancel = { vm.cancelAi() }, onApply = { vm.openAiTool(AITool.UPSCALE) })
        return
    }
    val result = state.upscaleResult
    if (result == null) { LoadingBlock("Готовим модель…", pal); return }
    Box(Modifier.fillMaxWidth().height(220.dp).clip(RoundedCornerShape(22.dp)).background(pal.bgDeep).border(1.dp, pal.line, RoundedCornerShape(22.dp))) { Image(result.asImageBitmap(), null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
    Text("Результат: ${result.width} × ${result.height} px", color = pal.text, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.padding(top = 11.dp))
    Text("Real-ESRGAN general x4v3 (BSD-3-Clause) · 3,5 МБ модель в APK · 4× инференс → деликатный даунсэмпл до 2×. Детали восстанавливаются локально; исходное фото до 1280 px по длинной стороне. «Отмена» вернёт исходник.", color = pal.muted, fontSize = 11.5.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 4.dp))
    SheetActions(pal, applyText = "Применить 2×", onCancel = { vm.cancelAi() }, onApply = { vm.finishAi() })
}
