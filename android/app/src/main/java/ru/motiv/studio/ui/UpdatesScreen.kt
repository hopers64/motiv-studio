package ru.motiv.studio.ui

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.motiv.studio.BuildConfig
import ru.motiv.studio.editor.EditorViewModel
import ru.motiv.studio.model.EditorUiState
import ru.motiv.studio.model.UpdateStatus
import ru.motiv.studio.ui.theme.BlueDark
import ru.motiv.studio.ui.theme.BlueWash
import ru.motiv.studio.ui.theme.Butter
import ru.motiv.studio.ui.theme.Ink
import ru.motiv.studio.ui.theme.InkSoft
import ru.motiv.studio.ui.theme.MotivBlue
import ru.motiv.studio.ui.theme.Muted
import ru.motiv.studio.ui.theme.Paper
import ru.motiv.studio.ui.theme.PaperDeep
import ru.motiv.studio.ui.theme.Success
import ru.motiv.studio.ui.theme.Surface
import ru.motiv.studio.ui.theme.Tangerine
import ru.motiv.studio.updater.ApkUpdater
import ru.motiv.studio.updater.UpdateRepository
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private val ErrRed = Color(0xFFB92B32)
private val ErrWash = Color(0xFFFDECEC)
private val OkWash = Color(0xFFE3F4E9)

/**
 * Update Centre: check, read release notes, download with progress, verify
 * SHA-256 and hand the file to Android's package installer. Installing an
 * update always requires the user's confirmation in the system dialog.
 */
@Composable
fun UpdatesScreen(state: EditorUiState, viewModel: EditorViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var downloadedFile by remember { mutableStateOf<File?>(null) }
    val info = state.updateInfo
    val isFresh = info != null && UpdateRepository.isNewer(info.versionCode, BuildConfig.VERSION_CODE)
    val busy = state.updateStatus == UpdateStatus.DOWNLOADING || state.updateStatus == UpdateStatus.VERIFYING || state.updateStatus == UpdateStatus.CHECKING

    val startDownload: () -> Unit = {
        val target = state.updateInfo
        if (target != null && state.updateStatus != UpdateStatus.DOWNLOADING && state.updateStatus != UpdateStatus.VERIFYING) {
            scope.launch {
                try {
                    viewModel.updateDownloadStarted()
                    val file = withContext(Dispatchers.IO) {
                        ApkUpdater.download(context, target) { percent -> viewModel.updateDownloadProgress(percent) }
                    }
                    viewModel.updateVerifying()
                    downloadedFile = file
                    viewModel.updateReady()
                    ApkUpdater.install(context, file)
                } catch (error: Throwable) {
                    viewModel.updateFailed(error.message ?: "Не удалось скачать обновление")
                }
            }
        }
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (ApkUpdater.canRequestInstall(context)) startDownload()
        else viewModel.postMessage("Разрешите установку обновлений для МОТИВа и нажмите кнопку ещё раз.")
    }
    fun beginDownload() {
        if (!ApkUpdater.canRequestInstall(context)) {
            val intent = ApkUpdater.installPermissionIntent(context)
            if (intent != null) {
                runCatching { permissionLauncher.launch(intent) }
                    .onFailure { viewModel.postMessage("Не удалось открыть настройки разрешений. Разрешите установку из неизвестных источников вручную.") }
            } else startDownload()
        } else startDownload()
    }
    fun openInstallerAgain() {
        val file = downloadedFile
        if (file != null && file.exists()) {
            runCatching { ApkUpdater.install(context, file) }.onFailure { viewModel.postMessage("Не удалось открыть установщик: ${it.message}") }
        } else startDownload()
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(18.dp))
        Text("Обновления", color = Ink, style = MaterialTheme.typography.displaySmall)
        Text("Новая версия — прямо из приложения: проверим, скачаем, сверим контрольную сумму и откроем системный установщик.", color = InkSoft, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 8.dp))
        Spacer(Modifier.height(16.dp))

        // Current version hero.
        Surface(shape = RoundedCornerShape(30.dp), color = Ink, modifier = Modifier.fillMaxWidth()) {
            Box(Modifier.fillMaxWidth().padding(18.dp)) {
                Box(Modifier.align(Alignment.TopEnd).size(104.dp).clip(CircleShape).background(Butter.copy(alpha = 0.12f)))
                Box(Modifier.align(Alignment.TopEnd).padding(top = 20.dp, end = 24.dp).size(38.dp).clip(CircleShape).background(Tangerine.copy(alpha = 0.65f)))
                Column {
                    Surface(shape = CircleShape, color = Paper.copy(alpha = 0.1f)) {
                        Text("МОТИВ ДЛЯ ANDROID", color = Butter, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
                    }
                    Spacer(Modifier.height(22.dp))
                    Text("Версия ${BuildConfig.VERSION_NAME}", color = Color.White, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black)
                    Text("Сборка ${BuildConfig.VERSION_CODE} · стабильный канал", color = Color.White.copy(alpha = 0.64f), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 4.dp))
                    Spacer(Modifier.height(14.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(Modifier.size(7.dp).clip(CircleShape).background(if (isFresh) Tangerine else Color(0xFF7FE0A5)))
                        Text(statusLine(state, isFresh), color = Color.White.copy(alpha = 0.86f), style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        when (state.updateStatus) {
            UpdateStatus.AVAILABLE, UpdateStatus.READY -> {
                val ready = state.updateStatus == UpdateStatus.READY
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = if (ready) OkWash else BlueWash,
                    border = BorderStroke(1.dp, if (ready) Success.copy(alpha = 0.25f) else MotivBlue.copy(alpha = 0.2f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                            Box(Modifier.size(42.dp).clip(RoundedCornerShape(14.dp)).background(if (ready) Color.White.copy(alpha = 0.7f) else MotivBlue), contentAlignment = Alignment.Center) {
                                MotivGlyph(if (ready) Glyph.CHECK else Glyph.DOWNLOAD, color = if (ready) Success else Color.White, size = 23.dp)
                            }
                            Column(Modifier.weight(1f)) {
                                Text(if (ready) "Обновление готово" else "Доступно обновление", color = if (ready) Success else BlueDark, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                Text("Версия ${info?.versionName ?: "—"}", color = Ink, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black)
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        if (info != null) {
                            Text("${formatDate(info.releasedAt)} · ${formatSize(info.sizeBytes)} · ${if (info.mandatory) "обязательное" else "рекомендуемое"}", color = Muted, style = MaterialTheme.typography.labelMedium)
                            if (info.notes.isNotEmpty()) {
                                Spacer(Modifier.height(12.dp))
                                Surface(shape = RoundedCornerShape(18.dp), color = Surface.copy(alpha = 0.74f), modifier = Modifier.fillMaxWidth()) {
                                    Column(Modifier.padding(horizontal = 13.dp, vertical = 11.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                        Text("Что нового", color = Ink, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        info.notes.forEach { note ->
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Box(Modifier.padding(top = 7.dp).size(5.dp).clip(CircleShape).background(if (ready) Success else MotivBlue))
                                                Text(note, color = InkSoft, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        if (ready) {
                            Text("Файл скачан и проверен по SHA-256. Установщик Android уже открыт — подтвердите установку в системном окне. После обновления приложение запустится заново.", color = InkSoft, style = MaterialTheme.typography.bodyMedium)
                            Spacer(Modifier.height(14.dp))
                            Button(
                                onClick = { openInstallerAgain() }, shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(containerColor = Success, contentColor = Color.White),
                                elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp), modifier = Modifier.fillMaxWidth().height(52.dp)
                            ) {
                                MotivGlyph(Glyph.DOWNLOAD, color = Color.White, size = 21.dp)
                                Spacer(Modifier.width(9.dp))
                                Text("Открыть установщик ещё раз", style = MaterialTheme.typography.titleMedium)
                            }
                        } else {
                            Button(
                                onClick = { beginDownload() }, enabled = !busy && info != null, shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(containerColor = MotivBlue, contentColor = Color.White, disabledContainerColor = MotivBlue.copy(alpha = 0.4f), disabledContentColor = Color.White),
                                elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp), modifier = Modifier.fillMaxWidth().height(54.dp)
                            ) {
                                MotivGlyph(Glyph.DOWNLOAD, color = Color.White, size = 22.dp)
                                Spacer(Modifier.width(9.dp))
                                Text("Скачать и установить", style = MaterialTheme.typography.titleMedium)
                            }
                            Text("Android попросит разрешить установку из этого приложения и покажет системное подтверждение. Мы не устанавливаем APK молча.", color = Muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 9.dp))
                        }
                    }
                }
            }
            UpdateStatus.DOWNLOADING, UpdateStatus.VERIFYING -> {
                val percent = (state.updateProgress * 100f).roundToInt().coerceIn(0, 100)
                Surface(shape = RoundedCornerShape(26.dp), color = BlueWash, border = BorderStroke(1.dp, MotivBlue.copy(alpha = 0.2f)), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CircularProgressIndicator(color = MotivBlue, strokeWidth = 3.dp, modifier = Modifier.size(28.dp))
                            Column {
                                Text(if (state.updateStatus == UpdateStatus.DOWNLOADING) "Скачиваем обновление" else "Проверяем SHA-256", color = Ink, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                Text(if (state.updateStatus == UpdateStatus.DOWNLOADING) "Версия ${info?.versionName ?: "—"} · $percent%" else "Файл загружен, сверяем контрольную сумму…", color = Muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 2.dp))
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                        LinearProgressIndicator(
                            progress = { if (state.updateStatus == UpdateStatus.VERIFYING) 1f else state.updateProgress },
                            color = MotivBlue, trackColor = Color.White.copy(alpha = 0.72f),
                            modifier = Modifier.fillMaxWidth().height(9.dp).clip(CircleShape)
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(if (state.updateStatus == UpdateStatus.DOWNLOADING) "Не закрывайте приложение. Файл сохраняется в приватную папку обновлений, поэтому другие приложения его не видят." else "Подпись файла — SHA-256 из манифеста обновлений. Несовпавший файл будет удалён и не попадёт в установщик.", color = InkSoft, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            UpdateStatus.ERROR -> {
                val downloadError = info != null && isFresh
                Surface(shape = RoundedCornerShape(26.dp), color = ErrWash, border = BorderStroke(1.dp, ErrRed.copy(alpha = 0.18f)), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                            Box(Modifier.size(40.dp).clip(RoundedCornerShape(13.dp)).background(Color.White.copy(alpha = 0.7f)), contentAlignment = Alignment.Center) { MotivGlyph(Glyph.CLOSE, color = ErrRed, size = 22.dp) }
                            Column(Modifier.weight(1f)) {
                                Text(if (downloadError) "Загрузка не удалась" else "Не удалось проверить обновления", color = ErrRed, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(state.updateError ?: "Проверьте соединение с интернетом", color = InkSoft, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 2.dp))
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        Button(
                            onClick = { if (downloadError) beginDownload() else viewModel.checkForUpdates() },
                            enabled = !busy, shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = Ink, contentColor = Paper), elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                            modifier = Modifier.fillMaxWidth().height(50.dp)
                        ) {
                            MotivGlyph(Glyph.UPDATE, color = Paper, size = 20.dp)
                            Spacer(Modifier.width(8.dp))
                            Text(if (downloadError) "Повторить загрузку" else "Проверить снова", style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
            }
            else -> {
                // IDLE, CHECKING or UP_TO_DATE
                Surface(shape = RoundedCornerShape(26.dp), color = if (state.updateStatus == UpdateStatus.UP_TO_DATE) OkWash else BlueWash, border = BorderStroke(1.dp, (if (state.updateStatus == UpdateStatus.UP_TO_DATE) Success else MotivBlue).copy(alpha = 0.2f)), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (state.updateStatus == UpdateStatus.UP_TO_DATE) {
                                Box(Modifier.size(42.dp).clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.7f)), contentAlignment = Alignment.Center) { MotivGlyph(Glyph.CHECK, color = Success, size = 23.dp) }
                            } else CircularProgressIndicator(color = MotivBlue, strokeWidth = 3.dp, modifier = Modifier.size(30.dp))
                            Column(Modifier.weight(1f)) {
                                Text(if (state.updateStatus == UpdateStatus.UP_TO_DATE) "У вас последняя версия" else "Проверяем обновления…", color = Ink, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                Text(
                                    if (state.updateStatus == UpdateStatus.UP_TO_DATE) "Версия ${BuildConfig.VERSION_NAME} · проверено ${state.updateCheckedAt?.let { SimpleDateFormat("HH:mm", Locale("ru")).format(Date(it)) } ?: "только что"}"
                                    else "Смотрим манифест версии — обычно это пара секунд",
                                    color = Muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 2.dp)
                                )
                            }
                        }
                        if (state.updateStatus == UpdateStatus.UP_TO_DATE) {
                            Spacer(Modifier.height(14.dp))
                            OutlinedButton(
                                onClick = { viewModel.checkForUpdates() }, shape = CircleShape, border = BorderStroke(1.2.dp, Success.copy(alpha = 0.36f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Success), modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                MotivGlyph(Glyph.UPDATE, color = Success, size = 20.dp)
                                Spacer(Modifier.width(8.dp))
                                Text("Проверить обновления", style = MaterialTheme.typography.titleMedium)
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(20.dp))
        Text("Как это работает", color = Ink, style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(10.dp))
        Surface(shape = RoundedCornerShape(26.dp), color = Surface, border = BorderStroke(1.dp, Color(0xFFE4E6DD)), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                UpdateStep("1", "Проверка версии", "Приложение читает небольшой манифест обновлений на сайте МОТИВа. Без аккаунта и без идентификатора устройства.")
                UpdateStep("2", "Загрузка и SHA-256", "APK скачивается по HTTPS во внутреннюю папку приложения. Контрольная сумма сверяется с манифестом до установки.")
                UpdateStep("3", "Системный установщик", "Android сам показывает подтверждение и заменяет старую версию. Данные приложения при этом сохраняются.")
            }
        }
        Spacer(Modifier.height(14.dp))
        Surface(shape = RoundedCornerShape(24.dp), color = Ink, modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(16.dp)) {
                Box(Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(Butter), contentAlignment = Alignment.Center) { MotivGlyph(Glyph.SHIELD, color = Ink, size = 22.dp) }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Только обновления выходят в сеть", color = Paper, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text("Проверка версии и загрузка APK идут через интернет. Фото, видео, ретушь и проекты обрабатываются только на устройстве.", color = Paper.copy(alpha = 0.68f), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 3.dp))
                }
            }
        }
        Spacer(Modifier.height(20.dp))
        Text("Текущая сборка: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) · ${if (BuildConfig.DEBUG) "debug APK" else "release"}", color = Muted, style = MaterialTheme.typography.labelSmall, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(22.dp))
    }
}

private fun statusLine(state: EditorUiState, isFresh: Boolean): String {
    return when (state.updateStatus) {
        UpdateStatus.CHECKING, UpdateStatus.IDLE -> "Проверяем наличие новой версии…"
        UpdateStatus.UP_TO_DATE -> "Последняя доступная версия установлена"
        UpdateStatus.AVAILABLE -> "Доступна новая версия ${state.updateInfo?.versionName ?: ""}"
        UpdateStatus.DOWNLOADING -> "Загружаем ${((state.updateProgress * 100).roundToInt())}%"
        UpdateStatus.VERIFYING -> "Проверяем контрольную сумму…"
        UpdateStatus.READY -> "Готово к установке — откройте системный установщик"
        UpdateStatus.ERROR -> if (isFresh) "Не удалось скачать обновление" else "Нет связи с сервером обновлений"
    }
}

@Composable
private fun UpdateStep(number: String, title: String, text: String) {
    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(11.dp)) {
        Box(Modifier.size(30.dp).clip(CircleShape).background(BlueWash), contentAlignment = Alignment.Center) {
            Text(number, color = BlueDark, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Black)
        }
        Column(Modifier.weight(1f)) {
            Text(title, color = Ink, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(text, color = Muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 2.dp))
        }
    }
}

private fun formatDate(raw: String): String {
    if (raw.isBlank()) return "дата не указана"
    return runCatching {
        val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val formatted = SimpleDateFormat("d MMMM yyyy", Locale("ru")).format(parser.parse(raw) ?: Date())
        "вышла $formatted"
    }.getOrDefault(raw)
}

private fun formatSize(bytes: Long): String {
    if (bytes <= 0L) return "размер уточняется"
    return String.format(Locale("ru"), "%.1f МБ", bytes / (1024.0 * 1024.0))
}
