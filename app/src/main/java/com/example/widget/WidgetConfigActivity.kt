package com.example.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.RafiqApplication
import com.example.data.settings.UserSettings
import com.example.ui.components.EngravedCalligraphyText
import com.example.ui.components.RafiqCard
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.RafiqTheme
import com.example.ui.theme.rafiqColors
import kotlinx.coroutines.launch
import java.util.TimeZone

/**
 * استوديو تخصيص الأدوات الحي (Live Widget Configuration Studio):
 * - يعمل كشاشة إعدادات داخل التطبيق أو كـ android:configure عند إضافة الأداة على الشاشة الرئيسية.
 * - يعرض معاينة حية مطابقة 100% لناتج WidgetBitmapRenderer (WYSIWYG).
 */
class WidgetConfigActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        // Default cancel result if user backs out while adding a widget
        if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            setResult(Activity.RESULT_CANCELED, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId))
        }

        val app = application as RafiqApplication
        setContent {
            val settings by app.container.settingsRepository.settingsFlow.collectAsState(initial = UserSettings())
            val scope = rememberCoroutineScope()

            RafiqTheme(darkTheme = settings.darkThemeEnabled) {
                WidgetConfigStudioContent(
                    appWidgetId = appWidgetId,
                    settings = settings,
                    onSaveHijriOffset = { offset ->
                        scope.launch {
                            app.container.settingsRepository.setHijriAdjustmentDays(offset)
                            WidgetUpdateHelper.updateAllWidgets(this@WidgetConfigActivity)
                        }
                    },
                    onSaveAndApply = { config ->
                        val store = WidgetConfigStore(this@WidgetConfigActivity)
                        if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                            store.saveForWidget(appWidgetId, config)
                        } else {
                            store.saveGlobal(config)
                        }
                        WidgetUpdateHelper.updateAllWidgets(this@WidgetConfigActivity)
                        if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                            val resultValue = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                            setResult(Activity.RESULT_OK, resultValue)
                        }
                        finish()
                    },
                    onNavigateBack = { finish() }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WidgetConfigStudioContent(
    appWidgetId: Int,
    settings: UserSettings,
    onSaveHijriOffset: (Int) -> Unit,
    onSaveAndApply: (WidgetVisualConfig) -> Unit,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val ext = MaterialTheme.rafiqColors
    val store = remember { WidgetConfigStore(context) }
    var config by remember {
        mutableStateOf(
            if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) store.loadForWidget(appWidgetId)
            else store.loadGlobal()
        )
    }
    var previewTab by remember { mutableIntStateOf(0) } // 0 = Flagship, 1 = Prayer Times, 2 = Qibla, 3 = Dhikr, 4 = Milestone
    var hijriOffset by remember(settings.hijriAdjustmentDays) { mutableIntStateOf(settings.hijriAdjustmentDays) }

    val previewBitmap: Bitmap = remember(config, previewTab, settings, hijriOffset) {
        val app = context.applicationContext as? RafiqApplication
        val engine = app?.container?.prayerTimeEngine ?: com.example.domain.PrayerTimeEngine()
        val now = System.currentTimeMillis()
        val tz = TimeZone.getTimeZone(settings.timeZoneId)
        val today = engine.calculateForMillis(
            epochMillis = now,
            latitude = settings.latitude,
            longitude = settings.longitude,
            timeZone = tz,
            method = settings.calculationMethod,
            madhhab = settings.asrMadhhab,
            adjustments = settings.adjustments,
            highLatitudeRule = settings.highLatitudeRule,
            ramadanIshaPlus30 = settings.ramadanIshaPlus30,
            ishraqOffsetMinutes = settings.ishraqOffsetMinutes,
            locationId = settings.cityId
        )
        val tomorrow = engine.calculateNextLocalDaySchedule(
            epochMillis = now,
            latitude = settings.latitude,
            longitude = settings.longitude,
            timeZone = tz,
            method = settings.calculationMethod,
            madhhab = settings.asrMadhhab,
            adjustments = settings.adjustments,
            highLatitudeRule = settings.highLatitudeRule,
            ramadanIshaPlus30 = settings.ramadanIshaPlus30,
            ishraqOffsetMinutes = settings.ishraqOffsetMinutes,
            locationId = settings.cityId
        )
        val nextPrayer = engine.resolveNextPrayer(now, today, tomorrow)
        val palette = WidgetPalette.resolve(config.themeMode, context, now, today)
        when (previewTab) {
            1 -> WidgetBitmapRenderer.renderPrayerTimesWidget(
                context, 920, 460, config, palette, now, settings.cityName, today, nextPrayer, tz, settings.use24HourFormat, engine
            )
            2 -> WidgetBitmapRenderer.renderQiblaWidget(
                context, 520, config, palette, settings.cityName, engine.calculateQiblaDirection(settings.latitude, settings.longitude)
            )
            3 -> WidgetBitmapRenderer.renderDhikrAudioWidget(
                context, 920, 240, config, palette, "اللَّهُمَّ صَلِّ وَسَلِّمْ عَلَى نَبِيِّنَا مُحَمَّدٍ ﷺ", "الصلاة على النبي ﷺ"
            )
            4 -> {
                val m = com.example.domain.HijriFastingEngine.buildAnnualHijriMilestones(now, tz, hijriOffset).first()
                WidgetBitmapRenderer.renderHijriMilestoneWidget(context, 520, config, palette, m)
            }
            else -> WidgetBitmapRenderer.renderFlagshipHijriWheel(
                context, 940, 480, config, palette, now, tz, hijriOffset, settings.use24HourFormat,
                settings.fastingMonThuEnabled, settings.fastingWhiteDaysEnabled, settings.fastingSeasonalEnabled,
                nextPrayer, engine
            )
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "header") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onNavigateBack,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("widget_studio_back_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "رجوع")
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        EngravedCalligraphyText(
                            text = "استوديو أدوات الشاشة الرئيسية",
                            fontSize = 22.sp,
                            lineHeight = 36.sp,
                            solidColor = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Live Preview Stage (exact true aspect ratio per widget)
                item(key = "live_preview") {
                    val isDarkStage = config.themeMode in setOf(
                        WidgetThemeMode.NIGHT_OBSIDIAN,
                        WidgetThemeMode.EMERALD_NIGHT,
                        WidgetThemeMode.GLASS_DARK
                    )
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(24.dp),
                        color = if (isDarkStage) Color(0xFF1F2624) else Color(0xFFE7E2D7),
                        border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.35f))
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                listOf(
                                    0 to "الهجري والبكرة",
                                    1 to "المواقيت",
                                    2 to "القبلة",
                                    3 to "الذكر الصوتي",
                                    4 to "الموسم"
                                ).forEach { (idx, label) ->
                                    FilterChip(
                                        selected = previewTab == idx,
                                        onClick = { previewTab = idx },
                                        label = { Text(label, fontSize = 11.sp) }
                                    )
                                }
                            }
                            Image(
                                bitmap = previewBitmap.asImageBitmap(),
                                contentDescription = "معاينة حية للأداة",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .widthIn(max = if (previewTab == 2 || previewTab == 4) 200.dp else 440.dp)
                                    .fillMaxWidth()
                                    .height(
                                        when (previewTab) {
                                            2, 4 -> 188.dp
                                            3 -> 96.dp
                                            else -> 186.dp
                                        }
                                    )
                                    .testTag("widget_live_preview_image")
                            )
                            Text(
                                text = "للتعديل لاحقاً: افتح هذا الاستوديو من الإعدادات أو اضغط مطوّلاً على الأداة",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isDarkStage) Color(0xFFC9C3B4) else Color(0xFF5A564D)
                            )
                        }
                    }
                }

                // Theme Picker
                item(key = "theme_picker") {
                    RafiqCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("ثيم الأداة", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                WidgetThemeMode.entries.forEach { mode ->
                                    FilterChip(
                                        selected = config.themeMode == mode,
                                        onClick = { config = config.copy(themeMode = mode) },
                                        label = { Text(mode.labelAr, fontSize = 12.sp) },
                                        modifier = Modifier.testTag("widget_theme_${mode.id}"),
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = ext.goldSoftBg,
                                            selectedLabelColor = ext.goldSoftText
                                        )
                                    )
                                }
                            }
                        }
                    }
                }

                // Font & Numerals Picker (each chip previews its own real font!)
                item(key = "font_picker") {
                    RafiqCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("خطوط التطبيق المدمجة", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                WidgetFontChoice.entries.forEach { f ->
                                    val previewFamily = remember(f) {
                                        androidx.compose.ui.text.font.FontFamily(
                                            androidx.compose.ui.text.font.Font(f.textFontRes, FontWeight.Bold)
                                        )
                                    }
                                    val chipSize = if (f.textFontRes == com.example.R.font.urdu_typesetting_bold) 15.sp else 12.sp
                                    FilterChip(
                                        selected = config.fontChoice == f,
                                        onClick = { config = config.copy(fontChoice = f) },
                                        label = {
                                            Text(
                                                text = f.labelAr,
                                                fontFamily = previewFamily,
                                                fontSize = chipSize
                                            )
                                        },
                                        modifier = Modifier.testTag("widget_font_${f.id}"),
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = ext.goldSoftBg,
                                            selectedLabelColor = ext.goldSoftText
                                        )
                                    )
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Text("الأرقام وتنسيق الساعة", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                WidgetNumeralStyle.entries.forEach { num ->
                                    FilterChip(
                                        selected = config.numeralStyle == num,
                                        onClick = { config = config.copy(numeralStyle = num) },
                                        label = { Text(num.labelAr, fontSize = 12.sp) }
                                    )
                                }
                                FilterChip(
                                    selected = config.use24HourOverride == false,
                                    onClick = { config = config.copy(use24HourOverride = false) },
                                    label = { Text("12 ساعة", fontSize = 12.sp) }
                                )
                                FilterChip(
                                    selected = config.use24HourOverride == true,
                                    onClick = { config = config.copy(use24HourOverride = true) },
                                    label = { Text("24 ساعة", fontSize = 12.sp) }
                                )
                            }
                        }
                    }
                }

                // Sliders & Switches
                item(key = "scales_and_toggles") {
                    RafiqCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("حجم الساعة", style = MaterialTheme.typography.labelLarge, color = ext.textPrimary)
                            Slider(
                                value = config.clockSizeScale,
                                onValueChange = { config = config.copy(clockSizeScale = it) },
                                valueRange = 0.80f..1.20f,
                                colors = SliderDefaults.colors(thumbColor = GoldAccent, activeTrackColor = GoldAccent)
                            )
                            Text("حجم التاريخ الهجري", style = MaterialTheme.typography.labelLarge, color = ext.textPrimary)
                            Slider(
                                value = config.hijriSizeScale,
                                onValueChange = { config = config.copy(hijriSizeScale = it) },
                                valueRange = 0.80f..1.20f,
                                colors = SliderDefaults.colors(thumbColor = GoldAccent, activeTrackColor = GoldAccent)
                            )
                            Text("شفافية الخلفية", style = MaterialTheme.typography.labelLarge, color = ext.textPrimary)
                            Slider(
                                value = config.backgroundOpacity,
                                onValueChange = { config = config.copy(backgroundOpacity = it) },
                                valueRange = 0.35f..1.0f,
                                colors = SliderDefaults.colors(thumbColor = MaterialTheme.colorScheme.primary)
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            StudioToggle("إظهار شريط الصلاة القادمة", config.showNextPrayerBar) {
                                config = config.copy(showNextPrayerBar = it)
                            }
                            StudioToggle("إظهار التاريخ الميلادي", config.showGregorianDate) {
                                config = config.copy(showGregorianDate = it)
                            }
                            StudioToggle("إظهار شارة الصيام على البكرة", config.showFastingBadge) {
                                config = config.copy(showFastingBadge = it)
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("معايرة التاريخ الهجري (±2 يوم)", style = MaterialTheme.typography.bodyMedium, color = ext.textPrimary)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = {
                                            val next = (hijriOffset - 1).coerceIn(-2, 2)
                                            hijriOffset = next
                                            onSaveHijriOffset(next)
                                        },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) { Icon(Icons.Filled.Remove, contentDescription = "إنقاص يوم") }
                                    Text(if (hijriOffset >= 0) "+$hijriOffset" else "$hijriOffset", style = MaterialTheme.typography.titleMedium)
                                    IconButton(
                                        onClick = {
                                            val next = (hijriOffset + 1).coerceIn(-2, 2)
                                            hijriOffset = next
                                            onSaveHijriOffset(next)
                                        },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) { Icon(Icons.Filled.Add, contentDescription = "زيادة يوم") }
                                }
                            }
                        }
                    }
                }

                // Save CTA
                item(key = "save_cta") {
                    Button(
                        onClick = { onSaveAndApply(config) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("widget_save_apply_button"),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    ) {
                        Icon(Icons.Filled.Check, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("حفظ وتطبيق على الأدوات", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioToggle(title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(title, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.rafiqColors.textPrimary)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
