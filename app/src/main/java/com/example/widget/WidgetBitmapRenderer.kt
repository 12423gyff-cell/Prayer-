package com.example.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.domain.DailyPrayerSchedule
import com.example.domain.HijriAnnualMilestone
import com.example.domain.HijriFastingEngine
import com.example.domain.NextPrayerInfo
import com.example.domain.PrayerTimeEngine
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * محرك الرسم الفاخر عالي الدقة (Hi-DPI Vector Canvas Renderer) لجميع أدوات الشاشة الرئيسية:
 * - يستخدم ثنائي خطي التطبيق الأصليين افتراضياً:
 *   (أوردو الفاخر urdu_typesetting_bold للنصوص والتواريخ والذكر + خالد آرت بولد khalid_art_bold للساعة والأرقام).
 * - يعاير الحجم البصري لكل خط تلقائياً لأن خط أوردو أصغر ارتفاعاً (x-height) من خالد آرت.
 * - يرسم زخرفة هندسية إسلامية مثمّنة ناعمة (Rub el Hizb Lattice) بدون صور ثقيلة،
 *   مع إطار ذهبي مزدوج رفيع (Double Hairline) ولمعان علوي هادئ.
 * - يحافظ على التناسب الهندسي الكامل (min(w/refW, h/refH)) دون أي تمديد أو تشويه عند تغيير حجم الأداة.
 */
object WidgetBitmapRenderer {

    private val typefaceCache = mutableMapOf<Int, Typeface>()

    fun loadFontByRes(context: Context, fontRes: Int): Typeface {
        typefaceCache[fontRes]?.let { return it }
        val loaded = runCatching {
            ResourcesCompat.getFont(context, fontRes)
        }.getOrNull() ?: Typeface.DEFAULT_BOLD
        typefaceCache[fontRes] = loaded
        return loaded
    }

    fun loadTypeface(context: Context, fontChoice: WidgetFontChoice): Typeface =
        loadFontByRes(context, fontChoice.textFontRes)

    fun loadNumericTypeface(context: Context, fontChoice: WidgetFontChoice): Typeface =
        loadFontByRes(context, fontChoice.numericFontRes)

    /**
     * معامل المعايرة البصرية للخط:
     * خط أوردو الفاخر يتميز بأناقة عالية لكن ارتفاع حروفه الوسطي أصغر بوضوح من خط خالد آرت بولد،
     * لذلك نضبط حجمه ليتكافأ بصرياً مع الأرقام والعناوين دون أي قص للتشكيل.
     */
    private fun textOpticalScale(fontRes: Int): Float = when (fontRes) {
        R.font.urdu_typesetting_bold, R.font.urdu_typesetting_regular -> 1.32f
        R.font.amiri -> 1.12f
        R.font.aref_ruqaa -> 1.08f
        else -> 1.00f
    }

    private fun textScaleFor(choice: WidgetFontChoice): Float = textOpticalScale(choice.textFontRes)
    private fun numericScaleFor(choice: WidgetFontChoice): Float = textOpticalScale(choice.numericFontRes)

    /**
     * 1. الأداة الرئيسية الفاخرة (4×2): التاريخ الهجري والساعة وبكرة الصيام التفاعلية (iOS Wheel).
     */
    fun renderFlagshipHijriWheel(
        context: Context,
        widthPx: Int,
        heightPx: Int,
        config: WidgetVisualConfig,
        palette: WidgetPalette,
        nowMillis: Long,
        timeZone: TimeZone,
        hijriAdjustmentDays: Int,
        use24HourAppSetting: Boolean,
        includeMonThu: Boolean,
        includeWhiteDays: Boolean,
        includeSeasonal: Boolean,
        nextPrayer: NextPrayerInfo?,
        prayerEngine: PrayerTimeEngine
    ): Bitmap {
        val w = widthPx.coerceAtLeast(320)
        val h = heightPx.coerceAtLeast(150)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Proportional reference coordinate space: 360 x 176 dp
        val u = min(w / 360f, h / 176f).coerceIn(0.85f, 4.2f)
        val textTf = loadTypeface(context, config.fontChoice)
        val numTf = loadNumericTypeface(context, config.fontChoice)
        val tOpt = textScaleFor(config.fontChoice)
        val nOpt = numericScaleFor(config.fontChoice)
        val use24 = config.use24HourOverride ?: use24HourAppSetting
        val arabicDigits = config.numeralStyle.isArabicIndic

        val pad = 3.5f * u
        val cardRect = RectF(pad, pad, w - pad, h - pad)
        val outerRadius = 24f * u
        drawGeometricCardShell(canvas, cardRect, outerRadius, palette, config.backgroundOpacity, u, showCornerStars = true)

        // Balanced inner safe area filling the card cleanly regardless of aspect ratio
        val innerPadX = (cardRect.width() * 0.045f).coerceAtLeast(13f * u)
        val innerPadY = (cardRect.height() * 0.080f).coerceAtLeast(11f * u)
        val innerRect = RectF(
            cardRect.left + innerPadX,
            cardRect.top + innerPadY,
            cardRect.right - innerPadX,
            cardRect.bottom - innerPadY
        )

        val splitX = innerRect.left + innerRect.width() * 0.515f
        val leftRect = RectF(innerRect.left, innerRect.top, splitX - 7f * u, innerRect.bottom)
        val rightRect = RectF(splitX + 7f * u, innerRect.top, innerRect.right, innerRect.bottom)

        // Gradient vertical hairline divider
        val divPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeWidth = 1.0f * u
            shader = LinearGradient(
                splitX,
                innerRect.top + 8f * u,
                splitX,
                innerRect.bottom - 8f * u,
                intArrayOf(Color.TRANSPARENT, palette.accentGoldSoft, palette.accentGoldSoft, Color.TRANSPARENT),
                floatArrayOf(0f, 0.22f, 0.78f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawLine(splitX, innerRect.top + 8f * u, splitX, innerRect.bottom - 8f * u, divPaint)

        // ================= LEFT PANEL: Crest + Clock + Hijri + Gregorian + Next Prayer =================
        val leftCx = leftRect.centerX()

        // Top app badge row with delicate crescent dome icon
        val badgeText = "رفيق الصلاة والسنن"
        val badgePaint = makeTextPaint(textTf, 10.5f * u * tOpt, palette.accentGold, Paint.Align.CENTER)
        val iconSz = 14f * u
        val gap = 5f * u
        val badgeW = badgePaint.measureText(badgeText)
        val totalBadgeW = badgeW + iconSz + gap
        val badgeCy = leftRect.top + 11f * u
        val badgeBaseline = centerBaseline(badgeCy, badgePaint)
        canvas.drawText(badgeText, leftCx - (iconSz + gap) * 0.5f, badgeBaseline, badgePaint)
        drawMosqueMiniIcon(
            canvas = canvas,
            cx = leftCx + totalBadgeW * 0.5f - iconSz * 0.5f,
            cy = badgeCy,
            size = iconSz,
            color = palette.accentGold
        )

        // Large Tabular Clock (Khalid Art Bold by default)
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = nowMillis }
        val h24 = cal.get(Calendar.HOUR_OF_DAY)
        val min = cal.get(Calendar.MINUTE)
        val periodAr = if (use24) "" else if (h24 < 12) "ص" else "م"
        val hDisp = if (use24) h24 else (h24 % 12).let { if (it == 0) 12 else it }
        val clockDigits = HijriFastingEngine.formatDigits(String.format(Locale.US, "%d:%02d", hDisp, min), arabicDigits)

        val clockSize = 42f * u * config.clockSizeScale * nOpt.coerceAtMost(1.12f)
        val clockPaint = makeTextPaint(numTf, clockSize, palette.accentGold, Paint.Align.CENTER).apply {
            if (palette.isDark) {
                setShadowLayer(14f * u, 0f, 0f, palette.focalGlow)
            } else {
                setShadowLayer(2f * u, 0f, 1.5f * u, Color.argb(26, 90, 65, 22))
            }
        }
        val periodPaint = makeTextPaint(textTf, 15f * u * config.clockSizeScale * tOpt, palette.accentGold, Paint.Align.CENTER)

        val clockCy = leftRect.top + leftRect.height() * 0.37f
        val clockBase = centerBaseline(clockCy, clockPaint)
        val digitsW = clockPaint.measureText(clockDigits)
        val periodW = if (periodAr.isNotEmpty()) periodPaint.measureText(periodAr) + 6f * u else 0f
        val groupStart = leftCx - (digitsW + periodW) * 0.5f
        val maxClockW = leftRect.width() - 4f * u
        val clockScaleFit = if (digitsW + periodW > maxClockW && (digitsW + periodW) > 0f) {
            maxClockW / (digitsW + periodW)
        } else 1f
        if (clockScaleFit < 1f) {
            clockPaint.textSize *= clockScaleFit
            periodPaint.textSize *= clockScaleFit
        }
        val dW2 = clockPaint.measureText(clockDigits)
        val pW2 = if (periodAr.isNotEmpty()) periodPaint.measureText(periodAr) + 5f * u else 0f
        val gStart2 = leftCx - (dW2 + pW2) * 0.5f
        if (periodAr.isNotEmpty()) {
            canvas.drawText(periodAr, gStart2 + pW2 * 0.42f, centerBaseline(clockCy + 3f * u, periodPaint), periodPaint)
            canvas.drawText(clockDigits, gStart2 + pW2 + dW2 * 0.5f, centerBaseline(clockCy, clockPaint), clockPaint)
        } else {
            canvas.drawText(clockDigits, leftCx, clockBase, clockPaint)
        }

        // Hijri Date (Urdu Typesetting optical scaled for crisp elegance)
        val todayHijri = HijriFastingEngine.resolveHijriDate(nowMillis, timeZone, hijriAdjustmentDays)
        val hijriStr = HijriFastingEngine.formatDigits(
            "${todayHijri.weekdayNameAr} ${todayHijri.dayOfMonth} ${todayHijri.monthNameAr} ${todayHijri.year} هـ",
            arabicDigits
        )
        val hijriPaint = makeTextPaint(textTf, 13.5f * u * config.hijriSizeScale * tOpt, palette.inkPrimary, Paint.Align.CENTER)
        val hijriCy = leftRect.top + leftRect.height() * 0.61f
        drawFittedSingleLine(canvas, hijriStr, leftCx, centerBaseline(hijriCy, hijriPaint), leftRect.width() - 4f * u, hijriPaint)

        // Gregorian Date
        if (config.showGregorianDate) {
            val gregStr = HijriFastingEngine.formatDigits(
                prayerEngine.formatGregorianArabicDate(nowMillis, timeZone),
                arabicDigits
            )
            val gregPaint = makeTextPaint(textTf, 10.6f * u * tOpt, palette.inkSecondary, Paint.Align.CENTER)
            val gregCy = leftRect.top + leftRect.height() * 0.74f
            drawFittedSingleLine(canvas, gregStr, leftCx, centerBaseline(gregCy, gregPaint), leftRect.width() - 6f * u, gregPaint)
        }

        // Bottom Next Prayer Pill Bar
        if (config.showNextPrayerBar && nextPrayer != null) {
            val barH = 25f * u
            val barRect = RectF(
                leftRect.left + 1f * u,
                leftRect.bottom - barH,
                leftRect.right - 1f * u,
                leftRect.bottom
            )
            val barR = barH * 0.5f
            canvas.drawRoundRect(
                barRect,
                barR,
                barR,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = WidgetPalette.applyOpacity(palette.bottomBarFill, config.backgroundOpacity)
                }
            )
            canvas.drawRoundRect(
                barRect,
                barR,
                barR,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 0.85f * u
                    color = palette.bottomBarBorder
                }
            )

            val diffMin = ((nextPrayer.triggerTimeMillis - nowMillis) / 60_000L).coerceAtLeast(0L)
            val remainingText = when {
                diffMin >= 60L -> {
                    val hrs = diffMin / 60L
                    val rm = diffMin % 60L
                    if (rm == 0L) "بعد $hrs س" else "بعد $hrs س و$rm د"
                }
                diffMin == 0L -> "الآن"
                else -> "بعد $diffMin دقيقة"
            }
            val nextTimeStr = prayerEngine.formatTime(nextPrayer.triggerTimeMillis, timeZone, use24)
            val barStr = HijriFastingEngine.formatDigits(
                "${nextPrayer.key.arabicName}: $remainingText • $nextTimeStr",
                arabicDigits
            )
            val barTextPaint = makeTextPaint(textTf, 9.6f * u * tOpt, palette.inkPrimary, Paint.Align.CENTER)
            drawFittedSingleLine(
                canvas,
                barStr,
                barRect.centerX() - 6f * u,
                centerBaseline(barRect.centerY(), barTextPaint),
                barRect.width() - 28f * u,
                barTextPaint
            )
            drawHorizonSunIcon(canvas, barRect.right - 13f * u, barRect.centerY() + 1f * u, 11.5f * u, palette.accentGold)
        }

        // ================= RIGHT PANEL: Refined iOS Wheel Days Picker =================
        val rightCx = rightRect.centerX()
        val wheelCy = rightRect.centerY()

        // Symmetrical delicate curved drum tracks
        val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 0.95f * u
            color = WidgetPalette.applyOpacity(palette.accentGoldSoft, if (palette.isDark) 0.42f else 0.78f)
        }
        val arcInsetX = 11f * u
        val leftArc = Path().apply {
            moveTo(rightRect.left + arcInsetX, rightRect.top + 8f * u)
            quadTo(rightRect.left + arcInsetX * 0.12f, wheelCy, rightRect.left + arcInsetX, rightRect.bottom - 8f * u)
        }
        val rightArc = Path().apply {
            moveTo(rightRect.right - arcInsetX, rightRect.top + 8f * u)
            quadTo(rightRect.right - arcInsetX * 0.12f, wheelCy, rightRect.right - arcInsetX, rightRect.bottom - 8f * u)
        }
        canvas.drawPath(leftArc, arcPaint)
        canvas.drawPath(rightArc, arcPaint)

        // Subtle Up & Down chevrons
        val chevronColor = WidgetPalette.applyOpacity(palette.accentGold, 0.78f)
        drawChevron(canvas, rightCx, rightRect.top + 9f * u, 5.5f * u, true, chevronColor)
        drawChevron(canvas, rightCx, rightRect.bottom - 9f * u, 5.5f * u, false, chevronColor)

        val baseCal = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            add(Calendar.DAY_OF_MONTH, config.wheelDayOffset)
        }
        val prevCal = (baseCal.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, -1) }
        val nextCal = (baseCal.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, 1) }

        val prevHijri = HijriFastingEngine.resolveHijriDate(prevCal.timeInMillis, timeZone, hijriAdjustmentDays)
        val curHijri = HijriFastingEngine.resolveHijriDate(baseCal.timeInMillis, timeZone, hijriAdjustmentDays)
        val nextHijri = HijriFastingEngine.resolveHijriDate(nextCal.timeInMillis, timeZone, hijriAdjustmentDays)
        val curEval = HijriFastingEngine.evaluateHijriDay(
            hijri = curHijri,
            includeMonThu = includeMonThu,
            includeWhiteDays = includeWhiteDays,
            includeSeasonal = includeSeasonal
        )

        val sideDayPaint = makeTextPaint(
            textTf,
            11.4f * u * tOpt,
            WidgetPalette.applyOpacity(palette.inkMuted, 0.88f),
            Paint.Align.CENTER
        )
        val prevStr = HijriFastingEngine.formatDigits("${prevHijri.weekdayNameAr} ${prevHijri.dayOfMonth} ${prevHijri.monthNameAr}", arabicDigits)
        val nextStr = HijriFastingEngine.formatDigits("${nextHijri.weekdayNameAr} ${nextHijri.dayOfMonth} ${nextHijri.monthNameAr}", arabicDigits)

        val prevCy = rightRect.top + rightRect.height() * 0.21f
        val nextCy = rightRect.top + rightRect.height() * 0.79f
        drawFittedSingleLine(canvas, prevStr, rightCx, centerBaseline(prevCy, sideDayPaint), rightRect.width() - 24f * u, sideDayPaint)
        drawFittedSingleLine(canvas, nextStr, rightCx, centerBaseline(nextCy, sideDayPaint), rightRect.width() - 24f * u, sideDayPaint)

        // Focal Center Day Pill with Double Hairline & Ambient Glow
        val hasBadge = config.showFastingBadge && (curEval.isFastingDay || curEval.isForbiddenDay)
        val pillH = if (hasBadge) 54f * u else 40f * u
        val pillRect = RectF(
            rightRect.left + 3f * u,
            wheelCy - pillH * 0.5f,
            rightRect.right - 3f * u,
            wheelCy + pillH * 0.5f
        )
        val pillR = 14f * u

        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                pillRect.centerX(),
                pillRect.centerY(),
                pillRect.width() * 0.62f,
                palette.focalGlow,
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(
            RectF(pillRect.left - 8f * u, pillRect.top - 8f * u, pillRect.right + 8f * u, pillRect.bottom + 8f * u),
            pillR + 6f * u,
            pillR + 6f * u,
            glowPaint
        )
        canvas.drawRoundRect(pillRect, pillR, pillR, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.focalPillFill })
        canvas.drawRoundRect(
            pillRect,
            pillR,
            pillR,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 1.2f * u
                color = palette.focalPillBorder
            }
        )
        // Subtle inner inset hairline
        val inset = 2.6f * u
        canvas.drawRoundRect(
            RectF(pillRect.left + inset, pillRect.top + inset, pillRect.right - inset, pillRect.bottom - inset),
            (pillR - inset).coerceAtLeast(4f),
            (pillR - inset).coerceAtLeast(4f),
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 0.55f * u
                color = palette.innerHairline
            }
        )

        val curStr = HijriFastingEngine.formatDigits(
            "${curHijri.weekdayNameAr} ${curHijri.dayOfMonth} ${curHijri.monthNameAr}",
            arabicDigits
        )
        val curPaint = makeTextPaint(textTf, 14.5f * u * tOpt, palette.inkPrimary, Paint.Align.CENTER)
        val curCy = if (hasBadge) pillRect.top + 19f * u else pillRect.centerY()
        drawFittedSingleLine(canvas, curStr, rightCx, centerBaseline(curCy, curPaint), pillRect.width() - 16f * u, curPaint)

        // Golden Fasting Badge Pill inside focal card
        if (hasBadge) {
            val badgeLabel = curEval.badgeLabelAr.ifBlank { "صيام" }
            val bTextPaint = makeTextPaint(textTf, 9.6f * u * tOpt, palette.badgeText, Paint.Align.CENTER)
            val bIconSz = 10f * u
            val bWidth = (bTextPaint.measureText(badgeLabel) + bIconSz + 18f * u).coerceAtMost(pillRect.width() - 16f * u)
            val bH = 19f * u
            val bRect = RectF(
                rightCx - bWidth * 0.5f,
                pillRect.bottom - bH - 6.5f * u,
                rightCx + bWidth * 0.5f,
                pillRect.bottom - 6.5f * u
            )
            canvas.drawRoundRect(bRect, bH * 0.5f, bH * 0.5f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.badgeFill })
            canvas.drawRoundRect(
                bRect,
                bH * 0.5f,
                bH * 0.5f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 0.8f * u
                    color = palette.badgeBorder
                }
            )
            val bTextBase = centerBaseline(bRect.centerY(), bTextPaint)
            canvas.drawText(badgeLabel, bRect.centerX() - (bIconSz * 0.5f + 2f * u), bTextBase, bTextPaint)
            drawCrescentIcon(canvas, bRect.right - bIconSz * 0.8f - 4f * u, bRect.centerY(), bIconSz * 0.44f, palette.accentGold)
        }

        return bitmap
    }

    /**
     * 2. أداة الصلاة القادمة ومواقيت الفروض الخمسة (4×2).
     */
    fun renderPrayerTimesWidget(
        context: Context,
        widthPx: Int,
        heightPx: Int,
        config: WidgetVisualConfig,
        palette: WidgetPalette,
        nowMillis: Long,
        cityName: String,
        todaySchedule: DailyPrayerSchedule,
        nextPrayer: NextPrayerInfo,
        timeZone: TimeZone,
        use24HourAppSetting: Boolean,
        prayerEngine: PrayerTimeEngine
    ): Bitmap {
        val w = widthPx.coerceAtLeast(320)
        val h = heightPx.coerceAtLeast(150)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val u = min(w / 360f, h / 172f).coerceIn(0.85f, 4.2f)
        val textTf = loadTypeface(context, config.fontChoice)
        val numTf = loadNumericTypeface(context, config.fontChoice)
        val tOpt = textScaleFor(config.fontChoice)
        val nOpt = numericScaleFor(config.fontChoice)
        val use24 = config.use24HourOverride ?: use24HourAppSetting
        val arabicDigits = config.numeralStyle.isArabicIndic

        val pad = 3.5f * u
        val cardRect = RectF(pad, pad, w - pad, h - pad)
        drawGeometricCardShell(canvas, cardRect, 24f * u, palette, config.backgroundOpacity, u, showCornerStars = true)

        val innerL = cardRect.left + (cardRect.width() * 0.048f).coerceAtLeast(14f * u)
        val innerR = cardRect.right - (cardRect.width() * 0.048f).coerceAtLeast(14f * u)
        val innerT = cardRect.top + (cardRect.height() * 0.085f).coerceAtLeast(12f * u)
        val innerB = cardRect.bottom - (cardRect.height() * 0.085f).coerceAtLeast(12f * u)

        // Header Row: City + small pin/mosque on right, title on left
        val cityPaint = makeTextPaint(textTf, 10.8f * u * tOpt, palette.accentGold, Paint.Align.RIGHT)
        val titlePaint = makeTextPaint(textTf, 10.2f * u * tOpt, palette.inkSecondary, Paint.Align.LEFT)
        val headerCy = innerT + 8f * u
        canvas.drawText(cityName, innerR, centerBaseline(headerCy, cityPaint), cityPaint)
        canvas.drawText("مواقيت الصلاة اليوم", innerL, centerBaseline(headerCy, titlePaint), titlePaint)

        // Thin divider line beneath header
        canvas.drawLine(
            innerL,
            innerT + 19f * u,
            innerR,
            innerT + 19f * u,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.dividerColor; strokeWidth = 0.75f * u }
        )

        // Hero Row: Next prayer name (Urdu) + Countdown pill + Big Time (Khalid Art)
        val diffMin = ((nextPrayer.triggerTimeMillis - nowMillis) / 60_000L).coerceAtLeast(0L)
        val countdown = HijriFastingEngine.formatDigits(
            if (diffMin >= 60L) "بعد ${diffMin / 60} س ${diffMin % 60} د" else "بعد $diffMin دقيقة",
            arabicDigits
        )
        val nextTimeStr = HijriFastingEngine.formatDigits(
            prayerEngine.formatTime(nextPrayer.triggerTimeMillis, timeZone, use24),
            arabicDigits
        )
        val heroCy = innerT + (innerB - innerT) * 0.42f
        val nextNamePaint = makeTextPaint(textTf, 19.5f * u * tOpt, palette.inkPrimary, Paint.Align.RIGHT)
        canvas.drawText(nextPrayer.displayName, innerR, centerBaseline(heroCy - 7f * u, nextNamePaint), nextNamePaint)

        val cdPaint = makeTextPaint(textTf, 10.6f * u * tOpt, palette.accentEmerald, Paint.Align.RIGHT)
        canvas.drawText(countdown, innerR, centerBaseline(heroCy + 13f * u, cdPaint), cdPaint)

        val nextTimePaint = makeTextPaint(numTf, 26f * u * config.clockSizeScale * nOpt.coerceAtMost(1.1f), palette.accentGold, Paint.Align.LEFT).apply {
            if (palette.isDark) setShadowLayer(10f * u, 0f, 0f, palette.focalGlow)
        }
        canvas.drawText(nextTimeStr, innerL, centerBaseline(heroCy + 2f * u, nextTimePaint), nextTimePaint)

        // Horizontal 5-Prayer Strip (RTL: Fajr on right, Isha on left)
        val entries = todaySchedule.fiveFardEntries()
        val stripH = ((innerB - innerT) * 0.36f).coerceIn(48f * u, 60f * u)
        val stripTop = innerB - stripH
        val stripGap = 5.5f * u
        val cellW = (innerR - innerL - stripGap * 4) / 5f
        val namePaint = makeTextPaint(textTf, 10.4f * u * tOpt, palette.inkSecondary, Paint.Align.CENTER)
        val timePaint = makeTextPaint(numTf, 11.4f * u * nOpt.coerceAtMost(1.1f), palette.inkPrimary, Paint.Align.CENTER)

        entries.forEachIndexed { idx, (key, ms) ->
            val rtlIdx = 4 - idx
            val cxL = innerL + rtlIdx * (cellW + stripGap)
            val cRect = RectF(cxL, stripTop, cxL + cellW, innerB)
            val isNext = key == nextPrayer.key
            val cRadius = 12f * u

            if (isNext) {
                canvas.drawRoundRect(
                    RectF(cRect.left - 3f * u, cRect.top - 3f * u, cRect.right + 3f * u, cRect.bottom + 3f * u),
                    cRadius + 3f * u,
                    cRadius + 3f * u,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = RadialGradient(
                            cRect.centerX(), cRect.centerY(), cRect.width() * 0.8f,
                            palette.focalGlow, Color.TRANSPARENT, Shader.TileMode.CLAMP
                        )
                    }
                )
            }

            canvas.drawRoundRect(
                cRect,
                cRadius,
                cRadius,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (isNext) palette.badgeFill else WidgetPalette.applyOpacity(palette.bottomBarFill, 0.72f)
                }
            )
            canvas.drawRoundRect(
                cRect,
                cRadius,
                cRadius,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = (if (isNext) 1.25f else 0.75f) * u
                    color = if (isNext) palette.accentGold else palette.bottomBarBorder
                }
            )

            if (isNext) {
                canvas.drawCircle(cRect.centerX(), cRect.top + 6.5f * u, 2.2f * u, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.accentGold })
            }

            namePaint.color = if (isNext) palette.badgeText else palette.inkSecondary
            timePaint.color = if (isNext) palette.accentGold else palette.inkPrimary
            drawFittedSingleLine(canvas, key.arabicName, cRect.centerX(), centerBaseline(cRect.top + cRect.height() * 0.37f, namePaint), cRect.width() - 6f * u, namePaint)
            val shortTime = HijriFastingEngine.formatDigits(
                prayerEngine.formatTime(ms, timeZone, use24).replace(" ص", "").replace(" م", ""),
                arabicDigits
            )
            drawFittedSingleLine(canvas, shortTime, cRect.centerX(), centerBaseline(cRect.bottom - cRect.height() * 0.27f, timePaint), cRect.width() - 6f * u, timePaint)
        }

        return bitmap
    }

    /**
     * 3. أداة اتجاه وزاوية القبلة الفاخرة (2×2): قرص بوصلة دائري متكامل بدون استطالة.
     */
    fun renderQiblaWidget(
        context: Context,
        widthPx: Int,
        heightPx: Int,
        config: WidgetVisualConfig,
        palette: WidgetPalette,
        cityName: String,
        qiblaDegrees: Double
    ): Bitmap {
        val w = widthPx.coerceAtLeast(180)
        val h = heightPx.coerceAtLeast(180)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val u = min(w / 180f, h / 180f).coerceIn(0.8f, 4.2f)
        val textTf = loadTypeface(context, config.fontChoice)
        val numTf = loadNumericTypeface(context, config.fontChoice)
        val tOpt = textScaleFor(config.fontChoice)
        val nOpt = numericScaleFor(config.fontChoice)
        val arabicDigits = config.numeralStyle.isArabicIndic

        val pad = 3.5f * u
        val cardRect = RectF(pad, pad, w - pad, h - pad)
        drawGeometricCardShell(canvas, cardRect, 24f * u, palette, config.backgroundOpacity, u, showCornerStars = true)

        val cx = cardRect.centerX()
        val dialCy = cardRect.top + cardRect.height() * 0.42f
        val dialR = min(cardRect.width(), cardRect.height()) * 0.285f

        // Subtle radial glow inside dial
        canvas.drawCircle(
            cx,
            dialCy,
            dialR * 1.15f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(cx, dialCy, dialR * 1.15f, palette.focalGlow, Color.TRANSPARENT, Shader.TileMode.CLAMP)
            }
        )
        // Outer and inner concentric dial rings
        canvas.drawCircle(
            cx,
            dialCy,
            dialR,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 1.4f * u
                color = palette.accentGoldSoft
            }
        )
        canvas.drawCircle(
            cx,
            dialCy,
            dialR - 5.5f * u,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 0.65f * u
                color = palette.innerHairline
            }
        )

        // 36 crisp degree ticks
        val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        for (i in 0 until 36) {
            val deg = i * 10.0
            val rad = Math.toRadians(deg - 90.0)
            val isCardinal = i % 9 == 0
            val isMajor = i % 3 == 0
            val len = when {
                isCardinal -> 6.5f * u
                isMajor -> 4.2f * u
                else -> 2.4f * u
            }
            tickPaint.color = if (isCardinal) palette.accentGold else WidgetPalette.applyOpacity(palette.inkMuted, if (isMajor) 0.8f else 0.45f)
            tickPaint.strokeWidth = (if (isCardinal) 1.5f else if (isMajor) 1.0f else 0.7f) * u
            canvas.drawLine(
                cx + (cos(rad) * (dialR - len)).toFloat(),
                dialCy + (sin(rad) * (dialR - len)).toFloat(),
                cx + (cos(rad) * dialR).toFloat(),
                dialCy + (sin(rad) * dialR).toFloat(),
                tickPaint
            )
        }

        // Arabic cardinal markers (North highlighted)
        val cLabelPaint = makeTextPaint(textTf, 8.6f * u * tOpt, palette.inkMuted, Paint.Align.CENTER)
        val labelR = dialR + 9f * u
        cLabelPaint.color = palette.accentGold
        canvas.drawText("ش", cx, centerBaseline(dialCy - labelR, cLabelPaint), cLabelPaint)
        cLabelPaint.color = palette.inkMuted
        canvas.drawText("ج", cx, centerBaseline(dialCy + labelR, cLabelPaint), cLabelPaint)
        canvas.drawText("ق", cx + labelR, centerBaseline(dialCy, cLabelPaint), cLabelPaint)
        canvas.drawText("غ", cx - labelR, centerBaseline(dialCy, cLabelPaint), cLabelPaint)

        // Tapered dual-tone compass needle pointing to exact Qibla bearing
        val rad = Math.toRadians(qiblaDegrees - 90.0)
        val perpRad = rad + Math.PI / 2.0
        val tipLen = dialR - 8f * u
        val tailLen = dialR * 0.42f
        val halfBase = 4.2f * u

        val tipX = cx + (cos(rad) * tipLen).toFloat()
        val tipY = dialCy + (sin(rad) * tipLen).toFloat()
        val tailX = cx - (cos(rad) * tailLen).toFloat()
        val tailY = dialCy - (sin(rad) * tailLen).toFloat()
        val lX = cx + (cos(perpRad) * halfBase).toFloat()
        val lY = dialCy + (sin(perpRad) * halfBase).toFloat()
        val rX = cx - (cos(perpRad) * halfBase).toFloat()
        val rY = dialCy - (sin(perpRad) * halfBase).toFloat()

        // North/Qibla gold pointer
        val ptrPath = Path().apply {
            moveTo(tipX, tipY)
            lineTo(lX, lY)
            lineTo(rX, rY)
            close()
        }
        canvas.drawPath(ptrPath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.accentGold })

        // Soft emerald/muted tail pointer
        val tailPath = Path().apply {
            moveTo(tailX, tailY)
            lineTo(lX, lY)
            lineTo(rX, rY)
            close()
        }
        canvas.drawPath(tailPath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = WidgetPalette.applyOpacity(palette.accentEmerald, 0.55f) })

        // Center jewel pivot
        canvas.drawCircle(cx, dialCy, 4.5f * u, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.focalPillFill })
        canvas.drawCircle(cx, dialCy, 2.8f * u, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.accentGold })

        // Tiny Kaaba diamond icon near tip
        val kSize = 5.5f * u
        canvas.drawRoundRect(
            RectF(tipX - kSize * 0.5f, tipY - kSize * 0.5f, tipX + kSize * 0.5f, tipY + kSize * 0.5f),
            1.2f * u,
            1.2f * u,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.inkPrimary }
        )
        canvas.drawLine(
            tipX - kSize * 0.4f,
            tipY - kSize * 0.1f,
            tipX + kSize * 0.4f,
            tipY - kSize * 0.1f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.accentGold; strokeWidth = 1.0f * u }
        )

        // Degree readout (Khalid Art) + City name (Urdu Typesetting)
        val degStr = HijriFastingEngine.formatDigits(String.format(Locale.US, "%.1f°", qiblaDegrees), arabicDigits)
        val degPaint = makeTextPaint(numTf, 18.5f * u * nOpt.coerceAtMost(1.08f), palette.accentGold, Paint.Align.CENTER)
        canvas.drawText(degStr, cx, centerBaseline(cardRect.bottom - 31f * u, degPaint), degPaint)

        val cityPaint = makeTextPaint(textTf, 10.6f * u * tOpt, palette.inkPrimary, Paint.Align.CENTER)
        drawFittedSingleLine(canvas, "القبلة • $cityName", cx, centerBaseline(cardRect.bottom - 13f * u, cityPaint), cardRect.width() - 20f * u, cityPaint)

        return bitmap
    }

    /** Backwards-compatible square overload used by existing unit tests. */
    fun renderQiblaWidget(
        context: Context,
        sizePx: Int,
        config: WidgetVisualConfig,
        palette: WidgetPalette,
        cityName: String,
        qiblaDegrees: Double
    ): Bitmap = renderQiblaWidget(context, sizePx, sizePx, config, palette, cityName, qiblaDegrees)

    /**
     * 4. أداة الذكر اليومي والصلاة على النبي ﷺ مع زر تشغيل صوتي دائري فاخر (4×1).
     */
    fun renderDhikrAudioWidget(
        context: Context,
        widthPx: Int,
        heightPx: Int,
        config: WidgetVisualConfig,
        palette: WidgetPalette,
        dhikrText: String,
        subtitleAr: String
    ): Bitmap {
        val w = widthPx.coerceAtLeast(300)
        val h = heightPx.coerceAtLeast(80)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val u = min(w / 340f, h / 86f).coerceIn(0.8f, 3.8f)
        val textTf = loadTypeface(context, config.fontChoice)
        val tOpt = textScaleFor(config.fontChoice)

        val pad = 3f * u
        val cardRect = RectF(pad, pad, w - pad, h - pad)
        drawGeometricCardShell(canvas, cardRect, 22f * u, palette, config.backgroundOpacity, u, showCornerStars = false)

        // Left Play Circle Medallion
        val btnR = min(21f * u, cardRect.height() * 0.33f)
        val btnCx = cardRect.left + 16f * u + btnR
        val btnCy = cardRect.centerY()

        canvas.drawCircle(
            btnCx,
            btnCy,
            btnR + 4f * u,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(btnCx, btnCy, btnR + 4f * u, palette.focalGlow, Color.TRANSPARENT, Shader.TileMode.CLAMP)
            }
        )
        canvas.drawCircle(btnCx, btnCy, btnR, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.badgeFill })
        canvas.drawCircle(
            btnCx,
            btnCy,
            btnR,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 1.25f * u
                color = palette.accentGold
            }
        )
        val triPath = Path().apply {
            moveTo(btnCx - btnR * 0.22f, btnCy - btnR * 0.34f)
            lineTo(btnCx + btnR * 0.42f, btnCy)
            lineTo(btnCx - btnR * 0.22f, btnCy + btnR * 0.34f)
            close()
        }
        canvas.drawPath(triPath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.accentGold })

        // Subtle vertical divider next to play button
        val sepX = btnCx + btnR + 12f * u
        canvas.drawLine(
            sepX,
            cardRect.top + 16f * u,
            sepX,
            cardRect.bottom - 16f * u,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.dividerColor; strokeWidth = 0.85f * u }
        )

        // Right-aligned Arabic Dhikr block (generous line height for Urdu Typesetting)
        val textRight = cardRect.right - 16f * u
        val textLeft = sepX + 10f * u
        val maxTextW = (textRight - textLeft).toInt().coerceAtLeast(60)

        val subPaint = makeTextPaint(textTf, 9.6f * u * tOpt, palette.accentGold, Paint.Align.RIGHT)
        canvas.drawText(subtitleAr, textRight, centerBaseline(cardRect.top + cardRect.height() * 0.25f, subPaint), subPaint)

        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            typeface = textTf
            textSize = 12.2f * u * tOpt
            color = palette.inkPrimary
        }
        val layout = StaticLayout.Builder
            .obtain(dhikrText, 0, dhikrText.length, bodyPaint, maxTextW)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setTextDirection(TextDirectionHeuristics.RTL)
            .setLineSpacing(0f, 0.96f)
            .setMaxLines(2)
            .setEllipsize(TextUtils.TruncateAt.END)
            .setIncludePad(false)
            .build()
        val blockTop = (cardRect.top + cardRect.height() * 0.38f).coerceAtMost(cardRect.bottom - layout.height - 6f * u)
        canvas.save()
        canvas.translate(textLeft, blockTop)
        layout.draw(canvas)
        canvas.restore()

        return bitmap
    }

    /**
     * 5. أداة عداد أقرب موسم هجري (2×2): حلقة تقدم ذهبية بتناسب دائري مثالي.
     */
    fun renderHijriMilestoneWidget(
        context: Context,
        widthPx: Int,
        heightPx: Int,
        config: WidgetVisualConfig,
        palette: WidgetPalette,
        milestone: HijriAnnualMilestone
    ): Bitmap {
        val w = widthPx.coerceAtLeast(180)
        val h = heightPx.coerceAtLeast(180)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val u = min(w / 180f, h / 180f).coerceIn(0.8f, 4.2f)
        val textTf = loadTypeface(context, config.fontChoice)
        val numTf = loadNumericTypeface(context, config.fontChoice)
        val tOpt = textScaleFor(config.fontChoice)
        val nOpt = numericScaleFor(config.fontChoice)
        val arabicDigits = config.numeralStyle.isArabicIndic

        val pad = 3.5f * u
        val cardRect = RectF(pad, pad, w - pad, h - pad)
        drawGeometricCardShell(canvas, cardRect, 24f * u, palette, config.backgroundOpacity, u, showCornerStars = true)

        val cx = cardRect.centerX()
        val ringCy = cardRect.top + cardRect.height() * 0.40f
        val ringR = min(cardRect.width(), cardRect.height()) * 0.27f

        // Background track ring + inner delicate ring
        canvas.drawCircle(
            cx,
            ringCy,
            ringR,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 4.5f * u
                color = WidgetPalette.applyOpacity(palette.accentGoldSoft, if (palette.isDark) 0.34f else 0.50f)
            }
        )
        canvas.drawCircle(
            cx,
            ringCy,
            ringR - 7f * u,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 0.65f * u
                color = palette.innerHairline
            }
        )

        val progress = ((354 - milestone.daysRemaining.coerceIn(0, 354)) / 354f).coerceIn(0.06f, 1f)
        val sweep = progress * 360f
        canvas.drawArc(
            RectF(cx - ringR, ringCy - ringR, cx + ringR, ringCy + ringR),
            -90f,
            sweep,
            false,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 4.5f * u
                strokeCap = Paint.Cap.ROUND
                color = palette.accentGold
            }
        )
        // Bright tip dot
        val endRad = Math.toRadians(-90.0 + sweep)
        canvas.drawCircle(
            cx + (cos(endRad) * ringR).toFloat(),
            ringCy + (sin(endRad) * ringR).toFloat(),
            3.2f * u,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.focalPillFill }
        )
        canvas.drawCircle(
            cx + (cos(endRad) * ringR).toFloat(),
            ringCy + (sin(endRad) * ringR).toFloat(),
            2.1f * u,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.accentGold }
        )

        val daysNum = HijriFastingEngine.formatDigits(milestone.daysRemaining.toString(), arabicDigits)
        val numPaint = makeTextPaint(numTf, 26f * u * nOpt.coerceAtMost(1.1f), palette.accentGold, Paint.Align.CENTER).apply {
            if (palette.isDark) setShadowLayer(8f * u, 0f, 0f, palette.focalGlow)
        }
        canvas.drawText(daysNum, cx, centerBaseline(ringCy - 6f * u, numPaint), numPaint)

        val unitPaint = makeTextPaint(textTf, 9.8f * u * tOpt, palette.inkSecondary, Paint.Align.CENTER)
        canvas.drawText(if (milestone.daysRemaining == 0) "اليوم" else "يوماً", cx, centerBaseline(ringCy + 16f * u, unitPaint), unitPaint)

        val titlePaint = makeTextPaint(textTf, 11.4f * u * tOpt, palette.inkPrimary, Paint.Align.CENTER)
        val shortTitle = milestone.titleAr.substringBefore(" (").take(26)
        drawFittedSingleLine(canvas, shortTitle, cx, centerBaseline(cardRect.bottom - 31f * u, titlePaint), cardRect.width() - 20f * u, titlePaint)

        val datePaint = makeTextPaint(textTf, 9.5f * u * tOpt, palette.inkMuted, Paint.Align.CENTER)
        val dateStr = HijriFastingEngine.formatDigits(milestone.targetHijriDateLabelAr, arabicDigits)
        drawFittedSingleLine(canvas, dateStr, cx, centerBaseline(cardRect.bottom - 13f * u, datePaint), cardRect.width() - 20f * u, datePaint)

        return bitmap
    }

    /** Backwards-compatible square overload used by existing unit tests. */
    fun renderHijriMilestoneWidget(
        context: Context,
        sizePx: Int,
        config: WidgetVisualConfig,
        palette: WidgetPalette,
        milestone: HijriAnnualMilestone
    ): Bitmap = renderHijriMilestoneWidget(context, sizePx, sizePx, config, palette, milestone)

    /**
     * يرسم البطاقة الفاخرة بخلفية متدرجة + زخرفة هندسية إسلامية مثمّنة خفيفة (Vector Rub el Hizb Lattice)
     * + لمعان علوي رقيق + حدود مزدوجة (Double Hairline) بدون أي صور فوتوغرافية.
     */
    private fun drawGeometricCardShell(
        canvas: Canvas,
        rect: RectF,
        radius: Float,
        palette: WidgetPalette,
        opacity: Float,
        u: Float,
        showCornerStars: Boolean
    ) {
        val clipPath = Path().apply { addRoundRect(rect, radius, radius, Path.Direction.CW) }

        // Base subtle gradient fill
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                rect.left,
                rect.top,
                rect.right,
                rect.bottom,
                WidgetPalette.applyOpacity(palette.bgStart, opacity),
                WidgetPalette.applyOpacity(palette.bgEnd, opacity),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(rect, radius, radius, bgPaint)

        // Clipped subtle Islamic geometric lattice & top sheen
        canvas.save()
        canvas.clipPath(clipPath)

        // Top glossy edge highlight
        val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                rect.left,
                rect.top,
                rect.left,
                rect.top + rect.height() * 0.36f,
                WidgetPalette.applyOpacity(palette.sheenTop, opacity),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(rect, sheenPaint)

        // Subtle geometric Rub el Hizb (8-point Islamic star) corner medallions
        val latticePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 0.85f * u
            color = WidgetPalette.applyOpacity(palette.latticeColor, opacity)
        }
        if (showCornerStars) {
            val starR = min(rect.width(), rect.height()) * 0.28f
            drawIslamicStarLattice(canvas, rect.left + starR * 0.16f, rect.top + starR * 0.16f, starR, latticePaint)
            drawIslamicStarLattice(canvas, rect.right - starR * 0.16f, rect.bottom - starR * 0.16f, starR, latticePaint)
            // Secondary subtle opposite corners for balanced symmetry
            val minorR = starR * 0.56f
            drawIslamicStarLattice(canvas, rect.right - minorR * 0.12f, rect.top + minorR * 0.12f, minorR, latticePaint)
            drawIslamicStarLattice(canvas, rect.left + minorR * 0.12f, rect.bottom - minorR * 0.12f, minorR, latticePaint)
        } else {
            val starR = rect.height() * 0.62f
            drawIslamicStarLattice(canvas, rect.right - starR * 0.15f, rect.centerY(), starR, latticePaint)
            drawIslamicStarLattice(canvas, rect.left + starR * 0.15f, rect.centerY(), starR * 0.85f, latticePaint)
        }

        // Delicate diagonal subtle hairline grid texture inside corners
        val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 0.55f * u
            color = WidgetPalette.applyOpacity(palette.latticeColor, opacity * 0.55f)
        }
        val step = 18f * u
        var gx = rect.left - rect.height()
        while (gx < rect.right + rect.height()) {
            canvas.drawLine(gx, rect.top, gx + rect.height() * 0.35f, rect.bottom, gridPaint)
            gx += step
        }

        canvas.restore()

        // Outer concentric antique gold border
        canvas.drawRoundRect(
            rect,
            radius,
            radius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 1.15f * u
                color = WidgetPalette.applyOpacity(palette.borderStroke, 0.90f)
            }
        )

        // Inner offset hairline frame
        val inset = 3.6f * u
        val innerR = (radius - inset).coerceAtLeast(4f)
        canvas.drawRoundRect(
            RectF(rect.left + inset, rect.top + inset, rect.right - inset, rect.bottom - inset),
            innerR,
            innerR,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 0.60f * u
                color = WidgetPalette.applyOpacity(palette.innerHairline, 0.95f)
            }
        )
    }

    /** يرسم نجمة إسلامية مثمّنة متداخلة (مربعين متقاطعين بزاوية 45°) بدقة متجهة نقية. */
    private fun drawIslamicStarLattice(canvas: Canvas, cx: Float, cy: Float, radius: Float, paint: Paint) {
        val sq1 = Path()
        val sq2 = Path()
        for (i in 0 until 4) {
            val a1 = Math.toRadians(i * 90.0)
            val a2 = Math.toRadians(i * 90.0 + 45.0)
            val x1 = cx + (cos(a1) * radius).toFloat()
            val y1 = cy + (sin(a1) * radius).toFloat()
            val x2 = cx + (cos(a2) * radius).toFloat()
            val y2 = cy + (sin(a2) * radius).toFloat()
            if (i == 0) {
                sq1.moveTo(x1, y1)
                sq2.moveTo(x2, y2)
            } else {
                sq1.lineTo(x1, y1)
                sq2.lineTo(x2, y2)
            }
        }
        sq1.close()
        sq2.close()
        canvas.drawPath(sq1, paint)
        canvas.drawPath(sq2, paint)
        canvas.drawCircle(cx, cy, radius * 0.48f, paint)
        canvas.drawCircle(cx, cy, radius * 0.98f, paint)
    }

    private fun centerBaseline(centerY: Float, paint: Paint): Float =
        centerY - (paint.descent() + paint.ascent()) * 0.5f

    private fun makeTextPaint(typeface: Typeface, sizePx: Float, color: Int, align: Paint.Align): Paint =
        Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            this.typeface = typeface
            this.textSize = sizePx
            this.color = color
            this.textAlign = align
        }

    private fun drawFittedSingleLine(
        canvas: Canvas,
        text: String,
        cx: Float,
        baselineY: Float,
        maxWidth: Float,
        paint: Paint
    ) {
        val origSize = paint.textSize
        val measured = paint.measureText(text)
        if (measured > maxWidth && measured > 0f) {
            paint.textSize = (origSize * (maxWidth / measured)).coerceAtLeast(origSize * 0.62f)
        }
        canvas.drawText(text, cx, baselineY, paint)
        paint.textSize = origSize
    }

    private fun drawChevron(canvas: Canvas, cx: Float, cy: Float, r: Float, up: Boolean, color: Int) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.STROKE
            strokeWidth = r * 0.30f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val path = Path().apply {
            if (up) {
                moveTo(cx - r, cy + r * 0.42f)
                lineTo(cx, cy - r * 0.42f)
                lineTo(cx + r, cy + r * 0.42f)
            } else {
                moveTo(cx - r, cy - r * 0.42f)
                lineTo(cx, cy + r * 0.42f)
                lineTo(cx + r, cy - r * 0.42f)
            }
        }
        canvas.drawPath(path, p)
    }

    private fun drawMosqueMiniIcon(canvas: Canvas, cx: Float, cy: Float, size: Float, color: Int) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.STROKE
            strokeWidth = size * 0.095f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val r = size * 0.36f
        val path = Path().apply {
            moveTo(cx - r, cy + r * 0.85f)
            lineTo(cx - r, cy + r * 0.05f)
            quadTo(cx, cy - r * 1.12f, cx + r, cy + r * 0.05f)
            lineTo(cx + r, cy + r * 0.85f)
            close()
        }
        canvas.drawPath(path, p)
        // Side minarets + base line
        canvas.drawLine(cx - r * 1.38f, cy + r * 0.85f, cx - r * 1.38f, cy - r * 0.42f, p)
        canvas.drawLine(cx + r * 1.38f, cy + r * 0.85f, cx + r * 1.38f, cy - r * 0.42f, p)
        canvas.drawLine(cx - r * 1.55f, cy + r * 0.85f, cx + r * 1.55f, cy + r * 0.85f, p)
    }

    private fun drawHorizonSunIcon(canvas: Canvas, cx: Float, cy: Float, size: Float, color: Int) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.STROKE
            strokeWidth = size * 0.11f
            strokeCap = Paint.Cap.ROUND
        }
        val r = size * 0.31f
        canvas.drawArc(RectF(cx - r, cy - r, cx + r, cy + r), 180f, 180f, false, p)
        canvas.drawLine(cx - r * 1.48f, cy + r * 0.14f, cx + r * 1.48f, cy + r * 0.14f, p)
        canvas.drawLine(cx, cy - r * 1.48f, cx, cy - r * 1.12f, p)
        canvas.drawLine(cx - r * 1.14f, cy - r * 0.9f, cx - r * 0.82f, cy - r * 0.64f, p)
        canvas.drawLine(cx + r * 1.14f, cy - r * 0.9f, cx + r * 0.82f, cy - r * 0.64f, p)
    }

    private fun drawCrescentIcon(canvas: Canvas, cx: Float, cy: Float, r: Float, color: Int) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.FILL
        }
        val outer = Path().apply { addCircle(cx, cy, r, Path.Direction.CW) }
        val inner = Path().apply { addCircle(cx - r * 0.36f, cy - r * 0.18f, r * 0.82f, Path.Direction.CW) }
        outer.op(inner, Path.Op.DIFFERENCE)
        canvas.drawPath(outer, p)
    }
}
