package com.example.util

import android.content.ActivityNotFoundException
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.model.CatAssessment
import com.example.model.DiscomfortLevel
import com.example.model.MoodTone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max

sealed interface ShareCardOutcome {
    data class SharedViaSystem(val chooserIntent: Intent) : ShareCardOutcome
    data class SavedLocallyFallback(val displayMessage: String) : ShareCardOutcome
}

object ShareCardGenerator {
    private const val CARD_WIDTH = 1080
    private const val CARD_HEIGHT = 1350 // 4:5 portrait ratio
    private const val SHARE_DIR = "shared_cards"

    suspend fun prepareShare(
        context: Context,
        catBitmap: Bitmap,
        assessment: CatAssessment,
        chooserTitle: String,
        fallbackSavedMessage: String,
        timestampMillis: Long = System.currentTimeMillis()
    ): ShareCardOutcome = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val cardBitmap = renderCardBitmap(appContext, catBitmap, assessment, timestampMillis)
        try {
            val shareDir = File(appContext.cacheDir, SHARE_DIR).apply { mkdirs() }
            // Clean previous temp share files to avoid cache bloat
            shareDir.listFiles()?.forEach { oldFile ->
                if (oldFile.isFile) oldFile.delete()
            }
            val fileName = "meow_mood_${System.currentTimeMillis()}.png"
            val shareFile = File(shareDir, fileName)
            FileOutputStream(shareFile).use { out ->
                cardBitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }

            val contentUri = FileProvider.getUriForFile(
                appContext,
                "${appContext.packageName}.fileprovider",
                shareFile
            )

            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, contentUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            val hasShareTarget = shareIntent.resolveActivity(appContext.packageManager) != null
            if (hasShareTarget) {
                val chooser = Intent.createChooser(shareIntent, chooserTitle).apply {
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                ShareCardOutcome.SharedViaSystem(chooser)
            } else {
                saveCardToDevicePictures(appContext, cardBitmap, fileName)
                ShareCardOutcome.SavedLocallyFallback(fallbackSavedMessage)
            }
        } catch (_: ActivityNotFoundException) {
            saveCardToDevicePictures(appContext, cardBitmap, "meow_mood_${System.currentTimeMillis()}.png")
            ShareCardOutcome.SavedLocallyFallback(fallbackSavedMessage)
        } finally {
            if (!cardBitmap.isRecycled) {
                cardBitmap.recycle()
            }
        }
    }

    suspend fun saveFallbackImage(
        context: Context,
        catBitmap: Bitmap,
        assessment: CatAssessment,
        timestampMillis: Long = System.currentTimeMillis()
    ) = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val cardBitmap = renderCardBitmap(appContext, catBitmap, assessment, timestampMillis)
        try {
            saveCardToDevicePictures(
                appContext,
                cardBitmap,
                "meow_mood_${System.currentTimeMillis()}.png"
            )
        } finally {
            if (!cardBitmap.isRecycled) {
                cardBitmap.recycle()
            }
        }
    }

    private fun saveCardToDevicePictures(
        context: Context,
        bitmap: Bitmap,
        fileName: String
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/meow mood")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri: Uri? = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            if (uri != null) {
                resolver.openOutputStream(uri)?.use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                return
            }
        }

        val fallbackDir = context.getExternalFilesDir(Environment.DIRECTORY_PICTURES) ?: context.filesDir
        fallbackDir.mkdirs()
        val destFile = File(fallbackDir, fileName)
        FileOutputStream(destFile).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
    }

    internal fun renderCardBitmap(
        context: Context,
        catBitmap: Bitmap,
        assessment: CatAssessment,
        timestampMillis: Long = System.currentTimeMillis()
    ): Bitmap {
        val output = Bitmap.createBitmap(CARD_WIDTH, CARD_HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)

        val baseTypeface = runCatching {
            ResourcesCompat.getFont(context, R.font.plus_jakarta_sans)
        }.getOrNull() ?: Typeface.DEFAULT
        val boldTypeface = Typeface.create(baseTypeface, Typeface.BOLD)
        val regularTypeface = Typeface.create(baseTypeface, Typeface.NORMAL)

        // 1. Full-bleed Polaroid Warm-White Paper Sheet (no outer backdrop)
        canvas.drawColor(0xFFFBFAF6.toInt())

        val sideMargin = 56f
        val contentLeft = sideMargin
        val contentRight = CARD_WIDTH - sideMargin
        val contentWidth = contentRight - contentLeft // 968f

        // 2. Large Unobstructed Cat Photo Frame (classic Polaroid margins on top/left/right)
        val photoRect = RectF(
            contentLeft,
            sideMargin,
            contentRight,
            sideMargin + 940f
        )
        drawCenterCroppedRoundedBitmap(canvas, catBitmap, photoRect, 8f, verticalBias = 0.36f)
        val photoInnerBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
            color = 0xFFE6DFD3.toInt()
        }
        canvas.drawRoundRect(photoRect, 8f, 8f, photoInnerBorder)

        // 3. Polaroid Chin Content: Witty Monologue + Mood Pill(s), vertically centered above footer
        val footerBottom = CARD_HEIGHT - 44f
        val logoSize = 40f
        val footerTop = footerBottom - logoSize
        val dividerY = footerTop - 20f

        val monologueText = assessment.catMonologue.trim()
        val primaryMood = assessment.moodTop2.firstOrNull()?.label?.trim().orEmpty()
            .ifBlank { assessment.moodTitle.trim() }
            .ifBlank { "喵星心情日记" }

        val heroLine = if (monologueText.isNotBlank()) {
            "“$monologueText”"
        } else {
            primaryMood
        }
        val heroSize = when {
            heroLine.length <= 13 -> 44f
            heroLine.length <= 22 -> 38f
            else -> 33f
        }
        val heroPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF5A3D28.toInt() // PolaroidDeepBrown
            textSize = heroSize
            typeface = boldTypeface
        }
        val heroLayout = StaticLayout.Builder.obtain(
            heroLine,
            0,
            heroLine.length,
            heroPaint,
            contentWidth.toInt()
        )
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(6f, 1.0f)
            .setMaxLines(2)
            .build()

        val moodBadges = buildList {
            if (monologueText.isNotBlank()) {
                val primaryEmoji = MoodEmojiMapper.emojiForMood(primaryMood)
                add("$primaryEmoji $primaryMood" to true)
            }
            if (assessment.isCatDetected) {
                val secondaryMood = assessment.moodTop2
                    .drop(1)
                    .firstOrNull { !it.isPlayfulTwist }
                    ?.label
                    ?.trim()
                    .orEmpty()
                if (secondaryMood.isNotBlank() && secondaryMood != primaryMood) {
                    val secondaryEmoji = MoodEmojiMapper.emojiForMood(secondaryMood)
                    add("$secondaryEmoji $secondaryMood" to false)
                }
            }
        }

        val pillHeight = 48f
        val pillGapTop = 24f
        val blockHeight = heroLayout.height + if (moodBadges.isNotEmpty()) pillGapTop + pillHeight else 0f
        val availableChinHeight = (dividerY - photoRect.bottom).coerceAtLeast(blockHeight)
        var cursorY = photoRect.bottom + (availableChinHeight - blockHeight) / 2f

        canvas.save()
        canvas.translate(contentLeft, cursorY)
        heroLayout.draw(canvas)
        canvas.restore()
        cursorY += heroLayout.height + pillGapTop

        // 4. Mood Pill(s) (shown whenever monologue is headline, or when cat detected with secondary mood)
        if (moodBadges.isNotEmpty()) {
            val (primaryPillBg, primaryPillFg) = when (assessment.moodTone) {
                MoodTone.CALM -> 0xFFDFEBE3.toInt() to 0xFF2B523F.toInt()
                MoodTone.ALERT -> 0xFFFEF2CE.toInt() to 0xFF8C5308.toInt()
                MoodTone.CONCERN -> 0xFFFDE3E0.toInt() to 0xFFA6261B.toInt()
                MoodTone.UNCERTAIN -> 0xFFEBE8E1.toInt() to 0xFF56544E.toInt()
            }
            val secondaryPillBg = 0xFFF2EDE3.toInt()
            val secondaryPillFg = 0xFF6B5B4E.toInt()

            val pillTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = 26f
                typeface = boldTypeface
            }
            val pillPadH = 24f
            val pillGap = 14f

            val measuredPills = moodBadges.map { (text, isPrimary) ->
                val textW = pillTextPaint.measureText(text)
                Triple(text, isPrimary, textW + pillPadH * 2f)
            }
            val totalRowWidth = measuredPills.sumOf { it.third.toDouble() }.toFloat() +
                pillGap * (measuredPills.size - 1).coerceAtLeast(0)

            val pillsToDraw = if (totalRowWidth <= contentWidth) {
                measuredPills
            } else {
                measuredPills.take(1)
            }
            val actualRowWidth = pillsToDraw.sumOf { it.third.toDouble() }.toFloat() +
                pillGap * (pillsToDraw.size - 1).coerceAtLeast(0)
            var pillX = contentLeft + ((contentWidth - actualRowWidth) / 2f).coerceAtLeast(0f)

            pillsToDraw.forEach { (text, isPrimary, width) ->
                val clampedWidth = width.coerceAtMost(contentWidth)
                val pillRect = RectF(pillX, cursorY, pillX + clampedWidth, cursorY + pillHeight)
                val pillBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (isPrimary) primaryPillBg else secondaryPillBg
                }
                canvas.drawRoundRect(pillRect, pillHeight / 2f, pillHeight / 2f, pillBgPaint)

                pillTextPaint.color = if (isPrimary) primaryPillFg else secondaryPillFg
                val fm = pillTextPaint.fontMetrics
                val textBaseline = pillRect.centerY() - (fm.ascent + fm.descent) / 2f
                val textWidth = pillTextPaint.measureText(text)
                val textX = pillRect.centerX() - textWidth / 2f
                canvas.save()
                canvas.clipRect(pillRect)
                canvas.drawText(text, textX, textBaseline, pillTextPaint)
                canvas.restore()

                pillX += clampedWidth + pillGap
            }
        }

        // 5. Polaroid Footer Hairline + Date Stamp (Left) + Brand Signature (Right)
        val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFEDE7DC.toInt()
            strokeWidth = 1.5f
        }
        canvas.drawLine(contentLeft, dividerY, contentRight, dividerY, dividerPaint)

        val dateText = SimpleDateFormat("yyyy.MM.dd", Locale.getDefault())
            .format(Date(timestampMillis))
        val datePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF9A8A7C.toInt()
            textSize = 24f
            typeface = regularTypeface
            letterSpacing = 0.04f
        }
        val dateFm = datePaint.fontMetrics
        val footerCenterY = footerTop + logoSize / 2f
        val dateBaseline = footerCenterY - (dateFm.ascent + dateFm.descent) / 2f
        canvas.drawText(dateText, contentLeft, dateBaseline, datePaint)

        val brandText = "meow mood"
        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF3E5E50.toInt()
            textSize = 27f
            typeface = boldTypeface
        }
        val brandTextWidth = brandPaint.measureText(brandText)
        val logoGap = 12f
        val brandX = contentRight - brandTextWidth
        val logoLeft = brandX - logoGap - logoSize
        val logoRect = RectF(logoLeft, footerTop, logoLeft + logoSize, footerBottom)

        val logoBitmap = BitmapFactory.decodeResource(context.resources, R.drawable.ic_launcher_art)
        if (logoBitmap != null) {
            drawCenterCroppedRoundedBitmap(canvas, logoBitmap, logoRect, 10f)
            if (!logoBitmap.isRecycled) {
                logoBitmap.recycle()
            }
        }

        val brandFm = brandPaint.fontMetrics
        val brandBaseline = logoRect.centerY() - (brandFm.ascent + brandFm.descent) / 2f
        canvas.drawText(brandText, brandX, brandBaseline, brandPaint)

        return output
    }

    internal fun formatSharePettingScore(score: Int): String = "${score.coerceIn(0, 100)} 分"

    internal fun buildSafeMoodQuote(assessment: CatAssessment): String {
        if (!assessment.isCatDetected) {
            return "捕捉此刻与小猫相遇的瞬间，换个光线再贴贴吧。"
        }
        val medicalKeywords = listOf(
            "健康", "生病", "不舒服", "不适", "疼痛", "痛", "病",
            "医院", "就医", "兽医", "看病", "诊", "药", "伤", "检查", "量表", "异常", "分泌物",
            "补拍", "无法评估", "信息不足", "看清", "遮挡"
        )
        val safeCues = assessment.visualCues
            .map { it.trim() }
            .filter { cue -> cue.isNotBlank() && medicalKeywords.none { kw -> kw in cue } }
            .take(2)
        val mood = assessment.moodTitle.ifBlank { "自在营业" }
        val tag = assessment.pettingTag.ifBlank { "轻柔互动" }

        if (assessment.discomfortLevel == DiscomfortLevel.NONE) {
            val cleanTip = assessment.careTip.trim().trimEnd('。', '！', '!', '.', ' ')
            val safeTip = cleanTip.takeIf { tip ->
                tip.isNotBlank() && medicalKeywords.none { kw -> kw in tip }
            }
            return when {
                safeCues.isNotEmpty() && safeTip != null ->
                    "${safeCues.joinToString("，")} · ${safeTip}。"
                safeTip != null ->
                    "「$mood」此刻，${safeTip}。"
                safeCues.isNotEmpty() ->
                    "${safeCues.joinToString("，")}，把「$mood」的瞬间留存下来。"
                else ->
                    "「$mood」的日常瞬间，最适合用「$tag」的方式温柔贴贴。"
            }
        }

        if (assessment.discomfortLevel == DiscomfortLevel.INCONCLUSIVE) {
            return if (safeCues.isNotEmpty()) {
                "${safeCues.joinToString("，")}，把「$mood」的瞬间留存下来。"
            } else {
                "「$mood」的日常瞬间，最适合用「$tag」的方式温柔贴贴。"
            }
        }

        return if (safeCues.isNotEmpty()) {
            "${safeCues.joinToString("，")} · 给小猫留一点安静舒服的小角落吧。"
        } else {
            "此刻有点小情绪，给小猫留一点安静舒服的小角落吧。"
        }
    }

    private fun drawCenterCroppedRoundedBitmap(
        canvas: Canvas,
        bitmap: Bitmap,
        destRect: RectF,
        cornerRadius: Float,
        verticalBias: Float = 0.5f
    ) {
        val clipPath = Path().apply {
            addRoundRect(destRect, cornerRadius, cornerRadius, Path.Direction.CW)
        }
        canvas.save()
        canvas.clipPath(clipPath)

        val srcW = bitmap.width.toFloat().coerceAtLeast(1f)
        val srcH = bitmap.height.toFloat().coerceAtLeast(1f)
        val dstW = destRect.width()
        val dstH = destRect.height()

        val scale = max(dstW / srcW, dstH / srcH)
        val scaledW = srcW * scale
        val scaledH = srcH * scale
        val dx = destRect.left + (dstW - scaledW) / 2f
        val dy = destRect.top + (dstH - scaledH) * verticalBias.coerceIn(0f, 1f)

        val matrix = Matrix().apply {
            setScale(scale, scale)
            postTranslate(dx, dy)
        }
        val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(bitmap, matrix, bitmapPaint)
        canvas.restore()
    }
}
