@file:OptIn(ExperimentalTextApi::class)

package app.kairo.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextGeometricTransform
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.kairo.R

/*
 * design-system/foundations/typography.md: one variable font, Google Sans Flex, set fully rounded
 * (ROND 100) for all UI text. Headlines get character from the width/weight axes, not a 2nd face.
 * Kairo keeps tabular digits on every style (numbers don't jitter).
 */

private fun flex(weight: FontWeight, round: Float = 100f) = Font(
    resId = R.font.google_sans_flex,
    weight = weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight), FontVariation.Setting("ROND", round)),
)

/** All UI text: rounded Google Sans Flex. */
val RoundedSans = FontFamily(
    flex(FontWeight.Light), flex(FontWeight.Normal), flex(FontWeight.Medium),
    flex(FontWeight.SemiBold), flex(FontWeight.Bold), flex(FontWeight.ExtraBold),
)

/** Same file, not rounded: only for the stretched hero titles below. */
private val TitleFamily = FontFamily(
    listOf(FontWeight.Light, FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold, FontWeight.ExtraBold, FontWeight.Black)
        .map { flex(it, round = 0f) },
)

// Old names still used around the app.
val GoogleSansFlex = RoundedSans
val GoogleSansFlexRounded = RoundedSans

private fun s(w: FontWeight, size: Int, line: Int, track: Double) = TextStyle(
    fontFamily = RoundedSans, fontWeight = w, fontSize = size.sp, lineHeight = line.sp,
    letterSpacing = track.sp, fontFeatureSettings = "tnum",
)

private val base = Typography()
private fun TextStyle.k() = copy(fontFamily = RoundedSans, fontFeatureSettings = "tnum")

/** The type scale table (typography.md §3); labelLarge/Medium are 16/14sp, bigger than M3. */
val KairoTypography = Typography(
    displayLarge = s(FontWeight.Bold, 48, 56, 0.0),
    displayMedium = s(FontWeight.Bold, 36, 44, 0.0),
    displaySmall = s(FontWeight.Normal, 30, 38, 0.0),
    headlineLarge = s(FontWeight.SemiBold, 32, 40, 0.0),
    headlineMedium = s(FontWeight.SemiBold, 28, 36, 0.0),
    headlineSmall = s(FontWeight.SemiBold, 24, 32, 0.0),
    titleLarge = s(FontWeight.Normal, 22, 28, 0.0),
    titleMedium = s(FontWeight.Medium, 18, 24, 0.15),
    titleSmall = s(FontWeight.Medium, 14, 20, 0.1),
    bodyLarge = s(FontWeight.Normal, 16, 24, 0.5),
    bodyMedium = s(FontWeight.Normal, 14, 20, 0.25),
    bodySmall = s(FontWeight.Normal, 12, 16, 0.4),
    labelLarge = s(FontWeight.Medium, 16, 20, 0.1),
    labelMedium = s(FontWeight.Medium, 14, 16, 0.5),
    labelSmall = s(FontWeight.Medium, 11, 16, 0.5),
    displayLargeEmphasized = base.displayLargeEmphasized.k(), displayMediumEmphasized = base.displayMediumEmphasized.k(),
    displaySmallEmphasized = base.displaySmallEmphasized.k(), headlineLargeEmphasized = base.headlineLargeEmphasized.k(),
    headlineMediumEmphasized = base.headlineMediumEmphasized.k(), headlineSmallEmphasized = base.headlineSmallEmphasized.k(),
    titleLargeEmphasized = base.titleLargeEmphasized.k(), titleMediumEmphasized = base.titleMediumEmphasized.k(),
    titleSmallEmphasized = base.titleSmallEmphasized.k(), bodyLargeEmphasized = base.bodyLargeEmphasized.k(),
    bodyMediumEmphasized = base.bodyMediumEmphasized.k(), bodySmallEmphasized = base.bodySmallEmphasized.k(),
    labelLargeEmphasized = base.labelLargeEmphasized.k(), labelMediumEmphasized = base.labelMediumEmphasized.k(),
    labelSmallEmphasized = base.labelSmallEmphasized.k(),
)

private val tight = PlatformTextStyle(includeFontPadding = false)

/**
 * Stretched hero titles (typography.md §4) for onboarding, "what's new" and empty-state heroes.
 * Stretch grows past the box: pair with graphicsLayer { transformOrigin = TransformOrigin(0f, .5f) }.
 */
object HeroType {
    val big = TextStyle(fontFamily = TitleFamily, fontWeight = FontWeight.SemiBold, fontSize = 60.sp,
        textGeometricTransform = TextGeometricTransform(scaleX = 1.5f), letterSpacing = (-0.02).em, lineHeight = 0.95.em, platformStyle = tight)
    val medium = TextStyle(fontFamily = TitleFamily, fontWeight = FontWeight.Normal, fontSize = 50.sp,
        letterSpacing = (-0.02).em, lineHeight = 0.95.em, platformStyle = tight)
    val title = TextStyle(fontFamily = TitleFamily, fontWeight = FontWeight.Bold, fontSize = 32.sp,
        textGeometricTransform = TextGeometricTransform(scaleX = 1.3f), letterSpacing = (-0.02).em, lineHeight = 0.95.em, platformStyle = tight)
}

/**
 * Wide + heavy for numbers and dashboard headers (wdth 104–118, wght 600–760); condensed
 * (wdth 78–95) for long titles. typography.md §5.
 */
@Composable
fun rememberFlexFont(weight: Int, width: Float, round: Float = 100f): FontFamily = remember(weight, width, round) {
    FontFamily(Font(
        resId = R.font.google_sans_flex, weight = FontWeight(weight),
        variationSettings = FontVariation.Settings(
            FontVariation.weight(weight), FontVariation.width(width.coerceIn(25f, 151f)), FontVariation.Setting("ROND", round),
        ),
    ))
}

/**
 * Cherry typography roles matching Tomato's typographic proportions on the bundled Google Sans Flex
 * variable font (zero new font assets, tabular numerals preserved).
 */
object CherryType {
    val displayTitleFont = FontFamily(
        Font(
            resId = R.font.google_sans_flex,
            weight = FontWeight.Black,
            variationSettings = FontVariation.Settings(
                FontVariation.weight(900),
                FontVariation.width(112.5f),
                FontVariation.Setting("ROND", 35f),
            ),
        )
    )

    val roundedBoldFont = FontFamily(
        Font(
            resId = R.font.google_sans_flex,
            weight = FontWeight.SemiBold,
            variationSettings = FontVariation.Settings(
                FontVariation.weight(600),
                FontVariation.Setting("ROND", 100f),
            ),
        )
    )

    val topBarTitle = TextStyle(
        fontFamily = displayTitleFont,
        fontWeight = FontWeight.Black,
        fontSize = 32.sp,
        lineHeight = 32.sp,
    )

    val nextDuration = TextStyle(
        fontFamily = roundedBoldFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        fontFeatureSettings = "tnum",
    )

    val minuteInput = TextStyle(
        fontFamily = roundedBoldFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 48.sp,
        lineHeight = 56.sp,
        letterSpacing = (-1).sp,
        fontFeatureSettings = "tnum",
    )
}

