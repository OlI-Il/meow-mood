package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.MedicalServices
import androidx.compose.material.icons.outlined.Mood
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.CatAssessment
import com.example.model.DiscomfortLevel
import com.example.model.MoodCandidate
import com.example.model.MoodTone
import com.example.ui.theme.FelineAuraTheme

private data class HealthTierStyle(
    val cardTint: Color,
    val cardBorder: Color,
    val badgeBg: Color,
    val badgeFg: Color,
    val icon: ImageVector,
    val headline: String
)

@Composable
fun HealthAssessmentCard(
    assessment: CatAssessment,
    modifier: Modifier = Modifier
) {
    val aura = FelineAuraTheme.colors
    val style = when (assessment.discomfortLevel) {
        DiscomfortLevel.NONE -> HealthTierStyle(
            cardTint = MaterialTheme.colorScheme.surface,
            cardBorder = aura.calmBorder.copy(alpha = 0.65f),
            badgeBg = aura.calmContainer,
            badgeFg = aura.calmContent,
            icon = Icons.Outlined.CheckCircle,
            headline = stringResource(R.string.discomfort_none)
        )
        DiscomfortLevel.MILD_OBSERVE -> HealthTierStyle(
            cardTint = aura.alertContainer.copy(alpha = 0.42f),
            cardBorder = aura.alertBorder,
            badgeBg = aura.alertContainer,
            badgeFg = aura.alertContent,
            icon = Icons.Outlined.Visibility,
            headline = stringResource(R.string.discomfort_mild)
        )
        DiscomfortLevel.SEEK_VET -> HealthTierStyle(
            cardTint = aura.concernContainer.copy(alpha = 0.48f),
            cardBorder = aura.concernBorder,
            badgeBg = aura.concernContainer,
            badgeFg = aura.concernContent,
            icon = Icons.Outlined.MedicalServices,
            headline = stringResource(R.string.discomfort_seek_vet)
        )
        DiscomfortLevel.INCONCLUSIVE -> HealthTierStyle(
            cardTint = aura.uncertainContainer.copy(alpha = 0.45f),
            cardBorder = aura.uncertainBorder,
            badgeBg = aura.uncertainContainer,
            badgeFg = aura.uncertainContent,
            icon = Icons.Outlined.HelpOutline,
            headline = stringResource(R.string.discomfort_inconclusive)
        )
    }

    val borderWidth = when (assessment.discomfortLevel) {
        DiscomfortLevel.MILD_OBSERVE, DiscomfortLevel.SEEK_VET -> 1.5.dp
        else -> 1.dp
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = 16.dp,
                shape = RoundedCornerShape(28.dp),
                ambientColor = aura.cardShadow.copy(alpha = 0.14f),
                spotColor = aura.cardShadow.copy(alpha = 0.14f)
            )
            .testTag("health_assessment_card"),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(borderWidth, style.cardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(style.cardTint)
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header: Health block title + unified percentage confidence
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = style.badgeBg,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = style.icon,
                                contentDescription = null,
                                tint = style.badgeFg,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                    Text(
                        text = stringResource(R.string.section_health),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = style.badgeBg,
                    modifier = Modifier.testTag("confidence_percent_pill")
                ) {
                    Text(
                        text = stringResource(
                            R.string.confidence_percent_label,
                            assessment.confidencePercent
                        ),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = style.badgeFg,
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp)
                    )
                }
            }

            // 3-Tier Status Strip (正常 / 建议留意 / 建议就医)
            HealthTierStrip(activeLevel = assessment.discomfortLevel)

            // Main Health Status & Summary
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = style.headline,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = style.badgeFg,
                    modifier = Modifier.testTag("health_status_headline")
                )
                Text(
                    text = assessment.healthSummary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            // Highlighted guidance box for Yellow (建议留意), Red (建议就医), or Inconclusive
            if (assessment.discomfortLevel != DiscomfortLevel.NONE) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = style.badgeBg.copy(alpha = 0.78f),
                    border = BorderStroke(1.dp, style.cardBorder.copy(alpha = 0.7f))
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.section_care_tip),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = style.badgeFg
                        )
                        Text(
                            text = assessment.careTip,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Explicit appetite & excretion limitation notice
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("health_limitation_note"),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.60f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = stringResource(R.string.health_limitation_note),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun HealthTierStrip(
    activeLevel: DiscomfortLevel,
    modifier: Modifier = Modifier
) {
    val aura = FelineAuraTheme.colors

    data class TierItem(
        val level: DiscomfortLevel,
        val label: String,
        val activeBg: Color,
        val activeFg: Color,
        val activeBorder: Color
    )

    val tiers = listOf(
        TierItem(
            level = DiscomfortLevel.NONE,
            label = stringResource(R.string.health_tier_normal),
            activeBg = aura.calmContainer,
            activeFg = aura.calmContent,
            activeBorder = aura.calmBorder
        ),
        TierItem(
            level = DiscomfortLevel.MILD_OBSERVE,
            label = stringResource(R.string.health_tier_observe),
            activeBg = aura.alertContainer,
            activeFg = aura.alertContent,
            activeBorder = aura.alertBorder
        ),
        TierItem(
            level = DiscomfortLevel.SEEK_VET,
            label = stringResource(R.string.health_tier_vet),
            activeBg = aura.concernContainer,
            activeFg = aura.concernContent,
            activeBorder = aura.concernBorder
        )
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("health_tier_strip"),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            tiers.forEach { tier ->
                val isActive = tier.level == activeLevel
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    color = if (isActive) tier.activeBg else Color.Transparent,
                    border = if (isActive) BorderStroke(1.dp, tier.activeBorder) else null
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp, horizontal = 6.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .padding(end = 5.dp)
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isActive) tier.activeFg
                                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f)
                                )
                        )
                        Text(
                            text = tier.label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (isActive) {
                                tier.activeFg
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MoodAssessmentCard(
    assessment: CatAssessment,
    modifier: Modifier = Modifier
) {
    val aura = FelineAuraTheme.colors
    val (toneBg, toneFg) = when (assessment.moodTone) {
        MoodTone.CALM -> aura.calmContainer to aura.calmContent
        MoodTone.ALERT -> aura.alertContainer to aura.alertContent
        MoodTone.CONCERN -> aura.concernContainer to aura.concernContent
        MoodTone.UNCERTAIN -> aura.uncertainContainer to aura.uncertainContent
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = 16.dp,
                shape = RoundedCornerShape(28.dp),
                ambientColor = aura.cardShadow.copy(alpha = 0.14f),
                spotColor = aura.cardShadow.copy(alpha = 0.14f)
            )
            .testTag("mood_assessment_card"),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header: Mood Title + Top 2 badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = aura.apricotContainer,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.Mood,
                                contentDescription = null,
                                tint = aura.apricotContent,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                    Text(
                        text = stringResource(R.string.section_mood),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                if (assessment.moodTop2.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = aura.apricotContainer
                    ) {
                        Text(
                            text = stringResource(R.string.mood_top2_badge),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = aura.apricotContent,
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            if (assessment.moodTop2.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("mood_top2_list"),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    assessment.moodTop2.take(2).forEachIndexed { index, candidate ->
                        MoodCandidateRow(
                            rank = index + 1,
                            candidate = candidate,
                            accentBg = if (index == 0) toneBg else aura.apricotContainer,
                            accentFg = if (index == 0) toneFg else aura.apricotContent
                        )
                    }
                }
            } else {
                Text(
                    text = assessment.moodTitle,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Start
                )
            }

            if (assessment.visualCues.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text(
                        text = stringResource(R.string.section_visual_cues),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        assessment.visualCues.forEach { cue ->
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
                            ) {
                                Text(
                                    text = cue,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (assessment.discomfortLevel == DiscomfortLevel.NONE) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Spa,
                            contentDescription = null,
                            tint = aura.calmContent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = assessment.careTip,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MoodCandidateRow(
    rank: Int,
    candidate: MoodCandidate,
    accentBg: Color,
    accentFg: Color
) {
    val clamped = candidate.confidencePercent.coerceIn(1, 100)
    var targetFraction by remember(clamped) { mutableFloatStateOf(0f) }
    LaunchedEffect(clamped) {
        targetFraction = clamped / 100f
    }
    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "mood_candidate_progress_$rank"
    )

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = accentBg
                ) {
                    Text(
                        text = "#$rank",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = accentFg,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Text(
                    text = candidate.label,
                    style = if (rank == 1) {
                        MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    } else {
                        MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium)
                    },
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Text(
                text = "${clamped}%",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = accentFg
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(50))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animatedFraction.coerceIn(0.04f, 1f))
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(50))
                    .background(accentFg.copy(alpha = if (rank == 1) 0.92f else 0.62f))
            )
        }
    }
}

@Composable
fun PettingIndexCard(
    score: Int,
    tag: String,
    modifier: Modifier = Modifier
) {
    val aura = FelineAuraTheme.colors
    val clampedScore = score.coerceIn(0, 100)
    val (accentBg, accentFg) = when {
        clampedScore >= 70 -> aura.calmContainer to aura.calmContent
        clampedScore >= 40 -> aura.apricotContainer to aura.apricotContent
        else -> aura.concernContainer to aura.concernContent
    }

    var targetFraction by remember(clampedScore) { mutableFloatStateOf(0f) }
    LaunchedEffect(clampedScore) {
        targetFraction = clampedScore / 100f
    }
    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "petting_score_progress"
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = 14.dp,
                shape = RoundedCornerShape(28.dp),
                ambientColor = aura.cardShadow.copy(alpha = 0.12f),
                spotColor = aura.cardShadow.copy(alpha = 0.12f)
            )
            .testTag("petting_index_card"),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = accentBg,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.Pets,
                                contentDescription = null,
                                tint = accentFg,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Text(
                        text = stringResource(R.string.section_petting_index),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = accentBg
                    ) {
                        Text(
                            text = tag,
                            style = MaterialTheme.typography.labelSmall,
                            color = accentFg,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            maxLines = 1
                        )
                    }
                }

                Text(
                    text = "${clampedScore}%",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = accentFg
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(50))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animatedFraction.coerceIn(0.04f, 1f))
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(50))
                        .background(accentFg)
                )
            }

            Text(
                text = stringResource(R.string.petting_index_not_accuracy),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("petting_index_clarification")
            )
        }
    }
}
