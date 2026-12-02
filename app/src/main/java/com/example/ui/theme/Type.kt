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
 * خط أوردو الفاخر (Urdu Typesetting — UrdType.ttf & UrdTypeb.ttf):
 * مخصص لكلمة «مرحباً» واسم المستخدم في شاشة الترحيب الافتتاحية، وتحية القائمة الرئيسية،
 * ولنصوص الأحاديث النبوية الشريفة والأدلة الشرعية.
 */
val UrduTypesettingFontFamily = FontFamily(
    Font(R.font.urdu_typesetting_regular, FontWeight.Normal),
    Font(R.font.urdu_typesetting_regular, FontWeight.Medium),
    Font(R.font.urdu_typesetting_bold, FontWeight.SemiBold),
    Font(R.font.urdu_typesetting_bold, FontWeight.Bold)
)

/**
 * خط خالد آرت بولد (Khalid Art Bold — Khalid Art Bold.ttf):
 * الخط الرسمي المعمّم على سائر واجهات التطبيق (القوائم، البطاقات، أسماء الصلوات، الأوقات، الإمساكية، البوصلة، والإعدادات).
 */
val KhalidArtBoldFontFamily = FontFamily(
    Font(R.font.khalid_art_bold, FontWeight.Normal),
    Font(R.font.khalid_art_bold, FontWeight.Medium),
    Font(R.font.khalid_art_bold, FontWeight.SemiBold),
    Font(R.font.khalid_art_bold, FontWeight.Bold)
)

/**
 * مرادفات التوافق المعماري لضمان عمل جميع الشاشات والمكونات بنفس الهوية الطباعية المحدثة:
 * - AmiriFontFamily & ArefRuqaaFontFamily -> UrduTypesettingFontFamily (للترحيب والأحاديث)
 * - CairoFontFamily & TajawalFontFamily & NotoArabicFontFamily -> KhalidArtBoldFontFamily (لسائر التطبيق)
 */
val AmiriFontFamily: FontFamily = UrduTypesettingFontFamily
val ArefRuqaaFontFamily: FontFamily = UrduTypesettingFontFamily
val CairoFontFamily: FontFamily = KhalidArtBoldFontFamily
val TajawalFontFamily: FontFamily = KhalidArtBoldFontFamily
val NotoArabicFontFamily: FontFamily = KhalidArtBoldFontFamily

private val ZeroClipArabicPlatformStyle = PlatformTextStyle(
    includeFontPadding = true
)

private val RelaxedArabicLineHeightStyle = LineHeightStyle(
    alignment = LineHeightStyle.Alignment.Center,
    trim = LineHeightStyle.Trim.None
)

/**
 * نمط خط الترحيب المنقوش («مرحباً») بخط أوردو (Urdu Typesetting) باللون الأبيض النقي الكبير مع ظل نحت عميق.
 */
val EngravedWelcomeTitleStyle = TextStyle(
    fontFamily = UrduTypesettingFontFamily,
    fontWeight = FontWeight.Bold,
    fontSize = 58.sp,
    lineHeight = 88.sp,
    color = Color.White,
    platformStyle = ZeroClipArabicPlatformStyle,
    lineHeightStyle = RelaxedArabicLineHeightStyle,
    shadow = Shadow(
        color = Color(0xCC021714),
        offset = Offset(0f, 6f),
        blurRadius = 18f
    )
)

/**
 * نمط اسم المستخدم في شاشة الترحيب بخط أوردو (Urdu Typesetting) باللون الأبيض النقي الكبير.
 */
val EngravedWelcomeNameStyle = TextStyle(
    fontFamily = UrduTypesettingFontFamily,
    fontWeight = FontWeight.Bold,
    fontSize = 50.sp,
    lineHeight = 76.sp,
    color = Color.White,
    platformStyle = ZeroClipArabicPlatformStyle,
    lineHeightStyle = RelaxedArabicLineHeightStyle,
    shadow = Shadow(
        color = Color(0xCC021714),
        offset = Offset(0f, 5f),
        blurRadius = 16f
    )
)

/**
 * نمط تحية «مرحباً يا [اسم المستخدم]» في ترويسة القائمة الرئيسية بخط أوردو (Urdu Typesetting).
 */
val EngravedHomeBannerGreetingStyle = TextStyle(
    fontFamily = UrduTypesettingFontFamily,
    fontWeight = FontWeight.Bold,
    fontSize = 30.sp,
    lineHeight = 46.sp,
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
 * نمط عنوان القسم المنقوش بخط خالد آرت بولد لسائر شاشات التطبيق مع ارتفاع سطر يمنع أي قص للتشكيل.
 */
val EngravedSectionHeaderStyle = TextStyle(
    fontFamily = KhalidArtBoldFontFamily,
    fontWeight = FontWeight.Bold,
    fontSize = 23.sp,
    lineHeight = 38.sp,
    platformStyle = ZeroClipArabicPlatformStyle,
    lineHeightStyle = RelaxedArabicLineHeightStyle
)

val EngravedPrayerTitleStyle = TextStyle(
    fontFamily = KhalidArtBoldFontFamily,
    fontWeight = FontWeight.Bold,
    fontSize = 18.sp,
    lineHeight = 30.sp,
    platformStyle = ZeroClipArabicPlatformStyle,
    lineHeightStyle = RelaxedArabicLineHeightStyle
)

/**
 * نمط طباعي مخصص لنص الحديث النبوي الشريف المشكول بخط أوردو (Urdu Typesetting) مع ارتفاع سطر مريح للقراءة دون قص.
 */
val HadithArabicTextStyle = TextStyle(
    fontFamily = UrduTypesettingFontFamily,
    fontWeight = FontWeight.Normal,
    fontSize = 24.sp,
    lineHeight = 44.sp,
    platformStyle = ZeroClipArabicPlatformStyle,
    lineHeightStyle = RelaxedArabicLineHeightStyle
)

val HadithHeaderTextStyle = TextStyle(
    fontFamily = KhalidArtBoldFontFamily,
    fontWeight = FontWeight.Bold,
    fontSize = 18.sp,
    lineHeight = 30.sp,
    platformStyle = ZeroClipArabicPlatformStyle,
    lineHeightStyle = RelaxedArabicLineHeightStyle
)

/**
 * نظام الخطوط الشامل لسائر التطبيق المعتمد على خط خالد آرت بولد (Khalid Art Bold).
 */
val RafiqTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = KhalidArtBoldFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 30.sp,
        lineHeight = 46.sp,
        platformStyle = ZeroClipArabicPlatformStyle,
        lineHeightStyle = RelaxedArabicLineHeightStyle
    ),
    headlineMedium = TextStyle(
        fontFamily = KhalidArtBoldFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 25.sp,
        lineHeight = 38.sp,
        platformStyle = ZeroClipArabicPlatformStyle,
        lineHeightStyle = RelaxedArabicLineHeightStyle
    ),
    headlineSmall = TextStyle(
        fontFamily = KhalidArtBoldFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 21.sp,
        lineHeight = 34.sp,
        platformStyle = ZeroClipArabicPlatformStyle,
        lineHeightStyle = RelaxedArabicLineHeightStyle
    ),
    titleLarge = TextStyle(
        fontFamily = KhalidArtBoldFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 19.sp,
        lineHeight = 31.sp,
        platformStyle = ZeroClipArabicPlatformStyle,
        lineHeightStyle = RelaxedArabicLineHeightStyle
    ),
    titleMedium = TextStyle(
        fontFamily = KhalidArtBoldFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 16.sp,
        lineHeight = 27.sp,
        platformStyle = ZeroClipArabicPlatformStyle,
        lineHeightStyle = RelaxedArabicLineHeightStyle
    ),
    titleSmall = TextStyle(
        fontFamily = KhalidArtBoldFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 15.sp,
        lineHeight = 24.sp,
        platformStyle = ZeroClipArabicPlatformStyle,
        lineHeightStyle = RelaxedArabicLineHeightStyle
    ),
    bodyLarge = TextStyle(
        fontFamily = KhalidArtBoldFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,
        lineHeight = 26.sp,
        platformStyle = ZeroClipArabicPlatformStyle,
        lineHeightStyle = RelaxedArabicLineHeightStyle
    ),
    bodyMedium = TextStyle(
        fontFamily = KhalidArtBoldFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 24.sp,
        platformStyle = ZeroClipArabicPlatformStyle,
        lineHeightStyle = RelaxedArabicLineHeightStyle
    ),
    bodySmall = TextStyle(
        fontFamily = KhalidArtBoldFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 20.sp,
        platformStyle = ZeroClipArabicPlatformStyle,
        lineHeightStyle = RelaxedArabicLineHeightStyle
    ),
    labelLarge = TextStyle(
        fontFamily = KhalidArtBoldFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
        lineHeight = 21.sp,
        platformStyle = ZeroClipArabicPlatformStyle,
        lineHeightStyle = RelaxedArabicLineHeightStyle
    ),
    labelMedium = TextStyle(
        fontFamily = KhalidArtBoldFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 19.sp,
        platformStyle = ZeroClipArabicPlatformStyle,
        lineHeightStyle = RelaxedArabicLineHeightStyle
    ),
    labelSmall = TextStyle(
        fontFamily = KhalidArtBoldFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 17.sp,
        platformStyle = ZeroClipArabicPlatformStyle,
        lineHeightStyle = RelaxedArabicLineHeightStyle
    )
)
