package com.example

import com.example.model.CatAssessment
import com.example.model.DiscomfortLevel
import com.example.model.MoodCandidate
import com.example.model.MoodTone
import com.example.util.CalendarYearMonth
import com.example.util.HistoryCalendarHelper
import com.example.util.MoodEmojiMapper
import com.example.util.SavedCatRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class HistoryCalendarHelperTest {

    private val utc = TimeZone.getTimeZone("UTC")

    private fun timestampUtc(year: Int, month: Int, day: Int, hour: Int = 12): Long {
        return Calendar.getInstance(utc).apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    private fun makeRecord(
        id: String,
        moodLabel: String,
        timestampMillis: Long
    ): SavedCatRecord {
        return SavedCatRecord(
            id = id,
            timestampMillis = timestampMillis,
            thumbnailPath = "",
            photoPath = "",
            assessment = CatAssessment(
                isCatDetected = true,
                confidencePercent = 88,
                moodTitle = moodLabel,
                moodTone = MoodTone.CALM,
                moodTop2 = listOf(MoodCandidate(label = moodLabel, confidencePercent = 76)),
                discomfortLevel = DiscomfortLevel.NONE,
                healthSummary = "",
                visualCues = emptyList(),
                careTip = "可轻挠下巴互动",
                pettingScore = 82,
                pettingTag = ""
            )
        )
    }

    @Test
    fun `mood emoji mapper returns mapped emojis and falls back to cat`() {
        assertEquals("😴", MoodEmojiMapper.emojiForMood("慵懒松弛"))
        assertEquals("😌", MoodEmojiMapper.emojiForMood("舒适惬意"))
        assertEquals("🥺", MoodEmojiMapper.emojiForMood("求关注"))
        assertEquals("👀", MoodEmojiMapper.emojiForMood("专注盯梢"))
        assertEquals("😼", MoodEmojiMapper.emojiForMood("高冷营业"))
        assertEquals("😿", MoodEmojiMapper.emojiForMood("委屈缩成团"))
        assertEquals("😴", MoodEmojiMapper.emojiForMood("午后打盹中"))
        assertEquals("👀", MoodEmojiMapper.emojiForMood("窗边观察鸟"))
        assertEquals("🐱", MoodEmojiMapper.emojiForMood("完全没见过的神秘心情"))
        assertEquals("🐱", MoodEmojiMapper.emojiForMood(""))
        assertEquals("🐱", MoodEmojiMapper.emojiForMood(null))
    }

    @Test
    fun `monday first week offset is calculated accurately`() {
        // 2026-12-01 is Tuesday -> Monday offset = 1
        assertEquals(1, CalendarYearMonth(2026, 12).leadingMondayOffset(utc))
        // 2026-06-01 is Monday -> Monday offset = 0
        assertEquals(0, CalendarYearMonth(2026, 6).leadingMondayOffset(utc))
        // 2026-11-01 is Sunday -> Monday offset = 6
        assertEquals(6, CalendarYearMonth(2026, 11).leadingMondayOffset(utc))
    }

    @Test
    fun `month data groups records by day uses latest record emoji and computes most common mood`() {
        val records = listOf(
            makeRecord("r1", "求关注", timestampUtc(2026, 12, 5, hour = 9)),
            makeRecord("r2", "慵懒松弛", timestampUtc(2026, 12, 5, hour = 18)),
            makeRecord("r3", "慵懒松弛", timestampUtc(2026, 12, 8, hour = 11)),
            makeRecord("r4", "舒适惬意", timestampUtc(2026, 11, 20, hour = 15))
        )

        val minMonth = HistoryCalendarHelper.minSelectableMonth(
            records = records,
            maxMonth = CalendarYearMonth(2026, 12),
            timeZone = utc
        )
        assertEquals(CalendarYearMonth(2026, 11), minMonth)

        val decData = HistoryCalendarHelper.buildMonthData(
            records = records,
            targetMonth = CalendarYearMonth(2026, 12),
            timeZone = utc
        )
        assertEquals(3, decData.recordsInMonth.size)
        assertEquals("慵懒松弛", decData.mostCommonMood)
        assertEquals(2, decData.recordsByDay[5]?.size)
        assertEquals("r2", decData.recordsByDay[5]?.first()?.id)

        val octData = HistoryCalendarHelper.buildMonthData(
            records = records,
            targetMonth = CalendarYearMonth(2026, 10),
            timeZone = utc
        )
        assertEquals(0, octData.recordsInMonth.size)
        assertNull(octData.mostCommonMood)
    }
}
