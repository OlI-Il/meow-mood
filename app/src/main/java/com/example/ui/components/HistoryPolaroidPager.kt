package com.example.ui.components

import android.graphics.Bitmap
import android.os.Build
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import android.view.SoundEffectConstants
import android.view.View
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.example.ui.theme.FelineAuraTheme
import com.example.util.SavedCatRecord
import com.example.util.SavedRecordStore
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.absoluteValue
import kotlin.math.roundToInt

private const val SCRUB_TICK_COOLDOWN_MS = 40L

@Composable
fun HistoryPolaroidPagerPane(
    records: List<SavedCatRecord>,
    focusRecordId: String?,
    focusFallbackIndex: Int,
    onFocusChange: (recordId: String, index: Int) -> Unit,
    onRecordClick: (SavedCatRecord) -> Unit,
    modifier: Modifier = Modifier
) {
    val orderedRecords = records
    if (orderedRecords.isEmpty()) return

    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val cardDateFormatter = remember {
        SimpleDateFormat("M/d HH:mm", Locale.getDefault())
    }
    val bubbleDateFormatter = remember {
        SimpleDateFormat("M月d日", Locale.getDefault())
    }

    val targetInitialPage = remember(orderedRecords, focusRecordId, focusFallbackIndex) {
        resolveTargetPage(
            orderedRecords = orderedRecords,
            focusRecordId = focusRecordId,
            focusFallbackIndex = focusFallbackIndex
        )
    }

    val pagerState = rememberPagerState(
        initialPage = targetInitialPage,
        pageCount = { orderedRecords.size }
    )

    var lastTickedPage by remember { mutableIntStateOf(targetInitialPage) }
    var lastTickTimeMs by remember { mutableLongStateOf(0L) }
    var isInitialEmission by remember { mutableStateOf(true) }

    val latestRecords by rememberUpdatedState(orderedRecords)
    val latestOnFocusChange by rememberUpdatedState(onFocusChange)

    // Keep pager aligned silently if records change (e.g., async load finishes or record deleted)
    LaunchedEffect(orderedRecords) {
        val desiredPage = resolveTargetPage(
            orderedRecords = orderedRecords,
            focusRecordId = focusRecordId,
            focusFallbackIndex = focusFallbackIndex
        )
        if (pagerState.currentPage != desiredPage) {
            lastTickedPage = desiredPage
            pagerState.scrollToPage(desiredPage)
        }
        orderedRecords.getOrNull(desiredPage)?.let { record ->
            latestOnFocusChange(record.id, desiredPage)
        }
    }

    // Trigger haptic + system click sound when swiping to a new page
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPage }
            .distinctUntilChanged()
            .collect { newPage ->
                val list = latestRecords
                if (newPage in list.indices) {
                    latestOnFocusChange(list[newPage].id, newPage)
                }
                if (isInitialEmission) {
                    isInitialEmission = false
                    lastTickedPage = newPage
                    return@collect
                }
                if (newPage != lastTickedPage) {
                    val now = SystemClock.elapsedRealtime()
                    if (now - lastTickTimeMs >= SCRUB_TICK_COOLDOWN_MS) {
                        performPageTickFeedback(view)
                        lastTickTimeMs = now
                    }
                    lastTickedPage = newPage
                }
            }
    }

    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center
        ) {
            val maxCardWidthByHeight = (maxHeight - 88.dp).coerceAtLeast(180.dp)
            val cardWidth = (maxWidth * 0.78f)
                .coerceAtMost(420.dp)
                .coerceAtMost(maxCardWidthByHeight)
            val sidePadding = ((maxWidth - cardWidth) / 2f).coerceAtLeast(16.dp)

            HorizontalPager(
                state = pagerState,
                pageSize = PageSize.Fixed(cardWidth),
                contentPadding = PaddingValues(horizontal = sidePadding),
                pageSpacing = 10.dp,
                beyondViewportPageCount = 1,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("history_record_list")
            ) { page ->
                val record = orderedRecords[page]
                val pageOffset = (
                    (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
                ).absoluteValue.coerceIn(0f, 1f)

                val scale = lerp(1f, 0.9f, pageOffset)
                val alpha = lerp(1f, 0.68f, pageOffset)
                val baseTilt = remember(record.id) {
                    deterministicPolaroidTiltDegrees(record.id)
                }
                val rotation = lerp(0f, baseTilt, pageOffset)

                val formattedDate = remember(record.timestampMillis) {
                    if (record.timestampMillis > 0L) {
                        cardDateFormatter.format(Date(record.timestampMillis))
                    } else {
                        ""
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            rotationZ = rotation
                            this.alpha = alpha
                        },
                    contentAlignment = Alignment.Center
                ) {
                    PolaroidRecordCard(
                        record = record,
                        formattedDate = formattedDate,
                        onClick = {
                            if (page == pagerState.currentPage) {
                                latestOnFocusChange(record.id, page)
                                onRecordClick(record)
                            } else {
                                scope.launch {
                                    pagerState.animateScrollToPage(page)
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        if (orderedRecords.size > 1) {
            Spacer(modifier = Modifier.height(6.dp))
            HistoryDotIndicator(
                records = orderedRecords,
                currentPage = pagerState.currentPage,
                bubbleDateFormatter = bubbleDateFormatter,
                onTapPage = { targetPage ->
                    if (targetPage != pagerState.currentPage) {
                        scope.launch {
                            pagerState.animateScrollToPage(targetPage)
                        }
                    }
                },
                onScrubPage = { targetPage ->
                    if (targetPage != pagerState.currentPage) {
                        val now = SystemClock.elapsedRealtime()
                        if (targetPage != lastTickedPage && now - lastTickTimeMs >= SCRUB_TICK_COOLDOWN_MS) {
                            performPageTickFeedback(view)
                            lastTickTimeMs = now
                        }
                        lastTickedPage = targetPage
                        scope.launch {
                            pagerState.scrollToPage(targetPage)
                        }
                    }
                },
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }
    }
}

@Composable
private fun HistoryDotIndicator(
    records: List<SavedCatRecord>,
    currentPage: Int,
    bubbleDateFormatter: SimpleDateFormat,
    onTapPage: (Int) -> Unit,
    onScrubPage: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val totalCount = records.size
    if (totalCount <= 1) return

    val clampedCurrent = currentPage.coerceIn(0, totalCount - 1)
    val visibleCount = minOf(7, totalCount)
    val windowStart = if (totalCount <= 7) {
        0
    } else {
        (clampedCurrent - 3).coerceIn(0, totalCount - 7)
    }
    val windowEnd = windowStart + visibleCount - 1

    val density = LocalDensity.current
    val horizontalPaddingDp = 10.dp
    val slotWidthDp = 22.dp
    val horizontalPaddingPx = with(density) { horizontalPaddingDp.toPx() }
    val slotWidthPx = with(density) { slotWidthDp.toPx() }
    val bubbleGapPx = with(density) { 6.dp.roundToPx() }

    var isScrubbing by remember { mutableStateOf(false) }
    var rowSize by remember { mutableStateOf(IntSize.Zero) }
    var bubbleSize by remember { mutableStateOf(IntSize.Zero) }

    val latestWindowStart by rememberUpdatedState(windowStart)
    val latestCurrentPage by rememberUpdatedState(clampedCurrent)
    val latestOnTapPage by rememberUpdatedState(onTapPage)
    val latestOnScrubPage by rememberUpdatedState(onScrubPage)

    val activeRecord = records[clampedCurrent]
    val bubbleDateText = remember(activeRecord.timestampMillis) {
        if (activeRecord.timestampMillis > 0L) {
            bubbleDateFormatter.format(Date(activeRecord.timestampMillis))
        } else {
            ""
        }
    }

    val activeSlot = (clampedCurrent - windowStart).coerceIn(0, visibleCount - 1)
    val activeDotCenterXPx = horizontalPaddingPx + (activeSlot + 0.5f) * slotWidthPx

    Box(
        modifier = modifier.testTag("history_dot_indicator"),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = 48.dp)
                .onSizeChanged { rowSize = it }
                .pointerInput(totalCount, visibleCount) {
                    val touchSlop = viewConfiguration.touchSlop
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val downX = down.position.x
                        val startWindow = latestWindowStart
                        val downSlot = ((downX - horizontalPaddingPx) / slotWidthPx)
                            .toInt()
                            .coerceIn(0, visibleCount - 1)
                        val downTargetPage = (startWindow + downSlot).coerceIn(0, totalCount - 1)
                        val scrubAnchorPage = if (totalCount <= 7) {
                            downTargetPage
                        } else {
                            latestCurrentPage
                        }

                        var dragging = false
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id }
                                ?: event.changes.firstOrNull()
                                ?: break

                            if (!change.pressed) {
                                if (!dragging) {
                                    latestOnTapPage(downTargetPage)
                                }
                                isScrubbing = false
                                break
                            }

                            val currentX = change.position.x
                            if (!dragging && abs(currentX - downX) > touchSlop) {
                                dragging = true
                                isScrubbing = true
                            }

                            if (dragging) {
                                if (change.positionChange() != androidx.compose.ui.geometry.Offset.Zero) {
                                    change.consume()
                                }
                                val targetPage = mapScrubXToPage(
                                    x = currentX,
                                    downX = downX,
                                    anchorPage = scrubAnchorPage,
                                    rowWidthPx = rowSize.width.toFloat(),
                                    horizontalPaddingPx = horizontalPaddingPx,
                                    slotWidthPx = slotWidthPx,
                                    totalCount = totalCount
                                )
                                latestOnScrubPage(targetPage)
                            }
                        }
                    }
                }
                .padding(horizontal = horizontalPaddingDp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            for (index in windowStart..windowEnd) {
                val isSelected = index == clampedCurrent
                val posInWindow = index - windowStart

                val leftEdgeScale = when {
                    windowStart <= 0 -> 1f
                    posInWindow == 0 -> 0.50f
                    posInWindow == 1 -> 0.76f
                    else -> 1f
                }
                val rightEdgeScale = when {
                    windowEnd >= totalCount - 1 -> 1f
                    posInWindow == visibleCount - 1 -> 0.50f
                    posInWindow == visibleCount - 2 -> 0.76f
                    else -> 1f
                }
                val edgeScale = minOf(leftEdgeScale, rightEdgeScale)

                val targetDiameter = if (isSelected) {
                    10.dp
                } else {
                    6.5.dp * edgeScale
                }
                val animatedDiameter by animateDpAsState(
                    targetValue = targetDiameter,
                    animationSpec = tween(durationMillis = 150),
                    label = "dot_diameter_$posInWindow"
                )

                val targetColor = if (isSelected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.34f)
                }
                val animatedColor by animateColorAsState(
                    targetValue = targetColor,
                    animationSpec = tween(durationMillis = 150),
                    label = "dot_color_$posInWindow"
                )

                Box(
                    modifier = Modifier
                        .width(slotWidthDp)
                        .height(48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(animatedDiameter)
                            .clip(CircleShape)
                            .background(animatedColor)
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = isScrubbing && bubbleDateText.isNotBlank(),
            enter = fadeIn(tween(80)),
            exit = fadeOut(tween(110)),
            modifier = Modifier
                .align(Alignment.TopStart)
                .offset {
                    val x = (activeDotCenterXPx - bubbleSize.width / 2f).roundToInt()
                    val y = -(bubbleSize.height + bubbleGapPx)
                    IntOffset(x = x, y = y)
                }
                .graphicsLayer {
                    alpha = if (bubbleSize == IntSize.Zero) 0f else 1f
                }
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.inverseSurface,
                shadowElevation = 4.dp,
                modifier = Modifier
                    .onSizeChanged { bubbleSize = it }
                    .testTag("history_dot_date_bubble")
            ) {
                Text(
                    text = bubbleDateText,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = MaterialTheme.colorScheme.inverseOnSurface,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }
    }
}

private fun mapScrubXToPage(
    x: Float,
    downX: Float,
    anchorPage: Int,
    rowWidthPx: Float,
    horizontalPaddingPx: Float,
    slotWidthPx: Float,
    totalCount: Int
): Int {
    if (totalCount <= 1) return 0
    if (totalCount <= 7) {
        return ((x - horizontalPaddingPx) / slotWidthPx)
            .toInt()
            .coerceIn(0, totalCount - 1)
    }
    val leftBound = horizontalPaddingPx + slotWidthPx * 0.5f
    val rightBound = (rowWidthPx - horizontalPaddingPx - slotWidthPx * 0.5f)
        .coerceAtLeast(leftBound + 1f)
    val clampedDownX = downX.coerceIn(leftBound, rightBound)
    return if (x <= clampedDownX) {
        val span = (clampedDownX - leftBound).coerceAtLeast(1f)
        val fraction = ((clampedDownX - x) / span).coerceIn(0f, 1f)
        (anchorPage - (fraction * anchorPage).roundToInt()).coerceIn(0, totalCount - 1)
    } else {
        val span = (rightBound - clampedDownX).coerceAtLeast(1f)
        val fraction = ((x - clampedDownX) / span).coerceIn(0f, 1f)
        (anchorPage + (fraction * (totalCount - 1 - anchorPage)).roundToInt())
            .coerceIn(0, totalCount - 1)
    }
}

private fun resolveTargetPage(
    orderedRecords: List<SavedCatRecord>,
    focusRecordId: String?,
    focusFallbackIndex: Int
): Int {
    if (orderedRecords.isEmpty()) return 0
    if (focusRecordId != null) {
        val found = orderedRecords.indexOfFirst { it.id == focusRecordId }
        if (found >= 0) return found
        if (focusFallbackIndex >= 0) {
            return focusFallbackIndex.coerceIn(0, orderedRecords.lastIndex)
        }
    }
    return 0
}

private fun performPageTickFeedback(view: View) {
    val hapticConstant = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE ->
            HapticFeedbackConstants.SEGMENT_TICK
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1 ->
            HapticFeedbackConstants.TEXT_HANDLE_MOVE
        else ->
            HapticFeedbackConstants.CLOCK_TICK
    }
    view.performHapticFeedback(hapticConstant)
    view.playSoundEffect(SoundEffectConstants.CLICK)
}

@Composable
private fun PolaroidRecordCard(
    record: SavedCatRecord,
    formattedDate: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val aura = FelineAuraTheme.colors
    val moodName = record.assessment.moodTop2.firstOrNull()?.label ?: record.assessment.moodTitle
    val paperShape = RoundedCornerShape(3.dp)

    Surface(
        onClick = onClick,
        shape = paperShape,
        color = aura.polaroidPaper,
        shadowElevation = 0.dp,
        modifier = modifier
            .shadow(
                elevation = 6.dp,
                shape = paperShape,
                ambientColor = aura.polaroidShadow.copy(alpha = 0.22f),
                spotColor = aura.polaroidShadow.copy(alpha = 0.22f)
            )
            .testTag("history_record_row_${record.id}")
    ) {
        Column(
            modifier = Modifier.fillMaxWidth()
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, top = 16.dp, end = 16.dp)
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(2.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                val density = LocalDensity.current
                val targetSizePx = remember(maxWidth, density) {
                    with(density) { maxWidth.roundToPx().coerceAtLeast(1) }
                }
                val preferredPath = remember(record.photoPath, record.thumbnailPath) {
                    record.photoPath.ifBlank { record.thumbnailPath }
                }
                val fallbackPath = remember(record.thumbnailPath, preferredPath) {
                    record.thumbnailPath.takeIf { it.isNotBlank() && it != preferredPath }
                }
                val thumbnailBitmap by produceState<Bitmap?>(
                    initialValue = null,
                    key1 = preferredPath,
                    key2 = fallbackPath,
                    key3 = targetSizePx
                ) {
                    value = SavedRecordStore.loadThumbnailBitmap(
                        path = preferredPath,
                        targetSizePx = targetSizePx
                    ) ?: fallbackPath?.let {
                        SavedRecordStore.loadThumbnailBitmap(
                            path = it,
                            targetSizePx = targetSizePx
                        )
                    }
                }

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
                        modifier = Modifier.size(32.dp)
                    )
                }
            }

            val monologue = record.assessment.catMonologue.trim()
            val captionTitle = if (monologue.isNotBlank()) "“$monologue”" else moodName
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 86.dp)
                    .padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = captionTitle,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = 16.sp,
                        lineHeight = 20.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = aura.polaroidInk,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                if (formattedDate.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = formattedDate,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            lineHeight = 13.sp,
                            fontWeight = FontWeight.Normal,
                            letterSpacing = 0.2.sp
                        ),
                        color = aura.polaroidInk.copy(alpha = 0.60f),
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

private fun deterministicPolaroidTiltDegrees(seed: String): Float {
    val h1 = mixHash(seed.hashCode())
    val h2 = mixHash(h1 xor 0x517cc1b7)
    val sign = if ((h1 and 1) == 0) 1f else -1f
    val fraction = ((h2 ushr 1) % 1000) / 999f
    return sign * (1.2f + fraction * 1.6f)
}

private fun mixHash(value: Int): Int {
    var h = value
    h = h xor (h ushr 16)
    h *= -0x7a143595
    h = h xor (h ushr 13)
    h *= -0x3d4d51cd
    h = h xor (h ushr 16)
    return h
}
