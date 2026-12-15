package com.example

import com.example.model.CatAssessment
import com.example.model.DiscomfortLevel
import com.example.model.MoodCandidate
import com.example.model.MoodTone
import com.example.util.ShareCardGenerator
import org.junit.Assert.*
import org.junit.Test

/**
 * Example local unit test, which will execute on the development machine (host).
 *
 * See [testing documentation](http://d.android.com/tools/testing).
 */
class ExampleUnitTest {
  @Test
  fun addition_isCorrect() {
    assertEquals(4, 2 + 2)
  }

  @Test
  fun shareCard_usesFenUnitConsistentWithMainUi() {
    assertEquals("80 分", ShareCardGenerator.formatSharePettingScore(80))
    assertEquals("0 分", ShareCardGenerator.formatSharePettingScore(-5))
    assertEquals("100 分", ShareCardGenerator.formatSharePettingScore(120))
  }

  @Test
  fun shareCard_personalizesQuoteWithoutMedicalWords() {
    val calmAssessment = CatAssessment(
      isCatDetected = true,
      confidencePercent = 88,
      moodTitle = "专注盯梢",
      moodTone = MoodTone.ALERT,
      moodTop2 = listOf(MoodCandidate("专注盯梢", 76), MoodCandidate("跃跃欲试", 18)),
      discomfortLevel = DiscomfortLevel.NONE,
      healthSummary = "双耳前倾自然。",
      visualCues = listOf("双耳前倾", "眼神聚焦"),
      careTip = "用逗猫棒轻晃互动",
      pettingScore = 80,
      pettingTag = "绒毛手感极佳",
      catMonologue = "朕在视察江山呢"
    )
    assertEquals(
      "双耳前倾，眼神聚焦 · 用逗猫棒轻晃互动。",
      ShareCardGenerator.buildSafeMoodQuote(calmAssessment)
    )

    val concernAssessment = calmAssessment.copy(
      discomfortLevel = DiscomfortLevel.SEEK_VET,
      visualCues = listOf("耳位外撇", "明显挤眼"),
      careTip = "建议尽快就医检查"
    )
    val quote = ShareCardGenerator.buildSafeMoodQuote(concernAssessment)
    assertFalse(quote.contains("就医"))
    assertFalse(quote.contains("检查"))
    assertTrue(quote.contains("耳位外撇"))
  }

  @Test
  fun shareCard_inconclusiveHealthStillGeneratesNonMedicalMoodQuote() {
    val inconclusiveAssessment = CatAssessment(
      isCatDetected = true,
      confidencePercent = 58,
      moodTitle = "窝箱偷瞄",
      moodTone = MoodTone.ALERT,
      moodTop2 = listOf(MoodCandidate("窝箱偷瞄", 68), MoodCandidate("暗中观察", 24)),
      discomfortLevel = DiscomfortLevel.INCONCLUSIVE,
      healthSummary = "照片中未能看清猫咪的口鼻与胡须等关键面部特征，暂无法评估外观健康。",
      visualCues = listOf("纸箱探头", "竖耳倾听", "需正面补拍"),
      careTip = "建议正面补拍，确保看清猫咪双眼、双耳与口鼻后再看健康观察。",
      pettingScore = 62,
      pettingTag = "先伸手闻闻",
      catMonologue = "箱子是朕的"
    )
    val quote = ShareCardGenerator.buildSafeMoodQuote(inconclusiveAssessment)
    assertTrue(quote.contains("纸箱探头"))
    assertTrue(quote.contains("竖耳倾听"))
    assertTrue(quote.contains("窝箱偷瞄"))
    assertFalse(quote.contains("补拍"))
    assertFalse(quote.contains("健康"))
  }

  @Test
  fun analyzer_normalizesMultiIngredientMoodRecipeWithTwistAndStripsEmojis() {
    val raw = listOf(
      MoodCandidate(com.example.ai.CatVisionAnalyzer.stripEmojis("😴 惬意打盹"), 52, isPlayfulTwist = false),
      MoodCandidate(com.example.ai.CatVisionAnalyzer.stripEmojis("高冷营业"), 22, isPlayfulTwist = false),
      MoodCandidate(com.example.ai.CatVisionAnalyzer.stripEmojis("若有所思"), 12, isPlayfulTwist = false),
      MoodCandidate(com.example.ai.CatVisionAnalyzer.stripEmojis("表面配合其实想溜 😼"), 9, isPlayfulTwist = true)
    )

    val normalized = com.example.ai.CatVisionAnalyzer.normalizeMoodRecipe(
      candidates = raw,
      fallbackTitle = "惬意打盹",
      canShow = true,
      allowTwist = true
    )

    assertEquals(4, normalized.size)
    assertEquals(100, normalized.sumOf { it.confidencePercent })
    assertEquals("惬意打盹", normalized.first().label)
    assertFalse(normalized.first().isPlayfulTwist)
    assertTrue(normalized.last().isPlayfulTwist)
    assertEquals("表面配合其实想溜", normalized.last().label)
  }
}
