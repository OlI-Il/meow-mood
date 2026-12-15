package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.CatAssessment
import com.example.model.DiscomfortLevel
import com.example.ui.theme.FelineAuraTheme

@Composable
fun AssessmentResultSheet(
    assessment: CatAssessment,
    onRetakeClick: () -> Unit,
    onShareClick: () -> Unit,
    modifier: Modifier = Modifier,
    onSaveImageClick: () -> Unit = {},
    isHistoryDetail: Boolean = false,
    canShare: Boolean = true
) {
    val aura = FelineAuraTheme.colors
    val hasDetectedCat = assessment.isCatDetected

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (!hasDetectedCat) {
            NoCatDetectedCard()

            if (!isHistoryDetail) {
                Button(
                    onClick = onRetakeClick,
                    modifier = Modifier
                        .padding(top = 4.dp)
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("retake_button"),
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CameraAlt,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.action_reshoot),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
            return@Column
        }

        // 1. Dedicated Health Block (Priority #1: 3-tier status + appetite/excretion limitation)
        HealthAssessmentCard(assessment = assessment)

        // 2. Separate Mood Block (Top 2 moods + visual cues)
        MoodAssessmentCard(
            assessment = assessment,
            animateProgress = !isHistoryDetail
        )

        // 3. Playful Petting Index
        PettingIndexCard(
            score = assessment.pettingScore,
            tag = assessment.pettingTag,
            careTip = if (assessment.discomfortLevel == DiscomfortLevel.NONE) assessment.careTip else "",
            animateProgress = !isHistoryDetail
        )

        // 4. Bottom Action Area
        if (isHistoryDetail) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    onClick = onSaveImageClick,
                    enabled = canShare,
                    shape = RoundedCornerShape(50),
                    color = if (canShare) {
                        aura.calmContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("history_save_image_button")
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Download,
                            contentDescription = null,
                            tint = if (canShare) {
                                aura.calmContent
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.action_save_image),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (canShare) {
                                aura.calmContent
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }

                Surface(
                    onClick = onShareClick,
                    enabled = canShare,
                    shape = RoundedCornerShape(50),
                    color = if (canShare) {
                        aura.apricotContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("history_share_button")
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Share,
                            contentDescription = null,
                            tint = if (canShare) {
                                aura.apricotContent
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.action_share),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (canShare) {
                                aura.apricotContent
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
            }
        } else {
            // Single row: Primary "再测一次" pill + circular Save Image & Share icon buttons
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onRetakeClick,
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp)
                        .testTag("retake_button"),
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CameraAlt,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.action_retake),
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                Surface(
                    onClick = onSaveImageClick,
                    shape = CircleShape,
                    color = aura.calmContainer,
                    modifier = Modifier
                        .size(56.dp)
                        .testTag("save_image_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.Download,
                            contentDescription = stringResource(R.string.action_save_image),
                            tint = aura.calmContent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                Surface(
                    onClick = onShareClick,
                    shape = CircleShape,
                    color = aura.apricotContainer,
                    modifier = Modifier
                        .size(56.dp)
                        .testTag("share_card_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.Share,
                            contentDescription = stringResource(R.string.action_share),
                            tint = aura.apricotContent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }

        // 5. Honest Disclaimer Footer (single line)
        Text(
            text = stringResource(R.string.disclaimer_footer),
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.sp,
                letterSpacing = 0.sp
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp)
        )
    }
}
