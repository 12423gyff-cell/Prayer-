package com.example.widget

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import com.example.domain.DailyPrayerSchedule

/**
 * لوحة ألوان الأدوات الفاخرة المستوحاة مباشرةً من دليل التصميم المرجعي (عاجي دافئ / سبجي ليلي / ذهبي عتيق)
 * مدمجةً مع الهوية الزمردية الحقيقية للتطبيق (#185A4E / #0B1815 / #C4A46B / #D8B878).
 */
data class WidgetPalette(
    val bgStart: Int,
    val bgEnd: Int,
    val borderStroke: Int,
    val accentGold: Int,
    val accentGoldSoft: Int,
    val accentEmerald: Int,
    val inkPrimary: Int,
    val inkSecondary: Int,
    val inkMuted: Int,
    val focalPillFill: Int,
    val focalPillBorder: Int,
    val focalGlow: Int,
    val badgeFill: Int,
    val badgeBorder: Int,
    val badgeText: Int,
    val bottomBarFill: Int,
    val bottomBarBorder: Int,
    val dividerColor: Int,
    val latticeColor: Int,
    val innerHairline: Int,
    val sheenTop: Int,
    val isDark: Boolean
) {
    companion object {
        fun resolve(
            mode: WidgetThemeMode,
            context: Context,
            nowMillis: Long,
            todaySchedule: DailyPrayerSchedule?
        ): WidgetPalette {
            val effectiveMode = when (mode) {
                WidgetThemeMode.AUTO -> {
                    val isNightBySun = if (todaySchedule != null) {
                        nowMillis < todaySchedule.sunriseMillis || nowMillis >= todaySchedule.maghribMillis
                    } else {
                        val nightFlags = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
                        nightFlags == Configuration.UI_MODE_NIGHT_YES
                    }
                    if (isNightBySun) WidgetThemeMode.NIGHT_OBSIDIAN else WidgetThemeMode.DAY_IVORY
                }
                else -> mode
            }

            return when (effectiveMode) {
                WidgetThemeMode.DAY_IVORY -> dayIvory()
                WidgetThemeMode.NIGHT_OBSIDIAN -> nightObsidian()
                WidgetThemeMode.EMERALD_DAY -> emeraldDay()
                WidgetThemeMode.EMERALD_NIGHT -> emeraldNight()
                WidgetThemeMode.GLASS_LIGHT -> glassLight()
                WidgetThemeMode.GLASS_DARK -> glassDark()
                WidgetThemeMode.AUTO -> dayIvory()
            }
        }

        fun dayIvory() = WidgetPalette(
            bgStart = Color.parseColor("#FCF9F3"),
            bgEnd = Color.parseColor("#EFE8DA"),
            borderStroke = Color.parseColor("#B6955E"),
            accentGold = Color.parseColor("#A47F44"),
            accentGoldSoft = Color.parseColor("#D9C49B"),
            accentEmerald = Color.parseColor("#185A4E"),
            inkPrimary = Color.parseColor("#1A211E"),
            inkSecondary = Color.parseColor("#47504A"),
            inkMuted = Color.parseColor("#858279"),
            focalPillFill = Color.parseColor("#FFFFFF"),
            focalPillBorder = Color.parseColor("#B99962"),
            focalGlow = Color.parseColor("#2AA47F44"),
            badgeFill = Color.parseColor("#F5EBD4"),
            badgeBorder = Color.parseColor("#C7A870"),
            badgeText = Color.parseColor("#654615"),
            bottomBarFill = Color.parseColor("#EBE3D2"),
            bottomBarBorder = Color.parseColor("#CDB88E"),
            dividerColor = Color.parseColor("#30A47F44"),
            latticeColor = Color.parseColor("#14A47F44"),
            innerHairline = Color.parseColor("#38B6955E"),
            sheenTop = Color.parseColor("#66FFFFFF"),
            isDark = false
        )

        fun nightObsidian() = WidgetPalette(
            bgStart = Color.parseColor("#151C1A"),
            bgEnd = Color.parseColor("#0B0F0E"),
            borderStroke = Color.parseColor("#6E5B3A"),
            accentGold = Color.parseColor("#D9BC84"),
            accentGoldSoft = Color.parseColor("#57472C"),
            accentEmerald = Color.parseColor("#52CCB2"),
            inkPrimary = Color.parseColor("#F6F2E9"),
            inkSecondary = Color.parseColor("#C9C3B4"),
            inkMuted = Color.parseColor("#777D79"),
            focalPillFill = Color.parseColor("#1D2522"),
            focalPillBorder = Color.parseColor("#C3A268"),
            focalGlow = Color.parseColor("#40D9BC84"),
            badgeFill = Color.parseColor("#2C2518"),
            badgeBorder = Color.parseColor("#9B7E4B"),
            badgeText = Color.parseColor("#F2D79B"),
            bottomBarFill = Color.parseColor("#19211E"),
            bottomBarBorder = Color.parseColor("#443B2B"),
            dividerColor = Color.parseColor("#32D9BC84"),
            latticeColor = Color.parseColor("#17D9BC84"),
            innerHairline = Color.parseColor("#38D9BC84"),
            sheenTop = Color.parseColor("#18FFFFFF"),
            isDark = true
        )

        fun emeraldDay() = WidgetPalette(
            bgStart = Color.parseColor("#F4F8F6"),
            bgEnd = Color.parseColor("#E3EEEA"),
            borderStroke = Color.parseColor("#9CB8AF"),
            accentGold = Color.parseColor("#A88246"),
            accentGoldSoft = Color.parseColor("#D8C194"),
            accentEmerald = Color.parseColor("#185A4E"),
            inkPrimary = Color.parseColor("#17231F"),
            inkSecondary = Color.parseColor("#445852"),
            inkMuted = Color.parseColor("#768A84"),
            focalPillFill = Color.parseColor("#FFFFFF"),
            focalPillBorder = Color.parseColor("#185A4E"),
            focalGlow = Color.parseColor("#22185A4E"),
            badgeFill = Color.parseColor("#F3E8D3"),
            badgeBorder = Color.parseColor("#C4A46B"),
            badgeText = Color.parseColor("#654615"),
            bottomBarFill = Color.parseColor("#D9E8E3"),
            bottomBarBorder = Color.parseColor("#AEC6BE"),
            dividerColor = Color.parseColor("#2E185A4E"),
            latticeColor = Color.parseColor("#13185A4E"),
            innerHairline = Color.parseColor("#34185A4E"),
            sheenTop = Color.parseColor("#70FFFFFF"),
            isDark = false
        )

        fun emeraldNight() = WidgetPalette(
            bgStart = Color.parseColor("#132A24"),
            bgEnd = Color.parseColor("#0A1714"),
            borderStroke = Color.parseColor("#3F6358"),
            accentGold = Color.parseColor("#DCBE80"),
            accentGoldSoft = Color.parseColor("#54462A"),
            accentEmerald = Color.parseColor("#52CCB2"),
            inkPrimary = Color.parseColor("#F5F1E8"),
            inkSecondary = Color.parseColor("#ACC2BB"),
            inkMuted = Color.parseColor("#657F77"),
            focalPillFill = Color.parseColor("#17362F"),
            focalPillBorder = Color.parseColor("#C8A86C"),
            focalGlow = Color.parseColor("#36DCBE80"),
            badgeFill = Color.parseColor("#2B261C"),
            badgeBorder = Color.parseColor("#9A7F4D"),
            badgeText = Color.parseColor("#F2D79B"),
            bottomBarFill = Color.parseColor("#142E28"),
            bottomBarBorder = Color.parseColor("#30564C"),
            dividerColor = Color.parseColor("#3052CCB2"),
            latticeColor = Color.parseColor("#16DCBE80"),
            innerHairline = Color.parseColor("#32DCBE80"),
            sheenTop = Color.parseColor("#16FFFFFF"),
            isDark = true
        )

        fun glassLight() = dayIvory().copy(
            bgStart = Color.parseColor("#E3FCF9F3"),
            bgEnd = Color.parseColor("#CFEFE8DA"),
            borderStroke = Color.parseColor("#B0B6955E"),
            bottomBarFill = Color.parseColor("#BCEBE3D2"),
            latticeColor = Color.parseColor("#10A47F44")
        )

        fun glassDark() = nightObsidian().copy(
            bgStart = Color.parseColor("#D9121917"),
            bgEnd = Color.parseColor("#C40A0E0D"),
            borderStroke = Color.parseColor("#88D9BC84"),
            bottomBarFill = Color.parseColor("#A019211E"),
            latticeColor = Color.parseColor("#13D9BC84")
        )

        fun applyOpacity(color: Int, opacity: Float): Int {
            val baseAlpha = Color.alpha(color)
            val newAlpha = (baseAlpha * opacity.coerceIn(0.25f, 1.0f)).toInt().coerceIn(0, 255)
            return Color.argb(newAlpha, Color.red(color), Color.green(color), Color.blue(color))
        }
    }
}
