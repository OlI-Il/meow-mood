package com.example.model

import android.graphics.Bitmap
import com.example.util.SavedCatRecord

enum class MoodTone {
    CALM,
    ALERT,
    CONCERN,
    UNCERTAIN
}

enum class DiscomfortLevel {
    NONE,
    MILD_OBSERVE,
    SEEK_VET,
    INCONCLUSIVE
}

data class MoodCandidate(
    val label: String,
    val confidencePercent: Int,
    val isPlayfulTwist: Boolean = false
)

data class CatAssessment(
    val isCatDetected: Boolean,
    val confidencePercent: Int,
    val moodTitle: String,
    val moodTone: MoodTone,
    val moodTop2: List<MoodCandidate>,
    val discomfortLevel: DiscomfortLevel,
    val healthSummary: String,
    val visualCues: List<String>,
    val careTip: String,
    val pettingScore: Int,
    val pettingTag: String,
    val catMonologue: String = ""
)

enum class HistoryViewMode {
    POLAROID,
    CALENDAR
}

sealed interface CatAssessUiState {
    data object Previewing : CatAssessUiState
    data class Analyzing(val capturedBitmap: Bitmap) : CatAssessUiState
    data class Result(
        val capturedBitmap: Bitmap,
        val assessment: CatAssessment,
        val isSaved: Boolean = false
    ) : CatAssessUiState
    data class Error(val capturedBitmap: Bitmap?, val message: String) : CatAssessUiState
    data class HistoryList(
        val records: List<SavedCatRecord>,
        val isLoading: Boolean = false,
        val viewMode: HistoryViewMode = HistoryViewMode.POLAROID
    ) : CatAssessUiState
    data class HistoryDetail(
        val record: SavedCatRecord,
        val photoBitmap: Bitmap?
    ) : CatAssessUiState
}
