package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CameraAlt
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
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.CatAssessment
import com.example.model.DiscomfortLevel
import com.example.ui.theme.FelineAuraTheme

@Composable
fun AssessmentResultSheet(
    assessment: CatAssessment,
    isSaved: Boolean,
    onRetakeClick: () -> Unit,
    onSaveClick: () -> Unit,
    onShareClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val aura = FelineAuraTheme.colors
    val showPlayfulModules = assessment.isCatDetected &&
        assessment.discomfortLevel != DiscomfortLevel.INCONCLUSIVE

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Dedicated Health Block (Priority #1: 3-tier status + appetite/excretion limitation)
        HealthAssessmentCard(assessment = assessment)

        // 2. Separate Mood Block (Top 2 moods + visual cues)
        MoodAssessmentCard(assessment = assessment)

        // 3. Playful Petting Index (with explicit clarification that % is NOT accuracy)
        if (showPlayfulModules) {
            PettingIndexCard(
                score = assessment.pettingScore,
                tag = assessment.pettingTag
            )
        }

        // 4. Bottom Action Area: Primary "再测一次" (56.dp) + Secondary Row ("保存记录" | "分享", 48.dp, 12.dp gap)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = onRetakeClick,
                modifier = Modifier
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
                    text = stringResource(R.string.action_retake),
                    style = MaterialTheme.typography.labelLarge
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    onClick = onSaveClick,
                    enabled = !isSaved,
                    shape = RoundedCornerShape(50),
                    color = if (isSaved) aura.calmContainer else aura.apricotContainer,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("save_record_button")
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (!isSaved) {
                            Icon(
                                imageVector = Icons.Outlined.BookmarkBorder,
                                contentDescription = null,
                                tint = aura.apricotContent,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        Text(
                            text = if (isSaved) {
                                stringResource(R.string.action_saved_record)
                            } else {
                                stringResource(R.string.action_save_record)
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isSaved) aura.calmContent else aura.apricotContent
                        )
                    }
                }

                Surface(
                    onClick = onShareClick,
                    shape = RoundedCornerShape(50),
                    color = aura.apricotContainer,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("share_card_button")
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Share,
                            contentDescription = null,
                            tint = aura.apricotContent,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.action_share),
                            style = MaterialTheme.typography.labelLarge,
                            color = aura.apricotContent
                        )
                    }
                }
            }
        }

        // 5. Honest Disclaimer Footer
        Text(
            text = stringResource(R.string.disclaimer_footer),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 8.dp)
        )
    }
}
