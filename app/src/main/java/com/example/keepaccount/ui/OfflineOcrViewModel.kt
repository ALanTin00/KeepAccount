package com.example.keepaccount.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.keepaccount.ocr.OcrEngineId
import com.example.keepaccount.ocr.OcrEnginePreferences
import com.example.keepaccount.ocr.OfflineOcrService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class OfflineOcrViewModel(application: Application) : AndroidViewModel(application) {
    private val preferences = OcrEnginePreferences(application)
    private val ocrService = OfflineOcrService(application)
    private val _uiState = MutableStateFlow(OfflineOcrUiState(selectedEngine = preferences.selectedEngine))
    val uiState: StateFlow<OfflineOcrUiState> = _uiState.asStateFlow()

    fun selectEngine(engineId: OcrEngineId) {
        if (_uiState.value.isProcessing) return
        preferences.selectedEngine = engineId
        _uiState.update { it.copy(selectedEngine = engineId, error = null) }
    }

    fun selectImage(uri: Uri?) {
        if (uri == null || _uiState.value.isProcessing) return
        _uiState.update {
            it.copy(
                imageUri = uri,
                recognizedText = "",
                recognitionEngine = null,
                error = null,
            )
        }
    }

    fun recognize() = recognizeWith(_uiState.value.selectedEngine)

    fun retryWithOtherEngine() = recognizeWith(
        (_uiState.value.recognitionEngine ?: _uiState.value.selectedEngine).alternate(),
    )

    private fun recognizeWith(engineId: OcrEngineId) {
        val imageUri = _uiState.value.imageUri ?: return
        if (_uiState.value.isProcessing) return
        viewModelScope.launch {
            _uiState.update { it.copy(isProcessing = true, error = null) }
            try {
                val result = ocrService.recognize(engineId, imageUri)
                if (result.text.isBlank()) {
                    _uiState.update {
                        it.copy(isProcessing = false, recognitionEngine = engineId, error = OcrUiError.NO_TEXT)
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            isProcessing = false,
                            recognitionEngine = result.engine,
                            recognizedText = result.text.take(MAX_RECOGNIZED_TEXT),
                            error = null,
                        )
                    }
                }
            } catch (cancelled: CancellationException) {
                _uiState.update { it.copy(isProcessing = false) }
                throw cancelled
            } catch (_: Throwable) {
                _uiState.update {
                    it.copy(isProcessing = false, recognitionEngine = engineId, error = OcrUiError.RECOGNITION_FAILED)
                }
            }
        }
    }

    fun updateRecognizedText(value: String) {
        _uiState.update { it.copy(recognizedText = value.take(MAX_RECOGNIZED_TEXT), error = null) }
    }

    override fun onCleared() {
        ocrService.close()
        _uiState.value = OfflineOcrUiState(selectedEngine = preferences.selectedEngine)
        super.onCleared()
    }

    private companion object {
        const val MAX_RECOGNIZED_TEXT = 8_000
    }
}

data class OfflineOcrUiState(
    val selectedEngine: OcrEngineId = OcrEngineId.PP_OCR_V5,
    val recognitionEngine: OcrEngineId? = null,
    val imageUri: Uri? = null,
    val recognizedText: String = "",
    val isProcessing: Boolean = false,
    val error: OcrUiError? = null,
)

enum class OcrUiError {
    NO_TEXT,
    RECOGNITION_FAILED,
}
