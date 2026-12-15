package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R

val RobotoFontFamily = FontFamily(
    Font(R.font.roboto, FontWeight.Normal),
    Font(R.font.roboto, FontWeight.Medium),
    Font(R.font.roboto, FontWeight.SemiBold),
    Font(R.font.roboto, FontWeight.Bold)
)

val NotoSansBengaliFontFamily = FontFamily(
    Font(R.font.noto_sans_bengali, FontWeight.Normal),
    Font(R.font.noto_sans_bengali, FontWeight.Medium),
    Font(R.font.noto_sans_bengali, FontWeight.SemiBold),
    Font(R.font.noto_sans_bengali, FontWeight.Bold)
)

fun buildSaFFAtTypography(scaleMultiplier: Float = 1.0f, useBengali: Boolean = false): Typography {
    val activeFamily = if (useBengali) NotoSansBengaliFontFamily else RobotoFontFamily
    return Typography(
        headlineMedium = TextStyle(
            fontFamily = activeFamily,
            fontWeight = FontWeight.Medium,
            fontSize = (20f * scaleMultiplier).sp,
            lineHeight = (28f * scaleMultiplier).sp,
            letterSpacing = 0.sp
        ),
        headlineSmall = TextStyle(
            fontFamily = activeFamily,
            fontWeight = FontWeight.Medium,
            fontSize = (22f * scaleMultiplier).sp,
            lineHeight = (28f * scaleMultiplier).sp,
            letterSpacing = 0.sp
        ),
        titleMedium = TextStyle(
            fontFamily = activeFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = (16f * scaleMultiplier).sp,
            lineHeight = (22f * scaleMultiplier).sp,
            letterSpacing = 0.sp
        ),
        bodyLarge = TextStyle(
            fontFamily = activeFamily,
            fontWeight = FontWeight.Normal,
            fontSize = (15f * scaleMultiplier).sp,
            lineHeight = (21f * scaleMultiplier).sp,
            letterSpacing = 0.sp
        ),
        bodyMedium = TextStyle(
            fontFamily = activeFamily,
            fontWeight = FontWeight.Normal,
            fontSize = (14f * scaleMultiplier).sp,
            lineHeight = (20f * scaleMultiplier).sp,
            letterSpacing = 0.sp
        ),
        labelLarge = TextStyle(
            fontFamily = activeFamily,
            fontWeight = FontWeight.Medium,
            fontSize = (14f * scaleMultiplier).sp,
            lineHeight = (20f * scaleMultiplier).sp,
            letterSpacing = 0.1.sp
        ),
        labelMedium = TextStyle(
            fontFamily = activeFamily,
            fontWeight = FontWeight.Medium,
            fontSize = (12f * scaleMultiplier).sp,
            lineHeight = (16f * scaleMultiplier).sp,
            letterSpacing = 0.2.sp
        ),
        labelSmall = TextStyle(
            fontFamily = activeFamily,
            fontWeight = FontWeight.Normal,
            fontSize = (11f * scaleMultiplier).sp,
            lineHeight = (14f * scaleMultiplier).sp,
            letterSpacing = 0.2.sp,
            fontFeatureSettings = "tnum"
        )
    )
}
