package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.HistoryViewMode
import com.example.ui.theme.FelineAuraTheme
import com.example.util.CalendarYearMonth
import com.example.util.SavedCatRecord
import com.example.util.SavedRecordStore

@Composable
fun HistoryPageHeader(
    title: String,
    onBackClick: () -> Unit,
    backButtonTestTag: String,
    modifier: Modifier = Modifier,
    trailingAction: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            IconButton(
                onClick = onBackClick,
                modifier = Modifier
                    .size(48.dp)
                    .testTag(backButtonTestTag)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back),
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(22.dp)
                )
            }

            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (trailingAction != null) {
            trailingAction()
        }
    }
}

@Composable
fun HistoryListPane(
    records: List<SavedCatRecord>,
    isLoading: Boolean,
    viewMode: HistoryViewMode,
    onViewModeChange: (HistoryViewMode) -> Unit,
    displayedCalendarMonth: CalendarYearMonth,
    selectedCalendarDay: Int?,
    onCalendarMonthChange: (CalendarYearMonth) -> Unit,
    onCalendarDaySelect: (Int?) -> Unit,
    focusRecordId: String?,
    focusFallbackIndex: Int,
    onPolaroidFocusChange: (recordId: String, index: Int) -> Unit,
    onRecordClick: (SavedCatRecord) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        HistoryViewModeSegmentedToggle(
            selectedMode = viewMode,
            onSelectMode = onViewModeChange,
            modifier = Modifier.padding(horizontal = 20.dp)
        )

        Spacer(modifier = Modifier.height(10.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            when {
                isLoading && records.isEmpty() -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }
                viewMode == HistoryViewMode.CALENDAR -> {
                    HistoryCalendarPane(
                        records = records,
                        displayedMonth = displayedCalendarMonth,
                        selectedDay = selectedCalendarDay,
                        onMonthChange = onCalendarMonthChange,
                        onDaySelect = onCalendarDaySelect,
                        onRecordClick = onRecordClick,
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                }
                records.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 20.dp)
                            .testTag("history_empty_state"),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                modifier = Modifier.size(64.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Outlined.History,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                            }
                            Text(
                                text = stringResource(R.string.history_empty),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                else -> {
                    HistoryPolaroidPagerPane(
                        records = records,
                        focusRecordId = focusRecordId,
                        focusFallbackIndex = focusFallbackIndex,
                        onFocusChange = onPolaroidFocusChange,
                        onRecordClick = onRecordClick,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }
}

@Composable
private fun HistoryViewModeSegmentedToggle(
    selectedMode: HistoryViewMode,
    onSelectMode: (HistoryViewMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val aura = FelineAuraTheme.colors
    Surface(
        modifier = modifier
            .widthIn(max = 240.dp)
            .fillMaxWidth()
            .testTag("history_view_mode_toggle"),
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HistorySegmentItem(
                label = stringResource(R.string.history_tab_polaroid),
                selected = selectedMode == HistoryViewMode.POLAROID,
                selectedContainerColor = aura.calmContainer,
                selectedContentColor = aura.calmContent,
                unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                onClick = { onSelectMode(HistoryViewMode.POLAROID) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("history_mode_polaroid")
            )
            HistorySegmentItem(
                label = stringResource(R.string.history_tab_calendar),
                selected = selectedMode == HistoryViewMode.CALENDAR,
                selectedContainerColor = aura.calmContainer,
                selectedContentColor = aura.calmContent,
                unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                onClick = { onSelectMode(HistoryViewMode.CALENDAR) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("history_mode_calendar")
            )
        }
    }
}

@Composable
private fun HistorySegmentItem(
    label: String,
    selected: Boolean,
    selectedContainerColor: Color,
    selectedContentColor: Color,
    unselectedContentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 42.dp)
            .clip(RoundedCornerShape(50))
            .background(if (selected) selectedContainerColor else Color.Transparent)
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (selected) selectedContentColor else unselectedContentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}



@Composable
fun HistoryThumbnailImage(
    primaryPath: String,
    fallbackPath: String?,
    targetSizePx: Int,
    contentDescription: String?,
    placeholderIconSize: Dp,
    modifier: Modifier = Modifier
) {
    val cachedBitmap = remember(primaryPath, fallbackPath, targetSizePx) {
        SavedRecordStore.getCachedThumbnailWithFallback(
            primaryPath = primaryPath,
            fallbackPath = fallbackPath,
            targetSizePx = targetSizePx
        )
    }
    val thumbnailBitmap by produceState<Bitmap?>(
        initialValue = cachedBitmap,
        key1 = primaryPath,
        key2 = fallbackPath,
        key3 = targetSizePx
    ) {
        if (value == null || value?.isRecycled == true) {
            value = SavedRecordStore.loadThumbnailWithFallback(
                primaryPath = primaryPath,
                fallbackPath = fallbackPath,
                targetSizePx = targetSizePx
            )
        }
    }

    val bmp = thumbnailBitmap?.takeIf { !it.isRecycled }
    if (bmp != null) {
        val imageBitmap = remember(bmp) { bmp.asImageBitmap() }
        Image(
            bitmap = imageBitmap,
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = modifier.fillMaxSize()
        )
    } else {
        Icon(
            imageVector = Icons.Outlined.Pets,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            modifier = Modifier.size(placeholderIconSize)
        )
    }
}

@Composable
fun MissingHistoryPhotoCard(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(32.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.Pets,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(36.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.history_photo_missing),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun DeleteRecordConfirmDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val aura = FelineAuraTheme.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = stringResource(R.string.delete_confirm_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        },
        text = {
            Text(
                text = stringResource(R.string.delete_confirm_message),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                modifier = Modifier.testTag("confirm_delete_button")
            ) {
                Text(
                    text = stringResource(R.string.action_delete),
                    color = aura.concernContent,
                    fontWeight = FontWeight.SemiBold
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("cancel_delete_button")
            ) {
                Text(
                    text = stringResource(R.string.action_cancel),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    )
}
