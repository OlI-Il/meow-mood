package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.test.core.app.ApplicationProvider
import com.example.model.CatAssessment
import com.example.model.DiscomfortLevel
import com.example.model.MoodCandidate
import com.example.model.MoodTone
import com.example.util.SavedRecordStore
import kotlinx.coroutines.test.runTest
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import kotlin.math.max

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SavedRecordStoreTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        File(context.filesDir, "saved_cat_records.json").delete()
        File(context.filesDir, "saved_record_thumbs").deleteRecursively()
        File(context.filesDir, "saved_record_photos").deleteRecursively()
    }

    @Test
    fun `save load and delete full record compresses photo and removes files`() = runTest {
        val largeBitmap = Bitmap.createBitmap(2000, 1500, Bitmap.Config.ARGB_8888)
        val assessment = CatAssessment(
            isCatDetected = true,
            confidencePercent = 92,
            moodTitle = "松弛惬意",
            moodTone = MoodTone.CALM,
            moodTop2 = listOf(
                MoodCandidate("松弛惬意", 78),
                MoodCandidate("慵懒犯困", 16)
            ),
            discomfortLevel = DiscomfortLevel.MILD_OBSERVE,
            healthSummary = "左耳略偏，建议继续留意。",
            visualCues = listOf("耳位略偏", "胡须舒展"),
            careTip = "保持安静观察状态",
            pettingScore = 84,
            pettingTag = "欢迎轻柔吸猫",
            catMonologue = "本喵今日不营业"
        )

        val savedOlder = SavedRecordStore.saveRecord(
            context = context,
            bitmap = largeBitmap,
            assessment = assessment,
            timestampMillis = 1_000_000L
        )
        val savedNewer = SavedRecordStore.saveRecord(
            context = context,
            bitmap = largeBitmap,
            assessment = assessment.copy(moodTitle = "好奇警觉"),
            timestampMillis = 2_000_000L
        )

        val photoFile = File(savedOlder.photoPath)
        val thumbFile = File(savedOlder.thumbnailPath)
        assertTrue(photoFile.exists())
        assertTrue(thumbFile.exists())

        val decodedPhoto = BitmapFactory.decodeFile(photoFile.absolutePath)
        assertNotNull(decodedPhoto)
        assertTrue(max(decodedPhoto.width, decodedPhoto.height) <= 1080)

        val loaded = SavedRecordStore.loadRecords(context)
        assertEquals(2, loaded.size)
        assertEquals(savedNewer.id, loaded[0].id)
        assertEquals(savedOlder.id, loaded[1].id)
        assertEquals(DiscomfortLevel.MILD_OBSERVE, loaded[1].assessment.discomfortLevel)
        assertEquals(2, loaded[1].assessment.moodTop2.size)
        assertEquals(listOf("耳位略偏", "胡须舒展"), loaded[1].assessment.visualCues)
        assertEquals("保持安静观察状态", loaded[1].assessment.careTip)
        assertEquals(84, loaded[1].assessment.pettingScore)
        assertEquals("本喵今日不营业", loaded[1].assessment.catMonologue)

        val afterDelete = SavedRecordStore.deleteRecord(context, savedOlder.id)
        assertEquals(1, afterDelete.size)
        assertEquals(savedNewer.id, afterDelete[0].id)
        assertFalse(photoFile.exists())
        assertFalse(thumbFile.exists())
    }

    @Test
    fun `legacy records missing new fields load with safe defaults`() = runTest {
        val legacyJson = JSONArray().apply {
            put(JSONObject().apply {
                put("id", "rec_legacy_1")
                put("moodTitle", "慵懒晒太阳")
                put("pettingScore", 90)
                put("timestampMillis", 123456L)
                put("thumbnailPath", "/nonexistent/thumb.jpg")
            })
        }
        File(context.filesDir, "saved_cat_records.json").writeText(legacyJson.toString())

        val records = SavedRecordStore.loadRecords(context)
        assertEquals(1, records.size)
        val rec = records[0]
        assertEquals("rec_legacy_1", rec.id)
        assertEquals("慵懒晒太阳", rec.assessment.moodTitle)
        assertEquals(90, rec.assessment.pettingScore)
        assertEquals(DiscomfortLevel.NONE, rec.assessment.discomfortLevel)
        assertEquals(emptyList<MoodCandidate>(), rec.assessment.moodTop2)
        assertEquals(emptyList<String>(), rec.assessment.visualCues)
        assertEquals("", rec.assessment.careTip)
        assertEquals("", rec.assessment.catMonologue)
        assertEquals("/nonexistent/thumb.jpg", rec.photoPath)
    }

    @Test
    fun `loadThumbnailBitmap downsamples image according to targetSizePx`() = runTest {
        val largeFile = File(context.filesDir, "large_polaroid_test.jpg")
        val source = Bitmap.createBitmap(1200, 1200, Bitmap.Config.ARGB_8888)
        largeFile.outputStream().use { out ->
            source.compress(Bitmap.CompressFormat.JPEG, 90, out)
        }

        val sampled = SavedRecordStore.loadThumbnailBitmap(largeFile.absolutePath, targetSizePx = 240)
        assertNotNull(sampled)
        assertTrue(sampled!!.width <= 320)
        assertTrue(sampled.height <= 320)
        assertEquals(Bitmap.Config.RGB_565, sampled.config)
        largeFile.delete()
    }
}
