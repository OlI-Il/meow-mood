package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.MedicalServices
import androidx.compose.material.icons.outlined.Mood
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.CatAssessment
import com.example.model.DiscomfortLevel
import com.example.model.MoodCandidate
import com.example.model.MoodTone
import com.example.ui.theme.AuraWellnessColors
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
            icon = Icons.AutoMirrored.Outlined.HelpOutline,
            headline = stringResource(R.string.discomfort_inconclusive)
        )
    }

    val border = when (assessment.discomfortLevel) {
        DiscomfortLevel.MILD_OBSERVE, DiscomfortLevel.SEEK_VET -> BorderStroke(1.5.dp, style.cardBorder)
        DiscomfortLevel.INCONCLUSIVE -> BorderStroke(1.dp, style.cardBorder)
        DiscomfortLevel.NONE -> null
    }

    val cardShape = RoundedCornerShape(28.dp)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = 6.dp,
                shape = cardShape,
                ambientColor = aura.cardShadow.copy(alpha = 0.12f),
                spotColor = aura.cardShadow.copy(alpha = 0.12f)
            )
            .testTag("health_assessment_card"),
        shape = cardShape,
        color = MaterialTheme.colorScheme.surface,
        border = border
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(style.cardTint)
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header: Health block title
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

            if (assessment.discomfortLevel != DiscomfortLevel.INCONCLUSIVE) {
                HealthTierStrip(activeLevel = assessment.discomfortLevel)
            }

            // Main Health Status & Summary (summary hidden when NONE, shown for MILD_OBSERVE / SEEK_VET / INCONCLUSIVE)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = style.headline,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = style.badgeFg,
                    modifier = Modifier.testTag("health_status_headline")
                )
                if (assessment.discomfortLevel != DiscomfortLevel.NONE) {
                    Text(
                        text = assessment.healthSummary,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // Guidance box inside HealthAssessmentCard only for health care / retake tips
            if (assessment.discomfortLevel != DiscomfortLevel.NONE && assessment.careTip.isNotBlank()) {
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
                        val tipTitle = when (assessment.discomfortLevel) {
                            DiscomfortLevel.INCONCLUSIVE -> stringResource(R.string.section_care_tip_retake)
                            DiscomfortLevel.MILD_OBSERVE,
                            DiscomfortLevel.SEEK_VET,
                            DiscomfortLevel.NONE -> stringResource(R.string.section_care_tip_care)
                        }
                        Text(
                            text = tipTitle,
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
        }
    }
}

@Composable
private fun HealthTierStrip(activeLevel: DiscomfortLevel) {
    val aura = FelineAuraTheme.colors
    val tiers = listOf(
        Triple(
            DiscomfortLevel.NONE,
            stringResource(R.string.health_tier_normal),
            Triple(aura.calmContainer, aura.calmContent, aura.calmBorder)
        ),
        Triple(
            DiscomfortLevel.MILD_OBSERVE,
            stringResource(R.string.health_tier_observe),
            Triple(aura.alertContainer, aura.alertContent, aura.alertBorder)
        ),
        Triple(
            DiscomfortLevel.SEEK_VET,
            stringResource(R.string.health_tier_vet),
            Triple(aura.concernContainer, aura.concernContent, aura.concernBorder)
        )
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("health_tier_strip"),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        tiers.forEach { (level, label, palette) ->
            val (bg, fg, borderColor) = palette
            val isActive = activeLevel == level
            Surface(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp),
                color = if (isActive) bg else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                border = if (isActive) BorderStroke(1.dp, borderColor.copy(alpha = 0.78f)) else null
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 7.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal
                        ),
                        color = if (isActive) fg else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MoodAssessmentCard(
    assessment: CatAssessment,
    modifier: Modifier = Modifier,
    animateProgress: Boolean = true
) {
    val aura = FelineAuraTheme.colors
    val (toneBg, toneFg) = when (assessment.moodTone) {
        MoodTone.CALM -> aura.calmContainer to aura.calmContent
        MoodTone.ALERT -> aura.alertContainer to aura.alertContent
        MoodTone.CONCERN -> aura.concernContainer to aura.concernContent
        MoodTone.UNCERTAIN -> aura.uncertainContainer to aura.uncertainContent
    }

    val cardShape = RoundedCornerShape(28.dp)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = 6.dp,
                shape = cardShape,
                ambientColor = aura.cardShadow.copy(alpha = 0.12f),
                spotColor = aura.cardShadow.copy(alpha = 0.12f)
            )
            .testTag("mood_assessment_card"),
        shape = cardShape,
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            val ingredients = assessment.moodTop2.take(4)

            // Header: Mood Title + Recipe label
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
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

                if (ingredients.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.mood_recipe_label),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (ingredients.isNotEmpty()) {
                val ingredientColors = ingredients.mapIndexed { index, candidate ->
                    moodIngredientColor(
                        index = index,
                        isPlayfulTwist = candidate.isPlayfulTwist,
                        moodTone = assessment.moodTone,
                        toneFg = toneFg,
                        aura = aura
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("mood_top2_list"),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MoodRecipeStackedBar(
                        ingredients = ingredients,
                        segmentColors = ingredientColors,
                        animateProgress = animateProgress
                    )

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ingredients.forEachIndexed { index, candidate ->
                            MoodRecipeIngredientRow(
                                rank = index + 1,
                                candidate = candidate,
                                segmentColor = ingredientColors[index]
                            )
                        }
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
                var cuesExpanded by remember(assessment) { mutableStateOf(false) }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(
                                role = Role.Button,
                                onClick = { cuesExpanded = !cuesExpanded }
                            )
                            .padding(horizontal = 2.dp, vertical = 8.dp)
                            .testTag("visual_cues_toggle"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (cuesExpanded) {
                                stringResource(R.string.visual_cues_collapse)
                            } else {
                                stringResource(R.string.visual_cues_expand)
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    AnimatedVisibility(visible = cuesExpanded) {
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
            }
        }
    }
}

private fun moodIngredientColor(
    index: Int,
    isPlayfulTwist: Boolean,
    moodTone: MoodTone,
    toneFg: Color,
    aura: AuraWellnessColors
): Color {
    if (isPlayfulTwist) {
        return if (moodTone == MoodTone.CONCERN) aura.apricotContent else aura.concernBorder
    }
    return when (index) {
        0 -> toneFg
        1 -> if (moodTone == MoodTone.ALERT) aura.calmContent else aura.apricotContent
        2 -> if (moodTone == MoodTone.ALERT) aura.calmBorder else aura.alertBorder
        else -> aura.uncertainContent
    }
}

@Composable
private fun MoodRecipeStackedBar(
    ingredients: List<MoodCandidate>,
    segmentColors: List<Color>,
    animateProgress: Boolean
) {
    val totalWeight = ingredients.sumOf { it.confidencePercent.coerceAtLeast(1) }.coerceAtLeast(1).toFloat()
    var revealed by remember(ingredients, animateProgress) {
        mutableStateOf(!animateProgress)
    }
    LaunchedEffect(ingredients, animateProgress) {
        revealed = true
    }
    val animatedReveal by animateFloatAsState(
        targetValue = if (revealed) 1f else 0f,
        animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
        label = "mood_recipe_reveal"
    )
    val revealFraction = if (animateProgress) animatedReveal else 1f

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(12.dp)
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
            .testTag("mood_recipe_stacked_bar")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .drawWithContent {
                    clipRect(right = size.width * revealFraction) {
                        this@drawWithContent.drawContent()
                    }
                },
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            ingredients.forEachIndexed { index, candidate ->
                val weight = candidate.confidencePercent.coerceAtLeast(1).toFloat() / totalWeight
                Box(
                    modifier = Modifier
                        .weight(weight)
                        .fillMaxHeight()
                        .background(segmentColors[index])
                )
            }
        }
    }
}

@Composable
private fun MoodRecipeIngredientRow(
    rank: Int,
    candidate: MoodCandidate,
    segmentColor: Color
) {
    val clamped = candidate.confidencePercent.coerceIn(1, 100)

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(segmentColor)
            )
            Text(
                text = candidate.label,
                style = if (rank == 1) {
                    MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                } else {
                    MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium)
                },
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
        }

        Text(
            text = "${clamped}%",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = segmentColor
        )
    }
}

@Composable
fun PettingIndexCard(
    score: Int,
    tag: String = "",
    modifier: Modifier = Modifier,
    careTip: String = "",
    animateProgress: Boolean = true
) {
    val aura = FelineAuraTheme.colors
    val clampedScore = score.coerceIn(0, 100)
    val (accentBg, accentFg) = when {
        clampedScore >= 70 -> aura.calmContainer to aura.calmContent
        clampedScore >= 40 -> aura.apricotContainer to aura.apricotContent
        else -> aura.concernContainer to aura.concernContent
    }

    val targetFraction = (clampedScore / 100f).coerceIn(0.04f, 1f)
    var animTarget by remember(clampedScore, animateProgress) {
        mutableFloatStateOf(if (animateProgress) 0f else targetFraction)
    }
    LaunchedEffect(clampedScore, animateProgress) {
        animTarget = targetFraction
    }
    val animatedFraction by animateFloatAsState(
        targetValue = animTarget,
        animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
        label = "petting_progress"
    )
    val fillFraction = if (animateProgress) animatedFraction else targetFraction

    val cardShape = RoundedCornerShape(28.dp)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = 6.dp,
                shape = cardShape,
                ambientColor = aura.cardShadow.copy(alpha = 0.12f),
                spotColor = aura.cardShadow.copy(alpha = 0.12f)
            )
            .testTag("petting_index_card"),
        shape = cardShape,
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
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
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        softWrap = false
                    )
                    if (tag.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = accentBg,
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .testTag("petting_tag_pill")
                        ) {
                            Text(
                                text = tag.trim(),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = accentFg,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                Text(
                    text = "${clampedScore} 分",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = accentFg,
                    modifier = Modifier.testTag("petting_score_text")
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
                        .fillMaxWidth(fillFraction)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(50))
                        .background(accentFg)
                )
            }

            if (careTip.isNotBlank()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.section_care_tip_normal),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = careTip,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun NoCatDetectedCard(
    modifier: Modifier = Modifier
) {
    val aura = FelineAuraTheme.colors
    val cardShape = RoundedCornerShape(28.dp)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = 6.dp,
                shape = cardShape,
                ambientColor = aura.cardShadow.copy(alpha = 0.12f),
                spotColor = aura.cardShadow.copy(alpha = 0.12f)
            )
            .testTag("no_cat_detected_card"),
        shape = cardShape,
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = aura.uncertainContainer,
                modifier = Modifier.size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.Pets,
                        contentDescription = null,
                        tint = aura.uncertainContent,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Text(
                text = stringResource(R.string.no_cat_detected_title),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.testTag("no_cat_detected_title")
            )
        }
    }
}
