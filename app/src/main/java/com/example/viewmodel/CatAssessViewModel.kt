package com.example.viewmodel

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.ai.CatAssessmentAnalyzer
import com.example.ai.CatVisionAnalyzer
import com.example.model.CatAssessUiState
import com.example.model.HistoryViewMode
import com.example.util.SavedCatRecord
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
    private val analyzer: CatAssessmentAnalyzer
) : ViewModel() {

    constructor() : this(CatVisionAnalyzer())

    private val _uiState = MutableStateFlow<CatAssessUiState>(CatAssessUiState.Previewing)
    val uiState: StateFlow<CatAssessUiState> = _uiState.asStateFlow()

    private val _isFlashEnabled = MutableStateFlow(false)
    val isFlashEnabled: StateFlow<Boolean> = _isFlashEnabled.asStateFlow()

    private val _isFrontCamera = MutableStateFlow(false)
    val isFrontCamera: StateFlow<Boolean> = _isFrontCamera.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private var activeJob: Job? = null
    private var shareJob: Job? = null
    private var saveCardJob: Job? = null
    private var historyJob: Job? = null
    private var toastJob: Job? = null
    private var lastAppContext: Context? = null
    private var lastCapturedBitmap: Bitmap? = null
    private var cachedHistoryRecords: List<SavedCatRecord> = emptyList()
    private var selectedHistoryViewMode: HistoryViewMode = HistoryViewMode.POLAROID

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

    fun analyzeBitmap(bitmap: Bitmap, context: Context? = null) {
        activeJob?.cancel()
        context?.applicationContext?.let { lastAppContext = it }
        val appContext = context?.applicationContext ?: lastAppContext
        lastCapturedBitmap = bitmap
        activeJob = viewModelScope.launch {
            _uiState.value = CatAssessUiState.Analyzing(bitmap)
            try {
                val assessment = analyzer.analyze(bitmap)
                val saved = autoSaveIfValid(appContext, bitmap, assessment)
                _uiState.value = CatAssessUiState.Result(
                    capturedBitmap = bitmap,
                    assessment = assessment,
                    isSaved = saved
                )
                if (saved && appContext != null) {
                    showToast(appContext.getString(R.string.toast_record_saved))
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Cat assessment timed out after fallback attempt", e)
                _uiState.value = CatAssessUiState.Error(
                    capturedBitmap = bitmap,
                    message = "分析超时，请检查网络后重试。"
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
        lastAppContext = appContext
        activeJob = viewModelScope.launch {
            try {
                val bitmap = com.example.util.ImageProcessor.uriToScaledBitmap(appContext, uri)
                lastCapturedBitmap = bitmap
                _uiState.value = CatAssessUiState.Analyzing(bitmap)
                val assessment = analyzer.analyze(bitmap)
                val saved = autoSaveIfValid(appContext, bitmap, assessment)
                _uiState.value = CatAssessUiState.Result(
                    capturedBitmap = bitmap,
                    assessment = assessment,
                    isSaved = saved
                )
                if (saved) {
                    showToast(appContext.getString(R.string.toast_record_saved))
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Cat assessment from gallery timed out", e)
                _uiState.value = CatAssessUiState.Error(
                    capturedBitmap = lastCapturedBitmap,
                    message = "分析超时，请检查网络后重试。"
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

    private suspend fun autoSaveIfValid(
        appContext: Context?,
        bitmap: Bitmap,
        assessment: com.example.model.CatAssessment
    ): Boolean {
        if (appContext == null || !assessment.isCatDetected) {
            return false
        }
        return try {
            val savedRecord = SavedRecordStore.saveRecord(
                context = appContext,
                bitmap = bitmap,
                assessment = assessment
            )
            cachedHistoryRecords = listOf(savedRecord) + cachedHistoryRecords
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to auto-save record locally", e)
            false
        }
    }

    private fun formatAssessmentError(e: Exception): String {
        val raw = e.localizedMessage.orEmpty()
        val lower = raw.lowercase()
        return when {
            "prepayment" in lower || "credits are depleted" in lower ->
                "服务额度已用尽，请稍后再试。"
            "app check" in lower || "403" in lower ->
                "安全校验未通过，请重启应用后重试。"
            "quota" in lower || "429" in lower || "resource_exhausted" in lower ->
                "请求过于频繁，请稍后再试。"
            "network" in lower || "timeout" in lower || "unable to resolve host" in lower ->
                "网络不稳定，请检查网络后重试。"
            else -> "服务暂不可用，请稍后重试。"
        }
    }

    fun retryLast(context: Context? = null) {
        val bitmap = lastCapturedBitmap ?: run {
            resetToPreview()
            return
        }
        analyzeBitmap(bitmap, context)
    }


    fun shareCurrentResult(
        context: Context,
        onLaunchChooser: (Intent) -> Unit
    ) {
        val current = _uiState.value as? CatAssessUiState.Result ?: return
        if (!current.assessment.isCatDetected) {
            return
        }
        shareAssessment(
            context = context,
            catBitmap = current.capturedBitmap,
            assessment = current.assessment,
            onLaunchChooser = onLaunchChooser
        )
    }

    fun shareHistoryDetail(
        context: Context,
        onLaunchChooser: (Intent) -> Unit
    ) {
        val current = _uiState.value as? CatAssessUiState.HistoryDetail ?: return
        val bitmap = current.photoBitmap ?: run {
            showToast("照片缺失，无法分享")
            return
        }
        shareAssessment(
            context = context,
            catBitmap = bitmap,
            assessment = current.record.assessment,
            timestampMillis = current.record.timestampMillis.takeIf { it > 0L } ?: System.currentTimeMillis(),
            onLaunchChooser = onLaunchChooser
        )
    }

    private fun shareAssessment(
        context: Context,
        catBitmap: Bitmap,
        assessment: com.example.model.CatAssessment,
        onLaunchChooser: (Intent) -> Unit,
        timestampMillis: Long = System.currentTimeMillis()
    ) {
        if (shareJob?.isActive == true) return
        val appContext = context.applicationContext
        shareJob = viewModelScope.launch {
            try {
                val outcome = ShareCardGenerator.prepareShare(
                    context = appContext,
                    catBitmap = catBitmap,
                    assessment = assessment,
                    chooserTitle = appContext.getString(R.string.share_chooser_title),
                    fallbackSavedMessage = appContext.getString(R.string.toast_share_image_saved),
                    timestampMillis = timestampMillis
                )
                when (outcome) {
                    is ShareCardOutcome.SharedViaSystem -> {
                        try {
                            onLaunchChooser(outcome.chooserIntent)
                        } catch (e: Exception) {
                            Log.w(TAG, "System share chooser failed; falling back to local save", e)
                            ShareCardGenerator.saveFallbackImage(
                                context = appContext,
                                catBitmap = catBitmap,
                                assessment = assessment,
                                timestampMillis = timestampMillis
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
                showToast("分享失败，请重试")
            }
        }
    }

    fun saveCurrentResultCard(context: Context) {
        val current = _uiState.value as? CatAssessUiState.Result ?: return
        if (!current.assessment.isCatDetected) {
            return
        }
        saveAssessmentCard(
            context = context,
            catBitmap = current.capturedBitmap,
            assessment = current.assessment
        )
    }

    fun saveHistoryDetailCard(context: Context) {
        val current = _uiState.value as? CatAssessUiState.HistoryDetail ?: return
        val bitmap = current.photoBitmap ?: run {
            showToast("照片缺失，无法保存")
            return
        }
        saveAssessmentCard(
            context = context,
            catBitmap = bitmap,
            assessment = current.record.assessment,
            timestampMillis = current.record.timestampMillis.takeIf { it > 0L } ?: System.currentTimeMillis()
        )
    }

    private fun saveAssessmentCard(
        context: Context,
        catBitmap: Bitmap,
        assessment: com.example.model.CatAssessment,
        timestampMillis: Long = System.currentTimeMillis()
    ) {
        if (saveCardJob?.isActive == true) return
        val appContext = context.applicationContext
        saveCardJob = viewModelScope.launch {
            try {
                ShareCardGenerator.saveFallbackImage(
                    context = appContext,
                    catBitmap = catBitmap,
                    assessment = assessment,
                    timestampMillis = timestampMillis
                )
                showToast(appContext.getString(R.string.toast_image_saved_to_gallery))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to save mood card image", e)
                showToast("保存失败，请重试")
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

    fun openHistory(context: Context) {
        activeJob?.cancel()
        historyJob?.cancel()
        val appContext = context.applicationContext
        _uiState.value = CatAssessUiState.HistoryList(
            records = cachedHistoryRecords,
            isLoading = true,
            viewMode = selectedHistoryViewMode
        )
        historyJob = viewModelScope.launch {
            try {
                val records = SavedRecordStore.loadRecords(appContext)
                cachedHistoryRecords = records
                _uiState.value = CatAssessUiState.HistoryList(
                    records = records,
                    isLoading = false,
                    viewMode = selectedHistoryViewMode
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to load history records", e)
                _uiState.value = CatAssessUiState.HistoryList(
                    records = emptyList(),
                    isLoading = false,
                    viewMode = selectedHistoryViewMode
                )
            }
        }
    }

    fun setHistoryViewMode(mode: HistoryViewMode) {
        selectedHistoryViewMode = mode
        val current = _uiState.value as? CatAssessUiState.HistoryList ?: return
        if (current.viewMode != mode) {
            _uiState.value = current.copy(viewMode = mode)
        }
    }

    fun openHistoryDetail(record: SavedCatRecord) {
        historyJob?.cancel()
        historyJob = viewModelScope.launch {
            val photoBitmap = SavedRecordStore.loadPhotoBitmap(record)
            _uiState.value = CatAssessUiState.HistoryDetail(
                record = record,
                photoBitmap = photoBitmap
            )
        }
    }

    fun backFromHistoryDetail() {
        historyJob?.cancel()
        _uiState.value = CatAssessUiState.HistoryList(
            records = cachedHistoryRecords,
            isLoading = false,
            viewMode = selectedHistoryViewMode
        )
    }

    fun deleteHistoryRecord(context: Context, record: SavedCatRecord) {
        historyJob?.cancel()
        val appContext = context.applicationContext
        historyJob = viewModelScope.launch {
            try {
                val remaining = SavedRecordStore.deleteRecord(appContext, record.id)
                cachedHistoryRecords = remaining
                _uiState.value = CatAssessUiState.HistoryList(
                    records = remaining,
                    isLoading = false,
                    viewMode = selectedHistoryViewMode
                )
                showToast(appContext.getString(R.string.toast_record_deleted))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to delete history record", e)
                showToast("删除失败，请重试")
            }
        }
    }

    fun cancelAnalysis() {
        if (_uiState.value !is CatAssessUiState.Analyzing) return
        activeJob?.cancel()
        activeJob = null
        lastCapturedBitmap = null
        _uiState.value = CatAssessUiState.Previewing
    }

    fun resetToPreview() {
        activeJob?.cancel()
        shareJob?.cancel()
        saveCardJob?.cancel()
        historyJob?.cancel()
        activeJob = null
        lastCapturedBitmap = null
        _uiState.value = CatAssessUiState.Previewing
    }
}
