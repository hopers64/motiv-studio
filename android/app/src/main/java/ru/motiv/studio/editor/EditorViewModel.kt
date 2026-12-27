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
import ru.motiv.studio.domain.PhotoRenderer
import ru.motiv.studio.model.Adjustments
import ru.motiv.studio.model.EditorPreset
import ru.motiv.studio.model.EditorTool
import ru.motiv.studio.model.EditorUiState

/**
 * One state holder for the whole app. It never touches Context or navigation;
 * bitmap decoding and saving live at the UI boundary.
 */
class EditorViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(EditorUiState())
    val uiState: StateFlow<EditorUiState> = _uiState.asStateFlow()

    private var previewJob: Job? = null

    fun openPhoto(bitmap: Bitmap) {
        previewJob?.cancel()
        _uiState.value = EditorUiState(
            original = bitmap,
            preview = null,
            rendering = true,
            title = "Мой кадр"
        )
        schedulePreview(immediate = true)
    }

    fun closeEditor() {
        previewJob?.cancel()
        _uiState.value = EditorUiState()
    }

    fun selectPreset(preset: EditorPreset) {
        _uiState.update { it.copy(preset = preset, adjustments = Adjustments()) }
        schedulePreview()
    }

    fun selectTool(tool: EditorTool) {
        _uiState.update { it.copy(tool = tool) }
    }

    fun setExposure(value: Int) {
        _uiState.update { it.copy(adjustments = it.adjustments.withExposure(value)) }
        schedulePreview()
    }

    fun setContrast(value: Int) {
        _uiState.update { it.copy(adjustments = it.adjustments.withContrast(value)) }
        schedulePreview()
    }

    fun setSaturation(value: Int) {
        _uiState.update { it.copy(adjustments = it.adjustments.withSaturation(value)) }
        schedulePreview()
    }

    fun setWarmth(value: Int) {
        _uiState.update { it.copy(adjustments = it.adjustments.withWarmth(value)) }
        schedulePreview()
    }

    fun setCaptionEnabled(enabled: Boolean) {
        _uiState.update { it.copy(captionEnabled = enabled) }
        schedulePreview()
    }

    fun setAspect(aspect: Float?) {
        _uiState.update { it.copy(aspect = aspect) }
        schedulePreview()
    }

    fun setExporting(exporting: Boolean) {
        _uiState.update { it.copy(exporting = exporting) }
    }

    fun postMessage(message: String) {
        _uiState.update { it.copy(message = message) }
    }

    fun clearMessage() {
        _uiState.update { it.copy(message = null) }
    }

    fun resetLook() {
        _uiState.update { it.copy(preset = EditorPreset.ORIGINAL, adjustments = Adjustments()) }
        schedulePreview()
    }

    suspend fun renderExport(): Bitmap? {
        val snapshot = _uiState.value
        val original = snapshot.original ?: return null
        return withContext(Dispatchers.Default) {
            PhotoRenderer.render(
                source = original,
                preset = snapshot.preset,
                adjustments = snapshot.adjustments,
                captionEnabled = snapshot.captionEnabled,
                caption = "твой момент",
                aspect = snapshot.aspect,
                maxDimension = null
            )
        }
    }

    private fun schedulePreview(immediate: Boolean = false) {
        previewJob?.cancel()
        previewJob = viewModelScope.launch {
            if (!immediate) delay(45)
            val snapshot = _uiState.value
            val original = snapshot.original ?: return@launch
            _uiState.update { it.copy(rendering = true) }
            val preview = withContext(Dispatchers.Default) {
                PhotoRenderer.render(
                    source = original,
                    preset = snapshot.preset,
                    adjustments = snapshot.adjustments,
                    captionEnabled = snapshot.captionEnabled,
                    caption = "твой момент",
                    aspect = snapshot.aspect,
                    maxDimension = 1080
                )
            }
            _uiState.update { it.copy(preview = preview, rendering = false) }
        }
    }
}
