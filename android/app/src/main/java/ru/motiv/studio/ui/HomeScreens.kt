package ru.motiv.studio.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ru.motiv.studio.BuildConfig
import ru.motiv.studio.R
import ru.motiv.studio.data.EditorSnapshot
import ru.motiv.studio.editor.EditorViewModel
import ru.motiv.studio.model.*
import ru.motiv.studio.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun vmDemoBitmap(): Bitmap? = runCatching { BitmapFactory.decodeResource(AppServicesContextHolder.context.resources, R.drawable.demo_frame) }.getOrNull()

/** Tiny context holder set by root; only used for the built-in demo bitmap in onboarding shortcuts. */
object AppServicesContextHolder {
    lateinit var context: android.content.Context
}

@Composable
fun rememberPhotoPicker(onPicked: (Bitmap) -> Unit): () -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            decodeFromUri(context, uri)?.let(onPicked)
        }
    }
    return { launcher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
}

@Composable
fun BrandMark(modifier: Modifier = Modifier, size: Int = 34, light: Boolean = false) {
    Box(modifier.size(size.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val w = this.size.width; val h = this.size.height
            drawRoundRect(color = Color(0xFF2F49F5), cornerRadius = CornerRadius(w * 0.28f))
            val cx = w * 0.5f; val cy = h * 0.48f; val r = w * 0.3f
            val path = androidx.compose.ui.graphics.Path().apply {
                moveTo(cx, cy - r); quadraticTo(cx + r * 0.13f, cy - r * 0.13f, cx + r, cy); quadraticTo(cx + r * 0.13f, cy + r * 0.13f, cx, cy + r)
                quadraticTo(cx - r * 0.13f, cy + r * 0.13f, cx - r, cy); quadraticTo(cx - r * 0.13f, cy - r * 0.13f, cx, cy - r); close()
            }
            drawPath(path, Color(0xFFF7F8FF))
            drawCircle(Color(0xFFFF6A3D), radius = w * 0.095f, center = Offset(w * 0.82f, h * 0.83f))
        }
    }
}

@Composable
fun Wordmark(palette: MotivPalette = LocalMotivPalette.current, size: Int = 23) {
    Row(verticalAlignment = Alignment.Bottom) {
        Text("мотив", color = palette.text, fontWeight = FontWeight.Black, fontSize = size.sp, letterSpacing = (-1).sp)
        Box(Modifier.padding(start = 1.dp, bottom = 2.dp).size(5.dp).clip(CircleShape).background(palette.warm))
    }
}

// -------------------------------------------------------------------------------------------------
// Boot screen
// -------------------------------------------------------------------------------------------------

@Composable
fun BootScreen(onDone: () -> Unit) {
    val scale = remember { Animatable(0.55f) }
    val alpha = remember { Animatable(0f) }
    val glow = remember { Animatable(0f) }
    val words = remember { Animatable(0f) }
    val slogan = remember { Animatable(0f) }
    val rotation = remember { Animatable(-16f) }
    LaunchedEffect(Unit) {
        launch {
            scale.animateTo(1f, tween(520, easing = FastOutSlowInEasing))
            alpha.animateTo(1f, tween(280))
        }
        launch { rotation.animateTo(0f, tween(600)) }
        launch { glow.animateTo(1f, tween(700)) }
        delay(230); launch { words.animateTo(1f, tween(420)) }
        delay(220); slogan.animateTo(1f, tween(380))
        delay(500)
        onDone()
    }
    Box(Modifier.fillMaxSize().background(Paper).padding(28.dp)) {
        // sun-like radial backdrop
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(Brush.radialGradient(listOf(Color(0x55F7E77A), Color(0x11F7E77A), Color.Transparent), center = Offset(size.width * 0.5f, size.height * 0.35f), radius = size.width * 0.85f), radius = size.width * 0.85f, center = Offset(size.width * 0.5f, size.height * 0.35f))
            drawCircle(Color(0x18FF6A3D), radius = 140.dp.toPx(), center = Offset(size.width * 0.87f, size.height * 0.82f))
        }
        Column(Modifier.align(Alignment.Center).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.graphicsLayer { scaleX = scale.value; scaleY = scale.value; rotationZ = rotation.value }, contentAlignment = Alignment.Center) {
                Box(Modifier.size(122.dp).clip(RoundedCornerShape(36.dp)).background(Brush.linearGradient(listOf(Color(0xFF2037CD), Color(0xFF2F49F5), Color(0xFF6077FF)))), contentAlignment = Alignment.Center) {
                    MotivGlyph(Glyph.SPARK, Color.White, size = 64.dp)
                    Box(Modifier.align(Alignment.BottomEnd).padding(20.dp).size(16.dp * glow.value.coerceAtLeast(0.2f)).clip(CircleShape).background(Tangerine))
                }
            }
            Spacer(Modifier.height(30.dp))
            Row(Modifier.graphicsLayer { this.alpha = words.value; this.translationY = (1f - words.value) * 36f }, verticalAlignment = Alignment.Bottom) {
                Text("мотив", color = Ink, fontWeight = FontWeight.Black, fontSize = 48.sp, letterSpacing = (-2.4).sp)
                Box(Modifier.padding(start = 2.dp, bottom = 11.dp).size(9.dp).clip(CircleShape).background(Tangerine))
            }
            Text("ФОТОРЕДАКТОР", color = MotivBlue, fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 3.4.sp, modifier = Modifier.padding(top = 4.dp).graphicsLayer { this.alpha = words.value })
            Spacer(Modifier.height(24.dp))
            Text("Сила кадра —\nв твоём мотиве.", color = InkSoft, fontWeight = FontWeight.Medium, fontSize = 20.sp, lineHeight = 27.sp, textAlign = TextAlign.Center, modifier = Modifier.graphicsLayer { this.alpha = slogan.value; this.translationY = (1f - slogan.value) * 18f })
            Spacer(Modifier.height(38.dp))
            Box(Modifier.width(148.dp).height(3.dp).clip(RoundedCornerShape(2.dp)).background(Color(0xFF111A16).copy(alpha = 0.08f))) {
                LinearProgressIndicator(Modifier.fillMaxWidth().height(3.dp), color = MotivBlue, trackColor = Color.Transparent)
            }
            Spacer(Modifier.height(12.dp))
            Text("на устройстве  ·  без водяных знаков", color = Muted.copy(alpha = 0.75f), fontSize = 11.sp, letterSpacing = 0.3.sp)
        }
        Column(Modifier.align(Alignment.BottomCenter), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("МОТИВ 2.0  ·  ${BuildConfig.VERSION_NAME}", color = Muted.copy(alpha = 0.65f), fontSize = 11.sp, letterSpacing = 0.8.sp)
        }
    }
}

// -------------------------------------------------------------------------------------------------
// Redesigned home
// -------------------------------------------------------------------------------------------------

@Composable
fun HomeScreen(state: EditorUiState, vm: EditorViewModel) {
    val pal = LocalMotivPalette.current
    val context = LocalContext.current
    var pendingMode by remember { mutableStateOf(EditorMode.RETOUCH) }
    var menuOpen by remember { mutableStateOf(false) }
    val pickPhoto = rememberPhotoPicker { bitmap -> vm.openPhoto(bitmap, pendingMode) }
    val pickForAi = rememberPhotoPicker { bitmap -> vm.openScreen(AppScreen.AI_STUDIO); }

    Box(Modifier.fillMaxSize().background(pal.bg)) {
        Column(Modifier.fillMaxSize()) {
            // Top bar
            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(start = 20.dp, end = 14.dp, top = 10.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                BrandMark(size = 34)
                Spacer(Modifier.width(9.dp))
                Wordmark(palette = pal, size = 22)
                Spacer(Modifier.weight(1f))
                // create icon like the website — cobalt circular action with pen/spark
                Box(Modifier.size(46.dp).clip(CircleShape).background(Brush.linearGradient(listOf(pal.blueDeep, pal.blue))).clickable {
                    pendingMode = when (state.selectedHomeMode) {
                        EditorMode.RETOUCH, EditorMode.EFFECTS -> EditorMode.RETOUCH
                        else -> EditorMode.BASICS
                    }
                    pickPhoto()
                }, contentAlignment = Alignment.Center) {
                    MotivGlyph(Glyph.SPARK, Color.White, size = 22.dp)
                    Icon(Icons.Rounded.Add, null, tint = Color.White, modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).size(12.dp))
                }
                Spacer(Modifier.width(8.dp))
                IconCircle(Icons.Rounded.Download, "Обновления", { vm.openScreen(AppScreen.UPDATES) }, palette = pal, container = pal.surface, tint = pal.text, border = true, badge = state.hasFreshUpdate(), size = 44.dp)
                Spacer(Modifier.width(8.dp))
                IconCircle(Icons.Rounded.Menu, "Меню", { menuOpen = true }, palette = pal, container = pal.text, tint = pal.bg, size = 44.dp)
            }
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.size(6.dp).clip(CircleShape).background(pal.warm))
                    Text("ТВОЯ ФОТОСТУДИЯ", color = pal.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.6.sp)
                }
                Spacer(Modifier.height(8.dp))
                Text("Что создадим,\n${state.settings.name.lowercase()}?", color = pal.text, style = MaterialTheme.typography.displaySmall, lineHeight = 36.sp)
                Text("Всё нужное — на устройстве. Без аккаунтов и облаков.", color = pal.muted, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
                Spacer(Modifier.height(18.dp))

                // Hero card
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(30.dp)).background(Brush.linearGradient(listOf(Color(0xFF101B46), Color(0xFF2138B8), Color(0xFF2F49F5))))) {
                    Canvas(Modifier.matchParentSize()) {
                        drawCircle(Color(0x33F7E77A), radius = size.width * 0.36f, center = Offset(size.width * 0.97f, size.height * 0.02f))
                        drawCircle(Color(0x26FF8A5C), radius = size.width * 0.25f, center = Offset(size.width * 0.9f, size.height * 0.92f))
                        drawCircle(Color(0x20FFFFFF), radius = size.width * 0.17f, center = Offset(size.width * 0.06f, size.height * 0.96f))
                        for (i in 0..4) drawCircle(Color(0x44F7E77A), radius = (2 + i % 2) * 1.4.dp.toPx(), center = Offset(size.width * (0.72f + i * 0.052f), size.height * (0.16f + (i % 2) * 0.1f)))
                    }
                    Column(Modifier.padding(22.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.12f)).padding(horizontal = 10.dp, vertical = 5.dp)) {
                                Text("2.0  ·  AI НА УСТРОЙСТВЕ", color = Butter, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                        Text("Твой кадр.\nТвои правила.", color = Color.White, style = MaterialTheme.typography.headlineLarge, lineHeight = 34.sp)
                        Spacer(Modifier.height(8.dp))
                        Text(if (state.selectedHomeMode == EditorMode.RETOUCH) "Открой портрет и начни с умного улучшения." else if (state.selectedHomeMode == EditorMode.EFFECTS) "AI-инструменты: фон, свет, текст и детали." else "Свет, цвет и спокойная композиция.", color = Color.White.copy(alpha = 0.72f), fontSize = 13.sp)
                        Spacer(Modifier.height(18.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PrimaryButton("Выбрать фото", {
                                pendingMode = when (state.selectedHomeMode) { EditorMode.EFFECTS -> EditorMode.RETOUCH; else -> state.selectedHomeMode }
                                pickPhoto()
                            }, icon = Icons.Rounded.AddAPhoto, color = Color.White, contentColor = Ink, modifier = Modifier.weight(1f))
                            PrimaryButton("Демо", {
                                val bmp = runCatching { BitmapFactory.decodeResource(context.resources, R.drawable.demo_frame) }.getOrNull()
                                if (bmp != null) vm.openPhoto(bmp, when (state.selectedHomeMode) { EditorMode.EFFECTS -> EditorMode.RETOUCH; else -> state.selectedHomeMode })
                            }, outlined = true, color = Color.White, small = true)
                        }
                        Spacer(Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            listOf(EditorMode.BASICS, EditorMode.RETOUCH, EditorMode.EFFECTS).forEach { mode ->
                                val label = when (mode) { EditorMode.BASICS -> "Фото"; EditorMode.RETOUCH -> "Ретушь"; else -> "AI" }
                                val selected = state.selectedHomeMode == mode
                                Row(Modifier.clip(RoundedCornerShape(50)).background(if (selected) Butter else Color.White.copy(alpha = 0.12f)).clickable { vm.selectHomeMode(mode) }.padding(horizontal = 11.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(if (mode == EditorMode.EFFECTS) Icons.Rounded.AutoAwesome else modeIcon(mode), null, tint = if (selected) Ink else Color.White, modifier = Modifier.size(13.dp))
                                    Spacer(Modifier.width(4.dp)); Text(label, color = if (selected) Ink else Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))

                // AI strip
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("AI-студия", color = pal.text, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    Text("Локально", color = pal.success, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clip(RoundedCornerShape(50)).background(pal.success.copy(alpha = 0.12f)).padding(horizontal = 8.dp, vertical = 4.dp))
                }
                Text("Настоящие модели на устройстве. Фото никуда не уходят.", color = pal.muted, fontSize = 12.5.sp, modifier = Modifier.padding(top = 3.dp, bottom = 10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(end = 12.dp)) {
                    items(AITool.entries) { tool ->
                        Column(Modifier.width(132.dp).clip(RoundedCornerShape(22.dp)).background(if (tool == AITool.ENHANCE) Color(0xFF111A16) else pal.surface).border(1.dp, if (tool == AITool.ENHANCE) Color.Transparent else pal.line, RoundedCornerShape(22.dp)).clickable { vm.openScreen(AppScreen.AI_STUDIO) }.padding(14.dp)) {
                            Box(Modifier.size(36.dp).clip(RoundedCornerShape(12.dp)).background(if (tool == AITool.ENHANCE) Color.White.copy(alpha = 0.12f) else pal.blueWash), contentAlignment = Alignment.Center) {
                                Icon(aiIcon(tool), null, tint = if (tool == AITool.ENHANCE) Butter else pal.blue, modifier = Modifier.size(21.dp))
                            }
                            Spacer(Modifier.height(12.dp))
                            Text(tool.title, color = if (tool == AITool.ENHANCE) Color.White else pal.text, fontWeight = FontWeight.Bold, fontSize = 13.5.sp, maxLines = 1)
                            Text(tool.subtitle.substringBefore(',').take(34), color = if (tool == AITool.ENHANCE) Color.White.copy(alpha = 0.6f) else pal.muted, fontSize = 10.5.sp, lineHeight = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))

                // Recents
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Последние работы", color = pal.text, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    if (state.works.isNotEmpty()) Text("Все (${state.works.size})", color = pal.blue, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { vm.openScreen(AppScreen.WORKS) }.padding(6.dp))
                }
                Spacer(Modifier.height(10.dp))
                if (state.works.isEmpty()) {
                    MotivCard(modifier = Modifier.fillMaxWidth(), palette = pal, color = pal.surface, border = pal.line) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(48.dp).clip(RoundedCornerShape(15.dp)).background(pal.blueWash), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.PhotoLibrary, null, tint = pal.blue, modifier = Modifier.size(24.dp)) }
                            Spacer(Modifier.width(13.dp))
                            Column(Modifier.weight(1f)) {
                                Text("Первый кадр начинается здесь", color = pal.text, fontWeight = FontWeight.Bold, fontSize = 14.5.sp)
                                Text("Создайте фото — оно автоматически сохранится в «Моих работах».", color = pal.muted, fontSize = 12.sp, lineHeight = 16.sp)
                            }
                        }
                    }
                } else {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(state.works.take(6)) { w ->
                            Column(Modifier.width(124.dp).clickable { vm.openProject(w.id) }) {
                                PhotoImage(w.thumbnail, Modifier.fillMaxWidth().height(112.dp).clip(RoundedCornerShape(18.dp)).background(pal.bgDeep), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                                Text(w.title, color = pal.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
                            }
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))

                // Update / privacy cards
                UpdateStatusCard(state, vm, pal)
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(pal.surface).border(1.dp, pal.line, RoundedCornerShape(22.dp)).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(40.dp).clip(RoundedCornerShape(13.dp)).background(pal.success.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.VerifiedUser, null, tint = pal.success, modifier = Modifier.size(21.dp)) }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Всё на устройстве", color = pal.text, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                        Text("Ретушь и AI обрабатывают фото локально. Интернет нужен только для обновлений.", color = pal.muted, fontSize = 11.5.sp, lineHeight = 15.sp)
                    }
                }
                Spacer(Modifier.height(26.dp))
                Text("МОТИВ ${BuildConfig.VERSION_NAME}  ·  сделано с мотивом", color = pal.muted.copy(alpha = 0.7f), fontSize = 11.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
                Spacer(Modifier.height(26.dp))
            }
        }
        AnimatedVisibility(visible = menuOpen, enter = androidx.compose.animation.fadeIn(), exit = androidx.compose.animation.fadeOut()) {
            BurgerOverlay(state, vm, pal) { menuOpen = false }
        }
    }
}

private fun EditorUiState.hasFreshUpdate(): Boolean {
    val info = updateInfo ?: return updateStatus == UpdateStatus.AVAILABLE || updateStatus == UpdateStatus.READY
    return info.versionCode > BuildConfig.VERSION_CODE && updateStatus in listOf(UpdateStatus.AVAILABLE, UpdateStatus.DOWNLOADING, UpdateStatus.VERIFYING, UpdateStatus.READY)
}

@Composable
private fun UpdateStatusCard(state: EditorUiState, vm: EditorViewModel, pal: MotivPalette) {
    val fresh = state.hasFreshUpdate()
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(if (fresh) Color(0xFF111A16) else pal.surface).border(1.dp, if (fresh) Color.Transparent else pal.line, RoundedCornerShape(22.dp)).clickable { vm.openScreen(AppScreen.UPDATES) }.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(13.dp)).background(if (fresh) Butter else pal.blueWash), contentAlignment = Alignment.Center) { Icon(if (fresh) Icons.Rounded.SystemUpdate else Icons.Rounded.CheckCircle, null, tint = if (fresh) Ink else pal.blue, modifier = Modifier.size(22.dp)) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(when {
                fresh && state.updateInfo != null -> "Доступно обновление ${state.updateInfo.versionName}"
                state.updateStatus == UpdateStatus.CHECKING -> "Проверяем обновления…"
                state.updateStatus == UpdateStatus.ERROR -> "Не удалось проверить обновления"
                else -> "У вас последняя версия"
            }, color = if (fresh) Color.White else pal.text, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
            Text(if (fresh) "Нажмите, чтобы посмотреть, что нового" else "МОТИВ ${BuildConfig.VERSION_NAME} · нажмите, чтобы проверить", color = if (fresh) Color.White.copy(alpha = 0.62f) else pal.muted, fontSize = 11.5.sp)
        }
        Icon(Icons.Rounded.ChevronRight, null, tint = if (fresh) Butter else pal.muted)
    }
}

@Composable
private fun BurgerOverlay(state: EditorUiState, vm: EditorViewModel, pal: MotivPalette, onClose: () -> Unit) {
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)).clickable(onClick = onClose)) {
        Column(Modifier.align(Alignment.CenterEnd).fillMaxHeight().fillMaxWidth(0.88f).clip(RoundedCornerShape(topStart = 32.dp, bottomStart = 32.dp)).background(pal.bg).clickable(enabled = false) {}.statusBarsPadding().padding(horizontal = 18.dp)) {
            Spacer(Modifier.height(18.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Меню", color = pal.text, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
                IconCircle(Icons.Rounded.Close, "Закрыть", onClose, palette = pal, container = pal.surface, tint = pal.text, border = true, size = 40.dp)
            }
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(pal.surface).border(1.dp, pal.line, RoundedCornerShape(24.dp)).clickable { onClose(); vm.openScreen(AppScreen.PROFILE) }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                AvatarCircle(state.settings.avatarId, 50)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(state.settings.name, color = pal.text, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Text("Локальный профиль · данные на устройстве", color = pal.muted, fontSize = 11.sp)
                }
                Icon(Icons.Rounded.ChevronRight, null, tint = pal.muted)
            }
            Spacer(Modifier.height(8.dp))
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                MenuGroup("Работа", pal)
                MenuRow(Icons.Rounded.SpaceDashboard, "Личный кабинет", "Статистика и достижения", pal, state.profile.aiOps > 0) { onClose(); vm.openScreen(AppScreen.ACCOUNT) }
                MenuRow(Icons.Rounded.Folder, "Мои работы", "${state.works.size} сохранённых проектов", pal) { onClose(); vm.openScreen(AppScreen.WORKS) }
                MenuRow(Icons.Rounded.AutoAwesome, "AI-студия", "Фон · Улучшение · Портрет · OCR · Upscale", pal) { onClose(); vm.openScreen(AppScreen.AI_STUDIO) }
                MenuGroup("Контент", pal)
                MenuRow(Icons.Rounded.Category, "Шаблоны", "10 оригинальных композиций", pal) { onClose(); vm.openScreen(AppScreen.TEMPLATES) }
                MenuGroup("Приложение", pal)
                MenuRow(Icons.Rounded.Download, "Обновления", if (state.updateInfo != null) "Версия ${state.updateInfo.versionName}" else "Проверить новую версию", pal, state.hasFreshUpdate()) { onClose(); vm.openScreen(AppScreen.UPDATES) }
                MenuRow(Icons.Rounded.Settings, "Настройки приложения", "Тема, язык, экспорт, хранилище", pal) { onClose(); vm.openScreen(AppScreen.SETTINGS) }
                MenuGroup("Поддержка", pal)
                MenuRow(Icons.Rounded.HelpOutline, "Помощь", "Жесты, инструменты, ответы", pal) { onClose(); vm.openScreen(AppScreen.HELP) }
                MenuRow(Icons.Rounded.Info, "О приложении", "Версия ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})", pal) { onClose(); vm.openScreen(AppScreen.ABOUT) }
                Spacer(Modifier.height(18.dp))
            }
            Text("МОТИВ ${BuildConfig.VERSION_NAME}  ·  Сила кадра — в твоём мотиве.", color = pal.muted, fontSize = 10.5.sp, modifier = Modifier.align(Alignment.CenterHorizontally).padding(bottom = 16.dp, top = 6.dp))
        }
    }
}

@Composable
private fun MenuGroup(label: String, pal: MotivPalette) {
    Text(label.uppercase(), color = pal.muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp, modifier = Modifier.padding(start = 6.dp, top = 16.dp, bottom = 4.dp))
}
@Composable
private fun MenuRow(icon: ImageVector, title: String, subtitle: String, pal: MotivPalette, dot: Boolean = false, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(horizontal = 6.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(13.dp)).background(pal.surface), contentAlignment = Alignment.Center) { Icon(icon, null, tint = pal.text, modifier = Modifier.size(20.dp)) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = pal.text, fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp)
            Text(subtitle, color = pal.muted, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (dot) Box(Modifier.size(8.dp).clip(CircleShape).background(pal.warm))
        Icon(Icons.Rounded.ChevronRight, null, tint = pal.muted.copy(alpha = 0.6f), modifier = Modifier.size(20.dp))
    }
}

@Composable
fun AvatarCircle(id: Int, size: Int) {
    val colors = listOf(Color(0xFF2F49F5), Color(0xFFFF6A3D), Color(0xFF146C46), Color(0xFF6C3F75), Color(0xFFB66F45), Color(0xFF176B87), Color(0xFFB13D65), Color(0xFF3B4A44))
    Box(Modifier.size(size.dp).clip(CircleShape).background(colors[id.coerceIn(0, colors.lastIndex)]), contentAlignment = Alignment.Center) {
        Text(listOf("А", "М", "С", "К", "Т", "Л", "Е", "О")[id.coerceIn(0, 7)], color = Color.White, fontWeight = FontWeight.Black, fontSize = (size * 0.38f).sp)
    }
}

// -------------------------------------------------------------------------------------------------
// Sub-screen scaffold and profile/account/works/templates/help/about
// -------------------------------------------------------------------------------------------------

@Composable
fun SubScreen(palette: MotivPalette, title: String?, subtitle: String? = null, onBack: (() -> Unit), onMenu: (() -> Unit)? = null, action: (@Composable RowScope.() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().background(palette.bg).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 14.dp, top = 8.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconCircle(Icons.Rounded.ArrowBack, "Назад", onBack, palette = palette, container = palette.surface, tint = palette.text, border = true, size = 42.dp)
            Spacer(Modifier.width(10.dp))
            if (title != null) Text(title, color = palette.text, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            else { BrandMark(size = 32); Spacer(Modifier.width(8.dp)); Wordmark(palette, 21); Spacer(Modifier.weight(1f)) }
            if (action != null) action()
            if (onMenu != null) IconCircle(Icons.Rounded.Menu, "Меню", onMenu, palette = palette, container = palette.text, tint = palette.bg, size = 40.dp)
        }
        if (subtitle != null) Text(subtitle, color = palette.muted, fontSize = 12.5.sp, modifier = Modifier.padding(horizontal = 20.dp, vertical = 2.dp))
        Column(Modifier.fillMaxSize().padding(horizontal = 20.dp), content = content)
    }
}

@Composable
fun ProfileScreen(state: EditorUiState, vm: EditorViewModel, pal: MotivPalette) {
    var editName by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf(state.settings.name) }
    SubScreen(pal, "Профиль", "Локальные данные — никто, кроме вас, их не видит", onBack = { vm.goBack() }) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Spacer(Modifier.height(18.dp))
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(104.dp).clip(CircleShape).background(pal.blueWash), contentAlignment = Alignment.Center) { AvatarCircle(state.settings.avatarId, 88) }
                Spacer(Modifier.height(12.dp))
                Text(state.settings.name, color = pal.text, style = MaterialTheme.typography.headlineMedium)
                Text("С МОТИВом с ${SimpleDateFormat("d MMMM yyyy", Locale("ru")).format(Date(state.settings.memberSince))}", color = pal.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                Spacer(Modifier.height(14.dp))
                PrimaryButton("Изменить имя", { draft = state.settings.name; editName = true }, icon = Icons.Rounded.Edit, small = true, outlined = true, palette = pal)
            }
            SectionLabel("Аватар", pal)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for (i in 0 until 8) Box(Modifier.clip(CircleShape).then(if (state.settings.avatarId == i) Modifier.border(2.dp, pal.blue, CircleShape).padding(2.dp) else Modifier).clickable { vm.setAvatar(i) }) { AvatarCircle(i, 42) }
            }
            SectionLabel("О профиле", pal)
            MotivCard(palette = pal) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.CloudOff, null, tint = pal.success, modifier = Modifier.size(21.dp)); Spacer(Modifier.width(10.dp))
                    Column { Text("Локальный профиль", color = pal.text, fontWeight = FontWeight.Bold); Text("Без регистрации, сервера и синхронизации. Имя, аватар, статистика и достижения хранятся только на этом телефоне.", color = pal.muted, fontSize = 12.sp, lineHeight = 16.sp) }
                }
            }
            Spacer(Modifier.height(18.dp))
        }
    }
    if (editName) AlertDialog(onDismissRequest = { editName = false }, title = { Text("Как к вам обращаться?", color = pal.text) }, text = { OutlinedTextField(draft, { draft = it.take(40) }, label = { Text("Имя") }, singleLine = true) }, confirmButton = { TextButton({ vm.setName(draft); editName = false }) { Text("Сохранить") } }, dismissButton = { TextButton({ editName = false }) { Text("Отмена") } }, containerColor = pal.surface)
}

@Composable
fun AccountScreen(state: EditorUiState, vm: EditorViewModel, pal: MotivPalette) {
    var confirmReset by remember { mutableStateOf(false) }
    val p = state.profile
    SubScreen(pal, "Личный кабинет", "Ваши достижения на этом устройстве", onBack = { vm.goBack() }) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(Brush.linearGradient(listOf(Color(0xFF111A16), Color(0xFF173245)))).padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                AvatarCircle(state.settings.avatarId, 56)
                Spacer(Modifier.width(13.dp))
                Column(Modifier.weight(1f)) {
                    Text(state.settings.name, color = Color.White, style = MaterialTheme.typography.titleLarge)
                    Text("Творческий путь только начинается", color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp)
                }
                Box(Modifier.clip(RoundedCornerShape(50)).background(Butter).padding(horizontal = 9.dp, vertical = 5.dp)) { Text("2.0", color = Ink, fontWeight = FontWeight.Black, fontSize = 11.sp) }
            }
            SectionLabel("Статистика", pal)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatCard("Открыто фото", p.photosOpened.toString(), Icons.Rounded.AddAPhoto, pal, Modifier.weight(1f))
                StatCard("Экспортов", p.exports.toString(), Icons.Rounded.Download, pal, Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatCard("Проектов", p.projectsCreated.toString(), Icons.Rounded.Folder, pal, Modifier.weight(1f))
                StatCard("AI-операций", p.aiOps.toString(), Icons.Rounded.AutoAwesome, pal, Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            MotivCard(palette = pal, modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Palette, null, tint = pal.blue); Spacer(Modifier.width(10.dp))
                    Column { Text("Любимый инструмент", color = pal.muted, fontSize = 11.sp); Text(p.favoriteTool, color = pal.text, fontWeight = FontWeight.Bold, fontSize = 15.sp) }
                }
            }
            SectionLabel("Достижения", pal)
            for ((title, unlocked) in p.achievements) {
                Row(Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(RoundedCornerShape(18.dp)).background(pal.surface).border(1.dp, if (unlocked) pal.butter.copy(alpha = 0.55f) else pal.line, RoundedCornerShape(18.dp)).padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(38.dp).clip(CircleShape).background(if (unlocked) pal.butter else pal.bgDeep), contentAlignment = Alignment.Center) { Icon(if (unlocked) Icons.Rounded.EmojiEvents else Icons.Rounded.Lock, null, tint = if (unlocked) Ink else pal.muted, modifier = Modifier.size(20.dp)) }
                    Spacer(Modifier.width(11.dp))
                    Column(Modifier.weight(1f)) {
                        Text(title, color = pal.text, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text(when (title) { "Первый кадр" -> "Открыть первое фото"; "Портретист" -> "5 применений ретуши"; "Маэстро света" -> "10 фильтров и эффектов"; "Хранитель моментов" -> "3 сохранённых проекта"; "AI-исследователь" -> "3 AI-операции"; else -> "5 экспортов в галерею" }, color = pal.muted, fontSize = 11.5.sp)
                    }
                    Text(if (unlocked) "Получено" else "Впереди", color = if (unlocked) pal.success else pal.muted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            Spacer(Modifier.height(8.dp))
            PrimaryButton("Сбросить статистику", { confirmReset = true }, outlined = true, palette = pal)
            Spacer(Modifier.height(22.dp))
        }
    }
    if (confirmReset) AlertDialog(onDismissRequest = { confirmReset = false }, title = { Text("Сбросить статистику?", color = pal.text) }, text = { Text("Счётчики и достижения обнулятся. Профиль, настройки, фото и проекты останутся на месте.", color = pal.muted) }, confirmButton = { TextButton({ vm.resetProfileStats(); confirmReset = false }) { Text("Сбросить") } }, dismissButton = { TextButton({ confirmReset = false }) { Text("Отмена") } }, containerColor = pal.surface)
}

@Composable
private fun StatCard(label: String, value: String, icon: ImageVector, pal: MotivPalette, modifier: Modifier = Modifier) {
    Column(modifier.clip(RoundedCornerShape(20.dp)).background(pal.surface).border(1.dp, pal.line, RoundedCornerShape(20.dp)).padding(14.dp)) {
        Box(Modifier.size(32.dp).clip(RoundedCornerShape(10.dp)).background(pal.blueWash), contentAlignment = Alignment.Center) { Icon(icon, null, tint = pal.blue, modifier = Modifier.size(18.dp)) }
        Text(value, color = pal.text, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(top = 8.dp))
        Text(label, color = pal.muted, fontSize = 11.5.sp)
    }
}

@Composable
fun WorksScreen(state: EditorUiState, vm: EditorViewModel, pal: MotivPalette) {
    var pendingDelete by remember { mutableStateOf<ProjectSummary?>(null) }
    SubScreen(pal, "Мои работы", if (state.works.isEmpty()) "Здесь появятся ваши проекты" else "Сохранено на устройстве: ${state.works.size}", onBack = { vm.goBack() }) {
        if (state.works.isEmpty()) {
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Box(Modifier.size(72.dp).clip(RoundedCornerShape(24.dp)).background(pal.blueWash), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Folder, null, tint = pal.blue, modifier = Modifier.size(34.dp)) }
                Text("Пока пусто", color = pal.text, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 14.dp))
                Text("Нажмите «Создать» на главной и выберите фото.\nЧерновик сохранится автоматически.", color = pal.muted, fontSize = 13.sp, textAlign = TextAlign.Center, lineHeight = 18.sp, modifier = Modifier.padding(top = 6.dp))
                Spacer(Modifier.height(16.dp)); PrimaryButton("На главную", { vm.goBack() }, icon = Icons.Rounded.Home, palette = pal)
            }
        } else {
            LazyVerticalGrid(columns = GridCells.Fixed(2), contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxSize()) {
                items(state.works, key = { it.id }) { w ->
                    Column(Modifier.clip(RoundedCornerShape(22.dp)).background(pal.surface).border(1.dp, pal.line, RoundedCornerShape(22.dp)).clickable { vm.openProject(w.id) }) {
                        Box(Modifier.fillMaxWidth().aspectRatio(0.86f).background(pal.bgDeep)) {
                            PhotoImage(w.thumbnail, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                            Box(Modifier.align(Alignment.TopEnd).padding(8.dp).size(30.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.45f)).clickable { pendingDelete = w }, contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Delete, "Удалить", tint = Color.White, modifier = Modifier.size(16.dp)) }
                        }
                        Column(Modifier.padding(11.dp)) {
                            Text(w.title, color = pal.text, fontWeight = FontWeight.Bold, fontSize = 13.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${w.width}×${w.height} · ${SimpleDateFormat("d MMM, HH:mm", Locale("ru")).format(Date(w.updatedAt))}", color = pal.muted, fontSize = 10.5.sp, modifier = Modifier.padding(top = 2.dp))
                        }
                    }
                }
            }
        }
    }
    pendingDelete?.let { w ->
        AlertDialog(onDismissRequest = { pendingDelete = null }, title = { Text("Удалить «${w.title}»?", color = pal.text) }, text = { Text("Проект и его исходник будут удалены с устройства. Это действие нельзя отменить.", color = pal.muted) }, confirmButton = { TextButton({ vm.deleteProject(w.id); pendingDelete = null }) { Text("Удалить", color = pal.danger) } }, dismissButton = { TextButton({ pendingDelete = null }) { Text("Отмена") } }, containerColor = pal.surface)
    }
}

@Composable
fun TemplatesScreen(state: EditorUiState, vm: EditorViewModel, pal: MotivPalette) {
    var category by remember { mutableStateOf("Все") }
    val categories = listOf("Все") + motivationalTemplates.map { it.category }.distinct()
    val list = motivationalTemplates.filter { category == "Все" || it.category == category }
    SubScreen(pal, "Шаблоны", "Готовые композиции — замените фото, слои останутся вашими", onBack = { vm.goBack() }) {
        LazyRow(Modifier.padding(top = 10.dp, bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(7.dp)) { items(categories) { c -> Pill(c, category == c, { category = c }, palette = pal) } }
        LazyVerticalGrid(columns = GridCells.Fixed(2), contentPadding = PaddingValues(top = 10.dp, bottom = 24.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxSize()) {
            items(list, key = { it.id }) { t ->
                Column(Modifier.clip(RoundedCornerShape(22.dp)).background(pal.surface).border(1.dp, pal.line, RoundedCornerShape(22.dp)).clickable { vm.openTemplate(t.id) }) {
                    Box(Modifier.fillMaxWidth().aspectRatio(0.86f).background(pal.bgDeep)) {
                        val preview = state.templatePreviews[t.id]
                        if (preview != null) PhotoImage(preview, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop) else CircularProgressIndicator(Modifier.align(Alignment.Center).size(24.dp), color = pal.blue, strokeWidth = 2.dp)
                        Box(Modifier.align(Alignment.BottomStart).padding(9.dp).clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.46f)).padding(horizontal = 7.dp, vertical = 3.dp)) { Text(t.badge, color = Color.White, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold) }
                    }
                    Column(Modifier.padding(11.dp)) { Text(t.title, color = pal.text, fontWeight = FontWeight.Bold, fontSize = 14.sp); Text(t.subtitle, color = pal.muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                }
            }
        }
    }
}

@Composable
fun HelpScreen(pal: MotivPalette, vm: EditorViewModel) {
    SubScreen(pal, "Помощь", "Коротко о главном", onBack = { vm.goBack() }) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            val tips = listOf(
                Triple(Icons.Rounded.ZoomIn, "Жесты в редакторе", "Два пальца — увеличить фото до 8× и перемещаться по кадру. В «Пластике» один палец рисует штрих: увеличение помогает попасть точнее."),
                Triple(Icons.Rounded.Crop, "Свободная обрезка", "Откройте «Основы → Кадр». Тяните углы и стороны рамки, двигайте её внутри. Ползунок выравнивает горизонт, кнопка 90° поворачивает. «Применить» фиксирует кадр."),
                Triple(Icons.Rounded.AutoAwesome, "AI на устройстве", "Умное улучшение, Smart Portrait, фон, OCR и апскейл работают без сервера. Первый запуск OCR и апскейла может занять больше времени."),
                Triple(Icons.Rounded.AutoAwesome, "Background Lab", "Лучше всего работает на портретах и селфи с контрастным фоном. Выберите прозрачность, цвет, градиент или размытие — затем «Применить»."),
                Triple(Icons.Rounded.History, "Автосохранение", "Черновик сохраняется при редактировании в «Моих работах». Стрелки отмены/повтора хранят до 40 шагов за сессию."),
                Triple(Icons.Rounded.Lock, "Приватность", "Фото не загружаются на сервер. Сеть используется только для проверки и загрузки обновлений приложения.")
            )
            tips.forEach { (icon, title, text) ->
                MotivCard(palette = pal, modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(36.dp).clip(RoundedCornerShape(12.dp)).background(pal.blueWash), contentAlignment = Alignment.Center) { Icon(icon, null, tint = pal.blue, modifier = Modifier.size(19.dp)) }; Spacer(Modifier.width(10.dp)); Text(title, color = pal.text, fontWeight = FontWeight.Bold, fontSize = 15.sp) }
                    Text(text, color = pal.muted, fontSize = 12.5.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 9.dp))
                }
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}

@Composable
fun AboutScreen(state: EditorUiState, pal: MotivPalette, vm: EditorViewModel) {
    SubScreen(pal, "О приложении", onBack = { vm.goBack() }) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(28.dp)); BrandMark(size = 72); Spacer(Modifier.height(12.dp))
            Text("мотив.", color = pal.text, style = MaterialTheme.typography.displaySmall); Text("Фоторедактор", color = pal.blue, fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 2.sp)
            Text("Сила кадра — в твоём мотиве.", color = pal.muted, fontSize = 14.sp, modifier = Modifier.padding(top = 10.dp))
            Text("Версия ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})", color = pal.text, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 22.dp))
            Spacer(Modifier.height(12.dp)); MotivCard(palette = pal, modifier = Modifier.fillMaxWidth()) {
                Text("МОТИВ — независимый локальный фоторедактор. Здесь нет рекламы, подписок и аккаунтов. Все фотографии обрабатываются на устройстве.", color = pal.muted, fontSize = 13.sp, lineHeight = 19.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            }
            Spacer(Modifier.height(14.dp)); MotivCard(palette = pal, modifier = Modifier.fillMaxWidth()) {
                Text("Технологии и лицензии", color = pal.text, fontWeight = FontWeight.Bold)
                Text("Kotlin · Jetpack Compose · ML Kit Face Detection, Selfie Segmentation · Tesseract 4 (tessdata_fast rus/eng, Apache-2.0) · TensorFlow Lite · Real-ESRGAN general x4v3 (BSD-3-Clause) · Unbounded, Onest, Manrope, Playfair Display, PT Serif (SIL OFL 1.1) · Solar / Material Symbols (MIT / Apache-2.0).", color = pal.muted, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 6.dp))
            }
            Spacer(Modifier.height(14.dp)); PrimaryButton("Проверить обновления", { vm.openScreen(AppScreen.UPDATES) }, icon = Icons.Rounded.SystemUpdate, palette = pal)
            Text("Сделано с мотивом · 2026", color = pal.muted.copy(alpha = 0.65f), fontSize = 11.sp, modifier = Modifier.padding(22.dp))
        }
    }
}
