package ru.motiv.studio.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.motiv.studio.BuildConfig
import ru.motiv.studio.editor.EditorViewModel
import ru.motiv.studio.model.*
import ru.motiv.studio.ui.theme.Butter
import ru.motiv.studio.ui.theme.GraphiteButter
import ru.motiv.studio.ui.theme.GraphitePalette
import ru.motiv.studio.ui.theme.MotivPalette

@Composable
fun AiStudioScreen(state: EditorUiState, vm: EditorViewModel, pal: MotivPalette) {
    var pendingTool by remember { mutableStateOf(AITool.ENHANCE) }
    val pick = rememberPhotoPicker { bitmap -> vm.openPhoto(bitmap, EditorMode.RETOUCH, pendingTool) }
    SubScreen(pal, title = null, onBack = { vm.goBack() }) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Spacer(Modifier.height(8.dp))
            Text("AI-студия", color = pal.text, style = MaterialTheme.typography.displaySmall)
            Text("Настоящие модели. Ноль облака.\nФото обрабатывается только на вашем телефоне.", color = pal.muted, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 6.dp))
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Brush.linearGradient(listOf(Color(0xFF17211C), Color(0xFF233C55)))).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).clip(RoundedCornerShape(15.dp)).background(pal.butter), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.AutoAwesome, null, tint = Color(0xFF111A16), modifier = Modifier.size(24.dp)) }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Выберите фото — AI сделает остальное", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.5.sp)
                    Text("Анализ и обработка занимают секунды и работают офлайн", color = Color.White.copy(alpha = 0.62f), fontSize = 11.5.sp)
                }
            }
            Spacer(Modifier.height(14.dp))
            AITool.entries.forEach { tool ->
                val highlight = tool == AITool.ENHANCE
                Row(Modifier.fillMaxWidth().padding(bottom = 10.dp).clip(RoundedCornerShape(22.dp)).background(if (highlight) Color(0xFFFFF7E3) else pal.surface).border(1.dp, if (highlight) Color(0xFFF2DCA3) else pal.line, RoundedCornerShape(22.dp)).clickable { pendingTool = tool; pick() }.padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(46.dp).clip(RoundedCornerShape(15.dp)).background(if (highlight) Color.White else pal.blueWash), contentAlignment = Alignment.Center) { Icon(aiIcon(tool), null, tint = if (highlight) Color(0xFF9A6B00) else pal.blue, modifier = Modifier.size(25.dp)) }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(tool.title, color = if (highlight) Color(0xFF2A2008) else pal.text, fontWeight = FontWeight.Bold, fontSize = 15.5.sp)
                            if (highlight) { Spacer(Modifier.width(7.dp)); Box(Modifier.clip(RoundedCornerShape(50)).background(Color(0xFFF7E77A)).padding(horizontal = 6.dp, vertical = 2.dp)) { Text("SMART", color = Color(0xFF3B3000), fontSize = 8.sp, fontWeight = FontWeight.Black, letterSpacing = 0.7.sp) } }
                        }
                        Text(tool.subtitle, color = if (highlight) Color(0xFF6A5C37) else pal.muted, fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 2.dp))
                    }
                    Icon(Icons.Rounded.ArrowForward, null, tint = if (highlight) Color(0xFF9A6B00) else pal.muted, modifier = Modifier.size(18.dp))
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 4.dp).clip(RoundedCornerShape(20.dp)).background(pal.surface).border(1.dp, pal.line, RoundedCornerShape(20.dp)).padding(14.dp), verticalAlignment = Alignment.Top) {
                Icon(Icons.Rounded.Shield, null, tint = pal.success, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(9.dp))
                Column { Text("Ни одного сетевого запроса с фото", color = pal.text, fontWeight = FontWeight.Bold, fontSize = 13.sp); Text("ML Kit Selfie Segmentation · интеллектуальный анализ · Tesseract OCR (rus/eng) · Real-ESRGAN x4v3 TFLite (3,5 МБ) встроены в приложение. Обработка — на CPU телефона. Скорость апскейла зависит от устройства.", color = pal.muted, fontSize = 11.5.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 3.dp)) }
            }
            Spacer(Modifier.height(22.dp))
        }
    }
}

@Composable
private fun SettingSwitch(title: String, subtitle: String, checked: Boolean, pal: MotivPalette, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) { Text(title, color = pal.text, fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp); Text(subtitle, color = pal.muted, fontSize = 12.sp, lineHeight = 16.sp) }
        Spacer(Modifier.width(10.dp))
        Switch(checked = checked, onCheckedChange = onChange, colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = pal.blue, uncheckedThumbColor = pal.muted, uncheckedTrackColor = pal.surfaceHigh, uncheckedBorderColor = pal.line))
    }
}

@Composable
private fun SettingsCard(title: String, pal: MotivPalette, content: @Composable ColumnScope.() -> Unit) {
    Text(title.uppercase(), color = pal.muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp, modifier = Modifier.padding(top = 18.dp, bottom = 7.dp, start = 4.dp))
    MotivCard(palette = pal, modifier = Modifier.fillMaxWidth(), padding = PaddingValues(horizontal = 15.dp, vertical = 5.dp), content = content)
}

@Composable
fun SettingsScreen(state: EditorUiState, vm: EditorViewModel, pal: MotivPalette) {
    val s = state.settings
    val storage = remember(state.works, s) { vm.storageUsageMb() }
    SubScreen(pal, "Настройки", "Приложение, редактор и приватность", onBack = { vm.goBack() }) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            SettingsCard("Оформление", pal) {
                Text("Тема", color = pal.text, fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp, modifier = Modifier.padding(top = 10.dp))
                ThemeMode.entries.forEach { mode ->
                    val selected = s.themeMode == mode
                    Row(Modifier.fillMaxWidth().padding(top = 7.dp).clip(RoundedCornerShape(15.dp)).background(if (selected) pal.blueWash else pal.bg).border(1.dp, if (selected) pal.blue.copy(alpha = 0.6f) else pal.line, RoundedCornerShape(15.dp)).clickable { vm.setThemeMode(mode) }.padding(11.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(when (mode) { ThemeMode.HYBRID -> Icons.Rounded.Contrast; ThemeMode.DARK -> Icons.Rounded.DarkMode; ThemeMode.LIGHT -> Icons.Rounded.LightMode }, null, tint = if (selected) pal.blue else pal.muted, modifier = Modifier.size(19.dp))
                        Spacer(Modifier.width(9.dp)); Column(Modifier.weight(1f)) { Text(mode.label, color = pal.text, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp); Text(when (mode) { ThemeMode.HYBRID -> "Светлая главная · графитовый редактор"; ThemeMode.DARK -> "Все экраны тёмные"; ThemeMode.LIGHT -> "Все экраны светлые" }, color = pal.muted, fontSize = 11.sp) }
                        if (selected) Icon(Icons.Rounded.CheckCircle, null, tint = pal.blue, modifier = Modifier.size(19.dp))
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 10.dp)) {
                    Column(Modifier.weight(1f)) { Text("Язык интерфейса", color = pal.text, fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp); Text("Русский · English готовится в следующем обновлении", color = pal.muted, fontSize = 11.5.sp) }
                    Pill("RU", true, {}, palette = pal)
                }
            }
            SettingsCard("Редактор", pal) {
                SettingSwitch("Тактильный отклик", "Мягкая вибрация на ползунках и ключевых действиях", s.haptics, pal, vm::setHaptics)
                SettingSwitch("Подсказка «проведите»", "Анимированный палец на первом открытии ползунков", s.sliderHints, pal, vm::setSliderHints)
                SettingSwitch("Сетка по умолчанию", "Правило третей при открытии кадрирования", s.gridDefault, pal, vm::setGridDefault)
                SettingSwitch("Сохранять оригинал", "Исходник остаётся в приватной папке проекта для отмены и повторного экспорта", s.saveOriginals, pal, vm::setSaveOriginals)
            }
            SettingsCard("Экспорт по умолчанию", pal) {
                Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    ExportFormat.entries.filter { isFormatSupported(it) }.forEach { f -> Pill(f.label, s.defaultExportFormat == f, { vm.setDefaultExportFormat(f) }, palette = pal, modifier = Modifier.weight(1f)) }
                }
                Text("PNG сохраняет прозрачность. JPEG — универсальный. WebP компактнее. HEIF доступен на Android 9+.", color = pal.muted, fontSize = 11.5.sp, lineHeight = 16.sp, modifier = Modifier.padding(bottom = 10.dp))
            }
            SettingsCard("Хранилище", pal) {
                Row(Modifier.fillMaxWidth().padding(vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(36.dp).clip(RoundedCornerShape(12.dp)).background(pal.blueWash), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Storage, null, tint = pal.blue, modifier = Modifier.size(19.dp)) }
                    Spacer(Modifier.width(10.dp)); Column(Modifier.weight(1f)) { Text("Проекты и исходники", color = pal.text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp); Text("Занято ${"%.1f".format(storage)} МБ · ${state.works.size} проектов", color = pal.muted, fontSize = 11.5.sp) }
                }
                Text("Удаление проектов — только вручную в «Моих работах». Кэш OCR и превью очищается системой автоматически.", color = pal.muted, fontSize = 11.5.sp, lineHeight = 16.sp, modifier = Modifier.padding(bottom = 11.dp))
            }
            SettingsCard("Обновления", pal) {
                SettingSwitch("Проверять при запуске", "Приложение читает только публичный манифест версии на сайте МОТИВа", s.autoCheckUpdates, pal, vm::setAutoCheckUpdates)
                Row(Modifier.fillMaxWidth().clickable { vm.checkForUpdates() }.padding(vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Text("Проверить сейчас", color = pal.text, fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp); Text("Установлено ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})", color = pal.muted, fontSize = 12.sp) }
                    Icon(Icons.Rounded.Refresh, null, tint = pal.blue)
                }
            }
            SettingsCard("Приватность и обучение", pal) {
                Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.Top) {
                    Icon(Icons.Rounded.Shield, null, tint = pal.success, modifier = Modifier.size(20.dp)); Spacer(Modifier.width(9.dp))
                    Text("Фото, маски, точки лица и тексты не покидают устройство. Интернет используется только для проверки обновлений и загрузки APK. Облачных аккаунтов и рекламных SDK нет.", color = pal.muted, fontSize = 12.sp, lineHeight = 17.sp)
                }
                Row(Modifier.fillMaxWidth().clickable { vm.resetOnboarding() }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Text("Снова показать подсказки", color = pal.text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp); Text("Анимированные подсказки ползунков и обучение", color = pal.muted, fontSize = 11.5.sp) }
                    Icon(Icons.Rounded.Replay, null, tint = pal.blue, modifier = Modifier.size(19.dp))
                }
                Row(Modifier.fillMaxWidth().clickable { vm.openScreen(AppScreen.ABOUT) }.padding(top = 6.dp, bottom = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("О приложении и лицензиях", color = pal.text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, modifier = Modifier.weight(1f))
                    Icon(Icons.Rounded.ChevronRight, null, tint = pal.muted)
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
