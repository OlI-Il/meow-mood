package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

// Soft Mist Light Tokens (Oura x Gentler Streak inspired)
val MistCanvasBackground = Color(0xFFFAF9F6)
val PureAuraSurface = Color(0xFFFFFFFF)
val SoftCloudSurfaceVariant = Color(0xFFF2EFE9)
val DeepBotanicalPrimary = Color(0xFF3E5E50)
val OnBotanicalPrimary = Color(0xFFFAF9F6)
val SoftInkText = Color(0xFF1E221F)
val MutedPewterText = Color(0xFF6B6F6A)
val WhisperOutline = Color(0xFFE9E4DB)
val SoftShadowTint = Color(0xFF8F877B)

// Soft Night Wellness Dark Tokens
val NightMistBackground = Color(0xFF121413)
val NightAuraSurface = Color(0xFF1B1E1C)
val NightCloudSurfaceVariant = Color(0xFF252926)
val NightBotanicalPrimary = Color(0xFFA2C4B2)
val OnNightBotanicalPrimary = Color(0xFF13201A)
val WarmCloudInk = Color(0xFFF3F0EA)
val NightMutedPewter = Color(0xFFA2A7A0)
val NightWhisperOutline = Color(0xFF2C312D)

// Ambient Aura Glow Tokens (Light)
val LightSageGlow = Color(0xFFCDE0D4)
val LightApricotGlow = Color(0xFFF3DEC4)
val LightAlertAmberGlow = Color(0xFFF6E1BC)
val LightAlertCreamGlow = Color(0xFFEDE2D1)
val LightConcernTerracottaGlow = Color(0xFFF3CFC6)
val LightConcernPeachGlow = Color(0xFFF6E2D5)
val LightUncertainStoneGlow = Color(0xFFE5E2DA)
val LightUncertainWarmGlow = Color(0xFFEDE8DF)

// Ambient Aura Glow Tokens (Dark)
val DarkSageGlow = Color(0xFF20382C)
val DarkApricotGlow = Color(0xFF362A1E)
val DarkAlertAmberGlow = Color(0xFF3B2D18)
val DarkAlertCreamGlow = Color(0xFF2B251D)
val DarkConcernTerracottaGlow = Color(0xFF3F201A)
val DarkConcernPeachGlow = Color(0xFF31221E)
val DarkUncertainStoneGlow = Color(0xFF242725)
val DarkUncertainWarmGlow = Color(0xFF292622)

// Semantic Pill & Capsule Tokens (Light)
val LightCalmSageContainer = Color(0xFFDFEBE3)
val LightCalmSageText = Color(0xFF2B523F)

val LightApricotPillContainer = Color(0xFFF7E8D4)
val LightApricotPillText = Color(0xFF6F4D26)

val LightAlertContainer = Color(0xFFFEF2CE)
val LightAlertText = Color(0xFF8C5308)
val LightAlertBorder = Color(0xFFE7B84A)

val LightConcernContainer = Color(0xFFFDE3E0)
val LightConcernText = Color(0xFFA6261B)
val LightConcernBorder = Color(0xFFE5867C)

val LightUncertainContainer = Color(0xFFEBE8E1)
val LightUncertainText = Color(0xFF56544E)
val LightUncertainBorder = Color(0xFFCFCAC0)

val LightCalmBorder = Color(0xFFB5CEBE)

// Semantic Pill & Capsule Tokens (Dark)
val DarkCalmSageContainer = Color(0xFF233A2E)
val DarkCalmSageText = Color(0xFFAAD4BC)
val DarkCalmBorder = Color(0xFF395D4A)

val DarkApricotPillContainer = Color(0xFF3A2E20)
val DarkApricotPillText = Color(0xFFE7C7A1)

val DarkAlertContainer = Color(0xFF3E3016)
val DarkAlertText = Color(0xFFF5C97B)
val DarkAlertBorder = Color(0xFF7B5B20)

val DarkConcernContainer = Color(0xFF47221D)
val DarkConcernText = Color(0xFFF6A499)
val DarkConcernBorder = Color(0xFF8C4137)

val DarkUncertainContainer = Color(0xFF2A2C29)
val DarkUncertainText = Color(0xFFC2C0B9)
val DarkUncertainBorder = Color(0xFF454843)

// Viewfinder Frame
val ViewfinderDarkFrame = Color(0xFF141514)

// Polaroid Warm White Paper & Deep Brown Ink
val PolaroidWarmWhite = Color(0xFFFBFAF6)
val PolaroidDeepBrown = Color(0xFF5A3D28)

@Immutable
data class AuraWellnessColors(
    val defaultGlowLeft: Color,
    val defaultGlowRight: Color,
    val calmGlowLeft: Color,
    val calmGlowRight: Color,
    val alertGlowLeft: Color,
    val alertGlowRight: Color,
    val concernGlowLeft: Color,
    val concernGlowRight: Color,
    val uncertainGlowLeft: Color,
    val uncertainGlowRight: Color,
    val calmContainer: Color,
    val calmContent: Color,
    val calmBorder: Color,
    val apricotContainer: Color,
    val apricotContent: Color,
    val alertContainer: Color,
    val alertContent: Color,
    val alertBorder: Color,
    val concernContainer: Color,
    val concernContent: Color,
    val concernBorder: Color,
    val uncertainContainer: Color,
    val uncertainContent: Color,
    val uncertainBorder: Color,
    val cardShadow: Color,
    val polaroidPaper: Color,
    val polaroidInk: Color,
    val polaroidShadow: Color
)

val LightAuraWellnessColors = AuraWellnessColors(
    defaultGlowLeft = LightSageGlow,
    defaultGlowRight = LightApricotGlow,
    calmGlowLeft = LightSageGlow,
    calmGlowRight = LightApricotGlow,
    alertGlowLeft = LightAlertAmberGlow,
    alertGlowRight = LightAlertCreamGlow,
    concernGlowLeft = LightConcernTerracottaGlow,
    concernGlowRight = LightConcernPeachGlow,
    uncertainGlowLeft = LightUncertainStoneGlow,
    uncertainGlowRight = LightUncertainWarmGlow,
    calmContainer = LightCalmSageContainer,
    calmContent = LightCalmSageText,
    calmBorder = LightCalmBorder,
    apricotContainer = LightApricotPillContainer,
    apricotContent = LightApricotPillText,
    alertContainer = LightAlertContainer,
    alertContent = LightAlertText,
    alertBorder = LightAlertBorder,
    concernContainer = LightConcernContainer,
    concernContent = LightConcernText,
    concernBorder = LightConcernBorder,
    uncertainContainer = LightUncertainContainer,
    uncertainContent = LightUncertainText,
    uncertainBorder = LightUncertainBorder,
    cardShadow = SoftShadowTint,
    polaroidPaper = PolaroidWarmWhite,
    polaroidInk = PolaroidDeepBrown,
    polaroidShadow = Color.Black
)

val DarkAuraWellnessColors = AuraWellnessColors(
    defaultGlowLeft = DarkSageGlow,
    defaultGlowRight = DarkApricotGlow,
    calmGlowLeft = DarkSageGlow,
    calmGlowRight = DarkApricotGlow,
    alertGlowLeft = DarkAlertAmberGlow,
    alertGlowRight = DarkAlertCreamGlow,
    concernGlowLeft = DarkConcernTerracottaGlow,
    concernGlowRight = DarkConcernPeachGlow,
    uncertainGlowLeft = DarkUncertainStoneGlow,
    uncertainGlowRight = DarkUncertainWarmGlow,
    calmContainer = DarkCalmSageContainer,
    calmContent = DarkCalmSageText,
    calmBorder = DarkCalmBorder,
    apricotContainer = DarkApricotPillContainer,
    apricotContent = DarkApricotPillText,
    alertContainer = DarkAlertContainer,
    alertContent = DarkAlertText,
    alertBorder = DarkAlertBorder,
    concernContainer = DarkConcernContainer,
    concernContent = DarkConcernText,
    concernBorder = DarkConcernBorder,
    uncertainContainer = DarkUncertainContainer,
    uncertainContent = DarkUncertainText,
    uncertainBorder = DarkUncertainBorder,
    cardShadow = Color.Black,
    polaroidPaper = PolaroidWarmWhite,
    polaroidInk = PolaroidDeepBrown,
    polaroidShadow = Color.Black
)
