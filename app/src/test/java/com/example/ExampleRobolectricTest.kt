package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.domain.DetailedLocationResolver
import com.example.domain.PrayerMinuteAdjustments
import com.example.scheduler.BootRescheduleReceiver
import com.example.scheduler.PermissionStatusChecker
import com.example.ui.screens.shortestAngleDelta
import com.example.ui.screens.smoothCircularAngle
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("رفيق الصلاة والسنن", appName)

        // Verify custom fonts (Urdu Typesetting & Khalid Art Bold) exist in resources and load as Typefaces
        val urduReg = androidx.core.content.res.ResourcesCompat.getFont(context, R.font.urdu_typesetting_regular)
        val urduBold = androidx.core.content.res.ResourcesCompat.getFont(context, R.font.urdu_typesetting_bold)
        val khalidBold = androidx.core.content.res.ResourcesCompat.getFont(context, R.font.khalid_art_bold)
        org.junit.Assert.assertNotNull("Urdu Typesetting Regular must load from res/font", urduReg)
        org.junit.Assert.assertNotNull("Urdu Typesetting Bold must load from res/font", urduBold)
        org.junit.Assert.assertNotNull("Khalid Art Bold must load from res/font", khalidBold)

        assertEquals(com.example.ui.theme.UrduTypesettingFontFamily, com.example.ui.theme.EngravedWelcomeTitleStyle.fontFamily)
        assertEquals(com.example.ui.theme.UrduTypesettingFontFamily, com.example.ui.theme.EngravedWelcomeNameStyle.fontFamily)
        assertEquals(com.example.ui.theme.UrduTypesettingFontFamily, com.example.ui.theme.EngravedHomeBannerGreetingStyle.fontFamily)
        assertEquals(com.example.ui.theme.UrduTypesettingFontFamily, com.example.ui.theme.HadithArabicTextStyle.fontFamily)
        assertEquals(com.example.ui.theme.KhalidArtBoldFontFamily, com.example.ui.theme.RafiqTypography.titleLarge.fontFamily)
        assertEquals(com.example.ui.theme.KhalidArtBoldFontFamily, com.example.ui.theme.RafiqTypography.bodyLarge.fontFamily)
    }

    @Test
    fun `circular low pass filter smoothly crosses north 359 to 1 degree without 360 wrap jump`() {
        // Crossing clockwise from 359° to 1°: shortest arc is +2°, so smoothed angle must be near 359.3°, NEVER ~180°
        val smoothedClockwise = smoothCircularAngle(currentDeg = 359f, targetDeg = 1f, alpha = 0.25f)
        assertTrue(
            "Clockwise North crossing must stay near 359..360/0..1 (actual: $smoothedClockwise)",
            smoothedClockwise >= 359f || smoothedClockwise <= 1f
        )

        // Crossing counter-clockwise from 1° to 359°: shortest arc is -2°
        val smoothedCounterClockwise = smoothCircularAngle(currentDeg = 1f, targetDeg = 359f, alpha = 0.25f)
        assertTrue(
            "Counter-clockwise North crossing must stay near 359..360/0..1 (actual: $smoothedCounterClockwise)",
            smoothedCounterClockwise >= 359f || smoothedCounterClockwise <= 1f
        )

        assertEquals(2f, shortestAngleDelta(359f, 1f), 0.01f)
        assertEquals(-2f, shortestAngleDelta(1f, 359f), 0.01f)
    }

    @Test
    fun `three layer location haversine fallback and 60 minute manual offsets persist accurately`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val app = context.applicationContext as RafiqApplication
        val settingsRepo = app.container.settingsRepository

        // Layer 3 Haversine nearest city lookup near Makkah
        val (nearestMakkah, distKm) = DetailedLocationResolver.findNearestCityHaversine(21.4230, 39.8265)
        assertEquals("makkah", nearestMakkah.id)
        assertTrue("Distance to Makkah center must be < 2 km", distKm < 2.0)

        // Persist detailed neighborhood + city via setGpsCoordinates
        settingsRepo.setGpsCoordinates(
            latitude = 21.4230,
            longitude = 39.8265,
            nearestCity = nearestMakkah,
            timeZoneId = "Asia/Riyadh",
            detailedCityNameAr = "حي العزيزية، مكة المكرمة",
            detailedCountryNameAr = "المملكة العربية السعودية"
        )
        val savedGps = settingsRepo.settingsFlow.first()
        assertEquals("حي العزيزية، مكة المكرمة", savedGps.cityName)
        assertEquals("المملكة العربية السعودية", savedGps.countryName)

        // Manual prayer time offsets support full ±60 minutes range
        settingsRepo.setMinuteAdjustments(
            PrayerMinuteAdjustments(fajr = 45, dhuhr = -35, asr = 15, maghrib = 5, isha = -50)
        )
        val savedAdj = settingsRepo.settingsFlow.first().adjustments
        assertEquals(45, savedAdj.fajr)
        assertEquals(-35, savedAdj.dhuhr)
        assertEquals(-50, savedAdj.isha)

        // BootRescheduleReceiver includes SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED
        assertTrue(
            "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED" in BootRescheduleReceiver.SUPPORTED_ACTIONS
        )
        val permStatus = PermissionStatusChecker.check(context)
        assertTrue(PermissionStatusChecker.oemBatteryGuideArabic(permStatus.manufacturerName).isNotBlank())
    }
}
