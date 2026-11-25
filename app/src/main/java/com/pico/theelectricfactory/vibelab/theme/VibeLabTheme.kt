package com.pico.theelectricfactory.vibelab.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Typography
import com.pico.theelectricfactory.vibelab.R

private val OnestFontFamily =
    FontFamily(
        weightVariant(FontWeight.Thin, 100),
        weightVariant(FontWeight.ExtraLight, 200),
        weightVariant(FontWeight.Light, 300),
        weightVariant(FontWeight.Normal, 400),
        weightVariant(FontWeight.Medium, 500),
        weightVariant(FontWeight.SemiBold, 600),
        weightVariant(FontWeight.Bold, 700),
        weightVariant(FontWeight.ExtraBold, 800),
        weightVariant(FontWeight.Black, 900),
    )

/** Rounded display face of the panels' design: titles, big numbers and button labels. */
val FredokaFontFamily =
    FontFamily(
        weightVariant(FontWeight.Medium, 500, R.font.fredoka),
        weightVariant(FontWeight.SemiBold, 600, R.font.fredoka),
        weightVariant(FontWeight.Bold, 700, R.font.fredoka),
    )

/** The panels' design text face: eyebrows, subtitles and captions. */
val NunitoFontFamily =
    FontFamily(
        weightVariant(FontWeight.Normal, 400, R.font.nunito),
        weightVariant(FontWeight.Bold, 700, R.font.nunito),
        weightVariant(FontWeight.ExtraBold, 800, R.font.nunito),
        weightVariant(FontWeight.Black, 900, R.font.nunito),
    )

/**
 * The panels' face for Chinese, in place of both Fredoka and Nunito, which have no Chinese characters.
 * It is Noto Sans SC cut down to the characters in the app's strings, so it weighs a few dozen KB
 * instead of ~18 MB. It must be cut again whenever a Chinese string gains a new character.
 */
val NotoSansScFontFamily =
    FontFamily(
        weightVariant(FontWeight.Normal, 400, R.font.noto_sans_sc),
        weightVariant(FontWeight.Medium, 500, R.font.noto_sans_sc),
        weightVariant(FontWeight.SemiBold, 600, R.font.noto_sans_sc),
        weightVariant(FontWeight.Bold, 700, R.font.noto_sans_sc),
        weightVariant(FontWeight.ExtraBold, 800, R.font.noto_sans_sc),
        weightVariant(FontWeight.Black, 900, R.font.noto_sans_sc),
    )

@OptIn(ExperimentalTextApi::class)
private fun weightVariant(weight: FontWeight, wght: Int, resId: Int = R.font.onest): Font =
    Font(
        resId = resId,
        weight = weight,
        variationSettings = FontVariation.Settings(FontVariation.weight(wght)),
    )

@Composable
fun VibeLabTheme(content: @Composable () -> Unit) {
    PicoTheme(
        colorScheme =
            PicoTheme.colorScheme.copy(
                labelPrimary = PicoTheme.colorScheme.labelPrimaryLight,
                labelSecondary = PicoTheme.colorScheme.labelPrimaryLight.copy(alpha = 0.80f),
            ),
        typography = PicoTheme.typography.withFontFamily(OnestFontFamily),
        content = content,
    )
}

private fun Typography.withFontFamily(fontFamily: FontFamily): Typography =
    copy(
        bodyLarge = bodyLarge.copy(fontFamily = fontFamily),
        bodyLargeMultiline = bodyLargeMultiline.copy(fontFamily = fontFamily),
        bodyMedium = bodyMedium.copy(fontFamily = fontFamily),
        bodyMediumMultiline = bodyMediumMultiline.copy(fontFamily = fontFamily),
        bodySmall = bodySmall.copy(fontFamily = fontFamily),
        bodyTiny = bodyTiny.copy(fontFamily = fontFamily),
        displayLarge = displayLarge.copy(fontFamily = fontFamily),
        displayMedium = displayMedium.copy(fontFamily = fontFamily),
        displaySmall = displaySmall.copy(fontFamily = fontFamily),
        headlineLarge = headlineLarge.copy(fontFamily = fontFamily),
        headlineMedium = headlineMedium.copy(fontFamily = fontFamily),
        headlineSmall = headlineSmall.copy(fontFamily = fontFamily),
        labelLarge = labelLarge.copy(fontFamily = fontFamily),
        labelMedium = labelMedium.copy(fontFamily = fontFamily),
        labelSmall = labelSmall.copy(fontFamily = fontFamily),
        titleLarge = titleLarge.copy(fontFamily = fontFamily),
        titleMedium = titleMedium.copy(fontFamily = fontFamily),
        titleSmall = titleSmall.copy(fontFamily = fontFamily),
    )
