package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.FelineAuraTheme
import com.example.util.CalendarMonthData
import com.example.util.CalendarYearMonth
import com.example.util.HistoryCalendarHelper
import com.example.util.MoodEmojiMapper
import com.example.util.SavedCatRecord
import com.example.util.SavedRecordStore
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val WEEKDAY_HEADERS = listOf("一", "二", "三", "四", "五", "六", "日")

@Composable
fun HistoryCalendarPane(
    records: List<SavedCatRecord>,
    displayedMonth: CalendarYearMonth,
    selectedDay: Int?,
    onMonthChange: (CalendarYearMonth) -> Unit,
    onDaySelect: (Int?) -> Unit,
    onRecordClick: (SavedCatRecord) -> Unit,
    modifier: Modifier = Modifier
) {
    val todayCal = remember { Calendar.getInstance() }
    val todayMonth = remember(todayCal) {
        CalendarYearMonth(
            year = todayCal.get(Calendar.YEAR),
            month = todayCal.get(Calendar.MONTH) + 1
        )
    }
    val todayDay = remember(todayCal) { todayCal.get(Calendar.DAY_OF_MONTH) }

    val minMonth = remember(records, todayMonth) {
        HistoryCalendarHelper.minSelectableMonth(records = records, maxMonth = todayMonth)
    }

    val clampedMonth = remember(displayedMonth, minMonth, todayMonth) {
        when {
            displayedMonth < minMonth -> minMonth
            displayedMonth > todayMonth -> todayMonth
            else -> displayedMonth
        }
    }

    LaunchedEffect(clampedMonth, displayedMonth) {
        if (clampedMonth != displayedMonth) {
            onMonthChange(clampedMonth)
            onDaySelect(null)
        }
    }

    val monthData = remember(records, clampedMonth) {
        HistoryCalendarHelper.buildMonthData(records = records, targetMonth = clampedMonth)
    }

    val activeSelectedDay = selectedDay?.takeIf { day ->
        !monthData.recordsByDay[day].isNullOrEmpty()
    }
    LaunchedEffect(selectedDay, activeSelectedDay) {
        if (selectedDay != null && activeSelectedDay == null) {
            onDaySelect(null)
        }
    }

    val selectedDayRecords = remember(monthData, activeSelectedDay) {
        if (activeSelectedDay == null) {
            emptyList()
        } else {
            monthData.recordsByDay[activeSelectedDay].orEmpty()
        }
    }

    val canGoPrev = clampedMonth > minMonth
    val canGoNext = clampedMonth < todayMonth
    val timeFormatter = remember {
        SimpleDateFormat("HH:mm", Locale.getDefault())
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("history_calendar_pane"),
        contentPadding = PaddingValues(top = 4.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item(key = "calendar_summary") {
            val summaryText = if (monthData.recordsInMonth.isEmpty()) {
                stringResource(R.string.calendar_month_empty)
            } else {
                stringResource(
                    R.string.calendar_month_summary,
                    monthData.recordsInMonth.size,
                    monthData.mostCommonMood ?: ""
                )
            }
            Text(
                text = summaryText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .widthIn(max = 540.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp)
                    .testTag("calendar_month_summary")
            )
        }

        item(key = "calendar_card") {
            CalendarMonthCard(
                monthData = monthData,
                todayMonth = todayMonth,
                todayDay = todayDay,
                selectedDay = activeSelectedDay,
                canGoPrev = canGoPrev,
                canGoNext = canGoNext,
                onPrevMonth = {
                    onDaySelect(null)
                    onMonthChange(clampedMonth.previousMonth())
                },
                onNextMonth = {
                    onDaySelect(null)
                    onMonthChange(clampedMonth.nextMonth())
                },
                onDayClick = { day, hasRecords ->
                    if (!hasRecords) {
                        onDaySelect(null)
                    } else {
                        onDaySelect(if (activeSelectedDay == day) null else day)
                    }
                },
                modifier = Modifier
                    .widthIn(max = 540.dp)
                    .fillMaxWidth()
            )
        }

        if (selectedDayRecords.isNotEmpty()) {
            items(
                items = selectedDayRecords,
                key = { it.id }
            ) { record ->
                CalendarDayRecordRow(
                    record = record,
                    formattedTime = remember(record.timestampMillis) {
                        if (record.timestampMillis > 0L) {
                            timeFormatter.format(Date(record.timestampMillis))
                        } else {
                            ""
                        }
                    },
                    onClick = { onRecordClick(record) },
                    modifier = Modifier
                        .widthIn(max = 540.dp)
                        .fillMaxWidth()
                )
            }
        } else if (monthData.recordsInMonth.isNotEmpty()) {
            item(key = "calendar_select_hint") {
                Text(
                    text = stringResource(R.string.calendar_select_day_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .widthIn(max = 540.dp)
                        .fillMaxWidth()
                        .padding(top = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun CalendarMonthCard(
    monthData: CalendarMonthData,
    todayMonth: CalendarYearMonth,
    todayDay: Int,
    selectedDay: Int?,
    canGoPrev: Boolean,
    canGoNext: Boolean,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onDayClick: (day: Int, hasRecords: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val aura = FelineAuraTheme.colors
    val month = monthData.yearMonth
    val weeks = remember(month) {
        val leading = month.leadingMondayOffset()
        val daysInMonth = month.daysInMonth()
        val totalRaw = leading + daysInMonth
        val trailing = (7 - (totalRaw % 7)) % 7
        buildList {
            repeat(leading) { add(null) }
            for (day in 1..daysInMonth) {
                add(day)
            }
            repeat(trailing) { add(null) }
        }.chunked(7)
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, aura.calmBorder.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = onPrevMonth,
                    enabled = canGoPrev,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("calendar_prev_month")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                        contentDescription = stringResource(R.string.cd_prev_month),
                        tint = if (canGoPrev) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.28f)
                        }
                    )
                }

                Text(
                    text = stringResource(R.string.calendar_month_title, month.year, month.month),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.testTag("calendar_month_title")
                )

                IconButton(
                    onClick = onNextMonth,
                    enabled = canGoNext,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("calendar_next_month")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                        contentDescription = stringResource(R.string.cd_next_month),
                        tint = if (canGoNext) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.28f)
                        }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                WEEKDAY_HEADERS.forEach { label ->
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                weeks.forEach { week ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        week.forEach { day ->
                            if (day == null) {
                                Spacer(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                )
                            } else {
                                val dayRecords = monthData.recordsByDay[day].orEmpty()
                                val latestRecord = dayRecords.maxByOrNull { it.timestampMillis }
                                val emoji = latestRecord?.let {
                                    MoodEmojiMapper.emojiForMood(HistoryCalendarHelper.primaryMoodLabel(it))
                                }
                                val isToday = month == todayMonth && day == todayDay
                                val isSelected = selectedDay == day && dayRecords.isNotEmpty()

                                CalendarDayCell(
                                    day = day,
                                    emoji = emoji,
                                    recordCount = dayRecords.size,
                                    isToday = isToday,
                                    isSelected = isSelected,
                                    onClick = { onDayClick(day, dayRecords.isNotEmpty()) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarDayCell(
    day: Int,
    emoji: String?,
    recordCount: Int,
    isToday: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val aura = FelineAuraTheme.colors
    val hasRecords = emoji != null && recordCount > 0

    Box(
        modifier = modifier
            .sizeIn(minWidth = 44.dp, minHeight = 48.dp)
            .clip(CircleShape)
            .clickable(enabled = hasRecords, onClick = onClick)
            .testTag("calendar_day_$day"),
        contentAlignment = Alignment.Center
    ) {
        val circleBg = if (isSelected) {
            aura.calmContainer.copy(alpha = 0.78f)
        } else {
            Color.Transparent
        }
        val circleModifier = Modifier
            .size(42.dp)
            .clip(CircleShape)
            .background(circleBg)
            .then(
                if (isToday) {
                    Modifier.border(
                        width = 1.5.dp,
                        color = MaterialTheme.colorScheme.primary,
                        shape = CircleShape
                    )
                } else {
                    Modifier
                }
            )

        Box(
            modifier = circleModifier,
            contentAlignment = Alignment.Center
        ) {
            if (hasRecords) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = day.toString(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.5.sp,
                            lineHeight = 10.sp,
                            fontWeight = if (isToday || isSelected) FontWeight.Bold else FontWeight.Medium,
                            letterSpacing = 0.sp
                        ),
                        color = if (isToday) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = emoji.orEmpty(),
                        fontSize = 16.sp,
                        lineHeight = 18.sp,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                Text(
                    text = day.toString(),
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 13.sp,
                        fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal
                    ),
                    color = if (isToday) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    textAlign = TextAlign.Center
                )
            }
        }

        if (recordCount > 1) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 2.dp, end = 2.dp)
                    .defaultMinSize(minWidth = 15.dp, minHeight = 15.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
                    .padding(horizontal = 3.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = recordCount.toString(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 9.sp,
                        lineHeight = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.sp
                    ),
                    color = MaterialTheme.colorScheme.onPrimary
                )
            }
        }
    }
}

@Composable
private fun CalendarDayRecordRow(
    record: SavedCatRecord,
    formattedTime: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val aura = FelineAuraTheme.colors
    val moodName = HistoryCalendarHelper.primaryMoodLabel(record)

    val density = LocalDensity.current
    val targetThumbPx = remember(density) {
        with(density) { 54.dp.roundToPx().coerceAtLeast(1) }
    }
    val imagePath = remember(record.thumbnailPath, record.photoPath) {
        record.thumbnailPath.ifBlank { record.photoPath }
    }
    val thumbnailBitmap by produceState<Bitmap?>(
        initialValue = null,
        key1 = imagePath,
        key2 = targetThumbPx
    ) {
        value = SavedRecordStore.loadThumbnailBitmap(
            path = imagePath,
            targetSizePx = targetThumbPx
        )
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, aura.calmBorder.copy(alpha = 0.45f)),
        modifier = modifier.testTag("calendar_record_row_${record.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                val bmp = thumbnailBitmap
                if (bmp != null) {
                    val imageBitmap = remember(bmp) { bmp.asImageBitmap() }
                    Image(
                        bitmap = imageBitmap,
                        contentDescription = moodName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.Pets,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = moodName,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                if (formattedTime.isNotBlank()) {
                    Text(
                        text = formattedTime,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
