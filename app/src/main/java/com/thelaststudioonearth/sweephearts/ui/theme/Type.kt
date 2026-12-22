package com.thelaststudioonearth.sweephearts.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.thelaststudioonearth.sweephearts.R

// Work Sans is one variable font file; each weight is a setting on it. Android before 8.0 can't vary
// it and shows the regular weight.
@OptIn(ExperimentalTextApi::class)
private fun workSans(weight: FontWeight) = Font(R.font.work_sans, weight, variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)))

val WorkSans = FontFamily(
    workSans(FontWeight.Normal),
    workSans(FontWeight.Medium),
    workSans(FontWeight.SemiBold),
    workSans(FontWeight.Bold),
)

private val base = Typography()

private fun TextStyle.inWorkSans(weight: FontWeight? = null) = copy(fontFamily = WorkSans, fontWeight = weight ?: fontWeight)

val Typography = Typography(
    displayLarge = base.displayLarge.inWorkSans(FontWeight.SemiBold),
    displayMedium = base.displayMedium.inWorkSans(FontWeight.SemiBold),
    displaySmall = base.displaySmall.inWorkSans(FontWeight.SemiBold),
    headlineLarge = base.headlineLarge.inWorkSans(FontWeight.SemiBold),
    headlineMedium = base.headlineMedium.inWorkSans(FontWeight.SemiBold),
    headlineSmall = base.headlineSmall.inWorkSans(FontWeight.SemiBold).copy(fontSize = 24.sp),
    titleLarge = base.titleLarge.inWorkSans(FontWeight.SemiBold),
    titleMedium = base.titleMedium.inWorkSans(FontWeight.SemiBold),
    titleSmall = base.titleSmall.inWorkSans(FontWeight.SemiBold),
    bodyLarge = base.bodyLarge.inWorkSans(FontWeight.Normal),
    bodyMedium = base.bodyMedium.inWorkSans(FontWeight.Normal),
    bodySmall = base.bodySmall.inWorkSans(FontWeight.Normal),
    labelLarge = base.labelLarge.inWorkSans(FontWeight.SemiBold),
    labelMedium = base.labelMedium.inWorkSans(FontWeight.SemiBold),
    labelSmall = base.labelSmall.inWorkSans(FontWeight.SemiBold),
)