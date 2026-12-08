package com.example.viewmodel

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.ai.CatVisionAnalyzer
import com.example.model.CatAssessUiState
import com.example.util.SavedRecordStore
import com.example.util.ShareCardGenerator
import com.example.util.ShareCardOutcome
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

private const val TAG = "CatAssessViewModel"

class CatAssessViewModel(
    private val analyzer: CatVisionAnalyzer = CatVisionAnalyzer()
) : ViewModel() {

    private val _uiState = MutableStateFlow<CatAssessUiState>(CatAssessUiState.Previewing)
    val uiState: StateFlow<CatAssessUiState> = _uiState.asStateFlow()

    private val _isFlashEnabled = MutableStateFlow(false)
    val isFlashEnabled: StateFlow<Boolean> = _isFlashEnabled.asStateFlow()

    private val _isFrontCamera = MutableStateFlow(false)
    val isFrontCamera: StateFlow<Boolean> = _isFrontCamera.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private var activeJob: Job? = null
    private var saveJob: Job? = null
    private var shareJob: Job? = null
    private var toastJob: Job? = null
    private var lastCapturedBitmap: Bitmap? = null

    fun toggleFlash() {
        if (!_isFrontCamera.value) {
            _isFlashEnabled.value = !_isFlashEnabled.value
        }
    }

    fun toggleCameraLens() {
        val nextFront = !_isFrontCamera.value
        _isFrontCamera.value = nextFront
        if (nextFront) {
            _isFlashEnabled.value = false
        }
    }

    fun analyzeBitmap(bitmap: Bitmap) {
        activeJob?.cancel()
        lastCapturedBitmap = bitmap
        activeJob = viewModelScope.launch {
            _uiState.value = CatAssessUiState.Analyzing(bitmap)
            try {
                val assessment = analyzer.analyze(bitmap)
                _uiState.value = CatAssessUiState.Result(
                    capturedBitmap = bitmap,
                    assessment = assessment
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Cat assessment timed out after fallback attempt", e)
                _uiState.value = CatAssessUiState.Error(
                    capturedBitmap = bitmap,
                    message = "分析响应超时，请检查网络后重试。"
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Cat assessment failed", e)
                _uiState.value = CatAssessUiState.Error(
                    capturedBitmap = bitmap,
                    message = formatAssessmentError(e)
                )
            }
        }
    }

    fun analyzeUri(context: Context, uri: Uri) {
        activeJob?.cancel()
        val appContext = context.applicationContext
        activeJob = viewModelScope.launch {
            try {
                val bitmap = com.example.util.ImageProcessor.uriToScaledBitmap(appContext, uri)
                lastCapturedBitmap = bitmap
                _uiState.value = CatAssessUiState.Analyzing(bitmap)
                val assessment = analyzer.analyze(bitmap)
                _uiState.value = CatAssessUiState.Result(
                    capturedBitmap = bitmap,
                    assessment = assessment
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Cat assessment from gallery timed out", e)
                _uiState.value = CatAssessUiState.Error(
                    capturedBitmap = lastCapturedBitmap,
                    message = "分析响应超时，请检查网络后重试。"
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gallery image processing or assessment failed", e)
                _uiState.value = CatAssessUiState.Error(
                    capturedBitmap = lastCapturedBitmap,
                    message = formatAssessmentError(e)
                )
            }
        }
    }

    fun analyzeTestResource(context: Context, resId: Int) {
        activeJob?.cancel()
        val appContext = context.applicationContext
        activeJob = viewModelScope.launch {
            try {
                val bitmap = com.example.util.ImageProcessor.drawableToScaledBitmap(appContext, resId)
                lastCapturedBitmap = bitmap
                _uiState.value = CatAssessUiState.Analyzing(bitmap)
                val assessment = analyzer.analyze(bitmap)
                _uiState.value = CatAssessUiState.Result(
                    capturedBitmap = bitmap,
                    assessment = assessment
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Test photo assessment timed out", e)
                _uiState.value = CatAssessUiState.Error(
                    capturedBitmap = lastCapturedBitmap,
                    message = "分析响应超时，请检查网络后重试。"
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Test photo assessment failed", e)
                _uiState.value = CatAssessUiState.Error(
                    capturedBitmap = lastCapturedBitmap,
                    message = formatAssessmentError(e)
                )
            }
        }
    }

    private fun formatAssessmentError(e: Exception): String {
        val raw = e.localizedMessage.orEmpty()
        val lower = raw.lowercase()
        return when {
            "prepayment" in lower || "credits are depleted" in lower ->
                "当前项目的 AI Studio 预付费额度已用尽，请前往 https://ai.studio/projects 检查并管理项目计费额度后重试。\n\n原始信息：$raw"
            "app check" in lower || "403" in lower ->
                "应用安全校验（App Check）未通过，请确认 Firebase 配置或重启应用后重试。\n\n原始信息：$raw"
            "quota" in lower || "429" in lower || "resource_exhausted" in lower ->
                "当前请求过于频繁或已达配额上限，请稍后再试。\n\n原始信息：$raw"
            raw.isNotBlank() -> raw
            else -> "评估服务暂时不可用，请稍后重试。"
        }
    }

    fun retryLast() {
        val bitmap = lastCapturedBitmap ?: run {
            resetToPreview()
            return
        }
        analyzeBitmap(bitmap)
    }

    fun reportCaptureError(message: String) {
        activeJob?.cancel()
        _uiState.value = CatAssessUiState.Error(
            capturedBitmap = lastCapturedBitmap,
            message = message
        )
    }

    fun saveCurrentRecord(context: Context) {
        val current = _uiState.value as? CatAssessUiState.Result ?: return
        if (current.isSaved || saveJob?.isActive == true) return
        val appContext = context.applicationContext
        saveJob = viewModelScope.launch {
            try {
                SavedRecordStore.saveRecord(
                    context = appContext,
                    bitmap = current.capturedBitmap,
                    moodTitle = current.assessment.moodTitle,
                    pettingScore = current.assessment.pettingScore
                )
                val latest = _uiState.value
                if (latest is CatAssessUiState.Result && latest.assessment == current.assessment) {
                    _uiState.value = latest.copy(isSaved = true)
                }
                showToast(appContext.getString(R.string.toast_record_saved))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to save record locally", e)
                showToast("保存失败，请重试")
            }
        }
    }

    fun shareCurrentResult(
        context: Context,
        onLaunchChooser: (Intent) -> Unit
    ) {
        val current = _uiState.value as? CatAssessUiState.Result ?: return
        if (shareJob?.isActive == true) return
        val appContext = context.applicationContext
        shareJob = viewModelScope.launch {
            try {
                val outcome = ShareCardGenerator.prepareShare(
                    context = appContext,
                    catBitmap = current.capturedBitmap,
                    assessment = current.assessment,
                    chooserTitle = appContext.getString(R.string.share_chooser_title),
                    fallbackSavedMessage = appContext.getString(R.string.toast_share_image_saved)
                )
                when (outcome) {
                    is ShareCardOutcome.SharedViaSystem -> {
                        try {
                            onLaunchChooser(outcome.chooserIntent)
                        } catch (e: Exception) {
                            Log.w(TAG, "System share chooser failed; falling back to local save", e)
                            ShareCardGenerator.saveFallbackImage(
                                context = appContext,
                                catBitmap = current.capturedBitmap,
                                assessment = current.assessment
                            )
                            showToast(appContext.getString(R.string.toast_share_image_saved))
                        }
                    }
                    is ShareCardOutcome.SavedLocallyFallback -> {
                        showToast(outcome.displayMessage)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to generate share card", e)
                showToast("分享卡片生成失败，请重试")
            }
        }
    }

    private fun showToast(message: String) {
        toastJob?.cancel()
        toastJob = viewModelScope.launch {
            _toastMessage.value = message
            delay(2000L)
            _toastMessage.value = null
        }
    }

    fun resetToPreview() {
        activeJob?.cancel()
        saveJob?.cancel()
        shareJob?.cancel()
        activeJob = null
        lastCapturedBitmap = null
        _uiState.value = CatAssessUiState.Previewing
    }
}
