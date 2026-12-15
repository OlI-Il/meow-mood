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
private const val PRIMARY_MODEL_NAME = "gemini-3.8-flash"
private const val FALLBACK_MODEL_NAME = "gemini-3.5-flash-lite"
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

fun interface CatAssessmentAnalyzer {
    suspend fun analyze(bitmap: Bitmap): CatAssessment
}

class CatVisionAnalyzer : CatAssessmentAnalyzer {

    private val assessmentSchema = Schema.obj(
        properties = mapOf(
            "isCatDetected" to Schema.boolean(
                description = "True if a real cat (full body, face, or clearly recognizable partial cat such as paw/back/peeking chin) is visible in the image."
            ),
            "eyesVisible" to Schema.boolean(
                description = "True ONLY if at least one eye and its surrounding eyelids/orbital area are clearly visible (not cropped out, hidden inside a box, turned completely away, or too dark/blurry to assess orbital tightening)."
            ),
            "earsVisible" to Schema.boolean(
                description = "True ONLY if at least one ear and its posture/angle on the head are clearly visible and uncropped."
            ),
            "muzzleVisible" to Schema.boolean(
                description = "True ONLY if the cat's muzzle/nose/whiskers area is clearly visible and uncropped."
            ),
            "confidencePercent" to Schema.integer(
                description = "0 to 100 integer representing overall visual assessment confidence based on photo clarity, lighting, and visibility of cat face/ears/body. Use 0 to 35 when no cat detected."
            ),
            "moodTitle" to Schema.string(
                description = "Short 2 to 6 Chinese character summary capturing the cat's specific primary mood or vibe grounded strictly in visible body/ear/mouth/hand-interaction cues (e.g. '专注盯梢', '惬意打盹', '高冷营业', '撒娇求抱', '上头啃手', '抱臂反杀', '露肚陷阱', '敏感戒备', '未检测到猫咪'). Never mislabel biting/bunny-kicking/ear-pinning as affectionate cuddling."
            ),
            "moodTone" to Schema.enumeration(
                values = listOf("CALM", "ALERT", "CONCERN", "UNCERTAIN"),
                description = "Visual tone matching the mood and clarity."
            ),
            "moodMix" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "label" to Schema.string(
                            description = "Short 2 to 8 Chinese character mood label with NO emojis. Stay accurate to visible facial/body/posture cues while keeping phrasing lively and vivid (e.g. '专注盯梢', '高冷营业', '上头啃手', '露肚陷阱', '窝箱偷瞄'). Only when the scene genuinely invites contrast or humor, an optional playful reading (e.g. '表面配合其实想跑', '疑似密谋推杯子') can be included."
                        ),
                        "probability" to Schema.integer(
                            description = "Natural percentage share from 1 to 99 reflecting visual cues, ordered descending. All items in moodMix MUST sum to 100; do not force a rigid percentage cap on playful readings."
                        ),
                        "isPlayfulTwist" to Schema.boolean(
                            description = "Optional flag: true only if this item is a witty/contrasting playful reading when the scene naturally calls for one (do NOT force one on every photo); false for straightforward mood readings."
                        )
                    )
                ),
                description = "2 to 4 lively, accurate mood ingredients ordered descending by probability and summing to 100 whenever isCatDetected=true. Empty array ONLY if isCatDetected=false."
            ),
            "discomfortLevel" to Schema.enumeration(
                values = listOf("NONE", "MILD_OBSERVE", "SEEK_VET", "INCONCLUSIVE"),
                description = "Three-tier Feline Grimace Scale (FGS) health observation based on ear position, orbital tightening, muzzle tension, whiskers change, and head position: NONE (0-1), MILD_OBSERVE (2-3), SEEK_VET (>=4 or clear distress/injury), or INCONCLUSIVE whenever no cat is visible OR any of eyesVisible/earsVisible/muzzleVisible is false."
            ),
            "healthSummary" to Schema.string(
                description = "One concise, objective Chinese sentence describing visible FGS facial cues (or honestly stating which facial parts are obscured/missing when INCONCLUSIVE) without claiming internal health, appetite, or excretion."
            ),
            "visualCues" to Schema.array(
                items = Schema.string(),
                description = "2 to 3 ultra-short Chinese keyword chips (3 to 7 chars each, e.g. '双耳放松', '抱臂啃咬', '耳朵后压') strictly grounded in visible body parts. Never invent obscured parts."
            ),
            "careTip" to Schema.string(
                description = "When discomfortLevel=NONE, ONE short actionable Chinese tip (<= 12 chars) tailored specifically to the cat's visible environment and posture in THIS photo (e.g. if biting/grabbing arm, advise withdrawing hand rather than petting; never default to generic '晒太阳' unless sunlight is visible). When MILD_OBSERVE/SEEK_VET, brief care guidance. When INCONCLUSIVE, clear retake framing tip asking to show full face/ears."
            ),
            "pettingScore" to Schema.integer(
                description = "0 to 100 calibrated petting safety & readiness score ('可撸指数', NOT accuracy): 85-98 ONLY for deeply relaxed sleeping/kneading/soft-eyed calm cats with zero alertness; 65-80 for calm awake/aloof resting; 40-62 for alert watching or belly-up playful traps; 15-35 for play-biting/arm-grabbing/bunny-kicks/flattened ears/hissing/discomfort. Use 0 ONLY when isCatDetected=false."
            ),
            "pettingTag" to Schema.string(
                description = "Short 3 to 7 Chinese character label for petting readiness (e.g. '欢迎狂吸', '轻挠下巴限定', '慎碰肚皮', '试探轻触', '咬手高危预警', '建议先别撸', '需要静养', '暂不可评估')."
            ),
            "catMonologue" to Schema.string(
                description = "First-person witty inner monologue from the cat's perspective in Chinese, strictly <= 10 characters, matching the detected mood/scene whenever isCatDetected=true (even if face is partially hidden). Witty, dramatic, aloof, or sassy, NEVER bland like '再摸一下嘛' and NEVER mentioning health, pain, illness, or medical words. Empty string ONLY if isCatDetected=false."
            )
        )
    )

    private val systemPrompt = content {
        text(
            """
            你是一位严谨又不失趣味的猫咪状态观察助手。你的任务是根据用户拍摄的单张照片，将【健康观察】与【心情猜测】分开评估，并结合当下神态给出趣味「可撸指数」。

            请严格遵循以下观察准则：
            1. 先确认主体：如果照片里完全没有猫咪（例如是人、风景、物体、狗狗或极度模糊无法辨认），必须设 isCatDetected=false、eyesVisible=false、earsVisible=false、muzzleVisible=false、confidencePercent=15、moodTone=UNCERTAIN、discomfortLevel=INCONCLUSIVE、moodTitle="未检测到猫咪"、moodMix=[]、healthSummary="照片中未识别到清晰的猫咪，暂无法进行外观健康观察。"、pettingScore=0、pettingTag="暂不可评估"，并在 careTip 诚实说明原因。若拍到了猫咪（哪怕只露出爪子、背影、或躲在纸箱里只露半张脸），则设 isCatDetected=true，并继续完成下面第 2、3、5、7 项。
            2. 独立健康观察（先核查五官可见性，再依据 Feline Grimace Scale, FGS 评估）：
               - 第一步先诚实填写 eyesVisible（眼周是否清晰可见）、earsVisible（耳朵是否清晰可见）、muzzleVisible（口鼻与胡须是否清晰可见）。**看不到不等于正常！**只要被纸箱/杂物遮挡、背对镜头、出框裁掉、过暗或模糊导致其中任意一项不可见，就必须把对应可见字段设为 false，并把 discomfortLevel 设为 INCONCLUSIVE！
               - 只有在 eyesVisible、earsVisible、muzzleVisible 全部为 true 时，才按 FGS 5 个维度（每项 0–2 分，总分 0–10 分）分档：
                 ① 耳朵位置（0=朝前；1=略外分；2=压平外撇）
                 ② 眼眶收紧（0=自然睁开或松弛闭眼打盹；1=轻度眯眼；2=明显挤眼紧绷）
                 ③ 口鼻紧张度（0=圆润松弛；1=轻度紧绷；2=拉紧扁平呈椭圆）
                 ④ 胡须状态（0=自然下垂；1=略微前倾；2=明显挺直聚拢前绷）
                 ⑤ 头部姿势（0=高于肩线；1=与肩线齐平；2=低于肩线低垂或下巴贴胸）
               - 严格分档标准：
                 - NONE（正常，FGS 0–1 分）：必须五官清晰且均自然舒展。healthSummary 客观描述所见维度，切勿断言“完全健康”或推测食欲/排泄。
                 - MILD_OBSERVE（建议留意，FGS 2–3 分或单项轻度异常）：存在轻度耳位外偏、略微眯眼、口鼻微紧等线索。
                 - SEEK_VET（建议就医，FGS ≥ 4 分或明显疼痛/外伤信号）：多项 FGS 中重度变化，或明显弓背虚弱、外伤/异常分泌物。
                 - INCONCLUSIVE（画面信息不足）：五官不全、背对镜头、过暗、遮挡或模糊导致看不清关键面部特征时使用，并在 healthSummary 诚实说明缺少哪部分面部信息，careTip 提示如何正面补拍。
                 - 正常闭眼打盹且耳位、口鼻、胡须与头姿松弛时，属于放松休息，不要误判为疼痛。
            3. 独立心情配方（moodMix，2～4 项成分，总和 100%，严禁加 emoji）：
               - 只要 isCatDetected=true（即使面部被遮挡或为局部照导致健康为 INCONCLUSIVE），都应结合眼神、耳廓朝向、嘴部动作、四肢姿势与环境物件，在 moodMix 中给出 **2～4 项**情绪成分（纯中文短语，不带 emoji，按概率从高到低排列，所有项 probability 之和恰好等于 100）：
                 · **准确为主、语气活泼**：第 1 项与 moodTitle 一致，先准确抓住照片里的核心情绪与神态，同时用词可以更鲜活有趣，避免干巴巴或近义词凑数。
                 · **反差 / 趣味解读（isPlayfulTwist=true，完全可选）**：不需要每张照片都硬凑！只有当画面里的表情、姿势或周边物品（纸箱、水杯、沙发、人手等）确实自带反差感或小剧场时，才自然带出一条（例如“表面配合其实想溜”、“疑似密谋推水杯”、“其实在等开饭”、“暗中蓄力中”）；**不限制固定概率区间**，由你根据画面真实感自由分配比例（若处于明显不适 `SEEK_VET`，保持克制，不要强行玩梗）。
               - **关键行为判别（严禁误判）**：
                 · 若画面出现人手/手臂，且猫咪出现**抱住手臂啃咬/嘴部压住皮肤、后腿蜷起蓄力（兔蹬腿）、双耳后压/飞机耳、或胡须前绷**，这属于**捕猎兴奋、玩闹上头或防御反击**，绝不是“粘人依偎”！请优先判为 `上头啃手`、`抱臂反杀`、`蓄力兔蹬` 或 `烦躁警告`（moodTone 选 CONCERN 或 ALERT）。
                 · 若猫咪仰躺露肚皮同时**圆眼直视/微撇耳/抬爪迎击**，要识别出可能是“露肚皮陷阱”或玩心试探，不要直接当成任揉撒娇。
               - probability 必须真实反映画面信号强弱，避免千篇一律输出固定数字（例如状态单纯给 2～3 项：76 / 24 或 64 / 23 / 13；线索多元给 3～4 项：44 / 28 / 19 / 9）。
               - 避免套用模板或虚构画面中不存在的元素（例如室内纸箱、阴影处不要猜成“晒暖犯困”），参考风格：
                 · 放松满足系：惬意打盹、慵懒发呆、安心踏实、眯眼享福、微醺放空、窝箱安睡
                 · 好奇探索系：专注盯梢、跃跃欲试、探头好奇、竖耳侦查、露肚试探、捕捉动静
                 · 互动性格系：求摸求抱、撒娇讨食、高冷营业、暗中观察、若有所思、等待投喂
                 · 兴奋/警告系：上头啃手、抱臂反杀、蓄力兔蹬、敏感戒备、躲闪试探、烦躁不耐、不安紧绷
               - visualCues 提炼 2–3 个极简短语标签（3–7字，不加 emoji），严格基于照片肉眼可见部位（有压耳、抱臂啃咬、抬爪防卫必须如实写出，绝不编造看不见的部位）。
            4. 统一置信度（confidencePercent）：
               - 给出 0–100 的整数，表示基于光线、清晰度与整体特征可见度的置信度。
            5. 「可撸指数」（只要 isCatDetected=true 即生成，严格拉开分差，严禁虚高打 80+）：
               - 85–98（极佳贴贴）：仅限闭眼熟睡、松弛瘫软或温和主动蹭人，且无任何警觉、压耳或咬抓风险。
               - 65–80（温和可撸）：安静卧着但眼神清醒、高冷营业或侧躺放空（多数日常室内照在此区间，不要动辄给 85+）。
               - 40–62（看准时机）：专注盯梢、高处观察、躲箱偷瞄，或仰躺露肚但抬爪圆眼（随时可能拍手或躲开）。
               - 15–35（劝退/手部高危）：出现咬手啃臂、兔蹬腿、飞机耳压耳、炸毛哈气、缩角戒备（moodTone=CONCERN），或健康观察为 MILD_OBSERVE/SEEK_VET（此时应给低分劝退，标签如“咬手高危预警”“建议先别撸”）。
               - 这是互动安全趣味分，不是判断准确率。
            6. 行动建议（careTip）：
               - 当 discomfortLevel=NONE 时，careTip 必须是一句不超过 12 个汉字的纯行动建议，且必须贴合照片中的真实场景与姿势（例如正在咬手抱臂建议“先撤手别强撸，拿玩具转移”，躲在纸箱里建议“别伸手进箱子惊扰它”，在猫爬架盯梢建议“轻声呼唤或用逗猫棒互动”，在地上松弛侧躺建议“轻挠下巴或顺毛轻抚”）；严禁千篇一律套用同一句默认话术（除非画面明显有阳光，否则不要提“晒太阳”），也不要复述心情；
               - 当 discomfortLevel=MILD_OBSERVE 或 SEEK_VET 时，简明给出照护或就医建议；当 INCONCLUSIVE 时，简明提示正面补拍看清五官的要点。
            7. 猫咪内心独白（catMonologue）：
               - 只要 isCatDetected=true 即生成（仅在 isCatDetected=false 时输出空字符串 ""）。
               - 用第一人称、贴合当前心情和画面物件写一句猫咪内心独白，严格控制在 10 个字以内（含标点总长度不超过 10 个字符）。
               - 风格必须有梗、有反差、句式多变，避免反复使用“勿扰，本喵在……”这类固定开头，严禁“再摸一下嘛”“好开心呀”这类平淡句子。
               - 严禁出现任何健康、生病、疼痛、不适、检查、就医、兽医等医疗相关词汇（即使需要留意或就医，独白也只表达情绪与脾气，绝不提病痛）。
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
            generationConfig = buildGenerationConfig(ThinkingLevel.LOW),
            systemInstruction = systemPrompt
        )
    }

    private val fallbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL_NAME,
            generationConfig = buildGenerationConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt
        )
    }

    override suspend fun analyze(bitmap: Bitmap): CatAssessment {
        val prompt = content {
            image(bitmap)
            text("请严格依据照片中真实可见的画面细节，先结合 Feline Grimace Scale（耳朵位置、眼眶收紧、口鼻紧张度、胡须、头部姿势）完成健康观察；若画面出现人手或手臂接触，请先核查猫咪是在松弛依偎，还是处于抱臂啃咬、耳朵后压、兔蹬腿或露肚试探状态，再客观拉开心情与可撸指数分差并按 JSON 结构输出。")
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

    internal fun parseAssessmentJson(rawJson: String): CatAssessment {
        val json = JSONObject(rawJson)
        val isCatDetected = json.optBoolean("isCatDetected", false)
        val rawDiscomfortLevel = parseDiscomfortLevel(json.optString("discomfortLevel", "INCONCLUSIVE"))
        val eyesVisible = json.optBoolean("eyesVisible", true)
        val earsVisible = json.optBoolean("earsVisible", true)
        val muzzleVisible = json.optBoolean("muzzleVisible", true)
        val missingParts = buildList {
            if (!eyesVisible) add("眼周")
            if (!earsVisible) add("双耳")
            if (!muzzleVisible) add("口鼻与胡须")
        }
        val forcedInconclusiveByVisibility = isCatDetected && missingParts.isNotEmpty()
        val discomfortLevel = if (!isCatDetected || forcedInconclusiveByVisibility) {
            DiscomfortLevel.INCONCLUSIVE
        } else {
            rawDiscomfortLevel
        }
        val canShowFunStats = isCatDetected

        val defaultConfidence = if (canShowFunStats) 75 else 25
        val confidencePercent = json.optInt("confidencePercent", defaultConfidence).coerceIn(0, 100)
        val rawMoodTitle = stripEmojis(json.optString("moodTitle", "状态待确认")).ifBlank { "状态待确认" }
        val moodTone = parseMoodTone(json.optString("moodTone", "UNCERTAIN"))

        val mixJson = json.optJSONArray("moodMix") ?: json.optJSONArray("moodTop2")
        val rawCandidates = if (canShowFunStats && mixJson != null) {
            val seenLabels = mutableSetOf<String>()
            (0 until mixJson.length()).mapNotNull { idx ->
                val item = mixJson.optJSONObject(idx) ?: return@mapNotNull null
                val label = stripEmojis(item.optString("label", ""))
                if (label.isBlank() || !seenLabels.add(label)) return@mapNotNull null
                val prob = item.optInt("probability", 50).coerceIn(1, 99)
                val isTwist = item.optBoolean("isPlayfulTwist", false)
                MoodCandidate(
                    label = label,
                    confidencePercent = prob,
                    isPlayfulTwist = isTwist
                )
            }
        } else {
            emptyList()
        }

        val moodMix = normalizeMoodRecipe(
            candidates = rawCandidates,
            fallbackTitle = rawMoodTitle,
            canShow = canShowFunStats,
            allowTwist = discomfortLevel != DiscomfortLevel.SEEK_VET
        )
        val moodTitle = if (canShowFunStats) {
            moodMix.firstOrNull { !it.isPlayfulTwist }?.label ?: rawMoodTitle
        } else {
            rawMoodTitle
        }

        val defaultHealthSummary = when (discomfortLevel) {
            DiscomfortLevel.NONE -> "可见面部特征与体态较为自然放松。"
            DiscomfortLevel.MILD_OBSERVE -> "可见轻度耳位外偏、眯眼或口鼻微紧等线索。"
            DiscomfortLevel.SEEK_VET -> "可见较明显的压耳、挤眼、口鼻紧绷或低头等不适信号。"
            DiscomfortLevel.INCONCLUSIVE -> if (forcedInconclusiveByVisibility) {
                "未能看清${missingParts.joinToString("、")}，暂无法判断外观健康。"
            } else {
                "光线或角度不足，未能看清面部细节。"
            }
        }
        val healthSummary = if (forcedInconclusiveByVisibility) {
            defaultHealthSummary
        } else {
            json.optString("healthSummary", "").ifBlank { defaultHealthSummary }
        }

        val cuesJson = json.optJSONArray("visualCues")
        val visualCues = if (cuesJson != null) {
            (0 until cuesJson.length())
                .mapNotNull { idx -> cuesJson.optString(idx).takeIf { it.isNotBlank() } }
        } else {
            emptyList()
        }
        val rawCareTip = json.optString("careTip", "").trim()
        val careTip = when {
            discomfortLevel == DiscomfortLevel.NONE -> sanitizeShortActionTip(rawCareTip, moodTone)
            forcedInconclusiveByVisibility -> if (rawDiscomfortLevel == DiscomfortLevel.INCONCLUSIVE && rawCareTip.isNotBlank()) {
                rawCareTip
            } else {
                "请正面补拍，看清双眼、双耳与口鼻。"
            }
            else -> rawCareTip.ifBlank {
                "请在光线充足处正对猫咪拍摄。"
            }
        }
        val (pettingScore, pettingTag) = if (canShowFunStats) {
            calibratePettingReadiness(
                rawScore = json.optInt("pettingScore", 50),
                rawTag = json.optString("pettingTag", "看心情营业"),
                discomfortLevel = discomfortLevel,
                moodTone = moodTone,
                moodTitle = moodTitle,
                visualCues = visualCues,
                careTip = careTip
            )
        } else {
            0 to "暂不可评估"
        }
        val catMonologue = sanitizeCatMonologue(
            raw = json.optString("catMonologue", ""),
            moodTone = moodTone,
            canShow = canShowFunStats
        )

        return CatAssessment(
            isCatDetected = isCatDetected,
            confidencePercent = confidencePercent,
            moodTitle = moodTitle,
            moodTone = moodTone,
            moodTop2 = moodMix,
            discomfortLevel = discomfortLevel,
            healthSummary = healthSummary,
            visualCues = visualCues,
            careTip = careTip,
            pettingScore = pettingScore,
            pettingTag = pettingTag,
            catMonologue = catMonologue
        )
    }

    private fun calibratePettingReadiness(
        rawScore: Int,
        rawTag: String,
        discomfortLevel: DiscomfortLevel,
        moodTone: MoodTone,
        moodTitle: String,
        visualCues: List<String>,
        careTip: String
    ): Pair<Int, String> {
        val combinedText = buildString {
            append(moodTitle)
            append(' ')
            append(visualCues.joinToString(" "))
            append(' ')
            append(careTip)
            append(' ')
            append(rawTag)
        }
        val highRiskKeywords = listOf(
            "咬", "啃", "抓", "挠人", "反杀", "攻击", "哈气", "炸毛", "兔蹬",
            "飞机耳", "压耳", "耳后压", "高危", "别碰", "别摸", "勿撸", "撤手",
            "戒备", "烦躁", "不耐", "紧绷", "委屈", "躲闪"
        )
        val cautiousKeywords = listOf(
            "盯", "侦查", "伏击", "狩猎", "探头", "偷瞄", "高冷", "露肚",
            "陷阱", "上头", "警惕", "试探", "打量", "警觉"
        )
        val hasHighRiskSignal = highRiskKeywords.any { it in combinedText }
        val hasCautiousSignal = cautiousKeywords.any { it in combinedText }

        val maxAllowed = when {
            discomfortLevel == DiscomfortLevel.SEEK_VET -> 25
            discomfortLevel == DiscomfortLevel.MILD_OBSERVE -> 38
            moodTone == MoodTone.CONCERN || hasHighRiskSignal -> 35
            moodTone == MoodTone.ALERT || moodTone == MoodTone.UNCERTAIN || hasCautiousSignal -> 70
            else -> 98
        }
        val calibratedScore = rawScore.coerceIn(0, maxAllowed)

        val overlyPositiveTagKeywords = listOf(
            "狂吸", "欢迎", "极佳", "满分", "随便", "贴贴", "挂件", "粘人", "抱"
        )
        val cleanTag = rawTag.trim().ifBlank {
            when {
                calibratedScore <= 35 -> "谨慎勿强撸"
                calibratedScore <= 65 -> "试探轻触"
                else -> "看心情营业"
            }
        }
        val calibratedTag = when {
            calibratedScore <= 38 && overlyPositiveTagKeywords.any { it in cleanTag } -> {
                if (hasHighRiskSignal && ("咬" in combinedText || "啃" in combinedText || "兔蹬" in combinedText || "撤手" in combinedText)) {
                    "咬手高危预警"
                } else {
                    "建议先别撸"
                }
            }
            calibratedScore <= 70 && ("狂吸" in cleanTag || "随便" in cleanTag || "满分" in cleanTag) -> "试探轻触"
            else -> cleanTag
        }
        return calibratedScore to calibratedTag
    }

    private fun sanitizeCatMonologue(
        raw: String,
        moodTone: MoodTone,
        canShow: Boolean
    ): String {
        if (!canShow) return ""
        val trimmed = raw.trim()
            .trim('“', '”', '「', '」', '"', '\'')
            .trimEnd('。', ' ')
        val medicalKeywords = listOf(
            "健康", "生病", "不舒服", "不适", "疼痛", "痛", "病",
            "医院", "就医", "兽医", "看病", "诊", "药", "伤", "检查", "量表"
        )
        val hasMedicalWord = medicalKeywords.any { it in trimmed }
        if (!hasMedicalWord && trimmed.isNotBlank()) {
            if (trimmed.length <= 10) {
                return trimmed
            }
            val firstClause = trimmed
                .split('，', ',', '。', '；', ';')
                .firstOrNull { it.isNotBlank() }
                ?.trim()
            if (!firstClause.isNullOrBlank() && firstClause.length <= 10) {
                return firstClause
            }
        }
        return when (moodTone) {
            MoodTone.CALM -> "本喵今日浅营业一下"
            MoodTone.ALERT -> "这动静，本喵盯上了"
            MoodTone.CONCERN -> "莫挨本喵，退下吧"
            MoodTone.UNCERTAIN -> "本喵的心思你别猜"
        }
    }

    private fun sanitizeShortActionTip(raw: String, moodTone: MoodTone): String {
        val cleaned = raw.trim().trimEnd('。', '！', '!', '.', ' ')
        if (cleaned.isNotBlank() && cleaned.length <= 12) {
            return cleaned
        }
        val firstClause = cleaned
            .split('，', ',', '。', '；', ';', '！', '!')
            .firstOrNull { it.isNotBlank() }
            ?.trim()
        if (!firstClause.isNullOrBlank() && firstClause.length <= 12) {
            return firstClause
        }
        return when (moodTone) {
            MoodTone.CALM -> "可轻挠下巴互动"
            MoodTone.ALERT -> "放慢动作轻声安抚"
            MoodTone.CONCERN -> "给它留点安静空间"
            MoodTone.UNCERTAIN -> "先轻柔观察再靠近"
        }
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

    companion object {
        internal fun normalizeMoodRecipe(
            candidates: List<MoodCandidate>,
            fallbackTitle: String,
            canShow: Boolean,
            allowTwist: Boolean
        ): List<MoodCandidate> {
            if (!canShow) return emptyList()
            if (candidates.isEmpty()) {
                return listOf(MoodCandidate(label = fallbackTitle, confidencePercent = 100))
            }

            val combined = candidates
                .map { item ->
                    if (allowTwist) item else item.copy(isPlayfulTwist = false)
                }
                .sortedByDescending { it.confidencePercent }
                .take(4)
            if (combined.size == 1) {
                return listOf(combined[0].copy(confidencePercent = 100))
            }

            // Largest-remainder normalization so the mood recipe sums cleanly to 100%
            val total = combined.sumOf { it.confidencePercent.coerceAtLeast(1) }.coerceAtLeast(1)
            val exactShares = combined.map { (it.confidencePercent.coerceAtLeast(1) * 100.0) / total }
            val floors = exactShares.map { kotlin.math.floor(it).toInt().coerceAtLeast(1) }.toMutableList()
            var diff = 100 - floors.sum()
            if (diff > 0) {
                val remainders = exactShares.indices.sortedByDescending { exactShares[it] - floors[it] }
                var idx = 0
                while (diff > 0) {
                    floors[remainders[idx % remainders.size]]++
                    diff--
                    idx++
                }
            } else if (diff < 0) {
                val order = floors.indices.sortedByDescending { floors[it] }
                var idx = 0
                while (diff < 0 && idx < order.size * 10) {
                    val target = order[idx % order.size]
                    if (floors[target] > 1) {
                        floors[target]--
                        diff++
                    }
                    idx++
                }
            }
            return combined.mapIndexed { i, item -> item.copy(confidencePercent = floors[i]) }
        }

        internal fun stripEmojis(raw: String): String {
            val sb = StringBuilder(raw.length)
            var i = 0
            while (i < raw.length) {
                val cp = raw.codePointAt(i)
                val charCount = Character.charCount(cp)
                val isEmojiLike = cp >= 0x1F000 ||
                    cp in 0x2600..0x27BF ||
                    cp == 0xFE0F ||
                    cp == 0x200D
                if (!isEmojiLike) {
                    sb.appendCodePoint(cp)
                }
                i += charCount
            }
            return sb.toString().trim().replace(Regex("\\s+"), " ")
        }
    }
}
