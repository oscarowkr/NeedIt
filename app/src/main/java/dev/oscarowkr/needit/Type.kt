package dev.oscarowkr.needit

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.DeviceFontFamilyName
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight

// Google Sans (formerly Product Sans) ships as a system font on Pixel phones.
// Other devices fall back to the default system font.
@OptIn(ExperimentalTextApi::class)
private fun deviceFamily(name: String) = FontFamily(
    Font(DeviceFontFamilyName(name), FontWeight.Normal),
    Font(DeviceFontFamilyName(name), FontWeight.Medium),
    Font(DeviceFontFamilyName(name), FontWeight.SemiBold),
    Font(DeviceFontFamilyName(name), FontWeight.Bold),
)

val GoogleSans = deviceFamily("google-sans")
val GoogleSansText = deviceFamily("google-sans-text")

private val base = Typography()

val AppTypography = Typography(
    displayLarge = base.displayLarge.copy(fontFamily = GoogleSans),
    displayMedium = base.displayMedium.copy(fontFamily = GoogleSans),
    displaySmall = base.displaySmall.copy(fontFamily = GoogleSans),
    headlineLarge = base.headlineLarge.copy(fontFamily = GoogleSans),
    headlineMedium = base.headlineMedium.copy(fontFamily = GoogleSans),
    headlineSmall = base.headlineSmall.copy(fontFamily = GoogleSans),
    titleLarge = base.titleLarge.copy(fontFamily = GoogleSans),
    titleMedium = base.titleMedium.copy(fontFamily = GoogleSans),
    titleSmall = base.titleSmall.copy(fontFamily = GoogleSans),
    bodyLarge = base.bodyLarge.copy(fontFamily = GoogleSansText),
    bodyMedium = base.bodyMedium.copy(fontFamily = GoogleSansText),
    bodySmall = base.bodySmall.copy(fontFamily = GoogleSansText),
    labelLarge = base.labelLarge.copy(fontFamily = GoogleSans),
    labelMedium = base.labelMedium.copy(fontFamily = GoogleSansText),
    labelSmall = base.labelSmall.copy(fontFamily = GoogleSansText),
)
