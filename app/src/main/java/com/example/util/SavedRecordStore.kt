package com.example.util

import android.content.Context
import android.graphics.Bitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max

data class SavedCatRecord(
    val id: String,
    val moodTitle: String,
    val pettingScore: Int,
    val timestampMillis: Long,
    val thumbnailPath: String
)

object SavedRecordStore {
    private const val RECORDS_FILE_NAME = "saved_cat_records.json"
    private const val THUMB_DIR_NAME = "saved_record_thumbs"
    private const val THUMB_MAX_DIM_PX = 320

    suspend fun saveRecord(
        context: Context,
        bitmap: Bitmap,
        moodTitle: String,
        pettingScore: Int,
        timestampMillis: Long = System.currentTimeMillis()
    ): SavedCatRecord = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val thumbDir = File(appContext.filesDir, THUMB_DIR_NAME).apply { mkdirs() }
        val recordId = "rec_$timestampMillis"
        val thumbFile = File(thumbDir, "$recordId.jpg")

        val thumbnail = createThumbnail(bitmap)
        try {
            FileOutputStream(thumbFile).use { out ->
                thumbnail.compress(Bitmap.CompressFormat.JPEG, 82, out)
            }
        } finally {
            if (thumbnail !== bitmap && !thumbnail.isRecycled) {
                thumbnail.recycle()
            }
        }

        val recordsFile = File(appContext.filesDir, RECORDS_FILE_NAME)
        val existingArray = if (recordsFile.exists()) {
            runCatching { JSONArray(recordsFile.readText()) }.getOrElse { JSONArray() }
        } else {
            JSONArray()
        }

        val entry = JSONObject().apply {
            put("id", recordId)
            put("moodTitle", moodTitle)
            put("pettingScore", pettingScore)
            put("timestampMillis", timestampMillis)
            put("thumbnailPath", thumbFile.absolutePath)
        }

        val updatedArray = JSONArray().apply {
            put(entry)
            for (i in 0 until existingArray.length()) {
                put(existingArray.get(i))
            }
        }
        recordsFile.writeText(updatedArray.toString())

        SavedCatRecord(
            id = recordId,
            moodTitle = moodTitle,
            pettingScore = pettingScore,
            timestampMillis = timestampMillis,
            thumbnailPath = thumbFile.absolutePath
        )
    }

    private fun createThumbnail(source: Bitmap): Bitmap {
        val maxSide = max(source.width, source.height)
        if (maxSide <= THUMB_MAX_DIM_PX) {
            return source
        }
        val scale = THUMB_MAX_DIM_PX.toFloat() / maxSide.toFloat()
        val targetW = (source.width * scale).toInt().coerceAtLeast(1)
        val targetH = (source.height * scale).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, targetW, targetH, true)
    }
}
