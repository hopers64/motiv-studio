package ru.motiv.studio.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.motiv.studio.BuildConfig
import ru.motiv.studio.R
import ru.motiv.studio.editor.EditorViewModel
import ru.motiv.studio.model.AppTab
import ru.motiv.studio.model.EditorMode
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MotivApp(viewModel: EditorViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(Unit) { viewModel.checkForUpdates() }
    LaunchedEffect(state.message) {
        state.message?.let {
            snackbar.showSnackbar(it)
            viewModel.clearMessage()
        }
    }
    BackHandler(enabled = state.original != null) { viewModel.closeEditor() }
    BackHandler(enabled = state.original == null && state.appTab != AppTab.HOME) { viewModel.selectTab(AppTab.HOME) }

    AnimatedContent(
        targetState = state.original != null,
        transitionSpec = {
            fadeIn(animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioNoBouncy)) togetherWith
                fadeOut(animationSpec = spring(stiffness = Spring.StiffnessMedium, dampingRatio = Spring.DampingRatioNoBouncy))
        },
        label = "screen"
    ) { inEditor ->
        if (inEditor) EditorScreen(state, viewModel, snackbar) else MainShell(state, viewModel, snackbar)
    }
}

@Composable
internal fun BrandLockup(light: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
        Box(
            modifier = Modifier.size(36.dp).clip(RoundedCornerShape(11.dp)).background(MotivBlue),
            contentAlignment = Alignment.Center
        ) {
            MotivGlyph(Glyph.SPARK, color = Paper, size = 25.dp)
            Box(Modifier.align(Alignment.TopEnd).padding(top = 5.dp, end = 5.dp).size(6.dp).clip(CircleShape).background(Tangerine))
        }
        Text(
            text = stringResource(R.string.brand_word),
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Black, letterSpacing = (-1.1).sp),
            color = if (light) Paper else Ink
        )
    }
}

@Composable
private fun MainShell(state: EditorUiState, viewModel: EditorViewModel, snackbar: SnackbarHostState) {
    Scaffold(
        containerColor = Paper,
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbar, modifier = Modifier.navigationBarsPadding().padding(bottom = 86.dp)) },
        bottomBar = {
            MotivBottomBar(
                selected = state.appTab,
                hasUpdate = state.hasFreshUpdate(),
                onSelect = viewModel::selectTab
            )
        }
    ) { inner ->
        Box(Modifier.fillMaxSize().padding(inner).statusBarsPadding()) {
            when (state.appTab) {
                AppTab.HOME -> HomeScreen(state, viewModel)
                AppTab.WORKS -> WorksScreen(state, viewModel)
                AppTab.UPDATES -> UpdatesScreen(state, viewModel)
            }
        }
    }
}

/** A version newer than this APK is known, or is already being prepared. */
internal fun EditorUiState.hasFreshUpdate(): Boolean {
    val info = updateInfo ?: return updateStatus == UpdateStatus.CHECKING
    val fresh = info.versionCode > BuildConfig.VERSION_CODE
    return fresh && (updateStatus == UpdateStatus.AVAILABLE || updateStatus == UpdateStatus.DOWNLOADING || updateStatus == UpdateStatus.VERIFYING || updateStatus == UpdateStatus.READY)
}

@Composable
private fun MotivBottomBar(selected: AppTab, hasUpdate: Boolean, onSelect: (AppTab) -> Unit) {
    Surface(
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
        color = Surface,
        shadowElevation = 16.dp,
        tonalElevation = 0.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            AppTab.entries.forEach { tab ->
                val active = selected == tab
                val tint by animateColorAsState(if (active) MotivBlue else Muted, spring(dampingRatio = 1f, stiffness = Spring.StiffnessMedium), label = "tabTint")
                val bg by animateColorAsState(if (active) BlueWash else Color.Transparent, spring(dampingRatio = 1f, stiffness = Spring.StiffnessMedium), label = "tabBg")
                Box(
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(20.dp)).background(bg)
                        .clickable { onSelect(tab) }.padding(vertical = 7.dp, horizontal = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Box {
                            MotivGlyph(
                                when (tab) { AppTab.HOME -> Glyph.HOME; AppTab.WORKS -> Glyph.WORKS; AppTab.UPDATES -> Glyph.UPDATE },
                                color = tint, size = 23.dp
                            )
                            if (tab == AppTab.UPDATES && hasUpdate) {
                                Box(Modifier.align(Alignment.TopEnd).size(7.dp).clip(CircleShape).background(Tangerine))
                            }
                        }
                        Text(tab.label, style = MaterialTheme.typography.labelSmall.copy(fontWeight = if (active) FontWeight.Bold else FontWeight.Medium), color = tint, maxLines = 1)
                    }
                }
            }
        }
    }
}

private data class HomeFeature(val title: String, val text: String, val glyph: Glyph, val accent: Color)

@Composable
private fun HomeScreen(state: EditorUiState, viewModel: EditorViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var loading by remember { mutableStateOf(false) }
    var homeMode by remember { mutableStateOf("retouch") } // photo | retouch | video

    fun openBitmap(bitmap: Bitmap?) {
        loading = false
        if (bitmap == null) viewModel.postMessage("Не удалось открыть изображение. Попробуйте другое фото.")
        else viewModel.openPhoto(bitmap, if (homeMode == "photo") EditorMode.FILTERS else EditorMode.RETOUCH)
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            loading = true
            scope.launch { openBitmap(withContext(Dispatchers.IO) { decodeFromUri(context, uri) }) }
        }
    }
    fun choosePhoto() = picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    fun loadDemo() {
        loading = true
        scope.launch {
            val bitmap = withContext(Dispatchers.IO) { BitmapFactory.decodeResource(context.resources, R.drawable.demo_frame) }
            openBitmap(bitmap)
        }
    }

    val features = listOf(
        HomeFeature("Ретушь 20+", "Кожа, форма лица, взгляд, губы, макияж и волосы", Glyph.FACE, BlueWash),
        HomeFeature("Свет и оптика", "Сияние, боке, световой блик и призма", Glyph.SPARK, Color(0xFFFFE7DA)),
        HomeFeature("Новое меню", "5 режимов и подходящие инструменты в каждом", Glyph.FRAME, Butter.copy(alpha = 0.42f)),
        HomeFeature("Обновления", "Проверка версии, загрузка и установка из приложения", Glyph.UPDATE, Color(0xFFE3F4E9))
    )

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)
    ) {
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            BrandLockup()
            Spacer(Modifier.weight(1f))
            Surface(shape = CircleShape, color = BlueWash) {
                Text("v${BuildConfig.VERSION_NAME}", color = BlueDark, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp))
            }
            Spacer(Modifier.width(2.dp))
            Box {
                IconButton(onClick = { viewModel.selectTab(AppTab.UPDATES) }) {
                    MotivGlyph(Glyph.DOWNLOAD, color = Ink, size = 24.dp)
                }
                if (state.hasFreshUpdate()) {
                    Box(Modifier.align(Alignment.TopEnd).padding(top = 10.dp, end = 10.dp).size(9.dp).clip(CircleShape).background(Tangerine))
                }
            }
        }

        Spacer(Modifier.height(20.dp))
        Text("Добрый день", color = InkSoft, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
        Text("Что создадим?", color = Ink, style = MaterialTheme.typography.displaySmall, modifier = Modifier.padding(top = 2.dp))
        Text("Новая портретная студия в кармане. Бережно к коже, внимательно к деталям — и всё на устройстве.", color = InkSoft, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 10.dp))

        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            ModePill("Фото", Glyph.PHOTO, homeMode == "photo", Modifier.weight(1f)) { homeMode = "photo" }
            ModePill("Ретушь", Glyph.FACE, homeMode == "retouch", Modifier.weight(1f)) { homeMode = "retouch" }
            ModePill("Видео", Glyph.FRAME, homeMode == "video", Modifier.weight(1f)) { homeMode = "video" }
        }

        Spacer(Modifier.height(12.dp))
        HomeHeroCard(
            mode = homeMode,
            loading = loading,
            onChoose = { choosePhoto() },
            onDemo = { loadDemo() }
        )

        Spacer(Modifier.height(12.dp))
        HomeUpdateBanner(state, viewModel)

        Spacer(Modifier.height(22.dp))
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text("В этом обновлении", color = Ink, style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.weight(1f))
            Text("1.0", color = Muted, style = MaterialTheme.typography.labelMedium)
        }
        Spacer(Modifier.height(10.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(end = 8.dp)) {
            items(features) { FeatureCard(it) }
        }
        Spacer(Modifier.height(22.dp))
        Surface(shape = RoundedCornerShape(22.dp), color = Ink, modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(16.dp)) {
                Box(Modifier.size(40.dp).clip(RoundedCornerShape(13.dp)).background(Butter), contentAlignment = Alignment.Center) {
                    MotivGlyph(Glyph.SHIELD, color = Ink, size = 23.dp)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Приватность по умолчанию", color = Paper, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Фото, ретушь и проекты не покидают устройство. Интернет нужен только для проверки обновлений.", color = Paper.copy(alpha = 0.68f), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 3.dp))
                }
            }
        }
        Spacer(Modifier.height(26.dp))
        Text("МОТИВ · версия ${BuildConfig.VERSION_NAME}, сборка ${BuildConfig.VERSION_CODE}", color = Muted, style = MaterialTheme.typography.labelSmall, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
        Spacer(Modifier.height(18.dp))
    }
}

@Composable
private fun ModePill(label: String, glyph: Glyph, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val bg by animateColorAsState(if (selected) Ink else Surface, spring(dampingRatio = 1f, stiffness = Spring.StiffnessMedium), label = "modeBg")
    val fg by animateColorAsState(if (selected) Paper else InkSoft, spring(dampingRatio = 1f, stiffness = Spring.StiffnessMedium), label = "modeFg")
    Surface(onClick = onClick, shape = CircleShape, color = bg, contentColor = fg, border = if (selected) null else BorderStroke(1.dp, Color(0xFFD9DED5)), modifier = modifier) {
        Row(horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 11.dp, horizontal = 6.dp)) {
            MotivGlyph(glyph, color = if (selected) Butter else fg, size = 19.dp)
            Spacer(Modifier.width(6.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}

@Composable
private fun HomeHeroCard(mode: String, loading: Boolean, onChoose: () -> Unit, onDemo: () -> Unit) {
    val isVideo = mode == "video"
    val title = when (mode) { "photo" -> "Фоторедактор"; "video" -> "Видео — уже в вебе"; else -> "Портретная ретушь" }
    val text = when (mode) {
        "photo" -> "9 пресетов, ручной свет, кадр, подпись и стикеры. Начните с любого фото."
        "video" -> "На Android видеоредактор появится в следующем обновлении. Полный видеоредактор уже работает в веб-версии МОТИВа."
        else -> "20+ инструментов: кожа, форма лица, взгляд, губы, макияж и цвет волос. Определим лицо локально и покажем результат сразу."
    }
    Surface(shape = RoundedCornerShape(30.dp), color = if (isVideo) Ink else MotivBlue, modifier = Modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().padding(18.dp)) {
            // Decorative sparks stay behind the content.
            Box(Modifier.align(Alignment.TopEnd).padding(top = 2.dp, end = 4.dp).size(86.dp).clip(CircleShape).background(Butter.copy(alpha = 0.14f)))
            Box(Modifier.align(Alignment.TopEnd).padding(top = 22.dp, end = 24.dp).size(34.dp).clip(CircleShape).background(Tangerine.copy(alpha = 0.6f)))
            Column {
                Surface(shape = CircleShape, color = if (isVideo) Paper.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.16f)) {
                    Text(if (isVideo) "Скоро" else if (mode == "photo") "Фото" else "Портрет · 1.0", color = if (isVideo) Butter else Color.White, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
                }
                Spacer(Modifier.height(16.dp))
                Text(title, color = Color.White, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black, modifier = Modifier.width(260.dp))
                Spacer(Modifier.height(8.dp))
                Text(text, color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.width(280.dp))
                if (!isVideo) {
                    Spacer(Modifier.height(16.dp))
                    Button(
                        onClick = onChoose, enabled = !loading, shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = Paper, contentColor = Ink, disabledContainerColor = Paper.copy(alpha = 0.6f), disabledContentColor = Ink),
                        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp), modifier = Modifier.fillMaxWidth().height(52.dp)
                    ) {
                        if (loading) CircularProgressIndicator(color = Ink, strokeWidth = 2.dp, modifier = Modifier.size(20.dp)) else MotivGlyph(Glyph.PHOTO, color = Ink, size = 21.dp)
                        Spacer(Modifier.width(9.dp))
                        Text(if (loading) "Открываем…" else if (mode == "photo") "Выбрать фото" else "Выбрать портрет", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = onDemo, enabled = !loading && mode != "photo", shape = CircleShape,
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.38f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White, disabledContentColor = Color.White.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth().height(46.dp)
                    ) {
                        MotivGlyph(Glyph.SPARK, color = Color.White, size = 18.dp)
                        Spacer(Modifier.width(8.dp))
                        Text("Попробовать на демо-портрете", style = MaterialTheme.typography.labelLarge)
                    }
                    Spacer(Modifier.height(11.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        MiniFact("0", "водяных знаков")
                        MiniFact("100%", "на устройстве")
                        MiniFact("5", "режимов")
                    }
                } else {
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(shape = CircleShape, color = Paper.copy(alpha = 0.1f)) { Text("Без рекламы", color = Paper.copy(alpha = 0.85f), style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) }
                        Surface(shape = CircleShape, color = Paper.copy(alpha = 0.1f)) { Text("Веб · доступно", color = Butter, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniFact(value: String, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(value, color = Butter, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        Text(label, color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun HomeUpdateBanner(state: EditorUiState, viewModel: EditorViewModel) {
    val info = state.updateInfo
    val fresh = info != null && info.versionCode > BuildConfig.VERSION_CODE
    val (title, subtitle, actionLabel, action) = when (state.updateStatus) {
        UpdateStatus.AVAILABLE, UpdateStatus.READY -> Quad("Доступно обновление ${info?.versionName}", "Новая версия уже готова к установке", "Что нового", { viewModel.selectTab(AppTab.UPDATES) })
        UpdateStatus.DOWNLOADING, UpdateStatus.VERIFYING -> Quad("Обновление ${info?.versionName}", "Загружаем и проверяем файл…", "Открыть", { viewModel.selectTab(AppTab.UPDATES) })
        UpdateStatus.ERROR -> if (fresh) Quad("Обновление ${info?.versionName}", "Загрузка прервалась — попробуйте снова", "Повторить", { viewModel.selectTab(AppTab.UPDATES) }) else Quad("Не удалось проверить обновления", "Проверьте соединение с интернетом", "Повторить", { viewModel.checkForUpdates() })
        UpdateStatus.UP_TO_DATE -> Quad("Установлена последняя версия", "${BuildConfig.VERSION_NAME} · проверено ${formatChecked(state.updateCheckedAt)}", "Обновления", { viewModel.selectTab(AppTab.UPDATES) })
        UpdateStatus.CHECKING, UpdateStatus.IDLE -> Quad("Проверяем обновления…", "Обычно это занимает пару секунд", "", {})
        else -> Quad("Проверяем обновления…", "", "", {})
    }
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = if (state.updateStatus == UpdateStatus.AVAILABLE || state.updateStatus == UpdateStatus.READY) BlueWash else Surface,
        border = BorderStroke(1.dp, if (state.updateStatus == UpdateStatus.AVAILABLE || state.updateStatus == UpdateStatus.READY) MotivBlue.copy(alpha = 0.24f) else Color(0xFFE4E6DD)),
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).clickable(enabled = actionLabel.isNotEmpty()) { action() }
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Box(Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(if (fresh) MotivBlue else PaperDeep), contentAlignment = Alignment.Center) {
                if (state.updateStatus == UpdateStatus.CHECKING) CircularProgressIndicator(color = MotivBlue, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                else MotivGlyph(if (state.updateStatus == UpdateStatus.UP_TO_DATE) Glyph.CHECK else Glyph.DOWNLOAD, color = if (fresh) Color.White else InkSoft, size = 21.dp)
            }
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f)) {
                Text(title, color = Ink, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, color = Muted, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 1.dp))
            }
            if (actionLabel.isNotEmpty()) {
                Spacer(Modifier.width(6.dp))
                Text(actionLabel, color = MotivBlue, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            }
        }
    }
}

private data class Quad(val a: String, val b: String, val c: String, val d: () -> Unit)

private fun formatChecked(timestamp: Long?): String {
    if (timestamp == null) return "только что"
    return SimpleDateFormat("HH:mm", Locale("ru")).format(Date(timestamp))
}

@Composable
private fun FeatureCard(feature: HomeFeature) {
    Surface(shape = RoundedCornerShape(24.dp), color = feature.accent, modifier = Modifier.width(186.dp).height(174.dp)) {
        Column(modifier = Modifier.padding(14.dp)) {
            Box(Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(Surface.copy(alpha = 0.75f)), contentAlignment = Alignment.Center) {
                MotivGlyph(feature.glyph, color = Ink, size = 21.dp)
            }
            Spacer(Modifier.weight(1f))
            Text(feature.title, color = Ink, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black)
            Text(feature.text, color = InkSoft, style = MaterialTheme.typography.bodySmall, maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
        }
    }
}

@Composable
private fun WorksScreen(state: EditorUiState, viewModel: EditorViewModel) {
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(18.dp))
        Text("Мои работы", color = Ink, style = MaterialTheme.typography.displaySmall)
        Text("Кадры, которые вы сохранили в этой сессии. Оригиналы лежат в галерее: Pictures/MOTIV.", color = InkSoft, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 8.dp))
        Spacer(Modifier.height(18.dp))
        if (state.works.isEmpty()) {
            Surface(shape = RoundedCornerShape(30.dp), color = Surface, border = BorderStroke(1.dp, Color(0xFFE4E6DD)), modifier = Modifier.fillMaxWidth()) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 24.dp, vertical = 36.dp)) {
                    Box(Modifier.size(76.dp).clip(RoundedCornerShape(26.dp)).background(BlueWash), contentAlignment = Alignment.Center) {
                        MotivGlyph(Glyph.WORKS, color = MotivBlue, size = 38.dp)
                    }
                    Spacer(Modifier.height(16.dp))
                    Text("Пока здесь тихо", color = Ink, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("Создайте первый портрет — он появится в «Работах» вместе с миниатюрой. Экспорт без водяных знаков.", color = Muted, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
                    Spacer(Modifier.height(18.dp))
                    Button(onClick = { viewModel.selectTab(AppTab.HOME) }, shape = CircleShape, colors = ButtonDefaults.buttonColors(containerColor = MotivBlue, contentColor = Color.White), elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp)) {
                        MotivGlyph(Glyph.SPARK, color = Color.White, size = 18.dp)
                        Spacer(Modifier.width(8.dp))
                        Text("Создать первый кадр", style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 18.dp), modifier = Modifier.fillMaxWidth()) {
                items(state.works) { work ->
                    Surface(shape = RoundedCornerShape(24.dp), color = Surface, border = BorderStroke(1.dp, Color(0xFFE4E6DD)), modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(10.dp)) {
                            Image(bitmap = work.thumbnail.asImageBitmap(), contentDescription = "Миниатюра работы", contentScale = ContentScale.Crop, modifier = Modifier.size(76.dp).clip(RoundedCornerShape(18.dp)).background(PaperDeep))
                            Spacer(Modifier.width(13.dp))
                            Column(Modifier.weight(1f)) {
                                Text(work.title, color = Ink, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(SimpleDateFormat("d MMMM, HH:mm", Locale("ru")).format(Date(work.timestamp)), color = Muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 2.dp))
                                Spacer(Modifier.height(6.dp))
                                Surface(shape = CircleShape, color = Color(0xFFE3F4E9)) { Text("PNG · в галерее", color = Success, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun MotivSnackbarHost(snackbar: SnackbarHostState, modifier: Modifier = Modifier) {
    SnackbarHost(snackbar, modifier = modifier)
}
