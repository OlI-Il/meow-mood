package com.example.util

import android.content.ActivityNotFoundException
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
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
        fallbackSavedMessage: String
    ): ShareCardOutcome = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val cardBitmap = renderCardBitmap(appContext, catBitmap, assessment)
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
        assessment: CatAssessment
    ) = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val cardBitmap = renderCardBitmap(appContext, catBitmap, assessment)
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

    private fun renderCardBitmap(
        context: Context,
        catBitmap: Bitmap,
        assessment: CatAssessment
    ): Bitmap {
        val output = Bitmap.createBitmap(CARD_WIDTH, CARD_HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)

        val baseTypeface = runCatching {
            ResourcesCompat.getFont(context, R.font.plus_jakarta_sans)
        }.getOrNull() ?: Typeface.DEFAULT
        val boldTypeface = Typeface.create(baseTypeface, Typeface.BOLD)
        val mediumTypeface = Typeface.create(baseTypeface, Typeface.NORMAL)

        // 1. Background: Beige-to-Sage soft gradient matching the app backdrop
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f,
                0f,
                CARD_WIDTH.toFloat(),
                CARD_HEIGHT.toFloat(),
                intArrayOf(
                    0xFFFBF7EE.toInt(),
                    0xFFF5EFE3.toInt(),
                    0xFFD7E8DD.toInt()
                ),
                floatArrayOf(0f, 0.48f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, CARD_WIDTH.toFloat(), CARD_HEIGHT.toFloat(), bgPaint)

        // Subtle ambient aura glows
        val warmGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                CARD_WIDTH * 0.18f,
                CARD_HEIGHT * 0.14f,
                CARD_WIDTH * 0.72f,
                0x88F3DEC4.toInt(),
                0x00F3DEC4,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(CARD_WIDTH * 0.18f, CARD_HEIGHT * 0.14f, CARD_WIDTH * 0.72f, warmGlowPaint)

        val sageGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                CARD_WIDTH * 0.85f,
                CARD_HEIGHT * 0.88f,
                CARD_WIDTH * 0.75f,
                0x99CDE0D4.toInt(),
                0x00CDE0D4,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(CARD_WIDTH * 0.85f, CARD_HEIGHT * 0.88f, CARD_WIDTH * 0.75f, sageGlowPaint)

        // 2. Main Elevated Surface Card
        val cardRect = RectF(64f, 64f, CARD_WIDTH - 64f, CARD_HEIGHT - 64f)
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            setShadowLayer(34f, 0f, 14f, 0x268F877B)
        }
        canvas.drawRoundRect(cardRect, 56f, 56f, cardPaint)

        val contentLeft = cardRect.left + 56f
        val contentRight = cardRect.right - 56f
        val contentWidth = contentRight - contentLeft // 840f

        // 3. Rounded Cat Photo
        val photoRect = RectF(contentLeft, cardRect.top + 56f, contentRight, cardRect.top + 56f + 530f)
        drawCenterCroppedRoundedBitmap(canvas, catBitmap, photoRect, 40f)
        val photoStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = 0xFFE9E4DB.toInt()
        }
        canvas.drawRoundRect(photoRect, 40f, 40f, photoStroke)

        // 4. Mood Title (ONLY mood, zero health/discomfort info)
        var cursorY = photoRect.bottom + 54f
        val moodTitleText = assessment.moodTitle.ifBlank { "喵星心情日记" }
        val titleSize = when {
            moodTitleText.length <= 6 -> 60f
            moodTitleText.length <= 10 -> 50f
            else -> 42f
        }
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF1E221F.toInt()
            textSize = titleSize
            typeface = boldTypeface
        }
        val titleLayout = StaticLayout.Builder.obtain(
            moodTitleText,
            0,
            moodTitleText.length,
            titlePaint,
            contentWidth.toInt()
        )
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setMaxLines(2)
            .build()

        canvas.save()
        canvas.translate(contentLeft, cursorY)
        titleLayout.draw(canvas)
        canvas.restore()
        cursorY += titleLayout.height + 36f

        // 5. Petting Index & Progress Bar
        val hasValidPettingScore = assessment.isCatDetected &&
            assessment.discomfortLevel != DiscomfortLevel.INCONCLUSIVE
        val displayScore = if (hasValidPettingScore) assessment.pettingScore.coerceIn(0, 100) else 65
        val displayTag = if (hasValidPettingScore) {
            assessment.pettingTag.ifBlank { "贴贴待机中" }
        } else {
            "今日互动时刻"
        }

        val (pillBgColor, accentColor) = when {
            displayScore >= 70 -> 0xFFDFEBE3.toInt() to 0xFF2B523F.toInt()
            displayScore >= 40 -> 0xFFF7E8D4.toInt() to 0xFF6F4D26.toInt()
            else -> 0xFFF7E8D4.toInt() to 0xFF8C5308.toInt()
        }

        val meterBoxRect = RectF(contentLeft, cursorY, contentRight, cursorY + 174f)
        val meterBoxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFF5F2EB.toInt()
        }
        canvas.drawRoundRect(meterBoxRect, 34f, 34f, meterBoxPaint)

        val innerLeft = meterBoxRect.left + 32f
        val innerRight = meterBoxRect.right - 32f

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF1E221F.toInt()
            textSize = 32f
            typeface = boldTypeface
        }
        val labelY = meterBoxRect.top + 64f
        canvas.drawText("可撸指数", innerLeft, labelY, labelPaint)

        // Tag pill next to label
        val labelWidth = labelPaint.measureText("可撸指数")
        val tagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            textSize = 24f
            typeface = boldTypeface
        }
        val tagTextWidth = tagPaint.measureText(displayTag)
        val tagPillLeft = innerLeft + labelWidth + 18f
        val tagPillRight = (tagPillLeft + tagTextWidth + 34f).coerceAtMost(innerRight - 140f)
        if (tagPillRight > tagPillLeft + 48f) {
            val tagPillRect = RectF(tagPillLeft, labelY - 30f, tagPillRight, labelY + 10f)
            val tagPillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = pillBgColor
            }
            canvas.drawRoundRect(tagPillRect, 20f, 20f, tagPillPaint)
            canvas.save()
            canvas.clipRect(tagPillRect)
            canvas.drawText(displayTag, tagPillLeft + 17f, labelY - 2f, tagPaint)
            canvas.restore()
        }

        // Percentage right-aligned
        val scoreText = "${displayScore}%"
        val scorePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            textSize = 44f
            typeface = boldTypeface
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText(scoreText, innerRight, labelY + 4f, scorePaint)

        // Progress Bar
        val trackRect = RectF(innerLeft, meterBoxRect.top + 108f, innerRight, meterBoxRect.top + 132f)
        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
        }
        canvas.drawRoundRect(trackRect, 12f, 12f, trackPaint)

        val fillFraction = (displayScore / 100f).coerceIn(0.06f, 1f)
        val fillWidth = (trackRect.width() * fillFraction).coerceAtLeast(24f)
        val fillRect = RectF(trackRect.left, trackRect.top, trackRect.left + fillWidth, trackRect.bottom)
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
        }
        canvas.drawRoundRect(fillRect, 12f, 12f, fillPaint)

        cursorY = meterBoxRect.bottom + 38f

        // 6. One-liner mood quote (strictly no health/discomfort mentions)
        val safeQuote = buildSafeMoodQuote(assessment)
        val quotePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF6B6F6A.toInt()
            textSize = 30f
            typeface = mediumTypeface
        }
        val quoteMaxWidth = (contentWidth - 24f).toInt()
        val quoteLayout = StaticLayout.Builder.obtain(
            safeQuote,
            0,
            safeQuote.length,
            quotePaint,
            quoteMaxWidth
        )
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(10f, 1.0f)
            .setMaxLines(2)
            .build()

        canvas.save()
        canvas.translate(contentLeft + 12f, cursorY)
        quoteLayout.draw(canvas)
        canvas.restore()

        // 7. Bottom-right small logo + "meow mood"
        val brandText = "meow mood"
        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF3E5E50.toInt()
            textSize = 30f
            typeface = boldTypeface
        }
        val brandTextWidth = brandPaint.measureText(brandText)
        val logoSize = 46f
        val logoGap = 14f
        val footerBottom = cardRect.bottom - 44f
        val footerTop = footerBottom - logoSize
        val brandX = contentRight - brandTextWidth
        val logoLeft = brandX - logoGap - logoSize
        val logoRect = RectF(logoLeft, footerTop, logoLeft + logoSize, footerBottom)

        val logoBitmap = BitmapFactory.decodeResource(context.resources, R.drawable.ic_launcher_art)
        if (logoBitmap != null) {
            drawCenterCroppedRoundedBitmap(canvas, logoBitmap, logoRect, 12f)
            if (!logoBitmap.isRecycled) {
                logoBitmap.recycle()
            }
        }

        val fm = brandPaint.fontMetrics
        val brandBaseline = logoRect.centerY() - (fm.ascent + fm.descent) / 2f
        canvas.drawText(brandText, brandX, brandBaseline, brandPaint)

        return output
    }

    private fun buildSafeMoodQuote(assessment: CatAssessment): String {
        if (!assessment.isCatDetected || assessment.discomfortLevel == DiscomfortLevel.INCONCLUSIVE) {
            return "捕捉此刻与小猫相遇的瞬间，换个光线再贴贴吧。"
        }
        val mood = assessment.moodTitle.ifBlank { "自在营业" }
        val tag = assessment.pettingTag.ifBlank { "轻柔互动" }
        return when (assessment.moodTone) {
            MoodTone.CALM -> "「$mood」的日常瞬间，最适合用「$tag」的方式温柔贴贴。"
            MoodTone.ALERT -> "「$mood」上线中，竖起耳朵认真感受周围的小世界。"
            MoodTone.CONCERN -> "此刻有点小情绪，给小猫留一点安静舒服的小角落吧。"
            MoodTone.UNCERTAIN -> "记录下小猫今天的可爱瞬间，每一帧都值得珍藏。"
        }
    }

    private fun drawCenterCroppedRoundedBitmap(
        canvas: Canvas,
        bitmap: Bitmap,
        destRect: RectF,
        cornerRadius: Float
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
        val dy = destRect.top + (dstH - scaledH) / 2f

        val matrix = Matrix().apply {
            setScale(scale, scale)
            postTranslate(dx, dy)
        }
        val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(bitmap, matrix, bitmapPaint)
        canvas.restore()
    }
}
