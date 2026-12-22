package com.example.ui.theme

import androidx.annotation.FontRes
import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontLoadingStrategy
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontSynthesis
import androidx.compose.ui.text.font.FontVariation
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

@OptIn(ExperimentalTextApi::class)
private fun weightedFont(
    @FontRes resId: Int,
    weight: FontWeight,
): Font = Font(
    resId = resId,
    weight = weight,
    style = FontStyle.Normal,
    loadingStrategy = FontLoadingStrategy.Blocking,
    variationSettings = FontVariation.Settings(
        FontVariation.weight(weight.weight),
    ),
)

/**
 * Builds a multi-weight [FontFamily] backed by dedicated static W400/W500/W600/W700 `.ttf`
 * resources while also wiring [FontVariation.weight] so variable font assets interpolate cleanly
 * along the `wght` axis on API 26+. Only genuine weights are registered so heavier weights fall
 * back to `FontSynthesis.All` instead of silently mapping back to a W400 file.
 */
private fun curatedMultiWeightFontFamily(
    @FontRes normalRes: Int,
    @FontRes mediumRes: Int,
    @FontRes semiBoldRes: Int,
    @FontRes boldRes: Int,
): FontFamily = FontFamily(
    weightedFont(normalRes, FontWeight.Normal),
    weightedFont(mediumRes, FontWeight.Medium),
    weightedFont(semiBoldRes, FontWeight.SemiBold),
    weightedFont(boldRes, FontWeight.Bold),
)

val GoogleSansFontFamily = curatedMultiWeightFontFamily(
    normalRes = R.font.google_sans,
    mediumRes = R.font.google_sans_medium,
    semiBoldRes = R.font.google_sans_semibold,
    boldRes = R.font.google_sans_bold,
)

val InterFontFamily = curatedMultiWeightFontFamily(
    normalRes = R.font.inter,
    mediumRes = R.font.inter_medium,
    semiBoldRes = R.font.inter_semibold,
    boldRes = R.font.inter_bold,
)

val PlusJakartaFontFamily = curatedMultiWeightFontFamily(
    normalRes = R.font.plus_jakarta_sans,
    mediumRes = R.font.plus_jakarta_sans_medium,
    semiBoldRes = R.font.plus_jakarta_sans_semibold,
    boldRes = R.font.plus_jakarta_sans_bold,
)

val OutfitFontFamily = curatedMultiWeightFontFamily(
    normalRes = R.font.outfit,
    mediumRes = R.font.outfit_medium,
    semiBoldRes = R.font.outfit_semibold,
    boldRes = R.font.outfit_bold,
)

val RubikFontFamily = curatedMultiWeightFontFamily(
    normalRes = R.font.rubik,
    mediumRes = R.font.rubik_medium,
    semiBoldRes = R.font.rubik_semibold,
    boldRes = R.font.rubik_bold,
)

val DmSansFontFamily = curatedMultiWeightFontFamily(
    normalRes = R.font.dm_sans,
    mediumRes = R.font.dm_sans_medium,
    semiBoldRes = R.font.dm_sans_semibold,
    boldRes = R.font.dm_sans_bold,
)

val JetBrainsMonoFontFamily = curatedMultiWeightFontFamily(
    normalRes = R.font.jetbrains_mono,
    mediumRes = R.font.jetbrains_mono_medium,
    semiBoldRes = R.font.jetbrains_mono_semibold,
    boldRes = R.font.jetbrains_mono_bold,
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
            fontSynthesis = FontSynthesis.All,
            fontSize = (60f * s).sp,
            lineHeight = (64f * s).sp,
            letterSpacing = (-1.5f * s).sp,
        ),
        displayMedium = TextStyle(
            fontFamily = fontFamily,
            fontWeight = fontWeight,
            fontSynthesis = FontSynthesis.All,
            fontSize = (45f * s).sp,
            lineHeight = (52f * s).sp,
            letterSpacing = 0.sp,
        ),
        displaySmall = TextStyle(
            fontFamily = fontFamily,
            fontWeight = fontWeight,
            fontSynthesis = FontSynthesis.All,
            fontSize = (36f * s).sp,
            lineHeight = (44f * s).sp,
            letterSpacing = 0.sp,
        ),
        headlineLarge = TextStyle(
            fontFamily = fontFamily,
            fontWeight = fontWeight,
            fontSynthesis = FontSynthesis.All,
            fontSize = (32f * s).sp,
            lineHeight = (40f * s).sp,
            letterSpacing = 0.sp,
        ),
        headlineMedium = TextStyle(
            fontFamily = fontFamily,
            fontWeight = fontWeight,
            fontSynthesis = FontSynthesis.All,
            fontSize = (24f * s).sp,
            lineHeight = (30f * s).sp,
            letterSpacing = (-0.3f * s).sp,
        ),
        headlineSmall = TextStyle(
            fontFamily = fontFamily,
            fontWeight = fontWeight,
            fontSynthesis = FontSynthesis.All,
            fontSize = (20f * s).sp,
            lineHeight = (26f * s).sp,
            letterSpacing = 0.sp,
        ),
        titleLarge = TextStyle(
            fontFamily = fontFamily,
            fontWeight = fontWeight,
            fontSynthesis = FontSynthesis.All,
            fontSize = (22f * s).sp,
            lineHeight = (28f * s).sp,
            letterSpacing = 0.sp,
        ),
        titleMedium = TextStyle(
            fontFamily = fontFamily,
            fontWeight = fontWeight,
            fontSynthesis = FontSynthesis.All,
            fontSize = (17f * s).sp,
            lineHeight = (22f * s).sp,
            letterSpacing = 0.sp,
        ),
        titleSmall = TextStyle(
            fontFamily = fontFamily,
            fontWeight = fontWeight,
            fontSynthesis = FontSynthesis.All,
            fontSize = (14f * s).sp,
            lineHeight = (20f * s).sp,
            letterSpacing = (0.1f * s).sp,
        ),
        bodyLarge = TextStyle(
            fontFamily = fontFamily,
            fontWeight = fontWeight,
            fontSynthesis = FontSynthesis.All,
            fontSize = (16f * s).sp,
            lineHeight = (22f * s).sp,
            letterSpacing = (0.15f * s).sp,
        ),
        bodyMedium = TextStyle(
            fontFamily = fontFamily,
            fontWeight = fontWeight,
            fontSynthesis = FontSynthesis.All,
            fontSize = (14f * s).sp,
            lineHeight = (20f * s).sp,
            letterSpacing = (0.15f * s).sp,
        ),
        bodySmall = TextStyle(
            fontFamily = fontFamily,
            fontWeight = fontWeight,
            fontSynthesis = FontSynthesis.All,
            fontSize = (12f * s).sp,
            lineHeight = (16f * s).sp,
            letterSpacing = (0.4f * s).sp,
        ),
        labelLarge = TextStyle(
            fontFamily = fontFamily,
            fontWeight = fontWeight,
            fontSynthesis = FontSynthesis.All,
            fontSize = (14f * s).sp,
            lineHeight = (20f * s).sp,
            letterSpacing = (0.1f * s).sp,
        ),
        labelMedium = TextStyle(
            fontFamily = fontFamily,
            fontWeight = fontWeight,
            fontSynthesis = FontSynthesis.All,
            fontSize = (12f * s).sp,
            lineHeight = (16f * s).sp,
            letterSpacing = (0.8f * s).sp,
        ),
        labelSmall = TextStyle(
            fontFamily = fontFamily,
            fontWeight = fontWeight,
            fontSynthesis = FontSynthesis.All,
            fontSize = (11f * s).sp,
            lineHeight = (14f * s).sp,
            letterSpacing = (0.6f * s).sp,
        ),
    )
}

val Typography: Typography = veilTypography()
