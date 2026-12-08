package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.model.CatAssessment
import com.example.model.DiscomfortLevel
import com.example.model.MoodCandidate
import com.example.model.MoodTone
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "CatVisionAnalyzer"
private const val PRIMARY_MODEL_NAME = "gemini-3.5-flash-lite"
private const val FALLBACK_MODEL_NAME = "gemini-3.8-flash"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class CatVisionAnalyzer {

    private val assessmentSchema = Schema.obj(
        properties = mapOf(
            "isCatDetected" to Schema.boolean(
                description = "True only if a real cat is clearly visible in the image."
            ),
            "confidencePercent" to Schema.integer(
                description = "0 to 100 integer representing overall visual assessment confidence based on photo clarity, lighting, and visibility of cat face/ears/body. Use 0 to 35 when INCONCLUSIVE or no cat detected."
            ),
            "moodTitle" to Schema.string(
                description = "Short 2 to 6 Chinese character summary of the cat's primary mood or state (e.g. '松弛惬意', '警惕不安', '画面信息不足', '未检测到猫咪')."
            ),
            "moodTone" to Schema.enumeration(
                values = listOf("CALM", "ALERT", "CONCERN", "UNCERTAIN"),
                description = "Visual tone matching the mood and clarity."
            ),
            "moodTop2" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "label" to Schema.string(
                            description = "Short 2 to 6 Chinese character mood label (e.g. '松弛惬意', '慵懒犯困', '好奇警觉', '紧张戒备')."
                        ),
                        "probability" to Schema.integer(
                            description = "Estimated likelihood percentage from 1 to 99 for this mood. Top 1 >= Top 2, and sum <= 100."
                        )
                    )
                ),
                description = "Top 2 most likely mood candidates ordered from highest to lowest probability when a cat is clearly visible. Return empty array if isCatDetected=false or discomfortLevel=INCONCLUSIVE."
            ),
            "discomfortLevel" to Schema.enumeration(
                values = listOf("NONE", "MILD_OBSERVE", "SEEK_VET", "INCONCLUSIVE"),
                description = "Three-tier physical health observation: NONE (照片中未观察到异常), MILD_OBSERVE (建议留意), SEEK_VET (建议就医), or INCONCLUSIVE whenever no cat is visible or key features are obscured/blurry."
            ),
            "healthSummary" to Schema.string(
                description = "One concise, objective Chinese sentence describing visible health cues (ears, eyes, muzzle/whiskers, posture) without claiming internal health, appetite, or excretion."
            ),
            "visualCues" to Schema.array(
                items = Schema.string(),
                description = "2 to 3 ultra-short Chinese keyword chips (3 to 7 chars each, e.g. '双耳放松', '眼神慵懒') strictly grounded in visible body parts. Never invent obscured parts."
            ),
            "careTip" to Schema.string(
                description = "One brief, gentle Chinese care note, or clear explanation of missing/blurry visual parts and retake framing tip if INCONCLUSIVE."
            ),
            "pettingScore" to Schema.integer(
                description = "0 to 100 playful petting readiness score ('可撸指数') grounded in visible relaxation and comfort (NOT accuracy). Use 0 when isCatDetected=false or discomfortLevel=INCONCLUSIVE."
            ),
            "pettingTag" to Schema.string(
                description = "Short 3 to 7 Chinese character label for petting readiness (e.g. '欢迎狂吸', '轻挠下巴限定', '谨慎靠近', '需要静养', '暂不可评估')."
            )
        )
    )

    private val systemPrompt = content {
        text(
            """
            你是一位严谨又不失趣味的猫咪状态观察助手。你的任务是根据用户拍摄的单张照片，将【健康观察】与【心情猜测】分开评估，并结合当下神态给出趣味「可撸指数」。

            请严格遵循以下观察准则：
            1. 先确认主体：如果照片里没有清晰的猫咪（例如是人、风景、物体、狗狗或极度模糊无法辨认），必须设 isCatDetected=false、confidencePercent=15、moodTone=UNCERTAIN、discomfortLevel=INCONCLUSIVE、moodTitle="未检测到猫咪"、moodTop2=[]、healthSummary="照片中未识别到清晰的猫咪，暂无法进行外观健康观察。"、pettingScore=0、pettingTag="暂不可评估"，并在 careTip 诚实说明原因。
            2. 独立健康观察（参考猫科面部痛苦量表 FGS，严格分三档）：
               - NONE（正常）：耳位自然、眼神放松、胡须与体态舒展，未在照片中观察到明显异常。healthSummary 客观描述所见部位，切勿断言“完全健康”或推测食欲/排泄。
               - MILD_OBSERVE（建议留意）：存在轻度紧张、略微眯眼、单侧耳位略偏或轻度蜷缩等需要留意的线索。
               - SEEK_VET（建议就医）：存在明显疼痛或不适信号（如双耳压低外撇、紧闭/半眯痛苦眼、胡须紧绷前挺、明显弓背虚弱或可见外伤/异常分泌物）。
               - INCONCLUSIVE（画面信息不足）：背对镜头、过暗、遮挡或模糊导致看不清面部与耳位，绝不能瞎猜。设 confidencePercent<=35、moodTone=UNCERTAIN、moodTitle="画面信息不足"、moodTop2=[]、pettingScore=0、pettingTag="暂不可评估"。
               - 正常闭眼打盹且面颊耳位松弛时，属于放松休息，不要误判为疼痛。
            3. 独立心情猜测（Top 2）：
               - 仅在清晰识别猫咪且非 INCONCLUSIVE 时，在 moodTop2 中给出最可能的 2 种心情（Top 1 与 moodTitle 一致，Top 2 为次要可能情绪），并给出合理概率（Top 1 >= Top 2，两者之和 <= 100，如 76 与 18）。
               - visualCues 提炼 2–3 个极简短语标签（3–7字），严格基于照片肉眼可见部位。
            4. 统一置信度（confidencePercent）：
               - 给出 0–100 的整数，表示基于光线、清晰度与面部/耳部可见度的整体评估置信度。
            5. 趣味「可撸指数」（仅在清晰识别猫咪且可判断时生成）：
               - pettingScore（0–100）：松弛惬意给 75–95；略微警觉或好奇观察给 45–70；紧张飞机耳、炸毛或不适（MILD_OBSERVE/SEEK_VET）给 10–35。这是互动趣味分，不是判断准确率。
            """.trimIndent()
        )
    }

    private fun buildGenerationConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = assessmentSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL_NAME,
            generationConfig = buildGenerationConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt
        )
    }

    private val fallbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL_NAME,
            generationConfig = buildGenerationConfig(ThinkingLevel.LOW),
            systemInstruction = systemPrompt
        )
    }

    suspend fun analyze(bitmap: Bitmap): CatAssessment {
        val prompt = content {
            image(bitmap)
            text("请严格依据照片中真实可见的画面细节，按 JSON 结构评估这只猫咪的状态与可撸指数。")
        }

        val rawJson = runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (rawJson.isBlank()) {
            throw IllegalStateException("模型未返回有效评估内容，请重试。")
        }

        return parseAssessmentJson(rawJson)
    }

    private fun parseAssessmentJson(rawJson: String): CatAssessment {
        val json = JSONObject(rawJson)
        val isCatDetected = json.optBoolean("isCatDetected", false)
        val discomfortLevel = parseDiscomfortLevel(json.optString("discomfortLevel", "INCONCLUSIVE"))
        val canShowFunStats = isCatDetected && discomfortLevel != DiscomfortLevel.INCONCLUSIVE

        val defaultConfidence = if (canShowFunStats) 75 else 25
        val confidencePercent = json.optInt("confidencePercent", defaultConfidence).coerceIn(0, 100)
        val moodTitle = json.optString("moodTitle", "状态待确认").ifBlank { "状态待确认" }
        val moodTone = parseMoodTone(json.optString("moodTone", "UNCERTAIN"))

        val top2Json = json.optJSONArray("moodTop2")
        val parsedTop2 = if (canShowFunStats && top2Json != null) {
            (0 until top2Json.length())
                .mapNotNull { idx ->
                    val item = top2Json.optJSONObject(idx) ?: return@mapNotNull null
                    val label = item.optString("label", "").trim()
                    if (label.isBlank()) return@mapNotNull null
                    val prob = item.optInt("probability", 50).coerceIn(1, 99)
                    MoodCandidate(label = label, confidencePercent = prob)
                }
                .sortedByDescending { it.confidencePercent }
                .take(2)
        } else {
            emptyList()
        }

        val moodTop2 = if (canShowFunStats && parsedTop2.isEmpty()) {
            listOf(MoodCandidate(label = moodTitle, confidencePercent = confidencePercent.coerceIn(50, 95)))
        } else {
            parsedTop2
        }

        val defaultHealthSummary = when (discomfortLevel) {
            DiscomfortLevel.NONE -> "从照片可见的双耳、眼神与体态来看，神态较为自然放松。"
            DiscomfortLevel.MILD_OBSERVE -> "照片中可见轻度紧张或偏态线索，建议继续留意后续精神与行为变化。"
            DiscomfortLevel.SEEK_VET -> "照片中观察到较明显的不适表情或姿态信号，建议尽快咨询兽医评估。"
            DiscomfortLevel.INCONCLUSIVE -> "当前照片光线、角度或清晰度有限，暂无法确认猫咪的外观健康细节。"
        }
        val healthSummary = json.optString("healthSummary", "").ifBlank { defaultHealthSummary }

        val cuesJson = json.optJSONArray("visualCues")
        val visualCues = if (cuesJson != null) {
            (0 until cuesJson.length())
                .mapNotNull { idx -> cuesJson.optString(idx).takeIf { it.isNotBlank() } }
        } else {
            emptyList()
        }
        val careTip = json.optString("careTip", "").ifBlank {
            "请在光线充足处正对猫咪面部或全身重新拍摄。"
        }
        val pettingScore = if (canShowFunStats) {
            json.optInt("pettingScore", 50).coerceIn(0, 100)
        } else {
            0
        }
        val pettingTag = if (canShowFunStats) {
            json.optString("pettingTag", "看心情营业").ifBlank { "看心情营业" }
        } else {
            "暂不可评估"
        }

        return CatAssessment(
            isCatDetected = isCatDetected,
            confidencePercent = confidencePercent,
            moodTitle = moodTitle,
            moodTone = moodTone,
            moodTop2 = moodTop2,
            discomfortLevel = discomfortLevel,
            healthSummary = healthSummary,
            visualCues = visualCues,
            careTip = careTip,
            pettingScore = pettingScore,
            pettingTag = pettingTag
        )
    }

    private fun parseMoodTone(value: String): MoodTone = when (value.uppercase()) {
        "CALM" -> MoodTone.CALM
        "ALERT" -> MoodTone.ALERT
        "CONCERN" -> MoodTone.CONCERN
        else -> MoodTone.UNCERTAIN
    }

    private fun parseDiscomfortLevel(value: String): DiscomfortLevel = when (value.uppercase()) {
        "NONE" -> DiscomfortLevel.NONE
        "MILD_OBSERVE" -> DiscomfortLevel.MILD_OBSERVE
        "SEEK_VET" -> DiscomfortLevel.SEEK_VET
        else -> DiscomfortLevel.INCONCLUSIVE
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient failure; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }
}
