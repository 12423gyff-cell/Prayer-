package com.example.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.example.R
import com.example.ui.theme.ArefRuqaaFontFamily
import com.example.ui.theme.rafiqColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.util.Locale

/**
 * الخلفية النباتية الزمردية الباهتة والشفافة للتطبيق (Translucent Botanical Watermark Wallpaper):
 * تعرض اللوحة النباتية المائية كخلفية هادئة باهتة وشفافة من الخلف فقط دون التأثير على وضوح النصوص أو تباين البطاقات.
 */
@Composable
fun RafiqBotanicalWatermarkBackground(
    darkTheme: Boolean,
    modifier: Modifier = Modifier
) {
    val baseBg = MaterialTheme.colorScheme.background
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(baseBg)
            .testTag("app_botanical_background")
    ) {
        Image(
            painter = painterResource(R.drawable.img_app_botanical_bg),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alpha = if (darkTheme) 0.16f else 0.24f,
            modifier = Modifier.fillMaxSize()
        )
        // Soft top-to-bottom veil so headers and cards always maintain >= 7:1 WCAG contrast
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            baseBg.copy(alpha = if (darkTheme) 0.72f else 0.62f),
                            baseBg.copy(alpha = if (darkTheme) 0.45f else 0.35f),
                            baseBg.copy(alpha = if (darkTheme) 0.55f else 0.42f)
                        )
                    )
                )
        )
    }
}

@Composable
fun RafiqCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface.copy(alpha = 0.93f),
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = containerColor,
            contentColor = contentColor
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        border = BorderStroke(0.75.dp, MaterialTheme.rafiqColors.goldAccent.copy(alpha = 0.32f))
    ) {
        Column(content = content)
    }
}

/**
 * مكوّن الخط العربي المنقوش بلا قص (Zero-Clipping Engraved Calligraphy):
 * - يضبط includeFontPadding وهامشاً عمودياً إضافياً لمنع قص التشكيل وحروف الرقعة الهابطة والصاعدة.
 * - يدعم الميلان الفني (مثل -6 درجات لشاشة الترحيب بأسلوب iPhone) وتدرج النقش الضوئي أو اللون القاطع عالي التباين.
 */
@Composable
fun EngravedCalligraphyText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle? = null,
    fontFamily: FontFamily = com.example.ui.theme.KhalidArtBoldFontFamily,
    fontSize: TextUnit = 32.sp,
    lineHeight: TextUnit = 50.sp,
    slantDegrees: Float = 0f,
    useGoldenIvoryBrush: Boolean = false,
    solidColor: Color = MaterialTheme.colorScheme.primary,
    primaryColor: Color = solidColor,
    shadowColor: Color = Color(0x40000000),
    textAlign: TextAlign = TextAlign.Start,
    maxLines: Int = Int.MAX_VALUE
) {
    val brush = remember(useGoldenIvoryBrush) {
        if (useGoldenIvoryBrush) {
            Brush.linearGradient(
                colors = listOf(
                    Color(0xFFFFFDF7),
                    Color(0xFFF7E9C8),
                    Color(0xFFE6C88B)
                )
            )
        } else null
    }

    val baseStyle = (style ?: TextStyle(
        fontFamily = fontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = fontSize,
        lineHeight = lineHeight
    )).copy(
        platformStyle = PlatformTextStyle(includeFontPadding = true),
        lineHeightStyle = LineHeightStyle(
            alignment = LineHeightStyle.Alignment.Center,
            trim = LineHeightStyle.Trim.None
        ),
        shadow = Shadow(
            color = shadowColor,
            offset = Offset(0f, 3f),
            blurRadius = 8f
        )
    )

    val finalStyle = if (brush != null) {
        baseStyle.copy(brush = brush)
    } else {
        baseStyle.copy(color = primaryColor)
    }

    Text(
        text = text,
        style = finalStyle,
        textAlign = textAlign,
        maxLines = maxLines,
        modifier = modifier
            .padding(vertical = 3.dp)
            .let { mod ->
                if (slantDegrees != 0f) {
                    mod.graphicsLayer {
                        rotationZ = slantDegrees
                    }
                } else mod
            }
    )
}

/**
 * عداد الثواني المعزول (IsolatedCountdownTicker):
 * يعزل تحديثات كل ثانية داخل هذا المكوّن الورقي الصغير فقط، ويتوقف تلقائياً في الخلفية
 * (repeatOnLifecycle(STARTED)) لضمان ثبات 60/120 FPS ومنع إعادة رسم الشاشة الرئيسية كاملةً كل ثانية.
 */
@Composable
fun IsolatedCountdownTicker(
    targetTimeMillis: Long,
    fallbackText: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    var nowMillis by remember(targetTimeMillis) { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(targetTimeMillis, lifecycleOwner) {
        if (targetTimeMillis <= 0L) return@LaunchedEffect
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (isActive) {
                nowMillis = System.currentTimeMillis()
                delay(1_000L)
            }
        }
    }

    val displayCountdown = remember(targetTimeMillis, nowMillis, fallbackText) {
        if (targetTimeMillis <= 0L) {
            fallbackText
        } else {
            val diffSeconds = ((targetTimeMillis - nowMillis) / 1000L).coerceAtLeast(0L)
            val hours = diffSeconds / 3600L
            val minutes = (diffSeconds % 3600L) / 60L
            val seconds = diffSeconds % 60L
            "%02d:%02d:%02d".format(Locale.US, hours, minutes, seconds)
        }
    }

    Text(
        text = displayCountdown,
        style = style,
        color = color,
        modifier = modifier
    )
}

@DrawableRes
fun prayerCategoryDrawableRes(category: String, prayerId: String = ""): Int = when {
    category == "fard" || prayerId.startsWith("fard_") -> R.drawable.img_icon_fard_mosque
    category == "sunnah_rawatib" || prayerId == "nafilah_duha" -> R.drawable.img_icon_sunnah_rawatib
    category == "nawafil" -> R.drawable.img_icon_nawafil_night
    else -> R.drawable.img_icon_causal_dua
}

@Composable
fun PrayerCategoryCircleBadge(
    category: String,
    prayerId: String = "",
    size: Dp = 44.dp,
    modifier: Modifier = Modifier
) {
    val isFard = category == "fard" || prayerId.startsWith("fard_")
    val isSunnahOrDuha = category == "sunnah_rawatib" || prayerId == "nafilah_duha"
    IslamicMedallionIconBadge(
        icon = prayerIslamicIcon(category, prayerId),
        size = size,
        isHighlighted = isFard,
        useGoldTheme = isSunnahOrDuha,
        modifier = modifier
    )
}

@Composable
fun StatusPillBadge(
    text: String,
    tone: String,
    modifier: Modifier = Modifier
) {
    val ext = MaterialTheme.rafiqColors
    val (bg, fg) = when (tone) {
        "fard_ayn", "fard_kifayah", "primary", "sunnah_muakkadah", "gold" -> ext.goldSoftBg to ext.goldSoftText
        "sunnah_ghayr_muakkadah", "nafilah", "soft" -> ext.softAccentBg to ext.softAccentText
        "disputed", "warning" -> ext.warningBg to ext.warningText
        else -> ext.neutralBadgeBg to ext.neutralBadgeText
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = bg
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = fg,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

fun recordTypeArabicLabel(recordType: String): String = when (recordType) {
    "standalone_prayer" -> "صلاة مستقلة"
    "weekly_obligatory_replacement" -> "فريضة أسبوعية (الجمعة)"
    "prayer_group" -> "مجموعة مرجعية"
    "prostration_worship" -> "عبادة سجود"
    "performance_description" -> "وصف تعليمي"
    "fiqh_concession" -> "رخصة فقهية"
    "disputed_practice" -> "مسألة مختلف فيها"
    else -> "سجل مرجعي"
}
