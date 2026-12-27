package ru.motiv.studio.editor

import android.graphics.Bitmap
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
import ru.motiv.studio.BuildConfig
import ru.motiv.studio.domain.FaceGeometry
import ru.motiv.studio.domain.PhotoRenderer
import ru.motiv.studio.model.Adjustments
import ru.motiv.studio.model.AppTab
import ru.motiv.studio.model.BasicsTool
import ru.motiv.studio.model.EditorMode
import ru.motiv.studio.model.EditorPreset
import ru.motiv.studio.model.EditorUiState
import ru.motiv.studio.model.EffectSettings
import ru.motiv.studio.model.EffectTool
import ru.motiv.studio.model.FaceStatus
import ru.motiv.studio.model.LiquifyStroke
import ru.motiv.studio.model.RetouchGroup
import ru.motiv.studio.model.RetouchSettings
import ru.motiv.studio.model.RetouchTool
import ru.motiv.studio.model.SavedWork
import ru.motiv.studio.model.StickerKind
import ru.motiv.studio.model.UpdateStatus
import ru.motiv.studio.model.amount
import ru.motiv.studio.model.autoPortrait
import ru.motiv.studio.model.defaultToneAmount
import ru.motiv.studio.model.effectRecipes
import ru.motiv.studio.model.toneIndex
import ru.motiv.studio.model.toolsFor
import ru.motiv.studio.model.withAmount
import ru.motiv.studio.model.withTone
import ru.motiv.studio.updater.UpdateRepository

/**
 * Single state holder. It never touches Context, navigation or the installer:
 * decoding, face detection, download and installation live at the UI boundary.
 */
class EditorViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(EditorUiState())
    val uiState: StateFlow<EditorUiState> = _uiState.asStateFlow()
    private var previewJob: Job? = null
    private var geometry: FaceGeometry? = null

    // ------------------------------------------------------------ navigation
    fun selectTab(tab: AppTab) = _uiState.update { it.copy(appTab = tab) }

    fun openPhoto(bitmap: Bitmap, startMode: EditorMode = EditorMode.RETOUCH) {
        previewJob?.cancel()
        geometry = null
        _uiState.update {
            it.copy(
                original = bitmap, preview = null, rendering = true, exporting = false,
                preset = EditorPreset.ORIGINAL, adjustments = Adjustments(), mode = startMode,
                basicsTool = BasicsTool.LIGHT, retouchGroup = RetouchGroup.SKIN, retouchTool = RetouchTool.AUTO,
                retouch = RetouchSettings(), effectTool = EffectTool.GLOW, effects = EffectSettings(), sticker = null,
                faceStatus = FaceStatus.LOADING, faceRetry = it.faceRetry + 1, captionEnabled = false, aspect = null,
                title = "Мой кадр", message = null
            )
        }
        schedulePreview(immediate = true)
    }

    fun closeEditor() {
        previewJob?.cancel()
        geometry = null
        _uiState.update {
            it.copy(original = null, preview = null, rendering = false, exporting = false, faceStatus = FaceStatus.IDLE, message = null)
        }
    }

    // ------------------------------------------------------------ editor tools
    fun selectPreset(preset: EditorPreset) {
        _uiState.update { it.copy(preset = preset, adjustments = Adjustments()) }
        schedulePreview()
    }

    fun selectMode(mode: EditorMode) = _uiState.update { it.copy(mode = mode) }
    fun selectBasicsTool(tool: BasicsTool) = _uiState.update { it.copy(basicsTool = tool) }
    fun selectRetouchGroup(group: RetouchGroup) = _uiState.update { it.copy(retouchGroup = group, retouchTool = toolsFor(group).first()) }
    fun selectRetouchTool(tool: RetouchTool) = _uiState.update { it.copy(retouchTool = tool) }
    fun selectEffectTool(tool: EffectTool) = _uiState.update { it.copy(effectTool = tool) }
    fun setBrushSize(value: Int) = _uiState.update { it.copy(brushSize = value.coerceIn(3, 22)) }
    fun setBrushStrength(value: Int) = _uiState.update { it.copy(brushStrength = value.coerceIn(10, 100)) }

    fun setExposure(value: Int) { _uiState.update { it.copy(adjustments = it.adjustments.withExposure(value)) }; schedulePreview() }
    fun setContrast(value: Int) { _uiState.update { it.copy(adjustments = it.adjustments.withContrast(value)) }; schedulePreview() }
    fun setSaturation(value: Int) { _uiState.update { it.copy(adjustments = it.adjustments.withSaturation(value)) }; schedulePreview() }
    fun setWarmth(value: Int) { _uiState.update { it.copy(adjustments = it.adjustments.withWarmth(value)) }; schedulePreview() }
    fun setCaptionEnabled(enabled: Boolean) { _uiState.update { it.copy(captionEnabled = enabled) }; schedulePreview() }
    fun setAspect(aspect: Float?) { _uiState.update { it.copy(aspect = aspect) }; schedulePreview() }
    fun resetLook() { _uiState.update { it.copy(preset = EditorPreset.ORIGINAL, adjustments = Adjustments()) }; schedulePreview() }

    fun setRetouchValue(value: Int) {
        val tool = _uiState.value.retouchTool
        if (tool == RetouchTool.AUTO || tool == RetouchTool.LIQUIFY) return
        _uiState.update { it.copy(retouch = it.retouch.withAmount(tool, value)) }
        schedulePreview()
    }

    fun selectTone(index: Int) {
        val tool = _uiState.value.retouchTool
        _uiState.update { state ->
            var next = state.retouch.withTone(tool, index)
            if (next.amount(tool) == 0) next = next.withAmount(tool, tool.defaultToneAmount())
            state.copy(retouch = next)
        }
        schedulePreview()
    }

    fun applyAutoPortrait() {
        if (_uiState.value.faceStatus != FaceStatus.READY) return
        _uiState.update { it.copy(retouch = autoPortrait()) }
        schedulePreview()
        postMessage("Автопортрет готов. Подстройте силу любого инструмента под себя.")
    }

    fun resetRetouch() {
        _uiState.update { it.copy(retouch = RetouchSettings(), retouchGroup = RetouchGroup.SKIN, retouchTool = RetouchTool.AUTO) }
        schedulePreview()
    }

    fun addStroke(stroke: LiquifyStroke) {
        _uiState.update { it.copy(retouch = it.retouch.copy(strokes = it.retouch.strokes + stroke)) }
        schedulePreview()
    }

    fun undoStroke() {
        _uiState.update { it.copy(retouch = it.retouch.copy(strokes = it.retouch.strokes.dropLast(1))) }
        schedulePreview()
    }

    fun clearStrokes() {
        _uiState.update { it.copy(retouch = it.retouch.copy(strokes = emptyList())) }
        schedulePreview()
    }

    fun setEffectAmount(value: Int) {
        val tool = _uiState.value.effectTool
        _uiState.update { it.copy(effects = it.effects.withAmount(tool, value)) }
        schedulePreview()
    }

    fun setLeakTone(index: Int) { _uiState.update { it.copy(effects = it.effects.copy(leakTone = index)) }; schedulePreview() }
    fun applyEffectRecipe(index: Int) { effectRecipes.getOrNull(index)?.let { _uiState.update { state -> state.copy(effects = it.second.copy()) }; schedulePreview() } }
    fun resetEffects() { _uiState.update { it.copy(effects = EffectSettings()) }; schedulePreview() }
    fun toggleSticker(kind: StickerKind?) { _uiState.update { it.copy(sticker = if (it.sticker == kind) null else kind) }; schedulePreview() }

    // ------------------------------------------------------------ portrait model
    fun setFaceGeometry(result: FaceGeometry?) {
        geometry = result
        _uiState.update { it.copy(faceStatus = if (result != null) FaceStatus.READY else FaceStatus.NONE) }
        if (_uiState.value.retouch.isActive || _uiState.value.effects.isActive) schedulePreview()
    }

    fun faceDetectionFailed() = _uiState.update { it.copy(faceStatus = FaceStatus.ERROR) }

    fun retryFace() {
        geometry = null
        _uiState.update { it.copy(faceStatus = FaceStatus.LOADING, faceRetry = it.faceRetry + 1) }
    }

    // ------------------------------------------------------------ works
    fun addWork(thumbnail: Bitmap) {
        _uiState.update { it.copy(works = listOf(SavedWork(it.title, thumbnail, System.currentTimeMillis())) + it.works) }
    }

    // ------------------------------------------------------------ updates
    fun checkForUpdates() {
        val status = _uiState.value.updateStatus
        if (status == UpdateStatus.CHECKING || status == UpdateStatus.DOWNLOADING || status == UpdateStatus.VERIFYING) return
        viewModelScope.launch {
            _uiState.update { it.copy(updateStatus = UpdateStatus.CHECKING, updateError = null) }
            try {
                val info = UpdateRepository.fetch()
                val newer = UpdateRepository.isNewer(info.versionCode, BuildConfig.VERSION_CODE)
                _uiState.update {
                    it.copy(
                        updateStatus = if (newer) UpdateStatus.AVAILABLE else UpdateStatus.UP_TO_DATE,
                        updateInfo = info, updateCheckedAt = System.currentTimeMillis(), updateProgress = 0f, updateError = null
                    )
                }
            } catch (error: Throwable) {
                _uiState.update { it.copy(updateStatus = UpdateStatus.ERROR, updateError = error.message ?: "Не удалось проверить обновления") }
            }
        }
    }

    fun updateDownloadStarted() = _uiState.update { it.copy(updateStatus = UpdateStatus.DOWNLOADING, updateProgress = 0f, updateError = null) }
    fun updateDownloadProgress(percent: Int) = _uiState.update { it.copy(updateProgress = percent.coerceIn(0, 100) / 100f) }
    fun updateVerifying() = _uiState.update { it.copy(updateStatus = UpdateStatus.VERIFYING, updateProgress = 1f) }
    fun updateReady() = _uiState.update { it.copy(updateStatus = UpdateStatus.READY, updateProgress = 1f, updateError = null) }
    fun updateFailed(message: String) = _uiState.update { it.copy(updateStatus = UpdateStatus.ERROR, updateError = message) }

    fun setExporting(exporting: Boolean) = _uiState.update { it.copy(exporting = exporting) }
    fun postMessage(message: String) = _uiState.update { it.copy(message = message) }
    fun clearMessage() = _uiState.update { it.copy(message = null) }

    // ------------------------------------------------------------ rendering
    suspend fun renderExport(): Bitmap? {
        val s = _uiState.value
        val original = s.original ?: return null
        return withContext(Dispatchers.Default) {
            runCatching {
                PhotoRenderer.render(
                    source = original, preset = s.preset, adjustments = s.adjustments, captionEnabled = s.captionEnabled,
                    caption = "твой момент", aspect = s.aspect, maxDimension = null,
                    retouch = s.retouch, effects = s.effects, geometry = geometry, sticker = s.sticker
                )
            }.getOrNull()
        }
    }

    private fun schedulePreview(immediate: Boolean = false) {
        previewJob?.cancel()
        previewJob = viewModelScope.launch {
            if (!immediate) delay(60)
            val s = _uiState.value
            val original = s.original ?: return@launch
            _uiState.update { it.copy(rendering = true) }
            val preview = withContext(Dispatchers.Default) {
                runCatching {
                    PhotoRenderer.render(
                        source = original, preset = s.preset, adjustments = s.adjustments, captionEnabled = s.captionEnabled,
                        caption = "твой момент", aspect = s.aspect, maxDimension = 1080,
                        retouch = s.retouch, effects = s.effects, geometry = geometry, sticker = s.sticker
                    )
                }.getOrNull()
            }
            _uiState.update { it.copy(preview = preview ?: it.preview, rendering = false) }
            if (preview == null) postMessage("Не удалось обработать кадр. Попробуйте уменьшить силу.")
        }
    }
}
