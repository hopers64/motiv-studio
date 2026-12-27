package ru.motiv.studio.ui

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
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
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.motiv.studio.R
import ru.motiv.studio.editor.EditorViewModel
import ru.motiv.studio.model.Adjustments
import ru.motiv.studio.model.EditorPreset
import ru.motiv.studio.model.EditorTool
import ru.motiv.studio.model.EditorUiState
import ru.motiv.studio.model.aspectOptions
import ru.motiv.studio.ui.theme.BlueDark
import ru.motiv.studio.ui.theme.BlueSoft
import ru.motiv.studio.ui.theme.BlueWash
import ru.motiv.studio.ui.theme.Butter
import ru.motiv.studio.ui.theme.Ink
import ru.motiv.studio.ui.theme.InkSoft
import ru.motiv.studio.ui.theme.Mint
import ru.motiv.studio.ui.theme.MotivBlue
import ru.motiv.studio.ui.theme.MotivMotion
import ru.motiv.studio.ui.theme.Muted
import ru.motiv.studio.ui.theme.Paper
import ru.motiv.studio.ui.theme.PaperDeep
import ru.motiv.studio.ui.theme.Success
import ru.motiv.studio.ui.theme.Surface
import ru.motiv.studio.ui.theme.Tangerine
import ru.motiv.studio.ui.theme.TangerineSoft
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun MotivApp(viewModel: EditorViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    BackHandler(enabled = state.original != null) { viewModel.closeEditor() }

    AnimatedContent(
        targetState = state.original != null,
        transitionSpec = {
            fadeIn(animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioNoBouncy)) togetherWith
                fadeOut(animationSpec = spring(stiffness = Spring.StiffnessMedium, dampingRatio = Spring.DampingRatioNoBouncy))
        },
        label = "screen"
    ) { inEditor ->
        if (inEditor) {
            EditorScreen(state = state, viewModel = viewModel)
        } else {
            HomeScreen(state = state, viewModel = viewModel)
        }
    }
}

@Composable
private fun BrandLockup(light: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(MotivBlue),
            contentAlignment = Alignment.Center
        ) {
            MotivGlyph(Glyph.SPARK, color = Paper, size = 25.dp)
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 5.dp, end = 5.dp)
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(Tangerine)
            )
        }
        Text(
            text = stringResource(R.string.brand_word),
            style = MaterialTheme.typography.titleLarge.copy(
                fontWeight = FontWeight.Black,
                letterSpacing = (-1.1).sp
            ),
            color = if (light) Paper else Ink
        )
    }
}

@Composable
private fun HomeScreen(state: EditorUiState, viewModel: EditorViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var loading by remember { mutableStateOf(false) }

    LaunchedEffect(state.message) {
        state.message?.let {
            snackbar.showSnackbar(it)
            viewModel.clearMessage()
        }
    }

    fun openBitmap(bitmap: Bitmap?) {
        loading = false
        if (bitmap == null) viewModel.postMessage(context.getString(R.string.pick_error))
        else viewModel.openPhoto(bitmap)
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            loading = true
            scope.launch {
                val bitmap = withContext(Dispatchers.IO) { decodeFromUri(context, uri) }
                openBitmap(bitmap)
            }
        }
    }

    Scaffold(
        containerColor = Paper,
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbar, modifier = Modifier.navigationBarsPadding().padding(bottom = 8.dp)) }
    ) { inner ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(inner)
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
        ) {
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                BrandLockup()
                Spacer(Modifier.weight(1f))
                Surface(shape = CircleShape, color = BlueWash) {
                    Text(
                        text = "Android · v0.1",
                        color = BlueDark,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }
            }

            Spacer(Modifier.height(26.dp))
            Text(
                text = stringResource(R.string.home_greeting),
                color = InkSoft,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = stringResource(R.string.home_title),
                color = Ink,
                style = MaterialTheme.typography.displaySmall,
                modifier = Modifier.padding(top = 2.dp)
            )
            Text(
                text = stringResource(R.string.home_lead),
                color = InkSoft,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(top = 14.dp)
            )

            Spacer(Modifier.height(22.dp))
            Button(
                onClick = {
                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                enabled = !loading,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MotivBlue,
                    contentColor = Color.White,
                    disabledContainerColor = MotivBlue.copy(alpha = 0.45f),
                    disabledContentColor = Color.White
                ),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp, pressedElevation = 0.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
            ) {
                if (loading) {
                    CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                } else {
                    MotivGlyph(Glyph.PHOTO, color = Color.White, size = 22.dp)
                }
                Spacer(Modifier.width(10.dp))
                Text(if (loading) "Открываем…" else stringResource(R.string.choose_photo), style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = {
                    loading = true
                    scope.launch {
                        val bitmap = withContext(Dispatchers.IO) {
                            BitmapFactory.decodeResource(context.resources, R.drawable.demo_frame)
                        }
                        openBitmap(bitmap)
                    }
                },
                enabled = !loading,
                shape = CircleShape,
                border = BorderStroke(1.5.dp, Color(0xFFB6C0B9)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Ink),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
            ) {
                MotivGlyph(Glyph.SPARK, color = MotivBlue, size = 20.dp)
                Spacer(Modifier.width(9.dp))
                Text(stringResource(R.string.try_demo), style = MaterialTheme.typography.titleMedium)
            }

            Spacer(Modifier.height(24.dp))
            HomeDemoCard()
            Spacer(Modifier.height(20.dp))
            FeatureLine(Glyph.LIGHT, "9 пресетов и ручной свет")
            Spacer(Modifier.height(10.dp))
            FeatureLine(Glyph.TEXT, "Подпись на кадре в один переключатель")
            Spacer(Modifier.height(10.dp))
            FeatureLine(Glyph.SHIELD, "Без водяных знаков. Всё на устройстве.")
            Spacer(Modifier.navigationBarsPadding().height(24.dp))
        }
    }
}

@Composable
private fun FeatureLine(glyph: Glyph, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(BlueWash),
            contentAlignment = Alignment.Center
        ) {
            MotivGlyph(glyph, color = MotivBlue, size = 18.dp)
        }
        Text(text, color = InkSoft, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun HomeDemoCard() {
    Surface(
        shape = RoundedCornerShape(32.dp),
        color = MotivBlue,
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(modifier = Modifier.padding(14.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(4f / 3f)
                    .clip(RoundedCornerShape(22.dp))
                    .background(PaperDeep)
            ) {
                Image(
                    painter = painterResource(R.drawable.demo_frame),
                    contentDescription = "Девушка в жёлтом пуховике фотографирует осенний лес",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0f to Color.Transparent,
                                0.56f to Color.Transparent,
                                1f to Color(0x9907100B)
                            )
                        )
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Butter,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp)
                ) {
                    Text(
                        text = "золотой час",
                        color = Ink,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
                Text(
                    text = "лови момент",
                    color = Color.White,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Black),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(16.dp)
                )
            }
        }
    }
}

@Composable
private fun EditorScreen(state: EditorUiState, viewModel: EditorViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val preview = state.preview

    LaunchedEffect(state.message) {
        state.message?.let {
            snackbar.showSnackbar(it)
            viewModel.clearMessage()
        }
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
            viewModel.setExporting(false)
            viewModel.postMessage(context.getString(if (saved) R.string.saved else R.string.save_error))
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) exportNow() else viewModel.postMessage(context.getString(R.string.save_error))
    }

    fun requestExport() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
        ) {
            permissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else {
            exportNow()
        }
    }

    Scaffold(
        containerColor = Paper,
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            SnackbarHost(
                hostState = snackbar,
                modifier = Modifier
                    .navigationBarsPadding()
                    .padding(bottom = 252.dp, start = 12.dp, end = 12.dp)
            )
        }
    ) { inner ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(inner)
                .statusBarsPadding()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp)
                    .padding(horizontal = 8.dp)
            ) {
                IconButton(onClick = { viewModel.closeEditor() }) {
                    MotivGlyph(Glyph.BACK, color = Ink, size = 24.dp)
                }
                Text(
                    text = stringResource(R.string.brand_word),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Black, letterSpacing = (-1).sp),
                    color = Ink
                )
                Spacer(Modifier.weight(1f))
                Surface(shape = CircleShape, color = TangerineSoft) {
                    Text(
                        text = "Фото",
                        color = Color(0xFF812A0F),
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
                Spacer(Modifier.width(4.dp))
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(PaperDeep),
                contentAlignment = Alignment.Center
            ) {
                if (preview != null) {
                    val ratio = preview.width.toFloat() / preview.height.toFloat()
                    val baseModifier = if (ratio >= 1f) {
                        Modifier
                            .fillMaxWidth(0.94f)
                            .aspectRatio(ratio)
                    } else {
                        Modifier
                            .fillMaxHeight(0.94f)
                            .aspectRatio(ratio)
                    }
                    Image(
                        bitmap = preview.asImageBitmap(),
                        contentDescription = "Предпросмотр обработанного кадра",
                        contentScale = ContentScale.Crop,
                        modifier = baseModifier
                            .shadow(20.dp, RoundedCornerShape(16.dp), clip = false)
                            .clip(RoundedCornerShape(16.dp))
                    )
                } else {
                    CircularProgressIndicator(color = MotivBlue, strokeWidth = 3.dp)
                }
                if (state.rendering && preview != null) {
                    Surface(
                        shape = CircleShape,
                        color = Surface.copy(alpha = 0.9f),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(14.dp)
                    ) {
                        CircularProgressIndicator(
                            color = MotivBlue,
                            strokeWidth = 2.dp,
                            modifier = Modifier
                                .padding(7.dp)
                                .size(16.dp)
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                color = Surface,
                shadowElevation = 16.dp,
                tonalElevation = 0.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp)
                        .padding(top = 12.dp, bottom = 12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        EditorTool.entries.forEach { tool ->
                            ToolTab(
                                tool = tool,
                                selected = state.tool == tool,
                                onClick = { viewModel.selectTool(tool) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    AnimatedContent(
                        targetState = state.tool,
                        transitionSpec = {
                            fadeIn(animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioNoBouncy)) togetherWith
                                fadeOut(animationSpec = spring(stiffness = Spring.StiffnessMedium, dampingRatio = Spring.DampingRatioNoBouncy))
                        },
                        label = "toolPanel"
                    ) { tool ->
                        Column(modifier = Modifier.fillMaxWidth().heightIn(min = 118.dp, max = 170.dp)) {
                            when (tool) {
                                EditorTool.FILTERS -> FiltersPanel(state, viewModel)
                                EditorTool.LIGHT -> LightPanel(state, viewModel)
                                EditorTool.TEXT -> TextPanel(state, viewModel)
                                EditorTool.FRAME -> FramePanel(state, viewModel)
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = { requestExport() },
                        enabled = preview != null && !state.exporting && !state.rendering,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MotivBlue,
                            contentColor = Color.White,
                            disabledContainerColor = MotivBlue.copy(alpha = 0.36f),
                            disabledContentColor = Color.White.copy(alpha = 0.85f)
                        ),
                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp, pressedElevation = 0.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                    ) {
                        if (state.exporting) {
                            CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(19.dp))
                        } else {
                            MotivGlyph(Glyph.EXPORT, color = Color.White, size = 21.dp)
                        }
                        Spacer(Modifier.width(9.dp))
                        Text(
                            text = if (state.exporting) stringResource(R.string.exporting) else stringResource(R.string.export),
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ToolTab(tool: EditorTool, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val container by animateColorAsState(
        targetValue = if (selected) MotivBlue else Color.Transparent,
        animationSpec = spring(dampingRatio = 1f, stiffness = Spring.StiffnessMedium),
        label = "toolContainer"
    )
    val content by animateColorAsState(
        targetValue = if (selected) Color.White else Muted,
        animationSpec = spring(dampingRatio = 1f, stiffness = Spring.StiffnessMedium),
        label = "toolContent"
    )
    val lift by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = MotivMotion.spatialFast,
        label = "toolLift"
    )
    val glyph = when (tool) {
        EditorTool.FILTERS -> Glyph.SPARK
        EditorTool.LIGHT -> Glyph.LIGHT
        EditorTool.TEXT -> Glyph.TEXT
        EditorTool.FRAME -> Glyph.FRAME
    }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = container,
        contentColor = content,
        modifier = modifier.scale(1f + lift * 0.025f)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(vertical = 9.dp, horizontal = 2.dp)
        ) {
            MotivGlyph(glyph, color = content, size = 21.dp)
            Text(tool.label, style = MaterialTheme.typography.labelSmall, color = content, maxLines = 1)
        }
    }
}

@Composable
private fun FiltersPanel(state: EditorUiState, viewModel: EditorViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(
                "Настроение кадра",
                style = MaterialTheme.typography.titleMedium,
                color = Ink,
                modifier = Modifier.weight(1f)
            )
            if (state.preset != EditorPreset.ORIGINAL || state.adjustments != Adjustments()) {
                Text(
                    "Сбросить",
                    style = MaterialTheme.typography.labelMedium,
                    color = MotivBlue,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { viewModel.resetLook() }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(EditorPreset.entries) { preset ->
                PresetChip(preset.label, preset == state.preset) { viewModel.selectPreset(preset) }
            }
        }
        Text(
            "Пресет меняет свет мгновенно. Ручные ползунки — во вкладке «Свет».",
            style = MaterialTheme.typography.bodyMedium,
            color = Muted
        )
    }
}

@Composable
private fun PresetChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val background by animateColorAsState(
        targetValue = if (selected) Ink else Paper,
        animationSpec = spring(dampingRatio = 1f, stiffness = Spring.StiffnessMedium),
        label = "presetBg"
    )
    val foreground by animateColorAsState(
        targetValue = if (selected) Paper else InkSoft,
        animationSpec = spring(dampingRatio = 1f, stiffness = Spring.StiffnessMedium),
        label = "presetFg"
    )
    Surface(onClick = onClick, shape = CircleShape, color = background, contentColor = foreground) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp)
        ) {
            if (selected) {
                Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(Butter))
            }
            Text(label, style = MaterialTheme.typography.labelLarge, color = foreground)
        }
    }
}

@Composable
private fun LightPanel(state: EditorUiState, viewModel: EditorViewModel) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(1.dp)
    ) {
        AdjustmentSlider("Экспозиция", state.adjustments.exposure, -50..50, viewModel::setExposure)
        AdjustmentSlider("Контраст", state.adjustments.contrast, -100..100, viewModel::setContrast)
        AdjustmentSlider("Насыщенность", state.adjustments.saturation, -100..100, viewModel::setSaturation)
        AdjustmentSlider("Теплота", state.adjustments.warmth, -100..100, viewModel::setWarmth)
    }
}

@Composable
private fun AdjustmentSlider(label: String, value: Int, range: IntRange, onChange: (Int) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxWidth().height(36.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = InkSoft, modifier = Modifier.width(92.dp))
        Slider(
            value = value.toFloat(),
            onValueChange = { onChange(it.roundToInt()) },
            valueRange = range.first.toFloat()..range.last.toFloat(),
            colors = SliderDefaults.colors(
                thumbColor = MotivBlue,
                activeTrackColor = MotivBlue,
                inactiveTrackColor = PaperDeep,
                activeTickColor = Color.Transparent,
                inactiveTickColor = Color.Transparent
            ),
            modifier = Modifier.weight(1f).height(32.dp)
        )
        Text(
            text = if (value > 0) "+$value" else "$value",
            style = MaterialTheme.typography.labelMedium,
            color = Ink,
            textAlign = TextAlign.End,
            modifier = Modifier.width(38.dp)
        )
    }
}

@Composable
private fun TextPanel(state: EditorUiState, viewModel: EditorViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Подпись на кадре", style = MaterialTheme.typography.titleMedium, color = Ink)
        Surface(shape = RoundedCornerShape(18.dp), color = Paper, modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(start = 14.dp, end = 8.dp, top = 8.dp, bottom = 8.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Плашка «твой момент»", style = MaterialTheme.typography.labelLarge, color = Ink)
                    Text("Появится внизу кадра и сохранится с фото", style = MaterialTheme.typography.bodyMedium, color = Muted)
                }
                Switch(
                    checked = state.captionEnabled,
                    onCheckedChange = viewModel::setCaptionEnabled,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = MotivBlue,
                        uncheckedThumbColor = Color.White,
                        uncheckedTrackColor = Color(0xFFB8C2BC),
                        uncheckedBorderColor = Color.Transparent
                    )
                )
            }
        }
    }
}

@Composable
private fun FramePanel(state: EditorUiState, viewModel: EditorViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Text("Пропорции кадра", style = MaterialTheme.typography.titleMedium, color = Ink)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(aspectOptions) { option ->
                PresetChip(option.label, state.aspect == option.ratio) { viewModel.setAspect(option.ratio) }
            }
        }
        Text("Кадрирование центрируется автоматически. Исходник не меняется.", style = MaterialTheme.typography.bodyMedium, color = Muted)
    }
}

private fun decodeFromUri(context: Context, uri: Uri): Bitmap? {
    val resolver = context.contentResolver
    return runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / sample > 3000) sample *= 2
        val options = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) } ?: return null
        val longest = max(decoded.width, decoded.height)
        if (longest <= 2400) {
            decoded
        } else {
            val scale = 2400f / longest
            val width = (decoded.width * scale).roundToInt().coerceAtLeast(1)
            val height = (decoded.height * scale).roundToInt().coerceAtLeast(1)
            val scaled = Bitmap.createScaledBitmap(decoded, width, height, true)
            if (scaled != decoded) decoded.recycle()
            scaled
        }
    }.getOrNull()
}

private fun saveBitmapToGallery(context: Context, bitmap: Bitmap): Boolean {
    val resolver = context.contentResolver
    val name = "motiv_${System.currentTimeMillis()}.png"
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/MOTIV")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false
        try {
            resolver.openOutputStream(uri)?.use { stream ->
                if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)) error("compress failed")
            } ?: error("no output stream")
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            true
        } catch (error: Throwable) {
            runCatching { resolver.delete(uri, null, null) }
            false
        }
    } else {
        @Suppress("DEPRECATION")
        val result = MediaStore.Images.Media.insertImage(resolver, bitmap, name, "MOTIV")
        result != null
    }
}
