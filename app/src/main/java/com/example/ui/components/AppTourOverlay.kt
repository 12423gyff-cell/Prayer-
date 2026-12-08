package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.RafiqRoutes
import com.example.ui.screens.SettingsSubPage
import kotlin.math.roundToInt

data class AppTourStep(
    val id: String,
    val titleAr: String,
    val descriptionAr: String,
    val route: String,
    val settingsSubPage: SettingsSubPage? = null,
    val anchorId: String
)

val APP_TOUR_STEPS: List<AppTourStep> = listOf(
    AppTourStep(
        id = "welcome_banner",
        titleAr = "بطاقة الترحيب والموقع الشخصي",
        descriptionAr = "يظهر هنا ترحيبك الشخصي باسمك؛ وبالضغط على البطاقة يمكنك ضبط مدينتك أو تحديد موقعك الدقيق عبر GPS.",
        route = RafiqRoutes.HOME,
        anchorId = TourAnchorIds.HOME_WELCOME_BANNER
    ),
    AppTourStep(
        id = "next_prayer_card",
        titleAr = "الصلاة القادمة والعد التنازلي الحي",
        descriptionAr = "تعرض الصلاة القادمة ووقت دخولها والوقت المتبقي لحظة بلحظة؛ اضغط عليها لفتح تفاصيل الصلاة وفضلها وعدد ركعاتها.",
        route = RafiqRoutes.HOME,
        anchorId = TourAnchorIds.HOME_NEXT_PRAYER
    ),
    AppTourStep(
        id = "quick_tools",
        titleAr = "بوصلة القبلة والمؤقت الهجري",
        descriptionAr = "وصول مباشر لبوصلة القبلة التفاعلية، وإمساكية الشهر وتذكير صيام الإثنين والخميس والأيام البيض.",
        route = RafiqRoutes.HOME,
        anchorId = TourAnchorIds.HOME_QUICK_TOOLS
    ),
    AppTourStep(
        id = "today_prayers",
        titleAr = "مواقيت الصلوات الخمس والتحكم بالجرس",
        descriptionAr = "تابع صلوات اليوم كاملةً، وفعّل أو أوقف الأذان لكل صلاة بضغطة واحدة على أيقونة الجرس.",
        route = RafiqRoutes.HOME,
        anchorId = TourAnchorIds.HOME_TODAY_PRAYERS
    ),
    AppTourStep(
        id = "my_list",
        titleAr = "قائمتي للسنن الرواتب والأوراد",
        descriptionAr = "هنا تجمع الفروض والسنن التي تحافظ عليها يومياً مع التحكم السريع بتذكير كل صلاة في وقتها.",
        route = RafiqRoutes.MY_LIST,
        anchorId = TourAnchorIds.MY_LIST_HEADER
    ),
    AppTourStep(
        id = "prayer_library",
        titleAr = "مكتبة الصلوات الشرعية الشاملة",
        descriptionAr = "ابحث عن أي صلاة أو نافلة مثل الضحى والوتر وقيام الليل، وتعرّف على حكمها الشرعي ووقتها وأضفها لقائمتك.",
        route = RafiqRoutes.LIBRARY,
        anchorId = TourAnchorIds.LIBRARY_SEARCH
    ),
    AppTourStep(
        id = "settings_hub",
        titleAr = "مركز الإعدادات الشامل",
        descriptionAr = "بوابة واحدة منظمة للتحكم في صوت الأذان، طريقة الحساب والمذهب، الإقامة، التذكير الصوتي، والوضع الليلي.",
        route = RafiqRoutes.SETTINGS,
        settingsSubPage = SettingsSubPage.HUB,
        anchorId = TourAnchorIds.NAV_SETTINGS
    ),
    AppTourStep(
        id = "settings_adhan",
        titleAr = "أصوات الأذان والمؤذنين",
        descriptionAr = "اختر صوت المؤذن المفضل لديك أو استورد ملف أذان من جهازك، وتحكم في الإعلان الصوتي ودعاء ما بعد الأذان.",
        route = RafiqRoutes.SETTINGS,
        settingsSubPage = SettingsSubPage.HUB,
        anchorId = TourAnchorIds.SETTINGS_ADHAN
    ),
    AppTourStep(
        id = "settings_voice_reminders_row",
        titleAr = "التذكير الصوتي الذكي وفتح القفل",
        descriptionAr = "يُسمعك الصلاة على النبي ﷺ والأذكار القصيرة دورياً أو عند فتح شاشة القفل، مع حماية تلقائية لأوقات الصلاة والهدوء الليلي.",
        route = RafiqRoutes.SETTINGS,
        settingsSubPage = SettingsSubPage.HUB,
        anchorId = TourAnchorIds.SETTINGS_VOICE_REMINDERS
    ),
    AppTourStep(
        id = "settings_voice_keeper",
        titleAr = "الحارس الخلفي الخفيف لدقة التذكيرات",
        descriptionAr = "تفعيل الحارس الخلفي الخفيف يضمن وصول التذكيرات بوقتها بالضبط وتشغيل الصلاة على النبي ﷺ عند فتح القفل بفاصل دقيقتين.",
        route = RafiqRoutes.SETTINGS,
        settingsSubPage = SettingsSubPage.VOICE_REMINDERS,
        anchorId = TourAnchorIds.SETTINGS_VOICE_REMINDERS
    ),
    AppTourStep(
        id = "settings_health",
        titleAr = "لوحة فحص التنبيهات والأذونات",
        descriptionAr = "تحقق من جاهزية الإشعارات والمنبهات الدقيقة واستثناء البطارية، وجرّب منبه الأذان الكامل بضغطة واحدة.",
        route = RafiqRoutes.SETTINGS,
        settingsSubPage = SettingsSubPage.HUB,
        anchorId = TourAnchorIds.SETTINGS_HEALTH
    ),
    AppTourStep(
        id = "tour_complete",
        titleAr = "أنت الآن جاهز بالكامل!",
        descriptionAr = "يمكنك إعادة هذه الجولة الإرشادية في أي وقت من «الإعدادات ← المظهر والترحيب وعن التطبيق». تقبّل الله طاعتك!",
        route = RafiqRoutes.HOME,
        anchorId = TourAnchorIds.HOME_NEXT_PRAYER
    )
)

@Composable
fun AppTourOverlay(
    currentStepIndex: Int,
    anchorRegistry: TourAnchorRegistry,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier
) {
    val safeIndex = currentStepIndex.coerceIn(0, APP_TOUR_STEPS.lastIndex)
    val step = APP_TOUR_STEPS[safeIndex]
    val isLastStep = safeIndex == APP_TOUR_STEPS.lastIndex
    val rawAnchor = anchorRegistry.getBounds(step.anchorId)

    BackHandler(enabled = true) {
        if (safeIndex > 0) onPrevious() else onSkip()
    }

    val infiniteTransition = rememberInfiniteTransition(label = "tourPulse")
    val arrowBouncePx by infiniteTransition.animateFloat(
        initialValue = -5f,
        targetValue = 5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 700, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "tourArrowBounce"
    )
    val glowAlpha by infiniteTransition.animateFloat(
        initialValue = 0.55f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "tourGlowAlpha"
    )

    val blockingInteraction = remember { MutableInteractionSource() }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .clickable(
                interactionSource = blockingInteraction,
                indication = null,
                onClick = {}
            )
            .testTag("app_tour_overlay")
    ) {
        val density = LocalDensity.current
        val rootWidthPx = with(density) { maxWidth.toPx() }
        val rootHeightPx = with(density) { maxHeight.toPx() }
        val spotlightPadPx = with(density) { 8.dp.toPx() }

        val spotlightRect: Rect? = rawAnchor?.let { rect ->
            val clampedTop = (rect.top - spotlightPadPx).coerceIn(0f, rootHeightPx)
            val clampedBottom = (rect.bottom + spotlightPadPx).coerceIn(0f, rootHeightPx)
            val clampedLeft = (rect.left - spotlightPadPx).coerceIn(0f, rootWidthPx)
            val clampedRight = (rect.right + spotlightPadPx).coerceIn(0f, rootWidthPx)
            if (clampedRight - clampedLeft > 16f && clampedBottom - clampedTop > 16f) {
                Rect(clampedLeft, clampedTop, clampedRight, clampedBottom)
            } else null
        }

        // Decide whether to place the tooltip card below or above the highlighted element
        val placeCardBelow = when {
            spotlightRect == null -> true
            spotlightRect.bottom < rootHeightPx * 0.56f -> true
            spotlightRect.top > rootHeightPx * 0.44f -> false
            else -> spotlightRect.center.y < rootHeightPx * 0.5f
        }

        // Dark translucent scrim + glowing golden spotlight cutout + animated directional golden arrow
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        ) {
            drawRect(color = Color(0xB8031A15))

            if (spotlightRect != null) {
                val radius = CornerRadius(18.dp.toPx(), 18.dp.toPx())
                // Punch transparent spotlight hole
                drawRoundRect(
                    color = Color.Transparent,
                    topLeft = Offset(spotlightRect.left, spotlightRect.top),
                    size = Size(spotlightRect.width, spotlightRect.height),
                    cornerRadius = radius,
                    blendMode = BlendMode.Clear
                )
                // Glowing golden border around spotlight
                drawRoundRect(
                    color = GoldOrnamentBright.copy(alpha = glowAlpha),
                    topLeft = Offset(spotlightRect.left, spotlightRect.top),
                    size = Size(spotlightRect.width, spotlightRect.height),
                    cornerRadius = radius,
                    style = Stroke(width = 2.6.dp.toPx())
                )

                // Directional golden arrow pointing directly at the highlighted target
                val arrowX = spotlightRect.center.x.coerceIn(size.width * 0.16f, size.width * 0.84f)
                val arrowLen = 28.dp.toPx()
                val arrowHead = 10.dp.toPx()
                val stroke = Stroke(
                    width = 3.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )

                if (placeCardBelow) {
                    // Card is below target -> arrow points UP toward target bottom edge
                    val tipY = (spotlightRect.bottom + 8.dp.toPx() + arrowBouncePx)
                        .coerceIn(16f, size.height - 80f)
                    val tailY = tipY + arrowLen
                    drawLine(
                        color = GoldOrnamentBright,
                        start = Offset(arrowX, tailY),
                        end = Offset(arrowX, tipY),
                        strokeWidth = 3.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    val headPath = Path().apply {
                        moveTo(arrowX - arrowHead, tipY + arrowHead)
                        lineTo(arrowX, tipY)
                        lineTo(arrowX + arrowHead, tipY + arrowHead)
                    }
                    drawPath(path = headPath, color = GoldOrnamentBright, style = stroke)
                } else {
                    // Card is above target -> arrow points DOWN toward target top edge
                    val tipY = (spotlightRect.top - 8.dp.toPx() + arrowBouncePx)
                        .coerceIn(80f, size.height - 16f)
                    val tailY = tipY - arrowLen
                    drawLine(
                        color = GoldOrnamentBright,
                        start = Offset(arrowX, tailY),
                        end = Offset(arrowX, tipY),
                        strokeWidth = 3.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    val headPath = Path().apply {
                        moveTo(arrowX - arrowHead, tipY - arrowHead)
                        lineTo(arrowX, tipY)
                        lineTo(arrowX + arrowHead, tipY - arrowHead)
                    }
                    drawPath(path = headPath, color = GoldOrnamentBright, style = stroke)
                }
            }
        }

        // Positioned Tooltip Card
        val cardAlignment = when {
            spotlightRect == null -> Alignment.Center
            placeCardBelow -> Alignment.BottomCenter
            else -> Alignment.TopCenter
        }

        val dynamicTopOffsetPx = if (spotlightRect != null && placeCardBelow) {
            (spotlightRect.bottom + with(density) { 42.dp.toPx() })
                .coerceAtMost(rootHeightPx * 0.60f)
                .roundToInt()
        } else 0

        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 18.dp, vertical = 18.dp),
            contentAlignment = if (spotlightRect != null && placeCardBelow) Alignment.TopCenter else cardAlignment
        ) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = Color(0xFFFAF9F4),
                border = BorderStroke(1.6.dp, GoldOrnamentMid),
                shadowElevation = 12.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 420.dp)
                    .let { mod ->
                        if (spotlightRect != null && placeCardBelow) {
                            mod.offset { IntOffset(0, dynamicTopOffsetPx.coerceAtLeast(0)) }
                        } else mod
                    }
                    .testTag("app_tour_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Header row: Golden icon + Step counter badge + Skip button
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                tint = GoldOrnamentMid,
                                modifier = Modifier.size(18.dp)
                            )
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color(0xFFE6F1ED)
                            ) {
                                Text(
                                    text = "دليل الاستخدام • ${safeIndex + 1} / ${APP_TOUR_STEPS.size}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        color = EmeraldRichMid
                                    ),
                                    modifier = Modifier
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                        .testTag("tour_step_counter")
                                )
                            }
                        }

                        TextButton(
                            onClick = onSkip,
                            modifier = Modifier.testTag("tour_skip_button")
                        ) {
                            Text(
                                text = "تخطي",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF566B64)
                                )
                            )
                        }
                    }

                    // Progress bar
                    LinearProgressIndicator(
                        progress = { (safeIndex + 1).toFloat() / APP_TOUR_STEPS.size.toFloat() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = GoldOrnamentMid,
                        trackColor = Color(0xFFE5EAE7)
                    )

                    // Title & clear Arabic description
                    Text(
                        text = step.titleAr,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        ),
                        color = EmeraldRichMid,
                        modifier = Modifier.testTag("tour_step_title")
                    )

                    Text(
                        text = step.descriptionAr,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 14.sp,
                            lineHeight = 23.sp
                        ),
                        color = Color(0xFF1F2B27),
                        modifier = Modifier.testTag("tour_step_description")
                    )

                    Spacer(modifier = Modifier.height(2.dp))

                    // Action buttons: Previous (optional) + Continue/Finish
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (safeIndex > 0) {
                            TextButton(
                                onClick = onPrevious,
                                modifier = Modifier.testTag("tour_prev_button")
                            ) {
                                Text(
                                    text = "السابق",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = FontWeight.Bold,
                                        color = EmeraldRichMid
                                    )
                                )
                            }
                        } else {
                            Spacer(modifier = Modifier.width(8.dp))
                        }

                        Button(
                            onClick = onNext,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EmeraldRichMid,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .height(46.dp)
                                .testTag("tour_next_button")
                        ) {
                            Text(
                                text = if (isLastStep) "ابدأ الاستخدام" else "استمرار",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp
                                ),
                                modifier = Modifier.padding(horizontal = 10.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
