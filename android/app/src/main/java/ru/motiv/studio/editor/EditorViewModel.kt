package ru.motiv.studio.editor

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.motiv.studio.AppServices
import ru.motiv.studio.BuildConfig
import ru.motiv.studio.R
import ru.motiv.studio.data.EditorSnapshot
import ru.motiv.studio.data.applyTo
import ru.motiv.studio.data.toSnapshot
import ru.motiv.studio.domain.BackgroundAi
import ru.motiv.studio.domain.BackgroundEngine
import ru.motiv.studio.domain.EnhanceEngine
import ru.motiv.studio.domain.FaceGeometry
import ru.motiv.studio.domain.OcrEngine
import ru.motiv.studio.domain.OcrResult
import ru.motiv.studio.domain.PhotoRenderer
import ru.motiv.studio.domain.PortraitAdvisor
import ru.motiv.studio.domain.UpscaleEngine
import ru.motiv.studio.model.AITool
import ru.motiv.studio.model.Adjustments
import ru.motiv.studio.model.AppLanguage
import ru.motiv.studio.model.AppScreen
import ru.motiv.studio.model.BackgroundMode
import ru.motiv.studio.model.BasicsTool
import ru.motiv.studio.model.CropTransform
import ru.motiv.studio.model.EditorMode
import ru.motiv.studio.model.EditorPreset
import ru.motiv.studio.model.EditorUiState
import ru.motiv.studio.model.EffectSettings
import ru.motiv.studio.model.EffectTool
import ru.motiv.studio.model.ExportFormat
import ru.motiv.studio.model.FaceStatus
import ru.motiv.studio.model.LayerFont
import ru.motiv.studio.model.LayerKind
import ru.motiv.studio.model.LiquifyStroke
import ru.motiv.studio.model.OverlayLayer
import ru.motiv.studio.model.RetouchGroup
import ru.motiv.studio.model.RetouchSettings
import ru.motiv.studio.model.RetouchTool
import ru.motiv.studio.model.StickerKind
import ru.motiv.studio.model.ThemeMode
import ru.motiv.studio.model.UpdateInfo
import ru.motiv.studio.model.UpdateStatus
import ru.motiv.studio.model.UserProfile
import ru.motiv.studio.model.UserSettings
import ru.motiv.studio.model.autoPortrait
import ru.motiv.studio.model.amount
import ru.motiv.studio.model.toneIndex
import ru.motiv.studio.model.defaultToneAmount
import ru.motiv.studio.model.effectRecipes
import ru.motiv.studio.model.motivationalTemplates
import ru.motiv.studio.model.tonesFor
import ru.motiv.studio.model.toolsFor
import ru.motiv.studio.model.withAmount
import ru.motiv.studio.model.withTone
import ru.motiv.studio.updater.UpdateRepository
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Single state holder for МОТИВ 2.0. UI stays declarative; persistence, AI inference and rendering live
 * here and never block the main thread. Everything user-visible is derived from [uiState].
 */
class EditorViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(EditorUiState())
    val uiState: StateFlow<EditorUiState> = _uiState.asStateFlow()

    private val prefs get() = AppServices.prefs
    private val projects get() = AppServices.projects
    private val context get() = AppServices.appContext

    private var previewJob: Job? = null
    private var previewDirty = false
    private var previewImmediate = false
    private var backgroundJob: Job? = null
    private var autosaveJob: Job? = null
    private var updateJob: Job? = null
    private var aiJob: Job? = null
    private var geometry: FaceGeometry? = null
    private var nextLayerId: Long = 1000L
    private var lastSavedOriginal: Bitmap? = null
    private var savedProjectsCounted = false
    private var lastHistoryKey: String? = null
    private var lastHistoryAt = 0L
    private val undoStack = ArrayDeque<HistoryEntry>()
    private val redoStack = ArrayDeque<HistoryEntry>()
    private var enhanceBase: Adjustments? = null
    private var backgroundCustomBitmap: Bitmap? = null

    private data class HistoryEntry(val snapshot: DocSnapshot, val key: String)
    private data class DocSnapshot(
        val original: Bitmap?, val preset: EditorPreset, val adjustments: Adjustments, val retouch: RetouchSettings,
        val effects: EffectSettings, val layers: List<OverlayLayer>, val crop: CropTransform, val selectedLayerId: Long?,
        val title: String, val geometry: FaceGeometry?, val faceStatus: FaceStatus
    )

    init {
        val settings = prefs.loadSettings()
        val profile = prefs.loadProfile()
        _uiState.update { it.copy(settings = settings, profile = profile, preset = it.preset) }
        loadWorks()
        buildTemplatePreviews()
        if (settings.autoCheckUpdates) checkForUpdates()
    }

    /** Drop only regenerable preview bitmaps; the user's original, edit state and undo stay intact. */
    fun onAppBackgrounded() {
        _uiState.update { it.copy(filterPreviews = emptyList(), effectPreviews = emptyList(), templatePreviews = emptyMap()) }
    }

    /** Rebuild previews that were intentionally dropped while the app was in the background. */
    fun onAppForegrounded() {
        val s = _uiState.value
        if (s.templatePreviews.isEmpty()) buildTemplatePreviews()
        if (s.screen == AppScreen.EDITOR && s.original != null && (s.filterPreviews.isEmpty() || s.effectPreviews.isEmpty())) {
            generateLivePreviews(s.original)
        }
    }

    /** Moderate/lower memory: shed the template thumbnails first; they are rebuilt on return. */
    fun onTrimMemory(level: Int) {
        if (level >= android.content.ComponentCallbacks2.TRIM_MEMORY_MODERATE) {
            _uiState.update { it.copy(templatePreviews = emptyMap()) }
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Shell, boot, navigation, settings
    // ---------------------------------------------------------------------------------------------

    fun finishBoot() = _uiState.update { it.copy(bootVisible = false) }
    fun selectHomeMode(mode: EditorMode) = _uiState.update { it.copy(selectedHomeMode = mode) }

    fun openScreen(screen: AppScreen) {
        if (screen == AppScreen.EDITOR) return
        _uiState.update { it.copy(previousScreen = it.screen, screen = screen) }
        if (screen == AppScreen.WORKS || screen == AppScreen.MAIN) loadWorks()
    }

    fun goBack() {
        val s = _uiState.value
        if (s.aiTool != null) { cancelAi(); return }
        val prev = s.previousScreen ?: AppScreen.MAIN
        _uiState.update { it.copy(screen = prev, previousScreen = AppScreen.MAIN) }
    }

    private fun persistSettings(transform: (UserSettings) -> UserSettings) {
        val updated = transform(_uiState.value.settings)
        prefs.saveSettings(updated)
        _uiState.update { it.copy(settings = updated) }
    }

    fun setThemeMode(mode: ThemeMode) = persistSettings { it.copy(themeMode = mode) }
    fun setLanguage(language: AppLanguage) = persistSettings { it.copy(language = language) }
    fun setHaptics(enabled: Boolean) = persistSettings { it.copy(haptics = enabled) }
    fun setSliderHints(enabled: Boolean) = persistSettings { it.copy(sliderHints = enabled) }
    fun setAutoCheckUpdates(enabled: Boolean) = persistSettings { it.copy(autoCheckUpdates = enabled) }
    fun setDefaultExportFormat(format: ExportFormat) = persistSettings { it.copy(defaultExportFormat = format) }
    fun setSaveOriginals(enabled: Boolean) = persistSettings { it.copy(saveOriginals = enabled) }
    fun setGridDefault(enabled: Boolean) = persistSettings { it.copy(gridDefault = enabled) }
    fun completeOnboarding() = persistSettings { it.copy(onboardingDone = true) }
    fun resetOnboarding() = persistSettings { it.copy(onboardingDone = false, sliderHints = true) }

    fun updateProfile(transform: (UserProfile) -> UserProfile) {
        val updated = transform(_uiState.value.profile)
        prefs.saveProfile(updated)
        _uiState.update { it.copy(profile = updated) }
    }

    fun setName(name: String) = persistSettings { it.copy(name = name.trim().take(40).ifBlank { "Творец" }) }
    fun setAvatar(avatarId: Int) = persistSettings { it.copy(avatarId = avatarId.coerceIn(0, 7)) }
    fun resetProfileStats() = updateProfile { UserProfile() }

    // ---------------------------------------------------------------------------------------------
    // Works, templates, projects
    // ---------------------------------------------------------------------------------------------

    fun loadWorks() {
        viewModelScope.launch {
            val list = withContext(Dispatchers.IO) { projects.list() }
            _uiState.update { it.copy(works = list, worksLoading = false) }
        }
    }

    private fun demoBitmap(maxSide: Int = 960): Bitmap? = runCatching {
        val raw = BitmapFactory.decodeResource(context.resources, R.drawable.demo_frame) ?: return null
        val k = maxSide.toFloat() / max(raw.width, raw.height)
        if (k >= 1f) raw else Bitmap.createScaledBitmap(raw, max(1, (raw.width * k).roundToInt()), max(1, (raw.height * k).roundToInt()), true).also { if (it !== raw) raw.recycle() }
    }.getOrNull()

    private fun buildTemplatePreviews() {
        viewModelScope.launch {
            val previews = withContext(Dispatchers.Default) {
                val demo = demoBitmap(520) ?: return@withContext emptyMap()
                val map = linkedMapOf<String, Bitmap>()
                for (t in motivationalTemplates) {
                    runCatching { PhotoRenderer.render(demo, t.preset, Adjustments(), t.layers, CropTransform.FULL, 420) }.getOrNull()?.let { map[t.id] = it }
                }
                if (demo.isRecycled.not()) demo.recycle()
                map
            }
            _uiState.update { it.copy(templatePreviews = previews) }
        }
    }

    fun openTemplate(templateId: String) {
        val t = motivationalTemplates.firstOrNull { it.id == templateId } ?: return
        val demo = demoBitmap(1400) ?: return
        cancelPreview()
        resetEditorStateForNewPhoto(demo, EditorMode.BASICS)
        _uiState.update {
            it.copy(screen = AppScreen.EDITOR, previousScreen = AppScreen.MAIN, title = t.title, preset = t.preset, layers = t.layers, selectedLayerId = null, mode = EditorMode.BASICS, basicsTool = BasicsTool.TEXT, faceRetry = it.faceRetry + 1)
        }
        onPhotoOpened(demo)
    }

    private fun resetEditorStateForNewPhoto(bitmap: Bitmap, startMode: EditorMode) {
        geometry = null; enhanceBase = null
        undoStack.clear(); redoStack.clear(); lastHistoryKey = null
        backgroundCustomBitmap?.let { if (!it.isRecycled) it.recycle() }; backgroundCustomBitmap = null
        _uiState.update {
            it.copy(
                original = bitmap, preview = null, rendering = true, projectId = null, title = "Мой кадр", createdAt = null,
                preset = EditorPreset.ORIGINAL, adjustments = Adjustments(), mode = startMode, basicsTool = BasicsTool.LIGHT,
                retouchGroup = RetouchGroup.SKIN, retouchTool = RetouchTool.SMOOTH, brushSize = 8, brushStrength = 55,
                retouch = RetouchSettings(), effectTool = EffectTool.GLOW, effects = EffectSettings(), layers = emptyList(), selectedLayerId = null,
                crop = CropTransform.FULL, faceStatus = FaceStatus.LOADING, faceRetry = it.faceRetry + 1, message = null,
                canUndo = false, canRedo = false, filterPreviews = emptyList(), effectPreviews = emptyList(),
                aiTool = null, aiBusy = false, aiError = null, enhanceSuggestion = null, portraitAdvice = emptyList(), portraitSuggested = null,
                ocrText = "", ocrLines = emptyList(), ocrDone = false, backgroundCutout = null, backgroundPreview = null,
                backgroundMode = BackgroundMode.REMOVE, backgroundCustom = null, upscaleProgress = 0f, upscaleResult = null, upscaleDone = false, upscaleError = null
            )
        }
        lastSavedOriginal = null
    }

    private fun onPhotoOpened(bitmap: Bitmap) {
        updateProfile { it.copy(photosOpened = it.photosOpened + 1, favoriteTool = if (it.favoriteTool == "—") "Ретушь" else it.favoriteTool) }
        schedulePreview(immediate = true)
        generateLivePreviews(bitmap)
        scheduleAutosave()
    }

    fun openPhoto(bitmap: Bitmap, startMode: EditorMode = EditorMode.RETOUCH, startAiTool: AITool? = null) {
        cancelPreview()
        resetEditorStateForNewPhoto(bitmap, startMode)
        _uiState.update { it.copy(screen = AppScreen.EDITOR, previousScreen = AppScreen.MAIN) }
        onPhotoOpened(bitmap)
        if (startAiTool != null) openAiTool(startAiTool)
    }

    fun openProject(id: String) {
        viewModelScope.launch {
            val loaded = withContext(Dispatchers.IO) { projects.load(id) } ?: run { postMessage("Не удалось открыть проект"); return@launch }
            cancelPreview()
            geometry = null; undoStack.clear(); redoStack.clear(); lastHistoryKey = null
            enhanceBase = null
            _uiState.update {
                loaded.snapshot.applyTo(it).copy(
                    screen = AppScreen.EDITOR, previousScreen = AppScreen.WORKS, original = loaded.original, preview = loaded.summary.thumbnail,
                    projectId = id, createdAt = loaded.createdAt, mode = EditorMode.BASICS, basicsTool = BasicsTool.LIGHT,
                    retouchGroup = RetouchGroup.SKIN, retouchTool = RetouchTool.SMOOTH, effectTool = EffectTool.GLOW,
                    selectedLayerId = null, faceStatus = FaceStatus.LOADING, faceRetry = it.faceRetry + 1, message = null,
                    canUndo = false, canRedo = false, rendering = true, exporting = false,
                    filterPreviews = emptyList(), effectPreviews = emptyList(), aiTool = null, aiBusy = false, aiError = null,
                    enhanceSuggestion = null, portraitAdvice = emptyList(), portraitSuggested = null, ocrText = "", ocrLines = emptyList(), ocrDone = false,
                    backgroundCutout = null, backgroundPreview = null, backgroundMode = BackgroundMode.REMOVE, backgroundCustom = null,
                    upscaleProgress = 0f, upscaleResult = null, upscaleDone = false, upscaleError = null
                )
            }
            lastSavedOriginal = loaded.original
            schedulePreview(immediate = true)
            generateLivePreviews(loaded.original)
        }
    }

    fun closeEditor() {
        val s = _uiState.value
        if (s.aiTool != null) cancelAi()
        viewModelScope.launch {
            saveProjectNow()
            cancelPreview()
            _uiState.update {
                it.copy(screen = AppScreen.MAIN, previousScreen = null, original = null, preview = null, projectId = null, layers = emptyList(), selectedLayerId = null, rendering = false, aiTool = null)
            }
            loadWorks()
        }
    }

    fun renameCurrentProject(title: String) {
        val clean = title.trim().take(60).ifBlank { "Мой кадр" }
        pushUndo("title")
        _uiState.update { it.copy(title = clean) }
        scheduleAutosave()
    }

    fun renameProject(id: String, title: String) {
        val clean = title.trim().take(60).ifBlank { "Мой кадр" }
        viewModelScope.launch {
            withContext(Dispatchers.IO) { projects.rename(id, clean) }
            if (_uiState.value.projectId == id) _uiState.update { it.copy(title = clean) }
            loadWorks()
        }
    }

    fun deleteProject(id: String) {
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) { projects.delete(id) }
            postMessage(if (ok) "Проект удалён" else "Не удалось удалить проект")
            loadWorks()
        }
    }

    fun refreshProjects() = loadWorks()

    // ---------------------------------------------------------------------------------------------
    // Autosave, thumbnails, history
    // ---------------------------------------------------------------------------------------------

    private fun scheduleAutosave() {
        autosaveJob?.cancel()
        autosaveJob = viewModelScope.launch {
            delay(900)
            saveProjectNow()
        }
    }

    private suspend fun saveProjectNow() {
        val s = _uiState.value
        val original = s.original ?: return
        if (s.screen != AppScreen.EDITOR && s.projectId == null) return
        var preview = s.preview
        if (preview == null || preview.isRecycled) {
            preview = withContext(Dispatchers.Default) { runCatching { PhotoRenderer.render(original, s.preset, s.adjustments, s.layers, s.crop, 420, s.retouch, s.effects, geometry) }.getOrNull() } ?: return
        }
        val snapshot = s.toSnapshot()
        val createdAt = s.createdAt ?: System.currentTimeMillis()
        val writeOriginal = lastSavedOriginal !== original
        val summary = withContext(Dispatchers.IO) {
            runCatching { projects.save(s.projectId, s.title, createdAt, original, preview, snapshot, writeOriginal) }.getOrNull()
        } ?: return
        lastSavedOriginal = original
        val wasNew = _uiState.value.projectId == null
        _uiState.update { it.copy(projectId = summary.id, createdAt = createdAt, works = (listOf(summary) + it.works.filter { w -> w.id != summary.id }).sortedByDescending { w -> w.updatedAt }) }
        if (wasNew) updateProfile { it.copy(projectsCreated = it.projectsCreated + 1) }
    }

    private fun capture(): DocSnapshot {
        val s = _uiState.value
        return DocSnapshot(s.original, s.preset, s.adjustments, s.retouch, s.effects, s.layers, s.crop, s.selectedLayerId, s.title, geometry, s.faceStatus)
    }

    private fun pushUndo(key: String? = null) {
        val now = System.currentTimeMillis()
        if (key != null && key == lastHistoryKey && now - lastHistoryAt < 700) {
            lastHistoryAt = now
            return
        }
        undoStack.addLast(HistoryEntry(capture(), key ?: "op"))
        while (undoStack.size > 40) undoStack.removeFirst()
        redoStack.clear()
        lastHistoryKey = key
        lastHistoryAt = now
        _uiState.update { it.copy(canUndo = undoStack.isNotEmpty(), canRedo = false) }
    }

    private fun restoreSnapshot(snap: DocSnapshot) {
        enhanceBase = null
        geometry = snap.geometry
        _uiState.update {
            it.copy(
                original = snap.original, preset = snap.preset, adjustments = snap.adjustments, retouch = snap.retouch, effects = snap.effects,
                layers = snap.layers, crop = snap.crop, selectedLayerId = snap.selectedLayerId, title = snap.title,
                faceStatus = snap.faceStatus, canUndo = undoStack.isNotEmpty(), canRedo = redoStack.isNotEmpty(),
                aiTool = null, aiBusy = false, aiError = null, enhanceSuggestion = null, portraitAdvice = emptyList(), backgroundCutout = null, backgroundPreview = null
            )
        }
        lastHistoryKey = null
        schedulePreview()
        scheduleAutosave()
    }

    fun undo() {
        if (undoStack.isEmpty() || _uiState.value.aiTool != null) return
        val entry = undoStack.removeLast()
        redoStack.addLast(HistoryEntry(capture(), entry.key))
        restoreSnapshot(entry.snapshot)
    }

    fun redo() {
        if (redoStack.isEmpty() || _uiState.value.aiTool != null) return
        val entry = redoStack.removeLast()
        undoStack.addLast(HistoryEntry(capture(), entry.key))
        restoreSnapshot(entry.snapshot)
    }

    // ---------------------------------------------------------------------------------------------
    // Preview pump
    // ---------------------------------------------------------------------------------------------

    private fun cancelPreview() {
        previewJob?.cancel()
        previewJob = null
        previewDirty = false
        previewImmediate = false
    }

    /**
     * Single-flight, conflating preview pump. The slider/state updates immediately; while a heavy
     * render is running, newer requests only mark the job dirty. When the current frame finishes,
     * exactly one render of the latest state is started. This prevents a queue of stale renders
     * from accumulating while the user drags a slider.
     */
    private fun schedulePreview(immediate: Boolean = false) {
        previewDirty = true
        if (immediate) previewImmediate = true
        if (previewJob?.isActive == true) return
        previewJob = viewModelScope.launch {
            val myJob = coroutineContext[Job]
            try {
                while (previewDirty) {
                    if (!previewImmediate) delay(16)
                    previewDirty = false
                    previewImmediate = false
                    val s = _uiState.value
                    val original = s.original ?: break
                    if (s.preview == null) _uiState.update { it.copy(rendering = true) }
                    val rendered = withContext(Dispatchers.Default) {
                        runCatching { PhotoRenderer.render(original, s.preset, s.adjustments, s.layers, s.crop, 1100, s.retouch, s.effects, geometry) }.getOrNull()
                    }
                    if (rendered != null && _uiState.value.original === original) {
                        _uiState.update { it.copy(preview = rendered, rendering = false) }
                    } else if (rendered == null && _uiState.value.original === original) {
                        _uiState.update { it.copy(rendering = false) }
                    }
                }
            } finally {
                if (previewJob === myJob) previewJob = null
                if (previewDirty && _uiState.value.screen == AppScreen.EDITOR) schedulePreview(previewImmediate)
            }
        }
    }

    private fun generateLivePreviews(original: Bitmap) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.Default) {
                val filters = EditorPreset.entries.mapNotNull { p ->
                    runCatching { PhotoRenderer.render(original, p, Adjustments(), emptyList(), CropTransform.FULL, 132) }.getOrNull()
                }
                val effects = EffectTool.entries.mapNotNull { tool ->
                    runCatching {
                        val fx = EffectSettings(glow = if (tool == EffectTool.GLOW) 70 else 0, bokeh = if (tool == EffectTool.BOKEH) 70 else 0, leak = if (tool == EffectTool.LEAK) 62 else 0, leakTone = if (tool == EffectTool.LEAK) 1 else 0, prism = if (tool == EffectTool.PRISM) 55 else 0)
                        PhotoRenderer.render(original, EditorPreset.ORIGINAL, Adjustments(), emptyList(), CropTransform.FULL, 132, effects = fx)
                    }.getOrNull()
                }
                filters to effects
            }
            if (_uiState.value.original === original) _uiState.update { it.copy(filterPreviews = result.first, effectPreviews = result.second) }
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Modes, basics, presets, adjustments
    // ---------------------------------------------------------------------------------------------

    fun selectMode(mode: EditorMode) = _uiState.update { it.copy(mode = mode, selectedLayerId = if (mode == EditorMode.STICKERS) it.selectedLayerId else null) }
    fun selectBasicsTool(tool: BasicsTool) = _uiState.update { it.copy(basicsTool = tool) }
    fun selectRetouchGroup(group: RetouchGroup) = _uiState.update { it.copy(retouchGroup = group, retouchTool = toolsFor(group).first()) }
    fun selectRetouchTool(tool: RetouchTool) = _uiState.update { it.copy(retouchTool = tool, retouchGroup = tool.group) }
    fun selectEffectTool(tool: EffectTool) = _uiState.update { it.copy(effectTool = tool) }
    fun setBrushSize(value: Int) = _uiState.update { it.copy(brushSize = value.coerceIn(3, 22)) }
    fun setBrushStrength(value: Int) = _uiState.update { it.copy(brushStrength = value.coerceIn(10, 100)) }

    fun selectPreset(preset: EditorPreset) {
        if (_uiState.value.preset == preset) return
        pushUndo("preset")
        _uiState.update { it.copy(preset = preset) }
        if (preset != EditorPreset.ORIGINAL) updateProfile { it.copy(filtersUsed = it.filtersUsed + 1, favoriteTool = "Фильтры") }
        schedulePreview()
        scheduleAutosave()
    }

    private fun changeAdjustments(key: String, transform: (Adjustments) -> Adjustments) {
        pushUndo(key)
        _uiState.update { it.copy(adjustments = transform(it.adjustments)) }
        if (key == "preset") updateProfile { it.copy(filtersUsed = it.filtersUsed + 1) }
        schedulePreview(); scheduleAutosave()
    }
    fun setExposure(v: Int) = changeAdjustments("exposure") { it.withExposure(v) }
    fun setContrast(v: Int) = changeAdjustments("contrast") { it.withContrast(v) }
    fun setSaturation(v: Int) = changeAdjustments("saturation") { it.withSaturation(v) }
    fun setWarmth(v: Int) = changeAdjustments("warmth") { it.withWarmth(v) }
    fun setFade(v: Int) = changeAdjustments("fade") { it.withFade(v) }
    fun setVignette(v: Int) = changeAdjustments("vignette") { it.withVignette(v) }
    fun setGrain(v: Int) = changeAdjustments("grain") { it.withGrain(v) }
    fun setSharpness(v: Int) = changeAdjustments("sharpness") { it.withSharpness(v) }
    fun setDenoise(v: Int) = changeAdjustments("denoise") { it.withDenoise(v) }
    fun resetAdjustments() { pushUndo("reset-adjust"); _uiState.update { it.copy(adjustments = Adjustments()) }; schedulePreview(); scheduleAutosave() }
    fun resetLook() { pushUndo("reset-look"); _uiState.update { it.copy(preset = EditorPreset.ORIGINAL, adjustments = Adjustments()) }; schedulePreview(); scheduleAutosave() }

    // ---------------------------------------------------------------------------------------------
    // Retouch / effects
    // ---------------------------------------------------------------------------------------------

    fun setRetouchValue(value: Int) {
        val tool = _uiState.value.retouchTool
        if (tool == RetouchTool.AUTO || tool == RetouchTool.LIQUIFY) return
        val wasZero = _uiState.value.retouch.amount(tool) == 0
        pushUndo("retouch-${tool.name}")
        _uiState.update { it.copy(retouch = it.retouch.withAmount(tool, value)) }
        if (wasZero && value != 0) updateProfile { it.copy(retouchesApplied = it.retouchesApplied + 1, favoriteTool = "Ретушь") }
        schedulePreview(); scheduleAutosave()
    }

    fun selectTone(index: Int) {
        val tool = _uiState.value.retouchTool
        if (tonesFor(tool).isEmpty()) return
        pushUndo("tone-${tool.name}")
        _uiState.update { state ->
            var settings = state.retouch.withTone(tool, index)
            if (settings.amount(tool) == 0) settings = settings.withAmount(tool, tool.defaultToneAmount())
            state.copy(retouch = settings)
        }
        schedulePreview(); scheduleAutosave()
    }

    fun applyAutoPortrait() {
        if (_uiState.value.faceStatus != FaceStatus.READY) return
        pushUndo("auto-portrait")
        _uiState.update { it.copy(retouch = autoPortrait()) }
        updateProfile { it.copy(retouchesApplied = it.retouchesApplied + 1, favoriteTool = "Ретушь") }
        postMessage("Автопортрет применён — можно подстроить каждый параметр")
        schedulePreview(); scheduleAutosave()
    }

    fun resetRetouch() { pushUndo("reset-retouch"); _uiState.update { it.copy(retouch = RetouchSettings()) }; schedulePreview(); scheduleAutosave() }
    fun addStroke(stroke: LiquifyStroke) {
        pushUndo("liquify")
        _uiState.update { it.copy(retouch = it.retouch.copy(strokes = (it.retouch.strokes + stroke).takeLast(120))) }
        schedulePreview(); scheduleAutosave()
    }
    fun undoStroke() { if (_uiState.value.retouch.strokes.isEmpty()) return; pushUndo("liquify-undo"); _uiState.update { it.copy(retouch = it.retouch.copy(strokes = it.retouch.strokes.dropLast(1))) }; schedulePreview(); scheduleAutosave() }
    fun clearStrokes() { if (_uiState.value.retouch.strokes.isEmpty()) return; pushUndo("liquify-clear"); _uiState.update { it.copy(retouch = it.retouch.copy(strokes = emptyList())) }; schedulePreview(); scheduleAutosave() }

    fun setEffectAmount(value: Int) {
        val tool = _uiState.value.effectTool
        pushUndo("effect-${tool.name}")
        _uiState.update { it.copy(effects = it.effects.withAmount(tool, value)) }
        schedulePreview(); scheduleAutosave()
    }
    fun setLeakTone(index: Int) { pushUndo("leak-tone"); _uiState.update { it.copy(effects = it.effects.copy(leakTone = index)) }; schedulePreview(); scheduleAutosave() }
    fun applyEffectRecipe(index: Int) { effectRecipes.getOrNull(index)?.let { pushUndo("effect-recipe"); _uiState.update { state -> state.copy(effects = it.second.copy()) }; updateProfile { p -> p.copy(filtersUsed = p.filtersUsed + 1, favoriteTool = "Эффекты") }; schedulePreview(); scheduleAutosave() } }
    fun resetEffects() { pushUndo("reset-effects"); _uiState.update { it.copy(effects = EffectSettings()) }; schedulePreview(); scheduleAutosave() }

    // ---------------------------------------------------------------------------------------------
    // Crop, free transform, layers
    // ---------------------------------------------------------------------------------------------

    fun applyCrop(crop: CropTransform) {
        val normalized = crop.normalized()
        if (normalized == _uiState.value.crop) return
        pushUndo("crop")
        _uiState.update { it.copy(crop = normalized) }
        postMessage("Кадр обновлён")
        schedulePreview(immediate = true); scheduleAutosave()
    }
    fun resetCrop() { if (_uiState.value.crop == CropTransform.FULL) return; pushUndo("crop-reset"); _uiState.update { it.copy(crop = CropTransform.FULL) }; schedulePreview(); scheduleAutosave() }

    /** Replaces the working source while keeping template layers, look and edits (used by Заменить фото). */
    fun replacePhoto(bitmap: Bitmap) {
        val s = _uiState.value
        if (s.original == null) { openPhoto(bitmap, EditorMode.BASICS); return }
        pushUndo("replace-photo")
        geometry = null; lastSavedOriginal = null
        _uiState.update { it.copy(original = bitmap, preview = null, faceStatus = FaceStatus.LOADING, faceRetry = it.faceRetry + 1, crop = CropTransform.FULL) }
        schedulePreview(immediate = true); generateLivePreviews(bitmap); scheduleAutosave()
    }

    /** Destructive 90° pixel rotation with undo; edits/layers stay in the document and can be adjusted. */
    fun rotateOriginal90() {
        val original = _uiState.value.original ?: return
        pushUndo("rotate-90")
        val matrix = android.graphics.Matrix().apply { postRotate(90f) }
        val rotated = Bitmap.createBitmap(original, 0, 0, original.width, original.height, matrix, true)
        geometry = null; lastSavedOriginal = null
        _uiState.update { it.copy(original = rotated, preview = null, crop = CropTransform.FULL, faceStatus = FaceStatus.LOADING, faceRetry = it.faceRetry + 1) }
        schedulePreview(immediate = true); generateLivePreviews(rotated); scheduleAutosave()
    }

    fun addTextLayer(text: String = "Твой текст") {
        pushUndo("add-text")
        val layer = OverlayLayer(id = nextLayerId++, kind = LayerKind.TEXT, name = text.take(20), text = text, x = 0.5f, y = 0.5f, fontSize = 0.1f, font = LayerFont.DISPLAY, color = 0xFFFFFFFF.toInt(), badge = false)
        _uiState.update { it.copy(layers = it.layers + layer, selectedLayerId = layer.id, mode = EditorMode.BASICS, basicsTool = BasicsTool.TEXT) }
        schedulePreview(); scheduleAutosave()
    }

    fun addSticker(kind: StickerKind) {
        pushUndo("add-sticker-${kind.name}")
        val layer = OverlayLayer(id = nextLayerId++, kind = LayerKind.STICKER, name = kind.label, sticker = kind, x = 0.5f, y = 0.5f, fontSize = 0.17f, color = PhotoRenderer.defaultStickerColor(kind), rotation = 0f)
        _uiState.update { it.copy(layers = it.layers + layer, selectedLayerId = layer.id, mode = EditorMode.STICKERS) }
        schedulePreview(); scheduleAutosave()
    }

    fun selectLayer(id: Long?) = _uiState.update { it.copy(selectedLayerId = id) }

    fun updateSelectedLayer(key: String = "layer-edit", transform: (OverlayLayer) -> OverlayLayer) {
        val id = _uiState.value.selectedLayerId ?: return
        pushUndo(key)
        _uiState.update { state -> state.copy(layers = state.layers.map { if (it.id == id && !it.locked) transform(it).copy(id = id) else it }) }
        schedulePreview(); scheduleAutosave()
    }

    fun updateLayer(id: Long, key: String = "layer-edit-${id}", transform: (OverlayLayer) -> OverlayLayer) {
        if (_uiState.value.layers.none { it.id == id }) return
        pushUndo(key)
        _uiState.update { state -> state.copy(layers = state.layers.map { if (it.id == id) transform(it).copy(id = id) else it }) }
        schedulePreview(); scheduleAutosave()
    }

    fun moveSelectedLayer(x: Float, y: Float) = updateSelectedLayer("layer-move") { it.copy(x = x.coerceIn(0f, 1f), y = y.coerceIn(0f, 1f)) }
    fun nudgeSelectedLayer(dx: Float, dy: Float) = updateSelectedLayer("layer-move") { it.copy(x = (it.x + dx).coerceIn(0f, 1f), y = (it.y + dy).coerceIn(0f, 1f)) }
    fun deleteLayer(id: Long) {
        if (_uiState.value.layers.none { it.id == id }) return
        pushUndo("delete-layer")
        _uiState.update { s -> s.copy(layers = s.layers.filterNot { it.id == id }, selectedLayerId = if (s.selectedLayerId == id) null else s.selectedLayerId) }
        schedulePreview(); scheduleAutosave()
    }
    fun duplicateLayer(id: Long) {
        val layer = _uiState.value.layers.firstOrNull { it.id == id } ?: return
        pushUndo("duplicate-layer")
        val copy = layer.copy(id = nextLayerId++, x = (layer.x + 0.04f).coerceAtMost(0.95f), y = (layer.y + 0.04f).coerceAtMost(0.95f), name = (layer.name.ifBlank { layer.text.take(18) } + " копия").take(32))
        _uiState.update { it.copy(layers = it.layers + copy, selectedLayerId = copy.id) }
        schedulePreview(); scheduleAutosave()
    }
    fun toggleLayerVisibility(id: Long) {
        pushUndo("layer-visibility")
        _uiState.update { s -> s.copy(layers = s.layers.map { if (it.id == id) it.copy(visible = !it.visible) else it }) }
        schedulePreview(); scheduleAutosave()
    }
    fun toggleLayerLock(id: Long) {
        pushUndo("layer-lock")
        _uiState.update { s -> s.copy(layers = s.layers.map { if (it.id == id) it.copy(locked = !it.locked) else it }) }
        scheduleAutosave()
    }
    fun moveLayer(id: Long, delta: Int) {
        val list = _uiState.value.layers.toMutableList()
        val from = list.indexOfFirst { it.id == id }
        val to = (from + delta).coerceIn(0, list.lastIndex)
        if (from < 0 || from == to) return
        pushUndo("layer-order")
        val item = list.removeAt(from); list.add(to, item)
        _uiState.update { it.copy(layers = list) }
        schedulePreview(); scheduleAutosave()
    }
    fun clearLayers() { if (_uiState.value.layers.isEmpty()) return; pushUndo("clear-layers"); _uiState.update { it.copy(layers = emptyList(), selectedLayerId = null) }; schedulePreview(); scheduleAutosave() }

    // ---------------------------------------------------------------------------------------------
    // Face detection and AI Studio
    // ---------------------------------------------------------------------------------------------

    fun setFaceGeometry(result: FaceGeometry?) {
        geometry = result
        _uiState.update { it.copy(faceStatus = if (result != null && result.isValid) FaceStatus.READY else FaceStatus.NONE) }
        val s = _uiState.value
        if (s.aiTool == AITool.PORTRAIT) runPortraitAdvice()
        if (s.retouch.isActive || s.effects.isActive) schedulePreview()
    }

    fun faceDetectionFailed() = _uiState.update { it.copy(faceStatus = FaceStatus.ERROR) }

    fun retryFace() = _uiState.update { it.copy(faceStatus = FaceStatus.LOADING, faceRetry = it.faceRetry + 1) }

    fun openAiTool(tool: AITool) {
        val s = _uiState.value
        val original = s.original ?: run { postMessage("Сначала выберите фото"); return }
        if (s.aiTool != null) cancelAi()
        pushUndo("ai-${tool.name}")
        _uiState.update { it.copy(aiTool = tool, aiBusy = true, aiError = null) }
        when (tool) {
            AITool.BACKGROUND -> runBackgroundCutout(original)
            AITool.ENHANCE -> runEnhance(original)
            AITool.PORTRAIT -> if (s.faceStatus == FaceStatus.LOADING || s.faceStatus == FaceStatus.IDLE) { _uiState.update { it.copy(aiBusy = true) } } else runPortraitAdvice()
            AITool.OCR -> runOcr(original)
            AITool.UPSCALE -> runUpscale(original)
        }
    }

    fun cancelAi() {
        val s = _uiState.value
        if (s.aiTool == null) return
        aiJob?.cancel(); backgroundJob?.cancel()
        val last = undoStack.lastOrNull()
        if (last != null && last.key == "ai-${s.aiTool!!.name}") {
            undoStack.removeLast()
            enhanceBase = null
            restoreSnapshot(last.snapshot)
        }
        _uiState.update { it.copy(aiTool = null, aiBusy = false, aiError = null, enhanceSuggestion = null, portraitAdvice = emptyList(), portraitSuggested = null, ocrText = "", ocrLines = emptyList(), ocrDone = false, backgroundCutout = null, backgroundPreview = null, upscaleProgress = 0f, upscaleResult = null, upscaleDone = false, upscaleError = null, canUndo = undoStack.isNotEmpty()) }
    }

    /** Applies edits made inside the AI sheet and closes it (history entry was pushed on open). */
    fun finishAi() {
        val s = _uiState.value
        val tool = s.aiTool ?: return
        when (tool) {
            AITool.ENHANCE -> {
                enhanceBase = null
                if (s.adjustments != undoStack.lastOrNull()?.snapshot?.adjustments) updateProfile { it.copy(aiOps = it.aiOps + 1, aiToolUses = it.aiToolUses + 1) }
                _uiState.update { it.copy(aiTool = null, aiBusy = false, aiError = null, enhanceSuggestion = null) }
                schedulePreview(); scheduleAutosave()
            }
            AITool.PORTRAIT -> {
                _uiState.update { it.copy(aiTool = null, aiBusy = false, aiError = null, portraitAdvice = emptyList(), portraitSuggested = null) }
                updateProfile { it.copy(aiOps = it.aiOps + 1, aiToolUses = it.aiToolUses + 1, retouchesApplied = it.retouchesApplied + 1, favoriteTool = "Smart Portrait") }
                schedulePreview(); scheduleAutosave()
            }
            AITool.OCR -> {
                _uiState.update { it.copy(aiTool = null, aiBusy = false, aiError = null, ocrText = "", ocrLines = emptyList(), ocrDone = false) }
            }
            AITool.BACKGROUND -> applyBackground()
            AITool.UPSCALE -> applyUpscale()
        }
    }

    private fun runEnhance(original: Bitmap) {
        viewModelScope.launch {
            val strength = _uiState.value.enhanceStrength
            val suggestion = withContext(Dispatchers.Default) { runCatching { EnhanceEngine.analyze(original) }.getOrNull() }
            if (suggestion == null) { _uiState.update { it.copy(aiBusy = false, aiError = "Не удалось проанализировать изображение") }; return@launch }
            val base = undoStack.lastOrNull()?.snapshot?.adjustments ?: _uiState.value.adjustments
            enhanceBase = base
            _uiState.update { it.copy(enhanceSuggestion = suggestion, enhanceStrength = strength, aiBusy = false) }
            setEnhanceStrength(strength)
        }
    }

    fun setEnhanceStrength(value: Int) {
        val s = _uiState.value
        val suggestion = s.enhanceSuggestion ?: return
        val base = enhanceBase ?: s.adjustments.also { enhanceBase = it }
        val k = value.coerceIn(0, 100) / 100f
        val scaled = EnhanceEngine.scaled(suggestion, value)
        _uiState.update {
            it.copy(enhanceStrength = value.coerceIn(0, 100), adjustments = base.enhancedBy(scaled.exposure, scaled.contrast, scaled.saturation, scaled.warmth, scaled.sharpness, scaled.denoise))
        }
        // Don't create one history entry per slider tick; the sheet's opening snapshot is the undo point.
        schedulePreview(); scheduleAutosave()
    }

    private fun runPortraitAdvice() {
        aiJob?.cancel()
        val original = _uiState.value.original ?: return
        aiJob = viewModelScope.launch {
            val geo = geometry
            val result = withContext(Dispatchers.Default) { runCatching { PortraitAdvisor.analyze(original, geo) }.getOrNull() }
            if (result == null) { _uiState.update { it.copy(aiBusy = false, aiError = "Анализ портрета не удался") }; return@launch }
            _uiState.update { it.copy(aiBusy = false, portraitAdvice = result.first, portraitSuggested = result.second) }
        }
    }

    fun applyPortraitAdvice() {
        val suggested = _uiState.value.portraitSuggested ?: return
        _uiState.update { it.copy(retouch = mergeRetouch(it.retouch, suggested)) }
        finishAi()
    }

    private fun mergeRetouch(base: RetouchSettings, suggestion: RetouchSettings): RetouchSettings {
        // Suggested preset starts from neutral values; add its positive changes to the user's settings
        // without touching manual liquify strokes or neutralising the user's existing look.
        var out = base
        for (tool in RetouchTool.entries) {
            if (tool == RetouchTool.AUTO || tool == RetouchTool.LIQUIFY) continue
            val delta = suggestion.amount(tool)
            if (delta == 0) continue
            val value = (base.amount(tool) + delta).coerceIn(if (tool == RetouchTool.FACE_SLIM) -50 else 0, if (tool == RetouchTool.FACE_SLIM) 50 else 100)
            out = out.withAmount(tool, value)
            if (tonesFor(tool).isNotEmpty() && base.amount(tool) == 0) out = out.withTone(tool, suggestion.toneIndex(tool))
        }
        return out
    }

    private fun runOcr(original: Bitmap) {
        aiJob?.cancel()
        aiJob = viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { OcrEngine.recognize(context, original) }.getOrNull() } ?: OcrResult("", emptyList())
            _uiState.update { it.copy(aiBusy = false, ocrText = result.text, ocrLines = result.lines, ocrDone = true, aiError = if (result.text.isBlank()) "Текст не найден. Попробуйте фото чётче и крупнее." else null) }
        }
    }

    fun addOcrAsLayer() {
        val text = _uiState.value.ocrLines.joinToString("\n").take(280).ifBlank { _uiState.value.ocrText.take(280) }
        if (text.isBlank()) return
        val layer = OverlayLayer(id = nextLayerId++, kind = LayerKind.TEXT, name = "Текст с фото", text = text, x = 0.5f, y = 0.5f, fontSize = if (text.lines().size > 3) 0.052f else 0.07f, font = LayerFont.SANS, color = 0xFFFFFFFF.toInt(), badge = true, bgColor = 0xCC111A16.toInt(), shadow = false)
        _uiState.update { it.copy(layers = it.layers + layer, selectedLayerId = layer.id, mode = EditorMode.BASICS, basicsTool = BasicsTool.TEXT) }
        updateProfile { it.copy(aiOps = it.aiOps + 1, aiToolUses = it.aiToolUses + 1) }
        finishAi()
        schedulePreview(); scheduleAutosave()
    }

    // ---- Background Lab -------------------------------------------------------------------------

    private fun runBackgroundCutout(original: Bitmap) {
        aiJob?.cancel()
        aiJob = viewModelScope.launch {
            val cut = BackgroundAi.cutout(original)
            if (cut == null) {
                _uiState.update { it.copy(aiBusy = false, aiError = "Не удалось выделить человека. Background Lab лучше всего работает на портретах и селфи.") }
                return@launch
            }
            _uiState.update { it.copy(backgroundCutout = cut, aiBusy = false, aiError = null) }
            recomputeBackgroundPreview()
        }
    }

    fun setBackgroundMode(mode: BackgroundMode) { _uiState.update { it.copy(backgroundMode = mode) }; recomputeBackgroundPreview() }
    fun setBackgroundColor(index: Int) { _uiState.update { it.copy(backgroundColor = BackgroundEngine.colors.getOrNull(index)?.second ?: 0xFFF3F4EE.toInt()) }; recomputeBackgroundPreview() }
    fun setBackgroundGradient(index: Int) { _uiState.update { it.copy(backgroundGradient = index, backgroundMode = BackgroundMode.GRADIENT) }; recomputeBackgroundPreview() }
    fun setBackgroundBlur(value: Int) { _uiState.update { it.copy(backgroundBlur = value.coerceIn(0, 100), backgroundMode = BackgroundMode.BLUR) }; recomputeBackgroundPreview() }
    fun setBackgroundCustom(bitmap: Bitmap?) {
        backgroundCustomBitmap?.let { if (!it.isRecycled) it.recycle() }
        backgroundCustomBitmap = bitmap
        _uiState.update { it.copy(backgroundCustom = bitmap, backgroundMode = if (bitmap != null) BackgroundMode.IMAGE else it.backgroundMode) }
        recomputeBackgroundPreview()
    }
    private fun recomputeBackgroundPreview() {
        backgroundJob?.cancel()
        backgroundJob = viewModelScope.launch {
            val s = _uiState.value
            val cutout = s.backgroundCutout ?: return@launch
            val preview = withContext(Dispatchers.Default) {
                runCatching { BackgroundEngine.compose(cutout, s.original, s.backgroundMode, s.backgroundColor, s.backgroundGradient, s.backgroundBlur, backgroundCustomBitmap, maxSide = 900) }.getOrNull()
            }
            if (preview != null) _uiState.update { it.copy(backgroundPreview = preview) }
        }
    }
    private fun applyBackground() {
        val s = _uiState.value
        val cutout = s.backgroundCutout ?: run { _uiState.update { it.copy(aiTool = null, aiBusy = false) }; return }
        viewModelScope.launch {
            val mode = s.backgroundMode; val original = s.original
            val composed = withContext(Dispatchers.Default) {
                runCatching { BackgroundEngine.compose(cutout, original, mode, s.backgroundColor, s.backgroundGradient, s.backgroundBlur, backgroundCustomBitmap, maxSide = null) }.getOrNull()
            }
            if (composed == null) { _uiState.update { it.copy(aiBusy = false, aiError = "Не удалось собрать фон") }; return@launch }
            // Keep AI entry in undo history; clear only ephemeral AI state.
            enhanceBase = null; geometry = null
            _uiState.update {
                it.copy(original = composed, preview = null, faceStatus = FaceStatus.LOADING, faceRetry = it.faceRetry + 1, aiTool = null, aiBusy = false, aiError = null,
                    backgroundCutout = null, backgroundPreview = null, backgroundCustom = null, backgroundMode = BackgroundMode.REMOVE, title = it.title)
            }
            backgroundCustomBitmap?.let { if (!it.isRecycled) it.recycle() }; backgroundCustomBitmap = null
            updateProfile { it.copy(aiOps = it.aiOps + 1, aiToolUses = it.aiToolUses + 1, favoriteTool = "Background Lab") }
            lastSavedOriginal = null
            postMessage("Фон применён. Исходник можно вернуть кнопкой отмены.")
            schedulePreview(immediate = true); generateLivePreviews(composed); scheduleAutosave()
        }
    }

    // ---- AI Upscale -----------------------------------------------------------------------------

    private fun runUpscale(original: Bitmap) {
        aiJob?.cancel()
        _uiState.update { it.copy(aiBusy = true, upscaleProgress = 0f, upscaleResult = null, upscaleDone = false, upscaleError = null) }
        aiJob = viewModelScope.launch {
            val result = withContext(Dispatchers.Default) {
                runCatching {
                    UpscaleEngine.upscale(context, original) { progress ->
                        _uiState.update { it.copy(upscaleProgress = progress.coerceIn(0f, 1f)) }
                    }
                }.getOrNull()
            }
            if (result == null) {
                _uiState.update { it.copy(aiBusy = false, aiError = UpscaleEngine.lastError ?: "AI Upscale недоступен: не удалось выполнить увеличение на этом устройстве.", upscaleError = "Модель не смогла обработать это фото") }
            } else {
                _uiState.update { it.copy(aiBusy = false, upscaleResult = result, upscaleDone = true, upscaleProgress = 1f, aiError = null) }
            }
        }
    }

    private fun applyUpscale() {
        val s = _uiState.value
        val result = s.upscaleResult ?: run { _uiState.update { it.copy(aiTool = null, aiBusy = false) }; return }
        enhanceBase = null; geometry = null
        _uiState.update { it.copy(original = result, preview = null, faceStatus = FaceStatus.LOADING, faceRetry = it.faceRetry + 1, aiTool = null, aiBusy = false, aiError = null, upscaleResult = null, upscaleDone = false, upscaleProgress = 0f, crop = CropTransform.FULL) }
        updateProfile { it.copy(aiOps = it.aiOps + 1, aiToolUses = it.aiToolUses + 1, favoriteTool = "AI Upscale") }
        lastSavedOriginal = null
        postMessage("AI Upscale применён: ${result.width} × ${result.height}. Отмена вернёт исходное разрешение.")
        schedulePreview(immediate = true); generateLivePreviews(result); scheduleAutosave()
    }

    // ---------------------------------------------------------------------------------------------
    // Export
    // ---------------------------------------------------------------------------------------------

    fun setExporting(value: Boolean) = _uiState.update { it.copy(exporting = value) }
    fun registerExport() = updateProfile { it.copy(exports = it.exports + 1) }

    suspend fun renderExport(scalePercent: Int = 100): Bitmap? {
        val s = _uiState.value
        val original = s.original ?: return null
        setExporting(true)
        val full = withContext(Dispatchers.Default) {
            runCatching { PhotoRenderer.render(original, s.preset, s.adjustments, s.layers, s.crop, null, s.retouch, s.effects, geometry) }.getOrNull()
        }
        setExporting(false)
        if (full == null) return null
        val p = scalePercent.coerceIn(25, 100)
        if (p >= 100) return full
        val out = Bitmap.createScaledBitmap(full, (full.width * p / 100f).roundToInt().coerceAtLeast(1), (full.height * p / 100f).roundToInt().coerceAtLeast(1), true)
        if (out !== full) full.recycle()
        return out
    }

    // ---------------------------------------------------------------------------------------------
    // Updates, messages, storage
    // ---------------------------------------------------------------------------------------------

    fun checkForUpdates() {
        if (updateJob?.isActive == true) return
        _uiState.update { it.copy(updateStatus = UpdateStatus.CHECKING, updateError = null) }
        updateJob = viewModelScope.launch {
            val result = runCatching { withContext(Dispatchers.IO) { UpdateRepository.fetch() } }
            val info: UpdateInfo? = result.getOrNull()
            if (info == null) {
                _uiState.update { it.copy(updateStatus = UpdateStatus.ERROR, updateError = "Не удалось проверить обновления. Проверьте подключение к интернету.", updateCheckedAt = System.currentTimeMillis()) }
            } else {
                val newer = UpdateRepository.isNewer(info.versionCode, BuildConfig.VERSION_CODE)
                _uiState.update { it.copy(updateStatus = if (newer) UpdateStatus.AVAILABLE else UpdateStatus.UP_TO_DATE, updateInfo = info, updateError = null, updateCheckedAt = System.currentTimeMillis()) }
            }
        }
    }

    fun updateDownloadStarted() = _uiState.update { it.copy(updateStatus = UpdateStatus.DOWNLOADING, updateProgress = 0f, updateError = null) }
    fun updateDownloadProgress(percent: Int) = _uiState.update { it.copy(updateProgress = percent.coerceIn(0, 100) / 100f) }
    fun updateVerifying() = _uiState.update { it.copy(updateStatus = UpdateStatus.VERIFYING, updateProgress = 1f) }
    fun updateReady() = _uiState.update { it.copy(updateStatus = UpdateStatus.READY, updateProgress = 1f, updateError = null) }
    fun updateFailed(message: String) = _uiState.update { it.copy(updateStatus = UpdateStatus.ERROR, updateError = message) }

    fun postMessage(message: String) = _uiState.update { it.copy(message = message) }
    fun clearMessage() = _uiState.update { it.copy(message = null) }

    fun storageUsageMb(): Double = runCatching { projects.storageBytes() / 1024.0 / 1024.0 }.getOrDefault(0.0)

    fun closeAll() { /* reserved for lifecycle hooks */ }
}
