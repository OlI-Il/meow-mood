package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Cameraswitch
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.FlashOff
import androidx.compose.material.icons.outlined.FlashOn
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.OpenInFull
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.model.MoodTone
import com.example.ui.theme.FelineAuraTheme
import java.util.Locale
import kotlin.math.abs

@Composable
fun AuraBackdrop(
    moodTone: MoodTone?,
    isBreathing: Boolean,
    modifier: Modifier = Modifier
) {
    val aura = FelineAuraTheme.colors
    val targetLeft = when (moodTone) {
        MoodTone.CALM -> aura.calmGlowLeft
        MoodTone.ALERT -> aura.alertGlowLeft
        MoodTone.CONCERN -> aura.concernGlowLeft
        MoodTone.UNCERTAIN -> aura.uncertainGlowLeft
        null -> aura.defaultGlowLeft
    }
    val targetRight = when (moodTone) {
        MoodTone.CALM -> aura.calmGlowRight
        MoodTone.ALERT -> aura.alertGlowRight
        MoodTone.CONCERN -> aura.concernGlowRight
        MoodTone.UNCERTAIN -> aura.uncertainGlowRight
        null -> aura.defaultGlowRight
    }

    val leftGlow by animateColorAsState(
        targetValue = targetLeft,
        animationSpec = tween(durationMillis = 650),
        label = "aura_left_glow"
    )
    val rightGlow by animateColorAsState(
        targetValue = targetRight,
        animationSpec = tween(durationMillis = 650),
        label = "aura_right_glow"
    )

    val targetGlowAlpha = if (moodTone != null || isBreathing) 1f else 0.45f
    val glowAlpha by animateFloatAsState(
        targetValue = targetGlowAlpha,
        animationSpec = tween(durationMillis = 450),
        label = "aura_glow_alpha"
    )

    val breathingScale = if (isBreathing) {
        val transition = rememberInfiniteTransition(label = "aura_breath")
        val value by transition.animateFloat(
            initialValue = 0.92f,
            targetValue = 1.08f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2200, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "aura_breath_scale"
        )
        value
    } else {
        1f
    }

    val baseBackground = MaterialTheme.colorScheme.background

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(baseBackground)
            .drawBehind {
                if (glowAlpha > 0.01f) {
                    val leftCenter = Offset(size.width * 0.22f, size.height * 0.16f)
                    val rightCenter = Offset(size.width * 0.80f, size.height * 0.20f)
                    val radiusLeft = size.maxDimension * 0.56f * breathingScale
                    val radiusRight = size.maxDimension * 0.52f * breathingScale

                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(leftGlow.copy(alpha = 0.88f * glowAlpha), Color.Transparent),
                            center = leftCenter,
                            radius = radiusLeft
                        ),
                        radius = radiusLeft,
                        center = leftCenter
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(rightGlow.copy(alpha = 0.82f * glowAlpha), Color.Transparent),
                            center = rightCenter,
                            radius = radiusRight
                        ),
                        radius = radiusRight,
                        center = rightCenter
                    )
                }
            }
    )
}

@Composable
fun AuraTopBar(
    modifier: Modifier = Modifier,
    showHistoryAction: Boolean = false,
    onHistoryClick: () -> Unit = {}
) {
    val aura = FelineAuraTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                modifier = Modifier
                    .size(40.dp)
                    .shadow(
                        elevation = 3.dp,
                        shape = RoundedCornerShape(13.dp),
                        ambientColor = aura.cardShadow.copy(alpha = 0.14f),
                        spotColor = aura.cardShadow.copy(alpha = 0.14f)
                    ),
                shape = RoundedCornerShape(13.dp),
                color = MaterialTheme.colorScheme.surface
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_launcher_art),
                    contentDescription = stringResource(R.string.cd_brand_logo),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Text(
                text = stringResource(R.string.brand_title),
                style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.3).sp
                ),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("brand_title_text")
            )
        }

        if (showHistoryAction) {
            Surface(
                onClick = onHistoryClick,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                shadowElevation = 2.dp,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("history_entry_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.History,
                        contentDescription = stringResource(R.string.cd_history),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun ViewfinderHintBar(
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.testTag("viewfinder_hint_bar"),
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
        shadowElevation = 1.dp
    ) {
        Text(
            text = stringResource(R.string.viewfinder_hint),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
        )
    }
}

@Composable
fun SoftViewfinderFrame(
    isCameraActive: Boolean,
    isFlashEnabled: Boolean,
    isFrontCamera: Boolean,
    placeholderMessage: String,
    onToggleFlash: () -> Unit,
    cameraContent: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    placeholderActionLabel: String? = null,
    onPlaceholderActionClick: (() -> Unit)? = null,
    canZoom: Boolean = false,
    zoomRatio: Float = 1f,
    minZoomRatio: Float = 1f,
    maxZoomRatio: Float = 1f,
    onZoomIn: () -> Unit = {},
    onZoomOut: () -> Unit = {},
    onResetZoom: () -> Unit = {}
) {
    val aura = FelineAuraTheme.colors

    Surface(
        modifier = modifier.shadow(
            elevation = 6.dp,
            shape = RoundedCornerShape(32.dp),
            ambientColor = aura.cardShadow.copy(alpha = 0.14f),
            spotColor = aura.cardShadow.copy(alpha = 0.14f)
        ),
        shape = RoundedCornerShape(32.dp),
        color = if (isCameraActive) {
            com.example.ui.theme.ViewfinderDarkFrame
        } else {
            MaterialTheme.colorScheme.surface
        }
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (isCameraActive) {
                cameraContent()

                SoftReticleOverlay(color = Color.White.copy(alpha = 0.60f))

                // Top-right: Flash toggle
                Surface(
                    onClick = onToggleFlash,
                    enabled = !isFrontCamera,
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.42f),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(14.dp)
                        .size(48.dp)
                        .testTag("flash_toggle_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isFlashEnabled && !isFrontCamera) {
                                Icons.Outlined.FlashOn
                            } else {
                                Icons.Outlined.FlashOff
                            },
                            contentDescription = stringResource(R.string.cd_flash),
                            tint = if (!isFrontCamera) {
                                Color.White.copy(alpha = 0.94f)
                            } else {
                                Color.White.copy(alpha = 0.35f)
                            },
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }

                if (canZoom) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 10.dp, start = 16.dp, end = 16.dp)
                    ) {
                        ZoomPillControl(
                            zoomRatio = zoomRatio,
                            minZoomRatio = minZoomRatio,
                            maxZoomRatio = maxZoomRatio,
                            onZoomOut = onZoomOut,
                            onZoomIn = onZoomIn,
                            onResetZoom = onResetZoom,
                            testTagPrefix = "camera"
                        )
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    aura.calmContainer.copy(alpha = 0.38f),
                                    MaterialTheme.colorScheme.surface,
                                    aura.apricotContainer.copy(alpha = 0.24f)
                                )
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        Surface(
                            modifier = Modifier
                                .size(92.dp)
                                .shadow(
                                    elevation = 5.dp,
                                    shape = RoundedCornerShape(24.dp),
                                    ambientColor = aura.cardShadow.copy(alpha = 0.14f),
                                    spotColor = aura.cardShadow.copy(alpha = 0.14f)
                                ),
                            shape = RoundedCornerShape(24.dp),
                            color = MaterialTheme.colorScheme.surface
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_launcher_art),
                                contentDescription = stringResource(R.string.cd_brand_logo),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        Text(
                            text = placeholderMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )

                        if (!placeholderActionLabel.isNullOrBlank() && onPlaceholderActionClick != null) {
                            Surface(
                                onClick = onPlaceholderActionClick,
                                shape = RoundedCornerShape(50),
                                color = aura.calmContainer,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("viewfinder_permission_action_button")
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 22.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = placeholderActionLabel,
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = aura.calmContent
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SoftReticleOverlay(color: Color) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val margin = 28.dp.toPx()
        val arcSize = 36.dp.toPx()
        val stroke = Stroke(width = 1.75.dp.toPx(), cap = StrokeCap.Round)

        val left = margin
        val top = margin
        val right = size.width - margin - arcSize
        val bottom = size.height - margin - arcSize

        drawArc(color, startAngle = 180f, sweepAngle = 90f, useCenter = false, topLeft = Offset(left, top), size = Size(arcSize, arcSize), style = stroke)
        drawArc(color, startAngle = 270f, sweepAngle = 90f, useCenter = false, topLeft = Offset(right, top), size = Size(arcSize, arcSize), style = stroke)
        drawArc(color, startAngle = 90f, sweepAngle = 90f, useCenter = false, topLeft = Offset(left, bottom), size = Size(arcSize, arcSize), style = stroke)
        drawArc(color, startAngle = 0f, sweepAngle = 90f, useCenter = false, topLeft = Offset(right, bottom), size = Size(arcSize, arcSize), style = stroke)
    }
}

@Composable
fun AuraCameraControlsDock(
    isShutterEnabled: Boolean,
    canSwitchLens: Boolean,
    onShutterClick: () -> Unit,
    onPickPhotoClick: () -> Unit,
    onToggleLens: () -> Unit,
    modifier: Modifier = Modifier
) {
    val aura = FelineAuraTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val shutterScale by animateFloatAsState(
        targetValue = if (isPressed) 0.91f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "shutter_scale"
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left: Gallery button
        Surface(
            onClick = onPickPhotoClick,
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 3.dp,
            modifier = Modifier
                .size(56.dp)
                .testTag("gallery_picker_button")
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Outlined.PhotoLibrary,
                    contentDescription = stringResource(R.string.cd_gallery),
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        // Center: Tactile Wellness Concentric Shutter
        Box(
            modifier = Modifier
                .scale(shutterScale)
                .size(80.dp)
                .shadow(
                    elevation = 7.dp,
                    shape = CircleShape,
                    ambientColor = aura.cardShadow.copy(alpha = 0.18f),
                    spotColor = aura.cardShadow.copy(alpha = 0.18f)
                )
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surface)
                .padding(7.dp)
                .clip(CircleShape)
                .background(
                    if (isShutterEnabled) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    }
                )
                .clickable(
                    enabled = isShutterEnabled,
                    interactionSource = interactionSource,
                    indication = null,
                    onClickLabel = stringResource(R.string.cd_shutter),
                    onClick = onShutterClick
                )
                .testTag("shutter_button"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.CameraAlt,
                contentDescription = stringResource(R.string.cd_shutter),
                tint = if (isShutterEnabled) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(26.dp)
            )
        }

        // Right: Flip Camera button (balanced symmetry)
        Surface(
            onClick = onToggleLens,
            enabled = canSwitchLens,
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 3.dp,
            modifier = Modifier
                .size(56.dp)
                .testTag("switch_camera_button")
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Outlined.Cameraswitch,
                    contentDescription = stringResource(R.string.cd_switch_camera),
                    tint = if (canSwitchLens) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                    },
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@Composable
fun CapturedHeroPortrait(
    bitmap: Bitmap,
    isScanning: Boolean,
    modifier: Modifier = Modifier,
    moodTone: MoodTone? = null,
    moodBadgeText: String? = null,
    onClick: (() -> Unit)? = null
) {
    val aura = FelineAuraTheme.colors
    val imageBitmap = remember(bitmap) { bitmap.asImageBitmap() }
    val shape = RoundedCornerShape(28.dp)
    val showMoodRim = moodTone != null && !isScanning

    val rimColor: Color
    val dotColor: Color
    when (moodTone) {
        MoodTone.CALM -> {
            rimColor = aura.calmBorder
            dotColor = aura.calmContent
        }
        MoodTone.ALERT -> {
            rimColor = aura.alertBorder
            dotColor = aura.alertContent
        }
        MoodTone.CONCERN -> {
            rimColor = aura.concernBorder
            dotColor = aura.concernContent
        }
        MoodTone.UNCERTAIN -> {
            rimColor = aura.uncertainBorder
            dotColor = aura.uncertainContent
        }
        null -> {
            rimColor = Color.Transparent
            dotColor = Color.Transparent
        }
    }

    val clickableModifier = if (onClick != null && !isScanning) {
        Modifier
            .clickable(
                role = Role.Image,
                onClickLabel = stringResource(R.string.cd_view_full_photo),
                onClick = onClick
            )
            .testTag("hero_photo_preview_trigger")
    } else {
        Modifier
    }

    Surface(
        modifier = modifier
            .shadow(
                elevation = 6.dp,
                shape = shape,
                ambientColor = aura.cardShadow.copy(alpha = 0.14f),
                spotColor = aura.cardShadow.copy(alpha = 0.14f)
            )
            .clip(shape)
            .then(clickableModifier),
        shape = shape,
        color = MaterialTheme.colorScheme.surface,
        border = if (showMoodRim) {
            BorderStroke(1.5.dp, rimColor.copy(alpha = 0.72f))
        } else {
            null
        }
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Image(
                bitmap = imageBitmap,
                contentDescription = stringResource(R.string.cd_captured_photo),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            if (isScanning) {
                SoftScanningBeamOverlay()
            } else if ((!moodBadgeText.isNullOrBlank() && moodTone != null) || onClick != null) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        if (!moodBadgeText.isNullOrBlank() && moodTone != null) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color.Black.copy(alpha = 0.48f),
                                border = BorderStroke(1.dp, rimColor.copy(alpha = 0.55f)),
                                modifier = Modifier.testTag("hero_mood_capsule")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(dotColor)
                                    )
                                    Text(
                                        text = moodBadgeText,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    if (onClick != null) {
                        Surface(
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.34f),
                            modifier = Modifier.size(28.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.OpenInFull,
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = 0.88f),
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FullPhotoPreviewDialog(
    bitmap: Bitmap,
    onDismiss: () -> Unit
) {
    val imageBitmap = remember(bitmap) { bitmap.asImageBitmap() }
    var scale by remember(bitmap) { mutableFloatStateOf(1f) }
    var offset by remember(bitmap) { mutableStateOf(Offset.Zero) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }

    val transformableState = rememberTransformableState { zoomChange, panChange, _ ->
        val newScale = (scale * zoomChange).coerceIn(1f, 4f)
        if (newScale <= 1.01f) {
            scale = 1f
            offset = Offset.Zero
        } else {
            scale = newScale
            val maxX = ((containerSize.width * (newScale - 1f)) / 2f).coerceAtLeast(0f)
            val maxY = ((containerSize.height * (newScale - 1f)) / 2f).coerceAtLeast(0f)
            offset = Offset(
                x = (offset.x + panChange.x).coerceIn(-maxX, maxX),
                y = (offset.y + panChange.y).coerceIn(-maxY, maxY)
            )
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.96f))
                .onSizeChanged { containerSize = it }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {
                        if (scale > 1.01f) {
                            scale = 1f
                            offset = Offset.Zero
                        } else {
                            onDismiss()
                        }
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Image(
                bitmap = imageBitmap,
                contentDescription = stringResource(R.string.cd_captured_photo),
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offset.x
                        translationY = offset.y
                    }
                    .transformable(
                        state = transformableState,
                        canPan = { scale > 1.01f }
                    )
                    .testTag("full_photo_preview_image")
            )

            Surface(
                onClick = onDismiss,
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.56f),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .safeDrawingPadding()
                    .padding(top = 12.dp, end = 16.dp)
                    .size(48.dp)
                    .testTag("close_full_photo_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = stringResource(R.string.cd_close_photo_preview),
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ZoomPillControl(
    zoomRatio: Float,
    minZoomRatio: Float,
    maxZoomRatio: Float,
    onZoomOut: () -> Unit,
    onZoomIn: () -> Unit,
    onResetZoom: () -> Unit,
    testTagPrefix: String,
    modifier: Modifier = Modifier
) {
    val canZoomOut = zoomRatio > minZoomRatio + 0.02f
    val canZoomIn = zoomRatio < maxZoomRatio - 0.02f
    val canReset = abs(zoomRatio - 1f.coerceIn(minZoomRatio, maxZoomRatio)) > 0.05f
    val density = LocalDensity.current
    val pillHeightPx = with(density) { 34.dp.toPx() }
    val formattedZoom = remember(zoomRatio) {
        String.format(Locale.US, "%.1fx", zoomRatio)
    }

    Row(
        modifier = modifier
            .height(48.dp)
            .drawBehind {
                val top = (size.height - pillHeightPx) / 2f
                drawRoundRect(
                    color = Color.Black.copy(alpha = 0.46f),
                    topLeft = Offset(0f, top),
                    size = Size(size.width, pillHeightPx),
                    cornerRadius = CornerRadius(pillHeightPx / 2f, pillHeightPx / 2f)
                )
            }
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .clickable(
                    enabled = canZoomOut,
                    role = Role.Button,
                    onClickLabel = stringResource(R.string.cd_zoom_out),
                    onClick = onZoomOut
                )
                .testTag("${testTagPrefix}_zoom_out_button"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.Remove,
                contentDescription = stringResource(R.string.cd_zoom_out),
                tint = Color.White.copy(alpha = if (canZoomOut) 0.94f else 0.35f),
                modifier = Modifier.size(16.dp)
            )
        }

        Box(
            modifier = Modifier
                .defaultMinSize(minWidth = 48.dp)
                .height(48.dp)
                .clip(RoundedCornerShape(50))
                .clickable(
                    enabled = canReset,
                    role = Role.Button,
                    onClickLabel = stringResource(R.string.cd_zoom_reset),
                    onClick = onResetZoom
                )
                .testTag("${testTagPrefix}_zoom_reset_button"),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = formattedZoom,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = Color.White.copy(alpha = 0.96f)
            )
        }

        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .clickable(
                    enabled = canZoomIn,
                    role = Role.Button,
                    onClickLabel = stringResource(R.string.cd_zoom_in),
                    onClick = onZoomIn
                )
                .testTag("${testTagPrefix}_zoom_in_button"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.Add,
                contentDescription = stringResource(R.string.cd_zoom_in),
                tint = Color.White.copy(alpha = if (canZoomIn) 0.94f else 0.35f),
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun SoftScanningBeamOverlay() {
    val transition = rememberInfiniteTransition(label = "soft_scan")
    val progress by transition.animateFloat(
        initialValue = 0.1f,
        targetValue = 0.9f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "soft_scan_progress"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.14f))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val y = size.height * progress
            val beamHeight = 44.dp.toPx()
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color.White.copy(alpha = 0.28f),
                        Color.Transparent
                    ),
                    startY = y - beamHeight / 2f,
                    endY = y + beamHeight / 2f
                ),
                topLeft = Offset(0f, y - beamHeight / 2f),
                size = Size(size.width, beamHeight)
            )
            drawLine(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color.White.copy(alpha = 0.92f),
                        Color.Transparent
                    )
                ),
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = 2.dp.toPx()
            )
        }
    }
}

@Composable
fun AuraAnalyzingCard(
    onCancelClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val aura = FelineAuraTheme.colors
    val transition = rememberInfiniteTransition(label = "dot_pulse")
    val pulseAlpha by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dot_pulse_alpha"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("analyzing_card"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(aura.calmContent.copy(alpha = pulseAlpha))
            )
            Text(
                text = stringResource(R.string.analyzing_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )
        }

        Text(
            text = stringResource(R.string.analyzing_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(modifier = Modifier.height(2.dp))

        Surface(
            onClick = onCancelClick,
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.82f),
            modifier = Modifier
                .widthIn(min = 132.dp)
                .height(48.dp)
                .testTag("cancel_analysis_button")
        ) {
            Box(
                modifier = Modifier.padding(horizontal = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.action_cancel),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun AuraErrorRecoveryCard(
    message: String,
    canRetry: Boolean,
    onRetry: () -> Unit,
    onBackToCamera: () -> Unit,
    modifier: Modifier = Modifier
) {
    val aura = FelineAuraTheme.colors

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = 6.dp,
                shape = RoundedCornerShape(32.dp),
                ambientColor = aura.cardShadow.copy(alpha = 0.12f),
                spotColor = aura.cardShadow.copy(alpha = 0.12f)
            ),
        shape = RoundedCornerShape(32.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = aura.concernContainer
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ErrorOutline,
                        contentDescription = null,
                        tint = aura.concernContent,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(R.string.error_title),
                        style = MaterialTheme.typography.labelLarge,
                        color = aura.concernContent
                    )
                }
            }

            SelectionContainer {
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    onClick = onBackToCamera,
                    shape = RoundedCornerShape(50),
                    color = aura.apricotContainer,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("back_to_camera_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = stringResource(R.string.action_back_to_camera),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = aura.apricotContent
                        )
                    }
                }

                if (canRetry) {
                    Button(
                        onClick = onRetry,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("retry_analysis_button"),
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.action_retry),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
    }
}


