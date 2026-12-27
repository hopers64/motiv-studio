package ru.motiv.studio.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.motiv.studio.BuildConfig
import ru.motiv.studio.editor.EditorViewModel
import ru.motiv.studio.model.EditorUiState
import ru.motiv.studio.model.UpdateStatus
import ru.motiv.studio.ui.theme.Butter
import ru.motiv.studio.ui.theme.MotivPalette
import ru.motiv.studio.updater.ApkUpdater
import ru.motiv.studio.updater.UpdateRepository
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun UpdatesScreen(state: EditorUiState, viewModel: EditorViewModel, pal: MotivPalette) {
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
                    val file = withContext(Dispatchers.IO) { ApkUpdater.download(context, target) { percent -> viewModel.updateDownloadProgress(percent) } }
                    viewModel.updateVerifying(); downloadedFile = file; viewModel.updateReady(); ApkUpdater.install(context, file)
                } catch (error: Throwable) {
                    viewModel.updateFailed(error.message ?: "Не удалось скачать обновление")
                }
            }
        }
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (ApkUpdater.canRequestInstall(context)) startDownload() else viewModel.postMessage("Разрешите установку обновлений для МОТИВа и нажмите кнопку ещё раз.")
    }
    fun beginDownload() {
        if (!ApkUpdater.canRequestInstall(context)) {
            val intent = ApkUpdater.installPermissionIntent(context)
            if (intent != null) runCatching { permissionLauncher.launch(intent) }.onFailure { viewModel.postMessage("Не удалось открыть настройки разрешений. Разрешите установку из неизвестных источников вручную.") } else startDownload()
        } else startDownload()
    }
    fun openInstallerAgain() {
        val file = downloadedFile
        if (file != null && file.exists()) runCatching { ApkUpdater.install(context, file) }.onFailure { viewModel.postMessage("Не удалось открыть установщик: ${it.message}") } else startDownload()
    }

    SubScreen(pal, "Обновления", "Проверим, скачаем, сверим SHA-256 и откроем системный установщик", onBack = { viewModel.goBack() }) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Spacer(Modifier.height(10.dp))
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(30.dp)).background(Brush.linearGradient(listOf(Color(0xFF111A16), Color(0xFF182F42)))).padding(20.dp)) {
                Box(Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.1f)).padding(horizontal = 10.dp, vertical = 5.dp)) { Text("МОТИВ ДЛЯ ANDROID  ·  2.0", color = Butter, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp) }
                Spacer(Modifier.height(18.dp))
                Text("Версия ${BuildConfig.VERSION_NAME}", color = Color.White, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black)
                Text("Сборка ${BuildConfig.VERSION_CODE} · канал stable", color = Color.White.copy(alpha = 0.62f), fontSize = 12.5.sp, modifier = Modifier.padding(top = 4.dp))
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(if (isFresh) pal.warm else pal.success))
                    Text(statusLine(state, isFresh), color = Color.White.copy(alpha = 0.88f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            Spacer(Modifier.height(14.dp))
            when {
                state.updateStatus == UpdateStatus.AVAILABLE || state.updateStatus == UpdateStatus.READY -> {
                    val ready = state.updateStatus == UpdateStatus.READY
                    MotivCard(palette = pal, modifier = Modifier.fillMaxWidth(), color = pal.surface) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(42.dp).clip(RoundedCornerShape(14.dp)).background(pal.butter.copy(alpha = 0.25f)), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.SystemUpdate, null, tint = pal.blue, modifier = Modifier.size(23.dp)) }
                            Spacer(Modifier.width(11.dp))
                            Column(Modifier.weight(1f)) { Text(if (ready) "Готово к установке" else "Доступно обновление ${info?.versionName ?: ""}", color = pal.text, fontWeight = FontWeight.Bold, fontSize = 16.sp); Text(if (ready) "Проверено по SHA-256 · ${formatSize(info?.sizeBytes ?: 0)}" else "${formatDate(info?.releasedAt ?: "")} · ${formatSize(info?.sizeBytes ?: 0)}", color = pal.muted, fontSize = 11.5.sp) }
                        }
                        if (info != null) {
                            Text("Что нового", color = pal.text, fontWeight = FontWeight.Bold, fontSize = 13.5.sp, modifier = Modifier.padding(top = 16.dp, bottom = 6.dp))
                            info.notes.forEach { note -> Row(Modifier.padding(bottom = 6.dp), verticalAlignment = Alignment.Top) { Box(Modifier.padding(top = 6.dp).size(5.dp).clip(CircleShape).background(pal.warm)); Spacer(Modifier.width(8.dp)); Text(note, color = pal.muted, fontSize = 12.5.sp, lineHeight = 17.sp) } }
                        }
                        Spacer(Modifier.height(8.dp))
                        PrimaryButton(if (ready) "Открыть установщик ещё раз" else "Скачать и установить", { if (ready) openInstallerAgain() else beginDownload() }, icon = if (ready) Icons.Rounded.InstallMobile else Icons.Rounded.Download, palette = pal, modifier = Modifier.fillMaxWidth(), enabled = !busy)
                        Text("Android покажет системное подтверждение. Молчаливой установки нет — последнее слово за вами.", color = pal.muted, fontSize = 11.sp, lineHeight = 15.sp, modifier = Modifier.padding(top = 9.dp))
                    }
                }
                state.updateStatus == UpdateStatus.DOWNLOADING || state.updateStatus == UpdateStatus.VERIFYING -> {
                    MotivCard(palette = pal, modifier = Modifier.fillMaxWidth()) {
                        Text(if (state.updateStatus == UpdateStatus.VERIFYING) "Проверяем SHA-256…" else "Скачиваем обновление…", color = pal.text, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Spacer(Modifier.height(12.dp))
                        LinearProgressIndicator(progress = { if (state.updateStatus == UpdateStatus.VERIFYING) 1f else state.updateProgress }, modifier = Modifier.fillMaxWidth().height(9.dp).clip(RoundedCornerShape(6.dp)), color = pal.blue, trackColor = pal.blueWash)
                        Text(if (state.updateStatus == UpdateStatus.VERIFYING) "Сверяем контрольную сумму файла" else "${(state.updateProgress * 100).toInt()}% · ${formatSize(((info?.sizeBytes ?: 0) * state.updateProgress).toLong())} из ${formatSize(info?.sizeBytes ?: 0)}", color = pal.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 9.dp))
                    }
                }
                state.updateStatus == UpdateStatus.ERROR -> {
                    MotivCard(palette = pal, modifier = Modifier.fillMaxWidth(), color = if (pal.dark) pal.warnBg else Color(0xFFFDECEC)) {
                        Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Rounded.ErrorOutline, null, tint = pal.danger, modifier = Modifier.size(22.dp)); Spacer(Modifier.width(9.dp)); Text(if (info != null && state.updateError?.contains("проверить") == true) "Не удалось проверить обновления" else "Что-то пошло не так", color = pal.text, fontWeight = FontWeight.Bold, fontSize = 15.sp) }
                        Text(state.updateError ?: "Проверьте подключение к интернету и попробуйте ещё раз.", color = pal.muted, fontSize = 12.5.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 7.dp))
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PrimaryButton("Повторить", { if (isFresh) beginDownload() else viewModel.checkForUpdates() }, palette = pal, modifier = Modifier.weight(1f), icon = Icons.Rounded.Refresh)
                            PrimaryButton("Проверить обновления", { viewModel.checkForUpdates() }, palette = pal, outlined = true, small = true)
                        }
                    }
                }
                else -> {
                    MotivCard(palette = pal, modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(42.dp).clip(CircleShape).background(pal.success.copy(alpha = 0.15f)), contentAlignment = Alignment.Center) { if (state.updateStatus == UpdateStatus.CHECKING) androidx.compose.material3.CircularProgressIndicator(Modifier.size(22.dp), color = pal.blue, strokeWidth = 2.dp) else Icon(Icons.Rounded.CheckCircle, null, tint = pal.success, modifier = Modifier.size(23.dp)) }
                            Spacer(Modifier.width(11.dp)); Column { Text(if (state.updateStatus == UpdateStatus.CHECKING) "Проверяем обновления…" else "У вас последняя версия 2.0.0", color = pal.text, fontWeight = FontWeight.Bold, fontSize = 15.5.sp); Text(if (state.updateCheckedAt != null) "Проверено ${SimpleDateFormat("HH:mm", Locale("ru")).format(Date(state.updateCheckedAt))}" else "Проверяем публичный манифест на сайте МОТИВа", color = pal.muted, fontSize = 11.5.sp) }
                        }
                        Spacer(Modifier.height(12.dp))
                        PrimaryButton("Проверить снова", { viewModel.checkForUpdates() }, palette = pal, outlined = true, enabled = !busy, icon = Icons.Rounded.Refresh, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            MotivCard(palette = pal, modifier = Modifier.fillMaxWidth()) {
                Text("Как это работает", color = pal.text, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                listOf("01" to "Манифест", "02" to "Загрузка APK", "03" to "SHA-256 и установка").forEachIndexed { i, (n, t) ->
                    Row(Modifier.padding(top = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(28.dp).clip(CircleShape).background(pal.blueWash), contentAlignment = Alignment.Center) { Text(n, color = pal.blue, fontWeight = FontWeight.Black, fontSize = 10.sp) }
                        Spacer(Modifier.width(10.dp)); Column { Text(t, color = pal.text, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp); Text(when (i) { 0 -> "Приложение читает updates.json с GitHub Pages. Только версия и ссылки — без ваших данных."; 1 -> "APK скачивается по HTTPS во временную папку приложения. Прогресс виден на экране."; else -> "Контрольная сумма сверяется с манифестом. Затем FileProvider передаёт файл системному установщику." }, color = pal.muted, fontSize = 11.5.sp, lineHeight = 16.sp) }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Text("APK 2.0.0 (${BuildConfig.VERSION_CODE}) · ${formatSize(info?.sizeBytes ?: 0)}. Это не Google Play: для установки нужно разрешение «Установка неизвестных приложений», а APK подписан debug-ключом.", color = pal.muted, fontSize = 11.sp, lineHeight = 16.sp, modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp))
            Spacer(Modifier.height(22.dp))
        }
    }
}

private fun statusLine(state: EditorUiState, isFresh: Boolean): String = when (state.updateStatus) {
    UpdateStatus.CHECKING -> "Проверяем обновления…"
    UpdateStatus.DOWNLOADING -> "Скачиваем обновление"
    UpdateStatus.VERIFYING -> "Проверяем контрольную сумму"
    UpdateStatus.READY -> "Готово к установке"
    UpdateStatus.ERROR -> "Ошибка обновления"
    UpdateStatus.AVAILABLE, UpdateStatus.UP_TO_DATE -> if (isFresh) "Доступна новая версия" else "У вас последняя версия"
    else -> "Нажмите «Проверить», чтобы узнать новости"
}
private fun formatDate(raw: String): String = runCatching { SimpleDateFormat("d MMMM yyyy", Locale("ru")).format(SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(raw)!!) }.getOrDefault(raw)
private fun formatSize(bytes: Long): String = if (bytes <= 0) "—" else "%.1f МБ".format(bytes / 1024.0 / 1024.0)
