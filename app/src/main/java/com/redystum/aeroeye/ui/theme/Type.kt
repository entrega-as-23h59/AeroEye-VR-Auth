package com.redystum.aeroeye.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val Default = Typography()

/** Few sizes with clear jumps between them, large enough to read in a headset. */
val Typography = Typography(
    displaySmall = Default.displaySmall.copy(
        fontSize = 40.sp,
        lineHeight = 46.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.8).sp
    ),
    headlineMedium = Default.headlineMedium.copy(
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.4).sp
    ),
    titleLarge = Default.titleLarge.copy(fontWeight = FontWeight.SemiBold),
    titleMedium = Default.titleMedium.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp),
    bodyLarge = Default.bodyLarge.copy(lineHeight = 25.sp, letterSpacing = 0.1.sp),
    bodyMedium = Default.bodyMedium.copy(letterSpacing = 0.1.sp),
    labelLarge = Default.labelLarge.copy(
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.SemiBold
    )
)
