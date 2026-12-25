package com.example.widget

import android.content.Context
import android.content.SharedPreferences
import androidx.annotation.FontRes
import com.example.R

enum class WidgetThemeMode(val id: String, val labelAr: String) {
    AUTO("AUTO", "تلقائي (ليلي/نهاري)"),
    DAY_IVORY("DAY_IVORY", "عاجي دافئ"),
    NIGHT_OBSIDIAN("NIGHT_OBSIDIAN", "سبجي ليلي"),
    EMERALD_DAY("EMERALD_DAY", "زمردي فاتح"),
    EMERALD_NIGHT("EMERALD_NIGHT", "زمردي ليلي"),
    GLASS_LIGHT("GLASS_LIGHT", "زجاجي فاتح"),
    GLASS_DARK("GLASS_DARK", "زجاجي داكن");

    companion object {
        fun fromId(id: String?): WidgetThemeMode =
            entries.firstOrNull { it.id == id } ?: AUTO
    }
}

enum class WidgetFontChoice(
    val id: String,
    val labelAr: String,
    @FontRes val textFontRes: Int,
    @FontRes val numericFontRes: Int
) {
    DUAL_SIGNATURE(
        id = "DUAL_SIGNATURE",
        labelAr = "الثنائي الأصلي (أوردو + خالد آرت)",
        textFontRes = R.font.urdu_typesetting_bold,
        numericFontRes = R.font.khalid_art_bold
    ),
    URDU(
        id = "URDU",
        labelAr = "أوردو الفاخر",
        textFontRes = R.font.urdu_typesetting_bold,
        numericFontRes = R.font.urdu_typesetting_bold
    ),
    KHALID(
        id = "KHALID",
        labelAr = "خالد آرت بولد",
        textFontRes = R.font.khalid_art_bold,
        numericFontRes = R.font.khalid_art_bold
    ),
    NASKH(
        id = "NASKH",
        labelAr = "خط النسخ (Amiri)",
        textFontRes = R.font.amiri,
        numericFontRes = R.font.khalid_art_bold
    ),
    RUQAA(
        id = "RUQAA",
        labelAr = "خط الرقعة (Aref Ruqaa)",
        textFontRes = R.font.aref_ruqaa,
        numericFontRes = R.font.khalid_art_bold
    );

    @get:FontRes
    val fontRes: Int get() = textFontRes

    companion object {
        fun fromId(id: String?): WidgetFontChoice =
            entries.firstOrNull { it.id == id } ?: DUAL_SIGNATURE
    }
}

enum class WidgetNumeralStyle(val id: String, val labelAr: String, val isArabicIndic: Boolean) {
    ARABIC_INDIC("ARABIC_INDIC", "عربية (١٢:٣٤)", true),
    WESTERN("WESTERN", "إنجليزية (12:34)", false);

    companion object {
        fun fromId(id: String?): WidgetNumeralStyle =
            entries.firstOrNull { it.id == id } ?: ARABIC_INDIC
    }
}

data class WidgetVisualConfig(
    val themeMode: WidgetThemeMode = WidgetThemeMode.DAY_IVORY,
    val fontChoice: WidgetFontChoice = WidgetFontChoice.DUAL_SIGNATURE,
    val numeralStyle: WidgetNumeralStyle = WidgetNumeralStyle.ARABIC_INDIC,
    val use24HourOverride: Boolean? = null,
    val clockSizeScale: Float = 1.0f,
    val hijriSizeScale: Float = 1.0f,
    val backgroundOpacity: Float = 1.0f,
    val showNextPrayerBar: Boolean = true,
    val showGregorianDate: Boolean = true,
    val showFastingBadge: Boolean = true,
    val wheelDayOffset: Int = 0
)

/**
 * مخزن سريع ومتزامن (SharedPreferences) لإعدادات أدوات الشاشة الرئيسية (Widgets)
 * يدعم الإعدادات العامة والتخصيص المستقل لكل أداة عبر `appWidgetId`.
 */
class WidgetConfigStore(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).also { p ->
            if (p.getInt(KEY_SCHEMA_VERSION, 1) < CURRENT_SCHEMA_VERSION) {
                p.edit()
                    .putString("global_font", WidgetFontChoice.DUAL_SIGNATURE.id)
                    .putInt(KEY_SCHEMA_VERSION, CURRENT_SCHEMA_VERSION)
                    .apply()
            }
        }

    fun loadGlobal(): WidgetVisualConfig = readConfig(prefix = "global_")

    fun saveGlobal(config: WidgetVisualConfig) {
        writeConfig(prefix = "global_", config = config)
    }

    fun loadForWidget(appWidgetId: Int): WidgetVisualConfig {
        val hasCustom = prefs.getBoolean("w_${appWidgetId}_customized", false)
        val base = if (hasCustom) readConfig("w_${appWidgetId}_") else loadGlobal()
        val offset = prefs.getInt("w_${appWidgetId}_wheel_offset", 0).coerceIn(-30, 30)
        return base.copy(wheelDayOffset = offset)
    }

    fun saveForWidget(appWidgetId: Int, config: WidgetVisualConfig) {
        prefs.edit().putBoolean("w_${appWidgetId}_customized", true).apply()
        writeConfig(prefix = "w_${appWidgetId}_", config = config)
        prefs.edit().putInt("w_${appWidgetId}_wheel_offset", config.wheelDayOffset.coerceIn(-30, 30)).apply()
    }

    fun stepWheelDayOffset(appWidgetId: Int, delta: Int): Int {
        val key = "w_${appWidgetId}_wheel_offset"
        val next = (prefs.getInt(key, 0) + delta).coerceIn(-30, 30)
        prefs.edit().putInt(key, next).apply()
        return next
    }

    fun resetWheelDayOffset(appWidgetId: Int) {
        prefs.edit().putInt("w_${appWidgetId}_wheel_offset", 0).apply()
    }

    fun deleteForWidget(appWidgetId: Int) {
        val editor = prefs.edit()
        val prefix = "w_${appWidgetId}_"
        prefs.all.keys.filter { it.startsWith(prefix) }.forEach { editor.remove(it) }
        editor.apply()
    }

    private fun readConfig(prefix: String): WidgetVisualConfig {
        val use24Raw = prefs.getInt("${prefix}use_24h", -1)
        return WidgetVisualConfig(
            themeMode = WidgetThemeMode.fromId(prefs.getString("${prefix}theme", WidgetThemeMode.DAY_IVORY.id)),
            fontChoice = WidgetFontChoice.fromId(prefs.getString("${prefix}font", WidgetFontChoice.DUAL_SIGNATURE.id)),
            numeralStyle = WidgetNumeralStyle.fromId(prefs.getString("${prefix}numerals", WidgetNumeralStyle.ARABIC_INDIC.id)),
            use24HourOverride = when (use24Raw) {
                0 -> false
                1 -> true
                else -> null
            },
            clockSizeScale = prefs.getFloat("${prefix}clock_scale", 1.0f).coerceIn(0.80f, 1.25f),
            hijriSizeScale = prefs.getFloat("${prefix}hijri_scale", 1.0f).coerceIn(0.80f, 1.25f),
            backgroundOpacity = prefs.getFloat("${prefix}opacity", 1.0f).coerceIn(0.35f, 1.0f),
            showNextPrayerBar = prefs.getBoolean("${prefix}show_next_prayer", true),
            showGregorianDate = prefs.getBoolean("${prefix}show_gregorian", true),
            showFastingBadge = prefs.getBoolean("${prefix}show_fasting_badge", true),
            wheelDayOffset = 0
        )
    }

    private fun writeConfig(prefix: String, config: WidgetVisualConfig) {
        prefs.edit()
            .putString("${prefix}theme", config.themeMode.id)
            .putString("${prefix}font", config.fontChoice.id)
            .putString("${prefix}numerals", config.numeralStyle.id)
            .putInt(
                "${prefix}use_24h",
                when (config.use24HourOverride) {
                    false -> 0
                    true -> 1
                    null -> -1
                }
            )
            .putFloat("${prefix}clock_scale", config.clockSizeScale.coerceIn(0.80f, 1.25f))
            .putFloat("${prefix}hijri_scale", config.hijriSizeScale.coerceIn(0.80f, 1.25f))
            .putFloat("${prefix}opacity", config.backgroundOpacity.coerceIn(0.35f, 1.0f))
            .putBoolean("${prefix}show_next_prayer", config.showNextPrayerBar)
            .putBoolean("${prefix}show_gregorian", config.showGregorianDate)
            .putBoolean("${prefix}show_fasting_badge", config.showFastingBadge)
            .putInt(KEY_SCHEMA_VERSION, CURRENT_SCHEMA_VERSION)
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "rafiq_widget_config"
        private const val KEY_SCHEMA_VERSION = "config_schema_version"
        private const val CURRENT_SCHEMA_VERSION = 2
    }
}
