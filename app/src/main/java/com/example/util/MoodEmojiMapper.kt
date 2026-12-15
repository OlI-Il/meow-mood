package com.example.util

import java.util.Calendar
import java.util.TimeZone

object MoodEmojiMapper {
    private const val FALLBACK_EMOJI = "🐱"

    private val moodEmojiMap: Map<String, String> = mapOf(
        // Relaxation / Contentment
        "慵懒松弛" to "😴",
        "慵懒犯困" to "😴",
        "慵懒发呆" to "😴",
        "惬意打盹" to "😴",
        "晒暖犯困" to "😪",
        "舒适惬意" to "😌",
        "松弛惬意" to "😌",
        "安心踏实" to "😌",
        "微醺放空" to "😌",
        "眯眼享福" to "😻",
        "自在营业" to "😸",

        // Curiosity / Exploration
        "专注盯梢" to "👀",
        "暗中观察" to "👀",
        "好奇观察" to "👀",
        "捕捉动静" to "🎯",
        "跃跃欲试" to "⚡",
        "探头好奇" to "🧐",
        "好奇警觉" to "🧐",
        "竖耳侦查" to "🧐",
        "玩心大起" to "🧶",

        // Interaction / Personality
        "求关注" to "🥺",
        "求摸求抱" to "🥺",
        "等待投喂" to "🥺",
        "撒娇求抱" to "🥰",
        "粘人贴贴" to "🥰",
        "撒娇讨食" to "😺",
        "高冷营业" to "😼",
        "若有所思" to "🤔",

        // Sensitive / Tense
        "敏感戒备" to "😾",
        "烦躁不耐" to "😾",
        "警惕护食" to "🙀",
        "不安紧绷" to "😰",
        "躲闪试探" to "😿",
        "委屈缩成团" to "😿"
    )

    fun emojiForMood(moodLabel: String?): String {
        val key = moodLabel?.trim().orEmpty()
        if (key.isEmpty()) return FALLBACK_EMOJI
        moodEmojiMap[key]?.let { return it }
        return when {
            "睡" in key || "困" in key || "盹" in key || "慵懒" in key || "发呆" in key -> "😴"
            "惬意" in key || "踏实" in key || "放松" in key || "享福" in key || "放空" in key -> "😌"
            "盯" in key || "观察" in key || "侦查" in key || "探头" in key -> "👀"
            "跃跃" in key || "捕捉" in key -> "⚡"
            "玩" in key -> "🧶"
            "贴贴" in key || "撒娇" in key || "求抱" in key || "求摸" in key -> "🥰"
            "食" in key || "投喂" in key || "罐" in key -> "😺"
            "高冷" in key || "傲娇" in key -> "😼"
            "戒备" in key || "烦躁" in key || "警惕" in key || "紧绷" in key || "不安" in key -> "😾"
            "委屈" in key || "躲闪" in key -> "😿"
            else -> FALLBACK_EMOJI
        }
    }
}

data class CalendarYearMonth(
    val year: Int,
    val month: Int // 1..12
) : Comparable<CalendarYearMonth> {

    fun toTotalMonths(): Int = year * 12 + (month - 1)

    fun previousMonth(): CalendarYearMonth =
        if (month == 1) CalendarYearMonth(year - 1, 12) else CalendarYearMonth(year, month - 1)

    fun nextMonth(): CalendarYearMonth =
        if (month == 12) CalendarYearMonth(year + 1, 1) else CalendarYearMonth(year, month + 1)

    fun daysInMonth(timeZone: TimeZone = TimeZone.getDefault()): Int {
        val cal = Calendar.getInstance(timeZone).apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    /** Number of leading blank cells when Monday is column 0 (0..6). */
    fun leadingMondayOffset(timeZone: TimeZone = TimeZone.getDefault()): Int {
        val cal = Calendar.getInstance(timeZone).apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return (cal.get(Calendar.DAY_OF_WEEK) + 5) % 7
    }

    override fun compareTo(other: CalendarYearMonth): Int =
        toTotalMonths().compareTo(other.toTotalMonths())

    companion object {
        fun fromTimestamp(
            timestampMillis: Long,
            timeZone: TimeZone = TimeZone.getDefault()
        ): CalendarYearMonth {
            val cal = Calendar.getInstance(timeZone).apply {
                timeInMillis = timestampMillis
            }
            return CalendarYearMonth(
                year = cal.get(Calendar.YEAR),
                month = cal.get(Calendar.MONTH) + 1
            )
        }

        fun current(timeZone: TimeZone = TimeZone.getDefault()): CalendarYearMonth {
            val cal = Calendar.getInstance(timeZone)
            return CalendarYearMonth(
                year = cal.get(Calendar.YEAR),
                month = cal.get(Calendar.MONTH) + 1
            )
        }
    }
}

data class CalendarMonthData(
    val yearMonth: CalendarYearMonth,
    val recordsInMonth: List<SavedCatRecord>,
    val recordsByDay: Map<Int, List<SavedCatRecord>>,
    val mostCommonMood: String?
)

object HistoryCalendarHelper {
    fun primaryMoodLabel(record: SavedCatRecord): String =
        record.assessment.moodTop2.firstOrNull()?.label?.trim().orEmpty()
            .ifBlank { record.assessment.moodTitle.trim() }
            .ifBlank { "猫咪记录" }

    fun minSelectableMonth(
        records: List<SavedCatRecord>,
        maxMonth: CalendarYearMonth = CalendarYearMonth.current(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): CalendarYearMonth {
        val earliestTs = records.mapNotNull { it.timestampMillis.takeIf { ts -> ts > 0L } }.minOrNull()
            ?: return maxMonth
        val earliestMonth = CalendarYearMonth.fromTimestamp(earliestTs, timeZone)
        return if (earliestMonth < maxMonth) earliestMonth else maxMonth
    }

    fun buildMonthData(
        records: List<SavedCatRecord>,
        targetMonth: CalendarYearMonth,
        timeZone: TimeZone = TimeZone.getDefault()
    ): CalendarMonthData {
        val cal = Calendar.getInstance(timeZone)
        val monthRecords = records
            .filter { record ->
                if (record.timestampMillis <= 0L) return@filter false
                cal.timeInMillis = record.timestampMillis
                cal.get(Calendar.YEAR) == targetMonth.year &&
                    (cal.get(Calendar.MONTH) + 1) == targetMonth.month
            }
            .sortedByDescending { it.timestampMillis }

        val byDay = mutableMapOf<Int, MutableList<SavedCatRecord>>()
        monthRecords.forEach { record ->
            cal.timeInMillis = record.timestampMillis
            val day = cal.get(Calendar.DAY_OF_MONTH)
            byDay.getOrPut(day) { mutableListOf() }.add(record)
        }

        val mostCommonMood = monthRecords
            .groupingBy(::primaryMoodLabel)
            .eachCount()
            .maxByOrNull { it.value }
            ?.key

        return CalendarMonthData(
            yearMonth = targetMonth,
            recordsInMonth = monthRecords,
            recordsByDay = byDay,
            mostCommonMood = mostCommonMood
        )
    }
}
