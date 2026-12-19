package com.lucaquaglio.telecomando.core.designsystem.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.lucaquaglio.telecomando.core.designsystem.R

private fun hanken(weight: FontWeight) = Font(
    resId = R.font.hanken_grotesk,
    weight = weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
)

/** Hanken Grotesk, bundled as a variable font so the app works offline and without Play services. */
val HankenGrotesk = FontFamily(
    hanken(FontWeight.Normal),
    hanken(FontWeight.Medium),
    hanken(FontWeight.SemiBold),
    hanken(FontWeight.Bold),
)

private val Base = TextStyle(fontFamily = HankenGrotesk)

/** Type scale mapped from the mock's sizes (28/20/16/15/14/13/12/11 px). */
val TelecomandoTypography = Typography(
    headlineMedium = Base.copy(
        fontSize = 28.sp,
        lineHeight = 32.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.02).em,
    ),
    // Dialog titles.
    headlineSmall = Base.copy(
        fontSize = 20.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.01).em,
    ),
    titleLarge = Base.copy(
        fontSize = 20.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.01).em,
    ),
    titleMedium = Base.copy(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
    titleSmall = Base.copy(fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = Base.copy(fontSize = 15.sp, lineHeight = 22.sp),
    bodyMedium = Base.copy(fontSize = 13.sp, lineHeight = 18.sp),
    bodySmall = Base.copy(fontSize = 12.sp, lineHeight = 16.sp),
    labelLarge = Base.copy(fontSize = 16.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold),
    labelMedium = Base.copy(fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium),
    labelSmall = Base.copy(fontSize = 11.sp, lineHeight = 14.sp),
)
