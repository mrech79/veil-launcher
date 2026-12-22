package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R

const val GLOBAL_FONT_SCALE_MIN: Float = 0.75f
const val GLOBAL_FONT_SCALE_MAX: Float = 1.35f
const val GLOBAL_FONT_SCALE_DEFAULT: Float = 1.0f
const val GLOBAL_FONT_WEIGHT_NORMAL: Int = 400
const val GLOBAL_FONT_WEIGHT_MEDIUM: Int = 500
const val GLOBAL_FONT_WEIGHT_SEMIBOLD: Int = 600
const val GLOBAL_FONT_WEIGHT_BOLD: Int = 700
const val GLOBAL_FONT_WEIGHT_DEFAULT: Int = GLOBAL_FONT_WEIGHT_NORMAL

val GlobalFontWeightSteps: List<Int> = listOf(
    GLOBAL_FONT_WEIGHT_NORMAL,
    GLOBAL_FONT_WEIGHT_MEDIUM,
    GLOBAL_FONT_WEIGHT_SEMIBOLD,
    GLOBAL_FONT_WEIGHT_BOLD,
)

fun normalizeGlobalFontWeightValue(weight: Int): Int = when {
    weight <= 449 -> GLOBAL_FONT_WEIGHT_NORMAL
    weight <= 549 -> GLOBAL_FONT_WEIGHT_MEDIUM
    weight <= 649 -> GLOBAL_FONT_WEIGHT_SEMIBOLD
    else -> GLOBAL_FONT_WEIGHT_BOLD
}

fun globalFontWeightStepIndex(weight: Int): Int = when (normalizeGlobalFontWeightValue(weight)) {
    GLOBAL_FONT_WEIGHT_MEDIUM -> 1
    GLOBAL_FONT_WEIGHT_SEMIBOLD -> 2
    GLOBAL_FONT_WEIGHT_BOLD -> 3
    else -> 0
}

fun globalFontWeightFromStepIndex(index: Int): Int =
    GlobalFontWeightSteps[index.coerceIn(0, GlobalFontWeightSteps.lastIndex)]

fun globalFontWeightFromInt(weight: Int): FontWeight = when (normalizeGlobalFontWeightValue(weight)) {
    GLOBAL_FONT_WEIGHT_MEDIUM -> FontWeight.Medium
    GLOBAL_FONT_WEIGHT_SEMIBOLD -> FontWeight.SemiBold
    GLOBAL_FONT_WEIGHT_BOLD -> FontWeight.Bold
    else -> FontWeight.Normal
}

fun globalFontWeightLabel(weight: Int): String = when (normalizeGlobalFontWeightValue(weight)) {
    GLOBAL_FONT_WEIGHT_MEDIUM -> "Medium"
    GLOBAL_FONT_WEIGHT_SEMIBOLD -> "SemiBold"
    GLOBAL_FONT_WEIGHT_BOLD -> "Bold"
    else -> "Normal"
}

object GlobalFontFamilyId {
    const val GOOGLE_SANS = "Google Sans"
    const val INTER = "Inter"
    const val PLUS_JAKARTA_SANS = "Plus Jakarta Sans"
    const val OUTFIT = "Outfit"
    const val RUBIK = "Rubik"
    const val DM_SANS = "DM Sans"
    const val JETBRAINS_MONO = "JetBrains Mono"

    val allNames: List<String> = listOf(
        GOOGLE_SANS,
        INTER,
        PLUS_JAKARTA_SANS,
        OUTFIT,
        RUBIK,
        DM_SANS,
        JETBRAINS_MONO,
    )
}

val GoogleSansFontFamily = FontFamily(
    Font(R.font.google_sans, FontWeight.Light),
    Font(R.font.google_sans, FontWeight.Normal),
    Font(R.font.google_sans, FontWeight.Medium),
    Font(R.font.google_sans, FontWeight.SemiBold),
    Font(R.font.google_sans, FontWeight.Bold),
)

val InterFontFamily = FontFamily(
    Font(R.font.inter, FontWeight.Light),
    Font(R.font.inter, FontWeight.Normal),
    Font(R.font.inter, FontWeight.Medium),
    Font(R.font.inter, FontWeight.SemiBold),
    Font(R.font.inter, FontWeight.Bold),
)

val PlusJakartaFontFamily = FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans, FontWeight.Bold),
)

val OutfitFontFamily = FontFamily(
    Font(R.font.outfit, FontWeight.Thin),
    Font(R.font.outfit, FontWeight.ExtraLight),
    Font(R.font.outfit, FontWeight.Light),
    Font(R.font.outfit, FontWeight.Normal),
    Font(R.font.outfit, FontWeight.Medium),
    Font(R.font.outfit, FontWeight.SemiBold),
    Font(R.font.outfit, FontWeight.Bold),
)

val RubikFontFamily = FontFamily(
    Font(R.font.rubik, FontWeight.Normal),
    Font(R.font.rubik, FontWeight.Medium),
    Font(R.font.rubik, FontWeight.SemiBold),
    Font(R.font.rubik, FontWeight.Bold),
    Font(R.font.rubik, FontWeight.ExtraBold),
    Font(R.font.rubik, FontWeight.Black),
)

val DmSansFontFamily = FontFamily(
    Font(R.font.dm_sans, FontWeight.Light),
    Font(R.font.dm_sans, FontWeight.Normal),
    Font(R.font.dm_sans, FontWeight.Medium),
    Font(R.font.dm_sans, FontWeight.SemiBold),
    Font(R.font.dm_sans, FontWeight.Bold),
)

val JetBrainsMonoFontFamily = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal),
    Font(R.font.jetbrains_mono, FontWeight.Medium),
    Font(R.font.jetbrains_mono, FontWeight.SemiBold),
    Font(R.font.jetbrains_mono, FontWeight.Bold),
)

fun resolveGlobalFontWeight(
    globalWeight: FontWeight = FontWeight.Normal,
): FontWeight = globalWeight

fun resolveGlobalFontFamily(fontName: String): FontFamily = when (fontName) {
    GlobalFontFamilyId.GOOGLE_SANS -> GoogleSansFontFamily
    GlobalFontFamilyId.INTER -> InterFontFamily
    GlobalFontFamilyId.PLUS_JAKARTA_SANS -> PlusJakartaFontFamily
    GlobalFontFamilyId.OUTFIT -> OutfitFontFamily
    GlobalFontFamilyId.RUBIK -> RubikFontFamily
    GlobalFontFamilyId.DM_SANS -> DmSansFontFamily
    GlobalFontFamilyId.JETBRAINS_MONO -> JetBrainsMonoFontFamily
    else -> GoogleSansFontFamily
}

fun veilTypography(
    fontFamily: FontFamily = GoogleSansFontFamily,
    fontScale: Float = GLOBAL_FONT_SCALE_DEFAULT,
    fontWeight: FontWeight = FontWeight.Normal,
): Typography {
    val s = fontScale.coerceIn(GLOBAL_FONT_SCALE_MIN, GLOBAL_FONT_SCALE_MAX)
    return Typography(
        displayLarge = TextStyle(
            fontFamily = fontFamily,
            fontWeight = fontWeight,
            fontSize = (60f * s).sp,
            lineHeight = (64f * s).sp,
            letterSpacing = (-1.5f * s).sp,
        ),
        displayMedium = TextStyle(
            fontFamily = fontFamily,
            fontWeight = fontWeight,
            fontSize = (45f * s).sp,
            lineHeight = (52f * s).sp,
            letterSpacing = 0.sp,
        ),
        displaySmall = TextStyle(
            fontFamily = fontFamily,
            fontWeight = fontWeight,
            fontSize = (36f * s).sp,
            lineHeight = (44f * s).sp,
            letterSpacing = 0.sp,
        ),
        headlineLarge = TextStyle(
            fontFamily = fontFamily,
            fontWeight = fontWeight,
            fontSize = (32f * s).sp,
            lineHeight = (40f * s).sp,
            letterSpacing = 0.sp,
        ),
        headlineMedium = TextStyle(
            fontFamily = fontFamily,
            fontWeight = fontWeight,
            fontSize = (24f * s).sp,
            lineHeight = (30f * s).sp,
            letterSpacing = (-0.3f * s).sp,
        ),
        headlineSmall = TextStyle(
            fontFamily = fontFamily,
            fontWeight = fontWeight,
            fontSize = (20f * s).sp,
            lineHeight = (26f * s).sp,
            letterSpacing = 0.sp,
        ),
        titleLarge = TextStyle(
            fontFamily = fontFamily,
            fontWeight = fontWeight,
            fontSize = (22f * s).sp,
            lineHeight = (28f * s).sp,
            letterSpacing = 0.sp,
        ),
        titleMedium = TextStyle(
            fontFamily = fontFamily,
            fontWeight = fontWeight,
            fontSize = (17f * s).sp,
            lineHeight = (22f * s).sp,
            letterSpacing = 0.sp,
        ),
        titleSmall = TextStyle(
            fontFamily = fontFamily,
            fontWeight = fontWeight,
            fontSize = (14f * s).sp,
            lineHeight = (20f * s).sp,
            letterSpacing = (0.1f * s).sp,
        ),
        bodyLarge = TextStyle(
            fontFamily = fontFamily,
            fontWeight = fontWeight,
            fontSize = (16f * s).sp,
            lineHeight = (22f * s).sp,
            letterSpacing = (0.15f * s).sp,
        ),
        bodyMedium = TextStyle(
            fontFamily = fontFamily,
            fontWeight = fontWeight,
            fontSize = (14f * s).sp,
            lineHeight = (20f * s).sp,
            letterSpacing = (0.15f * s).sp,
        ),
        bodySmall = TextStyle(
            fontFamily = fontFamily,
            fontWeight = fontWeight,
            fontSize = (12f * s).sp,
            lineHeight = (16f * s).sp,
            letterSpacing = (0.4f * s).sp,
        ),
        labelLarge = TextStyle(
            fontFamily = fontFamily,
            fontWeight = fontWeight,
            fontSize = (14f * s).sp,
            lineHeight = (20f * s).sp,
            letterSpacing = (0.1f * s).sp,
        ),
        labelMedium = TextStyle(
            fontFamily = fontFamily,
            fontWeight = fontWeight,
            fontSize = (12f * s).sp,
            lineHeight = (16f * s).sp,
            letterSpacing = (0.8f * s).sp,
        ),
        labelSmall = TextStyle(
            fontFamily = fontFamily,
            fontWeight = fontWeight,
            fontSize = (11f * s).sp,
            lineHeight = (14f * s).sp,
            letterSpacing = (0.6f * s).sp,
        ),
    )
}

val Typography: Typography = veilTypography()
