package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import com.example.model.CatAssessment
import com.example.model.DiscomfortLevel
import com.example.model.MoodCandidate
import com.example.model.MoodTone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max

data class SavedCatRecord(
    val id: String,
    val timestampMillis: Long,
    val thumbnailPath: String,
    val photoPath: String,
    val assessment: CatAssessment
)

object SavedRecordStore {
    private const val RECORDS_FILE_NAME = "saved_cat_records.json"
    private const val THUMB_DIR_NAME = "saved_record_thumbs"
    private const val PHOTO_DIR_NAME = "saved_record_photos"
    private const val THUMB_MAX_DIM_PX = 320
    private const val PHOTO_MAX_DIM_PX = 1080

    private val storeMutex = Mutex()
    private val thumbnailCache: LruCache<String, Bitmap> by lazy {
        val maxBytes = (Runtime.getRuntime().maxMemory() / 16L)
            .toInt()
            .coerceIn(4 * 1024 * 1024, 16 * 1024 * 1024)
        object : LruCache<String, Bitmap>(maxBytes) {
            override fun sizeOf(key: String, value: Bitmap): Int =
                value.allocationByteCount.coerceAtLeast(1)
        }
    }

    suspend fun saveRecord(
        context: Context,
        bitmap: Bitmap,
        assessment: CatAssessment,
        timestampMillis: Long = System.currentTimeMillis()
    ): SavedCatRecord = withContext(Dispatchers.IO) {
        storeMutex.withLock {
            val appContext = context.applicationContext
            val thumbDir = File(appContext.filesDir, THUMB_DIR_NAME).apply { mkdirs() }
            val photoDir = File(appContext.filesDir, PHOTO_DIR_NAME).apply { mkdirs() }

            var recordId = "rec_$timestampMillis"
            var thumbFile = File(thumbDir, "$recordId.jpg")
            var photoFile = File(photoDir, "$recordId.jpg")
            var suffix = 1
            while (thumbFile.exists() || photoFile.exists()) {
                recordId = "rec_${timestampMillis}_$suffix"
                thumbFile = File(thumbDir, "$recordId.jpg")
                photoFile = File(photoDir, "$recordId.jpg")
                suffix++
            }

            writeScaledJpeg(bitmap, photoFile, PHOTO_MAX_DIM_PX, 88)
            writeScaledJpeg(bitmap, thumbFile, THUMB_MAX_DIM_PX, 82)

            val recordsFile = File(appContext.filesDir, RECORDS_FILE_NAME)
            val existingArray = readJsonArraySafe(recordsFile)
            val entry = serializeRecord(
                id = recordId,
                timestampMillis = timestampMillis,
                thumbnailPath = thumbFile.absolutePath,
                photoPath = photoFile.absolutePath,
                assessment = assessment
            )

            val updatedArray = JSONArray().apply {
                put(entry)
                for (i in 0 until existingArray.length()) {
                    put(existingArray.get(i))
                }
            }
            recordsFile.writeText(updatedArray.toString())

            SavedCatRecord(
                id = recordId,
                timestampMillis = timestampMillis,
                thumbnailPath = thumbFile.absolutePath,
                photoPath = photoFile.absolutePath,
                assessment = assessment
            )
        }
    }

    suspend fun loadRecords(context: Context): List<SavedCatRecord> = withContext(Dispatchers.IO) {
        storeMutex.withLock {
            val appContext = context.applicationContext
            val recordsFile = File(appContext.filesDir, RECORDS_FILE_NAME)
            val array = readJsonArraySafe(recordsFile)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    parseRecordSafe(obj)?.let(::add)
                }
            }.sortedByDescending { it.timestampMillis }
        }
    }

    suspend fun deleteRecord(
        context: Context,
        recordId: String
    ): List<SavedCatRecord> = withContext(Dispatchers.IO) {
        storeMutex.withLock {
            val appContext = context.applicationContext
            val recordsFile = File(appContext.filesDir, RECORDS_FILE_NAME)
            val existingArray = readJsonArraySafe(recordsFile)
            val remainingArray = JSONArray()
            val remainingRecords = mutableListOf<SavedCatRecord>()

            for (i in 0 until existingArray.length()) {
                val obj = existingArray.optJSONObject(i) ?: continue
                val id = obj.optString("id", "")
                if (id == recordId) {
                    val photoPath = obj.optString("photoPath", "")
                    val thumbPath = obj.optString("thumbnailPath", "")
                    deleteFileSafely(photoPath)
                    deleteFileSafely(thumbPath)
                    evictThumbnailCache(photoPath)
                    evictThumbnailCache(thumbPath)
                } else {
                    remainingArray.put(obj)
                    parseRecordSafe(obj)?.let(remainingRecords::add)
                }
            }
            recordsFile.writeText(remainingArray.toString())
            remainingRecords.sortedByDescending { it.timestampMillis }
        }
    }

    suspend fun loadPhotoBitmap(record: SavedCatRecord): Bitmap? = withContext(Dispatchers.IO) {
        val candidates = listOf(record.photoPath, record.thumbnailPath)
            .filter { it.isNotBlank() }
        for (path in candidates) {
            val file = File(path)
            if (file.exists() && file.isFile) {
                val decoded = runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()
                if (decoded != null) return@withContext decoded
            }
        }
        null
    }

    fun getCachedThumbnailBitmap(
        path: String,
        targetSizePx: Int = THUMB_MAX_DIM_PX
    ): Bitmap? {
        if (path.isBlank()) return null
        val key = thumbnailCacheKey(path, targetSizePx)
        val cached = thumbnailCache.get(key)
        if (cached != null && !cached.isRecycled) {
            return cached
        }
        if (cached != null) {
            thumbnailCache.remove(key)
        }
        return null
    }

    fun getCachedThumbnailWithFallback(
        primaryPath: String,
        fallbackPath: String?,
        targetSizePx: Int
    ): Bitmap? {
        return getCachedThumbnailBitmap(primaryPath, targetSizePx)
            ?: fallbackPath?.let { getCachedThumbnailBitmap(it, targetSizePx) }
    }

    suspend fun loadThumbnailWithFallback(
        primaryPath: String,
        fallbackPath: String?,
        targetSizePx: Int
    ): Bitmap? {
        return loadThumbnailBitmap(path = primaryPath, targetSizePx = targetSizePx)
            ?: fallbackPath?.let { loadThumbnailBitmap(path = it, targetSizePx = targetSizePx) }
    }

    suspend fun loadThumbnailBitmap(
        path: String,
        targetSizePx: Int = THUMB_MAX_DIM_PX
    ): Bitmap? {
        if (path.isBlank()) return null
        getCachedThumbnailBitmap(path, targetSizePx)?.let { return it }
        return withContext(Dispatchers.IO) {
            getCachedThumbnailBitmap(path, targetSizePx)?.let { return@withContext it }
            val file = File(path)
            if (!file.exists() || !file.isFile) return@withContext null
            val safeTarget = targetSizePx.coerceAtLeast(64)
            runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.absolutePath, bounds)
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                    return@runCatching null
                }
                var sampleSize = 1
                val minSide = minOf(bounds.outWidth, bounds.outHeight)
                while (minSide / (sampleSize * 2) >= safeTarget) {
                    sampleSize *= 2
                }
                val decodeOptions = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = Bitmap.Config.RGB_565
                }
                BitmapFactory.decodeFile(file.absolutePath, decodeOptions)
            }.getOrNull()?.also { decoded ->
                if (!decoded.isRecycled) {
                    thumbnailCache.put(thumbnailCacheKey(path, targetSizePx), decoded)
                }
            }
        }
    }

    private fun thumbnailCacheKey(path: String, targetSizePx: Int): String =
        "$path#${targetSizePx.coerceAtLeast(64)}"

    private fun evictThumbnailCache(path: String) {
        if (path.isBlank()) return
        val prefix = "$path#"
        thumbnailCache.snapshot().keys
            .filter { it.startsWith(prefix) }
            .forEach { thumbnailCache.remove(it) }
    }

    private fun readJsonArraySafe(file: File): JSONArray {
        if (!file.exists()) return JSONArray()
        return runCatching { JSONArray(file.readText()) }.getOrElse { JSONArray() }
    }

    private fun serializeRecord(
        id: String,
        timestampMillis: Long,
        thumbnailPath: String,
        photoPath: String,
        assessment: CatAssessment
    ): JSONObject = JSONObject().apply {
        put("id", id)
        put("timestampMillis", timestampMillis)
        put("thumbnailPath", thumbnailPath)
        put("photoPath", photoPath)
        put("isCatDetected", assessment.isCatDetected)
        put("confidencePercent", assessment.confidencePercent)
        put("moodTitle", assessment.moodTitle)
        put("moodTone", assessment.moodTone.name)
        put("moodTop2", JSONArray().apply {
            assessment.moodTop2.forEach { candidate ->
                put(JSONObject().apply {
                    put("label", candidate.label)
                    put("confidencePercent", candidate.confidencePercent)
                    if (candidate.isPlayfulTwist) {
                        put("isPlayfulTwist", true)
                    }
                })
            }
        })
        put("discomfortLevel", assessment.discomfortLevel.name)
        put("healthSummary", assessment.healthSummary)
        put("visualCues", JSONArray().apply {
            assessment.visualCues.forEach { put(it) }
        })
        put("careTip", assessment.careTip)
        put("pettingScore", assessment.pettingScore)
        put("pettingTag", assessment.pettingTag)
        put("catMonologue", assessment.catMonologue)
    }

    private fun parseRecordSafe(obj: JSONObject): SavedCatRecord? = runCatching {
        val id = obj.optString("id", "").ifBlank { return@runCatching null }
        val timestampMillis = obj.optLong("timestampMillis", 0L)
        val thumbnailPath = obj.optString("thumbnailPath", "")
        val photoPath = obj.optString("photoPath", "").ifBlank { thumbnailPath }

        val moodTitle = obj.optString("moodTitle", "猫咪记录").ifBlank { "猫咪记录" }
        val moodTone = parseMoodToneSafe(obj.optString("moodTone", ""))
        val discomfortLevel = parseDiscomfortLevelSafe(obj.optString("discomfortLevel", ""))
        val isCatDetected = if (obj.has("isCatDetected")) obj.optBoolean("isCatDetected", true) else true
        val confidencePercent = obj.optInt("confidencePercent", 75).coerceIn(0, 100)

        val moodTop2 = mutableListOf<MoodCandidate>()
        val top2Array = obj.optJSONArray("moodTop2")
        if (top2Array != null) {
            for (i in 0 until top2Array.length()) {
                val item = top2Array.optJSONObject(i) ?: continue
                val label = item.optString("label", "").trim()
                if (label.isNotBlank()) {
                    val percent = item.optInt("confidencePercent", 50).coerceIn(0, 100)
                    val isTwist = item.optBoolean("isPlayfulTwist", false)
                    moodTop2.add(
                        MoodCandidate(
                            label = label,
                            confidencePercent = percent,
                            isPlayfulTwist = isTwist
                        )
                    )
                }
            }
        }

        val visualCues = mutableListOf<String>()
        val cuesArray = obj.optJSONArray("visualCues")
        if (cuesArray != null) {
            for (i in 0 until cuesArray.length()) {
                val cue = cuesArray.optString(i, "").trim()
                if (cue.isNotBlank()) {
                    visualCues.add(cue)
                }
            }
        }

        val healthSummary = obj.optString("healthSummary", "")
        val careTip = obj.optString("careTip", "")
        val pettingScore = obj.optInt("pettingScore", 0).coerceIn(0, 100)
        val pettingTag = obj.optString("pettingTag", "")
        val catMonologue = obj.optString("catMonologue", "").trim()

        SavedCatRecord(
            id = id,
            timestampMillis = timestampMillis,
            thumbnailPath = thumbnailPath,
            photoPath = photoPath,
            assessment = CatAssessment(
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
                pettingTag = pettingTag,
                catMonologue = catMonologue
            )
        )
    }.getOrNull()

    private fun parseMoodToneSafe(raw: String): MoodTone =
        MoodTone.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: MoodTone.CALM

    private fun parseDiscomfortLevelSafe(raw: String): DiscomfortLevel =
        DiscomfortLevel.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: DiscomfortLevel.NONE

    private fun deleteFileSafely(path: String) {
        if (path.isBlank()) return
        runCatching {
            val file = File(path)
            if (file.exists() && file.isFile) {
                file.delete()
            }
        }
    }

    private fun writeScaledJpeg(
        source: Bitmap,
        destFile: File,
        maxDimensionPx: Int,
        quality: Int
    ) {
        val scaled = scaleBitmapIfNeeded(source, maxDimensionPx)
        try {
            FileOutputStream(destFile).use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
            }
        } finally {
            if (scaled !== source && !scaled.isRecycled) {
                scaled.recycle()
            }
        }
    }

    private fun scaleBitmapIfNeeded(source: Bitmap, maxDimensionPx: Int): Bitmap {
        val maxSide = max(source.width, source.height)
        if (maxSide <= maxDimensionPx) {
            return source
        }
        val scale = maxDimensionPx.toFloat() / maxSide.toFloat()
        val targetW = (source.width * scale).toInt().coerceAtLeast(1)
        val targetH = (source.height * scale).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, targetW, targetH, true)
    }
}
