package com.example

import android.content.Context
import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.width
import androidx.test.core.app.ApplicationProvider
import com.example.ai.CatAssessmentAnalyzer
import com.example.model.CatAssessUiState
import com.example.model.CatAssessment
import com.example.model.DiscomfortLevel
import com.example.model.MoodCandidate
import com.example.model.MoodTone
import com.example.ui.CatAssessScreen
import com.example.ui.theme.FelineSenseTheme
import com.example.util.SavedRecordStore
import com.example.viewmodel.CatAssessViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CatAssessUiTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        File(context.filesDir, "saved_cat_records.json").delete()
        File(context.filesDir, "saved_record_thumbs").deleteRecursively()
        File(context.filesDir, "saved_record_photos").deleteRecursively()
    }

    private fun testBitmap(): Bitmap = Bitmap.createBitmap(120, 120, Bitmap.Config.ARGB_8888)

    private fun dummyCatAssessment(): CatAssessment = CatAssessment(
        isCatDetected = true,
        confidencePercent = 90,
        moodTitle = "惬意打盹",
        moodTone = MoodTone.CALM,
        moodTop2 = listOf(
            MoodCandidate("惬意打盹", 75),
            MoodCandidate("晒暖犯困", 20)
        ),
        discomfortLevel = DiscomfortLevel.NONE,
        healthSummary = "面部肌肉放松，双耳自然朝前。",
        visualCues = listOf("双耳放松", "眼神柔和"),
        careTip = "轻声陪伴不要打扰",
        pettingScore = 85,
        pettingTag = "轻挠下巴限定",
        catMonologue = "本喵今日浅营业"
    )

    @Test
    fun `analyzing state shows concise card and cancel button returns to preview`() {
        val gate = CompletableDeferred<CatAssessment>()
        val viewModel = CatAssessViewModel(
            analyzer = CatAssessmentAnalyzer { gate.await() }
        )

        composeRule.setContent {
            FelineSenseTheme {
                CatAssessScreen(viewModel = viewModel)
            }
        }

        composeRule.runOnIdle {
            viewModel.analyzeBitmap(testBitmap())
        }
        composeRule.waitForIdle()

        assertTrue(viewModel.uiState.value is CatAssessUiState.Analyzing)
        composeRule.onNodeWithTag("analyzing_hero_photo").assertIsDisplayed()
        composeRule.onNodeWithTag("analyzing_card").assertIsDisplayed()
        val photoBounds = composeRule.onNodeWithTag("analyzing_hero_photo").getUnclippedBoundsInRoot()
        val cardBounds = composeRule.onNodeWithTag("analyzing_card").getUnclippedBoundsInRoot()
        assertEquals(cardBounds.left.value, photoBounds.left.value, 0.5f)
        assertEquals(cardBounds.right.value, photoBounds.right.value, 0.5f)
        assertEquals(cardBounds.width.value, photoBounds.width.value, 0.5f)
        composeRule.onNodeWithText("正在温柔观察它的神态").assertIsDisplayed()
        composeRule.onNodeWithTag("cancel_analysis_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        assertTrue(viewModel.uiState.value is CatAssessUiState.Previewing)

        // Late completion must not override Previewing state after cancel
        gate.complete(dummyCatAssessment())
        composeRule.waitForIdle()
        assertTrue(viewModel.uiState.value is CatAssessUiState.Previewing)
    }

    @Test
    fun `system back during analyzing cancels analysis and returns to preview`() {
        val gate = CompletableDeferred<CatAssessment>()
        val viewModel = CatAssessViewModel(
            analyzer = CatAssessmentAnalyzer { gate.await() }
        )

        composeRule.setContent {
            FelineSenseTheme {
                CatAssessScreen(viewModel = viewModel)
            }
        }

        composeRule.runOnIdle {
            viewModel.analyzeBitmap(testBitmap())
        }
        composeRule.waitForIdle()
        assertTrue(viewModel.uiState.value is CatAssessUiState.Analyzing)

        composeRule.runOnUiThread {
            composeRule.activity.onBackPressedDispatcher.onBackPressed()
        }
        composeRule.waitForIdle()

        assertTrue(viewModel.uiState.value is CatAssessUiState.Previewing)
    }

    @Test
    fun `no cat detected hides metrics save and share and shows reshoot button`() {
        val noCatAssessment = CatAssessment(
            isCatDetected = false,
            confidencePercent = 15,
            moodTitle = "未检测到猫咪",
            moodTone = MoodTone.UNCERTAIN,
            moodTop2 = emptyList(),
            discomfortLevel = DiscomfortLevel.INCONCLUSIVE,
            healthSummary = "照片中未识别到清晰的猫咪。",
            visualCues = emptyList(),
            careTip = "请对准猫咪重新拍摄。",
            pettingScore = 0,
            pettingTag = "暂不可评估",
            catMonologue = ""
        )
        val viewModel = CatAssessViewModel(
            analyzer = CatAssessmentAnalyzer { noCatAssessment }
        )

        composeRule.setContent {
            FelineSenseTheme {
                CatAssessScreen(viewModel = viewModel)
            }
        }

        composeRule.runOnIdle {
            viewModel.analyzeBitmap(testBitmap())
        }
        composeRule.waitForIdle()

        assertTrue(viewModel.uiState.value is CatAssessUiState.Result)
        composeRule.onNodeWithTag("no_cat_detected_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("没有拍摄到猫咪").assertIsDisplayed()
        composeRule.onNodeWithTag("retake_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("重新拍摄").assertIsDisplayed()

        composeRule.onNodeWithTag("health_assessment_card").assertDoesNotExist()
        composeRule.onNodeWithTag("mood_assessment_card").assertDoesNotExist()
        composeRule.onNodeWithTag("petting_index_card").assertDoesNotExist()
        composeRule.onNodeWithTag("save_record_button").assertDoesNotExist()
        composeRule.onNodeWithTag("save_image_button").assertDoesNotExist()
        composeRule.onNodeWithTag("share_card_button").assertDoesNotExist()

        composeRule.onNodeWithTag("retake_button").performClick()
        composeRule.waitForIdle()
        assertTrue(viewModel.uiState.value is CatAssessUiState.Previewing)
    }

    @Test
    fun `inconclusive cat photo shows inconclusive health while keeping mood petting save and share`() {
        val unclearAssessment = CatAssessment(
            isCatDetected = true,
            confidencePercent = 58,
            moodTitle = "窝箱偷瞄",
            moodTone = MoodTone.ALERT,
            moodTop2 = listOf(
                MoodCandidate("窝箱偷瞄", 68),
                MoodCandidate("暗中观察", 24)
            ),
            discomfortLevel = DiscomfortLevel.INCONCLUSIVE,
            healthSummary = "照片中未能看清猫咪的口鼻与胡须等关键面部特征，暂无法评估外观健康。",
            visualCues = listOf("纸箱探头", "竖耳倾听"),
            careTip = "建议正面补拍，确保看清猫咪双眼、双耳与口鼻后再看健康观察。",
            pettingScore = 62,
            pettingTag = "先伸手闻闻",
            catMonologue = "箱子是朕的"
        )
        val viewModel = CatAssessViewModel(
            analyzer = CatAssessmentAnalyzer { unclearAssessment }
        )

        composeRule.setContent {
            FelineSenseTheme {
                CatAssessScreen(viewModel = viewModel)
            }
        }

        composeRule.runOnIdle {
            viewModel.analyzeBitmap(testBitmap(), context)
        }
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            ShadowLooper.idleMainLooper()
            viewModel.uiState.value is CatAssessUiState.Result
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("no_cat_detected_card").assertDoesNotExist()
        composeRule.onNodeWithTag("health_assessment_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("画面信息不足 · 暂无法判断").assertIsDisplayed()
        composeRule.onNodeWithText("照片中未能看清猫咪的口鼻与胡须等关键面部特征，暂无法评估外观健康。").assertIsDisplayed()
        composeRule.onNodeWithTag("mood_assessment_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("窝箱偷瞄").assertIsDisplayed()
        composeRule.onNodeWithTag("petting_index_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("62 分").assertIsDisplayed()
        composeRule.onNodeWithTag("save_image_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("share_card_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("retake_button").performScrollTo().assertIsDisplayed()

        val savedRecords = runBlocking { SavedRecordStore.loadRecords(context) }
        assertEquals(1, savedRecords.size)
        assertEquals(DiscomfortLevel.INCONCLUSIVE, savedRecords.first().assessment.discomfortLevel)
    }

    @Test
    fun `missing facial visibility overrides NONE discomfortLevel to INCONCLUSIVE while preserving mood stats`() {
        val rawJson = """
            {
              "isCatDetected": true,
              "eyesVisible": false,
              "earsVisible": true,
              "muzzleVisible": true,
              "confidencePercent": 64,
              "moodTitle": "窝箱偷瞄",
              "moodTone": "ALERT",
              "moodTop2": [
                {"label": "窝箱偷瞄", "probability": 72},
                {"label": "暗中观察", "probability": 21}
              ],
              "discomfortLevel": "NONE",
              "healthSummary": "看起来很正常",
              "visualCues": ["纸箱边缘", "竖耳微动"],
              "careTip": "轻唤它出来互动",
              "pettingScore": 76,
              "pettingTag": "轻挠耳后",
              "catMonologue": "这纸箱归我了"
            }
        """.trimIndent()

        val parsed = com.example.ai.CatVisionAnalyzer().parseAssessmentJson(rawJson)

        assertTrue(parsed.isCatDetected)
        assertEquals(DiscomfortLevel.INCONCLUSIVE, parsed.discomfortLevel)
        assertTrue(parsed.healthSummary.contains("眼周"))
        assertTrue(parsed.careTip.contains("正面补拍"))
        assertEquals(2, parsed.moodTop2.size)
        assertEquals("窝箱偷瞄", parsed.moodTitle)
        assertEquals(70, parsed.pettingScore)
        assertEquals("这纸箱归我了", parsed.catMonologue)
    }

    @Test
    fun `biting or airplane ear cues cap inflated pettingScore and neutralize clingy tag`() {
        val rawJson = """
            {
              "isCatDetected": true,
              "eyesVisible": true,
              "earsVisible": true,
              "muzzleVisible": true,
              "confidencePercent": 88,
              "moodTitle": "上头啃手",
              "moodTone": "ALERT",
              "moodTop2": [
                {"label": "上头啃手", "probability": 74},
                {"label": "抱臂反杀", "probability": 22}
              ],
              "discomfortLevel": "NONE",
              "healthSummary": "耳朵略向后压，处于玩闹兴奋状态。",
              "visualCues": ["抱臂啃咬", "压耳后撇"],
              "careTip": "先撤手别强撸",
              "pettingScore": 92,
              "pettingTag": "限定手臂挂件",
              "catMonologue": "这只手归我管"
            }
        """.trimIndent()

        val parsed = com.example.ai.CatVisionAnalyzer().parseAssessmentJson(rawJson)

        assertTrue(parsed.pettingScore <= 35)
        assertEquals("咬手高危预警", parsed.pettingTag)
    }

    @Test
    fun `moodMix json supports 4 ingredients with optional playful twist and no emojis`() {
        val rawJson = """
            {
              "isCatDetected": true,
              "eyesVisible": true,
              "earsVisible": true,
              "muzzleVisible": true,
              "confidencePercent": 86,
              "moodTitle": "😴 惬意打盹",
              "moodTone": "CALM",
              "moodMix": [
                {"label": "😴 惬意打盹", "probability": 52, "isPlayfulTwist": false},
                {"label": "高冷营业", "probability": 22, "isPlayfulTwist": false},
                {"label": "若有所思", "probability": 12, "isPlayfulTwist": false},
                {"label": "表面配合其实想溜 😼", "probability": 9, "isPlayfulTwist": true}
              ],
              "discomfortLevel": "NONE",
              "healthSummary": "面部放松。",
              "visualCues": ["双耳放松", "轻闭双眼"],
              "careTip": "轻声陪伴别打扰",
              "pettingScore": 84,
              "pettingTag": "轻挠下巴限定",
              "catMonologue": "勉强给你拍一张"
            }
        """.trimIndent()

        val parsed = com.example.ai.CatVisionAnalyzer().parseAssessmentJson(rawJson)

        assertEquals(4, parsed.moodTop2.size)
        assertEquals(100, parsed.moodTop2.sumOf { it.confidencePercent })
        assertEquals("惬意打盹", parsed.moodTitle)
        assertTrue(parsed.moodTop2.last().isPlayfulTwist)
        assertEquals("表面配合其实想溜", parsed.moodTop2.last().label)
    }

    @Test
    fun `valid cat result auto saves and displays retake button with share icon`() {
        val viewModel = CatAssessViewModel(
            analyzer = CatAssessmentAnalyzer { dummyCatAssessment() }
        )

        composeRule.setContent {
            FelineSenseTheme {
                CatAssessScreen(viewModel = viewModel)
            }
        }

        composeRule.runOnIdle {
            viewModel.analyzeBitmap(testBitmap(), context)
        }
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            ShadowLooper.idleMainLooper()
            viewModel.uiState.value is CatAssessUiState.Result
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("no_cat_detected_card").assertDoesNotExist()
        composeRule.onNodeWithTag("health_assessment_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("mood_assessment_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("mood_recipe_stacked_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("petting_index_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("petting_tag_pill").assertIsDisplayed()
        composeRule.onNodeWithText("轻挠下巴限定").assertIsDisplayed()
        composeRule.onNodeWithText("85 分").assertIsDisplayed()
        composeRule.onNodeWithTag("save_record_button").assertDoesNotExist()
        composeRule.onNodeWithTag("retake_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("再测一次").assertIsDisplayed()
        composeRule.onNodeWithTag("save_image_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithContentDescription("保存图片").assertIsDisplayed()
        composeRule.onNodeWithTag("share_card_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithContentDescription("分享").assertIsDisplayed()

        val savedRecords = runBlocking { SavedRecordStore.loadRecords(context) }
        assertEquals(1, savedRecords.size)
        assertEquals("惬意打盹", savedRecords.first().assessment.moodTitle)
    }

    @Test
    fun `history detail shows save image and share at bottom and delete in top bar`() {
        val viewModel = CatAssessViewModel(
            analyzer = CatAssessmentAnalyzer { dummyCatAssessment() }
        )
        val saved = runBlocking {
            SavedRecordStore.saveRecord(
                context = context,
                bitmap = testBitmap(),
                assessment = dummyCatAssessment()
            )
        }

        composeRule.setContent {
            FelineSenseTheme {
                CatAssessScreen(viewModel = viewModel)
            }
        }

        composeRule.runOnIdle {
            viewModel.openHistoryDetail(saved)
        }
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            ShadowLooper.idleMainLooper()
            viewModel.uiState.value is CatAssessUiState.HistoryDetail
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("history_save_image_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("保存图片").assertIsDisplayed()
        composeRule.onNodeWithTag("history_share_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("分享").assertIsDisplayed()
        composeRule.onNodeWithTag("history_delete_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("confirm_delete_button").assertIsDisplayed()
    }

    @Test
    fun `no cat result is not auto saved`() {
        val noCatAssessment = CatAssessment(
            isCatDetected = false,
            confidencePercent = 15,
            moodTitle = "未检测到猫咪",
            moodTone = MoodTone.UNCERTAIN,
            moodTop2 = emptyList(),
            discomfortLevel = DiscomfortLevel.INCONCLUSIVE,
            healthSummary = "未识别到猫咪。",
            visualCues = emptyList(),
            careTip = "请重拍。",
            pettingScore = 0,
            pettingTag = "暂不可评估",
            catMonologue = ""
        )
        val viewModel = CatAssessViewModel(
            analyzer = CatAssessmentAnalyzer { noCatAssessment }
        )

        composeRule.setContent {
            FelineSenseTheme {
                CatAssessScreen(viewModel = viewModel)
            }
        }

        composeRule.runOnIdle {
            viewModel.analyzeBitmap(testBitmap(), context)
        }
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            viewModel.uiState.value is CatAssessUiState.Result
        }
        composeRule.waitForIdle()

        val savedRecords = runBlocking { SavedRecordStore.loadRecords(context) }
        assertTrue(savedRecords.isEmpty())
    }

    @Test
    fun `camera placeholder displays explicit permission action button`() {
        val viewModel = CatAssessViewModel(
            analyzer = CatAssessmentAnalyzer { dummyCatAssessment() }
        )

        composeRule.setContent {
            FelineSenseTheme {
                CatAssessScreen(viewModel = viewModel)
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("viewfinder_permission_action_button").assertIsDisplayed()
        composeRule.onNodeWithText("开启相机").assertIsDisplayed()
    }

    @Test
    fun `history calendar preserves day numbers alongside emojis and remembers view mode`() {
        val viewModel = CatAssessViewModel(
            analyzer = CatAssessmentAnalyzer { dummyCatAssessment() }
        )
        val saved = runBlocking {
            SavedRecordStore.saveRecord(
                context = context,
                bitmap = testBitmap(),
                assessment = dummyCatAssessment()
            )
        }
        val cal = java.util.Calendar.getInstance()
        val todayDay = cal.get(java.util.Calendar.DAY_OF_MONTH)

        composeRule.setContent {
            FelineSenseTheme {
                CatAssessScreen(viewModel = viewModel)
            }
        }

        composeRule.runOnIdle {
            viewModel.openHistory(context)
        }
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            ShadowLooper.idleMainLooper()
            val state = viewModel.uiState.value
            state is CatAssessUiState.HistoryList && !state.isLoading
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("history_mode_calendar").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("calendar_day_$todayDay").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(todayDay.toString()).assertIsDisplayed()
        composeRule.onNodeWithText("😴").assertIsDisplayed()
        composeRule.onNodeWithTag("history_calendar_pane")
            .performScrollToNode(hasTestTag("calendar_record_row_${saved.id}"))
        composeRule.onNodeWithTag("calendar_record_row_${saved.id}").assertIsDisplayed()
        composeRule.onNodeWithText("惬意打盹").assertIsDisplayed()
        composeRule.onNodeWithText("75%").assertDoesNotExist()
        composeRule.onNodeWithText("“本喵今日浅营业”").assertDoesNotExist()

        composeRule.runOnIdle {
            viewModel.resetToPreview()
            viewModel.openHistory(context)
        }
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            ShadowLooper.idleMainLooper()
            val state = viewModel.uiState.value
            state is CatAssessUiState.HistoryList && !state.isLoading
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("history_calendar_pane").assertIsDisplayed()
    }

    @Test
    fun `history polaroid card shows date and time timestamp`() {
        val viewModel = CatAssessViewModel(
            analyzer = CatAssessmentAnalyzer { dummyCatAssessment() }
        )
        runBlocking {
            SavedRecordStore.saveRecord(
                context = context,
                bitmap = testBitmap(),
                assessment = dummyCatAssessment()
            )
        }
        val saved = runBlocking { SavedRecordStore.loadRecords(context) }.first()
        val expectedTime = java.text.SimpleDateFormat("M/d HH:mm", java.util.Locale.getDefault())
            .format(java.util.Date(saved.timestampMillis))

        composeRule.setContent {
            FelineSenseTheme {
                CatAssessScreen(viewModel = viewModel)
            }
        }

        composeRule.runOnIdle {
            viewModel.openHistory(context)
        }
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            ShadowLooper.idleMainLooper()
            val state = viewModel.uiState.value
            state is CatAssessUiState.HistoryList && !state.isLoading
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("“本喵今日浅营业”").assertIsDisplayed()
        composeRule.onNodeWithText("惬意打盹").assertDoesNotExist()
        composeRule.onNodeWithText(expectedTime).assertIsDisplayed()
    }

    @Test
    fun `assessment error shows clean Chinese message without raw details or internal URL`() {
        val viewModel = CatAssessViewModel(
            analyzer = CatAssessmentAnalyzer {
                throw IllegalStateException("HTTP 429 RESOURCE_EXHAUSTED https://ai.studio/projects")
            }
        )

        composeRule.setContent {
            FelineSenseTheme {
                CatAssessScreen(viewModel = viewModel)
            }
        }

        composeRule.runOnIdle {
            viewModel.analyzeBitmap(testBitmap())
        }
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            ShadowLooper.idleMainLooper()
            viewModel.uiState.value is CatAssessUiState.Error
        }
        composeRule.waitForIdle()

        val errorState = viewModel.uiState.value as CatAssessUiState.Error
        assertTrue(!errorState.message.contains("RESOURCE_EXHAUSTED"))
        assertTrue(!errorState.message.contains("ai.studio"))
        composeRule.onNodeWithText("请求过于频繁，请稍后再试。").assertIsDisplayed()
    }

    @Test
    fun `focus ring overlay shows when triggered and fades out after timeout`() {
        val point = androidx.compose.runtime.mutableStateOf<androidx.compose.ui.geometry.Offset?>(null)
        val triggerId = androidx.compose.runtime.mutableIntStateOf(0)

        composeRule.setContent {
            FelineSenseTheme {
                androidx.compose.foundation.layout.Box(
                    modifier = androidx.compose.ui.Modifier.fillMaxSize()
                ) {
                    com.example.ui.components.FocusRingOverlay(
                        focusPoint = point.value,
                        triggerId = triggerId.intValue
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("focus_ring_overlay").assertDoesNotExist()

        composeRule.runOnIdle {
            point.value = androidx.compose.ui.geometry.Offset(80f, 80f)
            triggerId.intValue = 1
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("focus_ring_overlay").assertIsDisplayed()

        composeRule.mainClock.advanceTimeBy(1_200L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("focus_ring_overlay").assertDoesNotExist()
    }

    @Test
    fun `share card generator renders polaroid layout bitmap cleanly`() {
        val bitmapWithMonologue = com.example.util.ShareCardGenerator.renderCardBitmap(
            context = context,
            catBitmap = testBitmap(),
            assessment = dummyCatAssessment(),
            timestampMillis = 1765353600000L
        )
        assertEquals(1080, bitmapWithMonologue.width)
        assertEquals(1350, bitmapWithMonologue.height)
        bitmapWithMonologue.recycle()

        val bitmapWithoutMonologue = com.example.util.ShareCardGenerator.renderCardBitmap(
            context = context,
            catBitmap = testBitmap(),
            assessment = dummyCatAssessment().copy(catMonologue = ""),
            timestampMillis = 1765353600000L
        )
        assertEquals(1080, bitmapWithoutMonologue.width)
        assertEquals(1350, bitmapWithoutMonologue.height)
        bitmapWithoutMonologue.recycle()
    }
}
