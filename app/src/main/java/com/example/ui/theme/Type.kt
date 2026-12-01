package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.sp
import com.example.R

/**
 * خط أميري (Amiri) — مخصص للأحاديث النبوية الشريفة، الآيات، الأدلة الشرعية، والعناوين التراثية.
 */
val AmiriFontFamily = FontFamily(
    Font(R.font.amiri, FontWeight.Normal),
    Font(R.font.amiri, FontWeight.Medium),
    Font(R.font.amiri, FontWeight.Bold)
)

/**
 * خط القاهرة (Cairo) — مخصص لواجهة المستخدم، أسماء الصلوات، الأرقام، المواقيت، والعدادات.
 */
val CairoFontFamily = FontFamily(
    Font(R.font.cairo, FontWeight.Normal),
    Font(R.font.cairo, FontWeight.Medium),
    Font(R.font.cairo, FontWeight.SemiBold),
    Font(R.font.cairo, FontWeight.Bold)
)

val TajawalFontFamily = FontFamily(
    Font(R.font.tajawal, FontWeight.Normal),
    Font(R.font.tajawal, FontWeight.Medium),
    Font(R.font.tajawal, FontWeight.SemiBold),
    Font(R.font.tajawal, FontWeight.Bold)
)

val NotoArabicFontFamily = FontFamily(
    Font(R.font.noto_sans_arabic, FontWeight.Normal),
    Font(R.font.noto_sans_arabic, FontWeight.Medium),
    Font(R.font.noto_sans_arabic, FontWeight.Bold)
)

/**
 * خط الرقعة (Aref Ruqaa) — مخصص للعناوين الترحيبية المنقوشة والأسماء والشعارات.
 */
val ArefRuqaaFontFamily = FontFamily(
    Font(R.font.aref_ruqaa, FontWeight.Normal),
    Font(R.font.aref_ruqaa, FontWeight.Bold)
)

private val ZeroClipArabicPlatformStyle = PlatformTextStyle(
    includeFontPadding = true
)

private val RelaxedArabicLineHeightStyle = LineHeightStyle(
    alignment = LineHeightStyle.Alignment.Center,
    trim = LineHeightStyle.Trim.None
)

/**
 * نمط خط الترحيب المنقوش باللون العاجي/الذهبي مع ظل نحت عميق يحاكي شاشات الترحيب الفاخرة في أجهزة iPhone.
 */
val EngravedWelcomeTitleStyle = TextStyle(
    fontFamily = ArefRuqaaFontFamily,
    fontWeight = FontWeight.Bold,
    fontSize = 48.sp,
    lineHeight = 72.sp,
    color = Color(0xFFFFFDF7),
    platformStyle = ZeroClipArabicPlatformStyle,
    lineHeightStyle = RelaxedArabicLineHeightStyle,
    shadow = Shadow(
        color = Color(0xCC021714),
        offset = Offset(0f, 6f),
        blurRadius = 18f
    )
)

val EngravedWelcomeNameStyle = TextStyle(
    fontFamily = ArefRuqaaFontFamily,
    fontWeight = FontWeight.Bold,
    fontSize = 42.sp,
    lineHeight = 64.sp,
    color = Color(0xFFF5E6C4),
    platformStyle = ZeroClipArabicPlatformStyle,
    lineHeightStyle = RelaxedArabicLineHeightStyle,
    shadow = Shadow(
        color = Color(0xCC021714),
        offset = Offset(0f, 5f),
        blurRadius = 16f
    )
)

val EngravedHomeBannerGreetingStyle = TextStyle(
    fontFamily = ArefRuqaaFontFamily,
    fontWeight = FontWeight.Bold,
    fontSize = 25.sp,
    lineHeight = 40.sp,
    color = Color(0xFFFFFDF7),
    platformStyle = ZeroClipArabicPlatformStyle,
    lineHeightStyle = RelaxedArabicLineHeightStyle,
    shadow = Shadow(
        color = Color(0xAA011310),
        offset = Offset(0f, 3f),
        blurRadius = 10f
    )
)

/**
 * نمط عنوان القسم المنقوش بخط عربي أصيل وقوي مع ارتفاع سطر يمنع أي قص للتشكيل.
 */
val EngravedSectionHeaderStyle = TextStyle(
    fontFamily = ArefRuqaaFontFamily,
    fontWeight = FontWeight.Bold,
    fontSize = 24.sp,
    lineHeight = 38.sp,
    platformStyle = ZeroClipArabicPlatformStyle,
    lineHeightStyle = RelaxedArabicLineHeightStyle
)

val EngravedPrayerTitleStyle = TextStyle(
    fontFamily = AmiriFontFamily,
    fontWeight = FontWeight.Bold,
    fontSize = 19.sp,
    lineHeight = 30.sp,
    platformStyle = ZeroClipArabicPlatformStyle,
    lineHeightStyle = RelaxedArabicLineHeightStyle
)

/**
 * نمط طباعي مخصص لنص الحديث النبوي الشريف المشكول بخط أميري مع ارتفاع سطر مريح للقراءة دون قص.
 */
val HadithArabicTextStyle = TextStyle(
    fontFamily = AmiriFontFamily,
    fontWeight = FontWeight.Normal,
    fontSize = 19.sp,
    lineHeight = 36.sp,
    platformStyle = ZeroClipArabicPlatformStyle,
    lineHeightStyle = RelaxedArabicLineHeightStyle
)

val HadithHeaderTextStyle = TextStyle(
    fontFamily = AmiriFontFamily,
    fontWeight = FontWeight.Bold,
    fontSize = 19.sp,
    lineHeight = 30.sp,
    platformStyle = ZeroClipArabicPlatformStyle,
    lineHeightStyle = RelaxedArabicLineHeightStyle
)

val RafiqTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = AmiriFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        lineHeight = 48.sp,
        platformStyle = ZeroClipArabicPlatformStyle,
        lineHeightStyle = RelaxedArabicLineHeightStyle
    ),
    headlineMedium = TextStyle(
        fontFamily = CairoFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 38.sp,
        platformStyle = ZeroClipArabicPlatformStyle
    ),
    headlineSmall = TextStyle(
        fontFamily = CairoFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 34.sp,
        platformStyle = ZeroClipArabicPlatformStyle
    ),
    titleLarge = TextStyle(
        fontFamily = CairoFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 31.sp,
        platformStyle = ZeroClipArabicPlatformStyle
    ),
    titleMedium = TextStyle(
        fontFamily = CairoFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 17.sp,
        lineHeight = 27.sp,
        platformStyle = ZeroClipArabicPlatformStyle
    ),
    titleSmall = TextStyle(
        fontFamily = CairoFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 15.sp,
        lineHeight = 24.sp,
        platformStyle = ZeroClipArabicPlatformStyle
    ),
    bodyLarge = TextStyle(
        fontFamily = CairoFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,
        lineHeight = 26.sp,
        platformStyle = ZeroClipArabicPlatformStyle
    ),
    bodyMedium = TextStyle(
        fontFamily = CairoFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 24.sp,
        platformStyle = ZeroClipArabicPlatformStyle
    ),
    bodySmall = TextStyle(
        fontFamily = CairoFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 20.sp,
        platformStyle = ZeroClipArabicPlatformStyle
    ),
    labelLarge = TextStyle(
        fontFamily = CairoFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
        lineHeight = 21.sp,
        platformStyle = ZeroClipArabicPlatformStyle
    ),
    labelMedium = TextStyle(
        fontFamily = CairoFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 19.sp,
        platformStyle = ZeroClipArabicPlatformStyle
    ),
    labelSmall = TextStyle(
        fontFamily = CairoFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 17.sp,
        platformStyle = ZeroClipArabicPlatformStyle
    )
)
