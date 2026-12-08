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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Cameraswitch
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.FlashOff
import androidx.compose.material.icons.outlined.FlashOn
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
import androidx.compose.runtime.remember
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
                val leftCenter = Offset(size.width * 0.22f, size.height * 0.16f)
                val rightCenter = Offset(size.width * 0.80f, size.height * 0.20f)
                val radiusLeft = size.maxDimension * 0.56f * breathingScale
                val radiusRight = size.maxDimension * 0.52f * breathingScale

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(leftGlow.copy(alpha = 0.88f), Color.Transparent),
                        center = leftCenter,
                        radius = radiusLeft
                    ),
                    radius = radiusLeft,
                    center = leftCenter
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(rightGlow.copy(alpha = 0.82f), Color.Transparent),
                        center = rightCenter,
                        radius = radiusRight
                    ),
                    radius = radiusRight,
                    center = rightCenter
                )
            }
    )
}

@Composable
fun AuraTopBar(
    modifier: Modifier = Modifier
) {
    val aura = FelineAuraTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            modifier = Modifier
                .size(40.dp)
                .shadow(
                    elevation = 6.dp,
                    shape = RoundedCornerShape(13.dp),
                    ambientColor = aura.cardShadow.copy(alpha = 0.18f),
                    spotColor = aura.cardShadow.copy(alpha = 0.18f)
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
}

@Composable
fun ViewfinderHintBar(
    modifier: Modifier = Modifier
) {
    val aura = FelineAuraTheme.colors
    Surface(
        modifier = modifier.testTag("viewfinder_hint_bar"),
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
        shadowElevation = 2.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(aura.calmContent.copy(alpha = 0.78f))
            )
            Text(
                text = stringResource(R.string.viewfinder_hint),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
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
            elevation = 16.dp,
            shape = RoundedCornerShape(32.dp),
            ambientColor = aura.cardShadow.copy(alpha = 0.22f),
            spotColor = aura.cardShadow.copy(alpha = 0.22f)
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
                // Soft viewfinder placeholder using the uploaded cat-with-camera icon
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    aura.calmContainer.copy(alpha = 0.55f),
                                    MaterialTheme.colorScheme.surface,
                                    aura.apricotContainer.copy(alpha = 0.35f)
                                )
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    SoftReticleOverlay(
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        Surface(
                            modifier = Modifier
                                .size(136.dp)
                                .shadow(
                                    elevation = 16.dp,
                                    shape = RoundedCornerShape(34.dp),
                                    ambientColor = aura.cardShadow.copy(alpha = 0.20f),
                                    spotColor = aura.cardShadow.copy(alpha = 0.20f)
                                ),
                            shape = RoundedCornerShape(34.dp),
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
            shadowElevation = 6.dp,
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
                    elevation = 12.dp,
                    shape = CircleShape,
                    ambientColor = aura.cardShadow.copy(alpha = 0.25f),
                    spotColor = aura.cardShadow.copy(alpha = 0.25f)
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
            shadowElevation = 6.dp,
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
    modifier: Modifier = Modifier
) {
    val aura = FelineAuraTheme.colors
    val imageBitmap = remember(bitmap) { bitmap.asImageBitmap() }

    Surface(
        modifier = modifier.shadow(
            elevation = 18.dp,
            shape = RoundedCornerShape(34.dp),
            ambientColor = aura.cardShadow.copy(alpha = 0.22f),
            spotColor = aura.cardShadow.copy(alpha = 0.22f)
        ),
        shape = RoundedCornerShape(34.dp),
        color = MaterialTheme.colorScheme.surface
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AuraAnalyzingCard(modifier: Modifier = Modifier) {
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

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = 16.dp,
                shape = RoundedCornerShape(32.dp),
                ambientColor = aura.cardShadow.copy(alpha = 0.16f),
                spotColor = aura.cardShadow.copy(alpha = 0.16f)
            ),
        shape = RoundedCornerShape(32.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = aura.calmContainer
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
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
                        text = stringResource(R.string.studio_eyebrow),
                        style = MaterialTheme.typography.labelSmall,
                        color = aura.calmContent
                    )
                }
            }

            Text(
                text = stringResource(R.string.analyzing_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )

            Text(
                text = stringResource(R.string.analyzing_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(top = 4.dp)
            ) {
                listOf("耳廓角度" to true, "眼神神态" to false, "胡须张力" to true).forEach { (label, useSage) ->
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (useSage) aura.calmContainer else aura.apricotContainer
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (useSage) aura.calmContent else aura.apricotContent,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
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
                elevation = 16.dp,
                shape = RoundedCornerShape(32.dp),
                ambientColor = aura.cardShadow.copy(alpha = 0.16f),
                spotColor = aura.cardShadow.copy(alpha = 0.16f)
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


