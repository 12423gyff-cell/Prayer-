package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.rafiqColors

/**
 * منظومة الأيقونات الإسلامية الهندسية الموحدة (Islamic & Ramadan Vector Icon System):
 * مصممة بأسلوب الأيقونات الإسلامية الواضحة المتناظرة (Solid & Duotone Cutout Glyphs)
 * مثل الكعبة المشرفة، فانوس رمضان، الهلال والنجمة، المسجد، المصحف على الرحل،
 * كفي الدعاء، سجادة الصلاة، بوصلة القبلة، التقويم الهجري، نداء الأذان، ونجمة الربع حزب.
 */
object IslamicIcons {

    /** 1. الكعبة المشرفة (Isometric Kaaba with Kiswah Band) */
    val Kaaba: ImageVector by lazy {
        ImageVector.Builder(
            name = "IslamicKaaba",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            // Top diamond roof
            path(fill = SolidColor(Color.Black)) {
                moveTo(12f, 2.2f)
                lineTo(20.5f, 6.6f)
                lineTo(12f, 11.0f)
                lineTo(3.5f, 6.6f)
                close()
            }
            // Left wall upper (above Kiswah belt)
            path(fill = SolidColor(Color.Black)) {
                moveTo(3.5f, 7.9f)
                lineTo(11.3f, 12.0f)
                lineTo(11.3f, 14.1f)
                lineTo(3.5f, 10.0f)
                close()
            }
            // Right wall upper (above Kiswah belt)
            path(fill = SolidColor(Color.Black)) {
                moveTo(20.5f, 7.9f)
                lineTo(12.7f, 12.0f)
                lineTo(12.7f, 14.1f)
                lineTo(20.5f, 10.0f)
                close()
            }
            // Left wall lower
            path(fill = SolidColor(Color.Black)) {
                moveTo(3.5f, 11.6f)
                lineTo(11.3f, 15.7f)
                lineTo(11.3f, 21.6f)
                lineTo(3.5f, 17.5f)
                close()
            }
            // Right wall lower with Kaaba door cutout
            path(
                fill = SolidColor(Color.Black),
                pathFillType = PathFillType.EvenOdd
            ) {
                moveTo(20.5f, 11.6f)
                lineTo(12.7f, 15.7f)
                lineTo(12.7f, 21.6f)
                lineTo(20.5f, 17.5f)
                close()
                // Door cutout on right wall
                moveTo(15.4f, 16.0f)
                lineTo(17.8f, 14.7f)
                lineTo(17.8f, 18.8f)
                lineTo(15.4f, 20.1f)
                close()
            }
        }.build()
    }

    /** 2. فانوس رمضان والنجوم (Ramadan Lantern / Fanoos with Stars) */
    val Lantern: ImageVector by lazy {
        ImageVector.Builder(
            name = "IslamicLantern",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            // Top ring & dome
            path(fill = SolidColor(Color.Black)) {
                moveTo(12f, 1.8f)
                lineTo(13.5f, 4.0f)
                curveTo(15.5f, 4.6f, 16.8f, 6.2f, 17.2f, 8.0f)
                lineTo(6.8f, 8.0f)
                curveTo(7.2f, 6.2f, 8.5f, 4.6f, 10.5f, 4.0f)
                close()
            }
            // Lantern body with 3 glowing window panes (EvenOdd cutout)
            path(
                fill = SolidColor(Color.Black),
                pathFillType = PathFillType.EvenOdd
            ) {
                moveTo(6.0f, 9.2f)
                lineTo(18.0f, 9.2f)
                lineTo(16.6f, 17.2f)
                lineTo(7.4f, 17.2f)
                close()

                // Left window pane
                moveTo(7.8f, 10.6f)
                lineTo(9.8f, 10.6f)
                lineTo(9.3f, 15.8f)
                lineTo(7.5f, 15.8f)
                close()

                // Center window pane
                moveTo(10.9f, 10.6f)
                lineTo(13.1f, 10.6f)
                lineTo(13.1f, 15.8f)
                lineTo(10.9f, 15.8f)
                close()

                // Right window pane
                moveTo(14.2f, 10.6f)
                lineTo(16.2f, 10.6f)
                lineTo(16.5f, 15.8f)
                lineTo(14.7f, 15.8f)
                close()
            }
            // Base pedestal
            path(fill = SolidColor(Color.Black)) {
                moveTo(8.0f, 18.2f)
                lineTo(16.0f, 18.2f)
                lineTo(14.2f, 20.6f)
                lineTo(12.0f, 22.2f)
                lineTo(9.8f, 20.6f)
                close()
            }
            // Left sparkle star
            path(fill = SolidColor(Color.Black)) {
                moveTo(3.2f, 12.2f)
                lineTo(4.0f, 13.4f)
                lineTo(5.2f, 14.2f)
                lineTo(4.0f, 15.0f)
                lineTo(3.2f, 16.2f)
                lineTo(2.4f, 15.0f)
                lineTo(1.2f, 14.2f)
                lineTo(2.4f, 13.4f)
                close()
            }
            // Right sparkle star
            path(fill = SolidColor(Color.Black)) {
                moveTo(20.8f, 11.2f)
                lineTo(21.4f, 12.2f)
                lineTo(22.4f, 12.8f)
                lineTo(21.4f, 13.4f)
                lineTo(20.8f, 14.4f)
                lineTo(20.2f, 13.4f)
                lineTo(19.2f, 12.8f)
                lineTo(20.2f, 12.2f)
                close()
            }
        }.build()
    }

    /** 3. الهلال والنجمة (Crescent Moon & Star / Hilal) */
    val Hilal: ImageVector by lazy {
        ImageVector.Builder(
            name = "IslamicHilal",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            // Crescent moon
            path(fill = SolidColor(Color.Black)) {
                moveTo(14.5f, 3.2f)
                curveTo(9.6f, 3.2f, 5.6f, 7.2f, 5.6f, 12.1f)
                curveTo(5.6f, 17.0f, 9.6f, 21.0f, 14.5f, 21.0f)
                curveTo(17.1f, 21.0f, 19.4f, 19.9f, 21.0f, 18.1f)
                curveTo(19.9f, 18.5f, 18.7f, 18.7f, 17.5f, 18.7f)
                curveTo(13.1f, 18.7f, 9.6f, 15.2f, 9.6f, 10.8f)
                curveTo(9.6f, 7.6f, 11.5f, 4.8f, 14.3f, 3.6f)
                close()
            }
            // 5-pointed star inside crescent
            path(fill = SolidColor(Color.Black)) {
                moveTo(16.8f, 6.2f)
                lineTo(17.7f, 8.2f)
                lineTo(19.9f, 8.5f)
                lineTo(18.3f, 10.0f)
                lineTo(18.7f, 12.2f)
                lineTo(16.8f, 11.1f)
                lineTo(14.9f, 12.2f)
                lineTo(15.3f, 10.0f)
                lineTo(13.7f, 8.5f)
                lineTo(15.9f, 8.2f)
                close()
            }
        }.build()
    }

    /** 4. المسجد الجامع والقبة (Mosque Dome & Arches) */
    val Mosque: ImageVector by lazy {
        ImageVector.Builder(
            name = "IslamicMosque",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            // Top finial crescent
            path(fill = SolidColor(Color.Black)) {
                moveTo(12.0f, 2.0f)
                curveTo(10.9f, 2.0f, 10.0f, 2.9f, 10.0f, 4.0f)
                curveTo(10.0f, 5.1f, 10.9f, 6.0f, 12.0f, 6.0f)
                curveTo(12.7f, 6.0f, 13.3f, 5.6f, 13.7f, 5.1f)
                curveTo(12.8f, 5.2f, 11.9f, 4.5f, 11.9f, 3.5f)
                curveTo(11.9f, 2.9f, 12.3f, 2.3f, 12.9f, 2.1f)
                curveTo(12.6f, 2.0f, 12.3f, 2.0f, 12.0f, 2.0f)
                close()
            }
            // Central dome
            path(fill = SolidColor(Color.Black)) {
                moveTo(12.0f, 6.6f)
                curveTo(8.5f, 7.2f, 6.5f, 9.8f, 6.2f, 13.0f)
                lineTo(17.8f, 13.0f)
                curveTo(17.5f, 9.8f, 15.5f, 7.2f, 12.0f, 6.6f)
                close()
            }
            // Lower facade with 3 mihrab arches cut out
            path(
                fill = SolidColor(Color.Black),
                pathFillType = PathFillType.EvenOdd
            ) {
                moveTo(3.0f, 14.0f)
                lineTo(21.0f, 14.0f)
                lineTo(21.0f, 21.2f)
                lineTo(3.0f, 21.2f)
                close()

                // Left arch cutout
                moveTo(5.2f, 21.2f)
                lineTo(5.2f, 17.6f)
                curveTo(5.2f, 16.5f, 6.0f, 15.8f, 7.0f, 15.8f)
                curveTo(8.0f, 15.8f, 8.8f, 16.5f, 8.8f, 17.6f)
                lineTo(8.8f, 21.2f)
                close()

                // Center grand arch cutout
                moveTo(10.2f, 21.2f)
                lineTo(10.2f, 17.0f)
                curveTo(10.2f, 15.7f, 11.0f, 15.0f, 12.0f, 15.0f)
                curveTo(13.0f, 15.0f, 13.8f, 15.7f, 13.8f, 17.0f)
                lineTo(13.8f, 21.2f)
                close()

                // Right arch cutout
                moveTo(15.2f, 21.2f)
                lineTo(15.2f, 17.6f)
                curveTo(15.2f, 16.5f, 16.0f, 15.8f, 17.0f, 15.8f)
                curveTo(18.0f, 15.8f, 18.8f, 16.5f, 18.8f, 17.6f)
                lineTo(18.8f, 21.2f)
                close()
            }
        }.build()
    }

    /** 5. المصحف المفتوح على الرحل (Open Quran on Rehal Stand) */
    val QuranRehal: ImageVector by lazy {
        ImageVector.Builder(
            name = "IslamicQuranRehal",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            // Left page
            path(fill = SolidColor(Color.Black)) {
                moveTo(3.2f, 5.2f)
                curveTo(6.2f, 4.8f, 9.0f, 5.6f, 11.3f, 7.0f)
                lineTo(11.3f, 15.8f)
                curveTo(9.0f, 14.5f, 6.2f, 13.8f, 3.2f, 14.2f)
                close()
            }
            // Right page
            path(fill = SolidColor(Color.Black)) {
                moveTo(20.8f, 5.2f)
                curveTo(17.8f, 4.8f, 15.0f, 5.6f, 12.7f, 7.0f)
                lineTo(12.7f, 15.8f)
                curveTo(15.0f, 14.5f, 17.8f, 13.8f, 20.8f, 14.2f)
                close()
            }
            // Rehal crossed wooden stand below
            path(fill = SolidColor(Color.Black)) {
                moveTo(2.4f, 15.6f)
                lineTo(12.0f, 18.2f)
                lineTo(21.6f, 15.6f)
                lineTo(22.0f, 17.2f)
                lineTo(14.5f, 19.3f)
                lineTo(18.2f, 21.4f)
                lineTo(16.0f, 22.2f)
                lineTo(12.0f, 19.9f)
                lineTo(8.0f, 22.2f)
                lineTo(5.8f, 21.4f)
                lineTo(9.5f, 19.3f)
                lineTo(2.0f, 17.2f)
                close()
            }
        }.build()
    }

    /** 6. كفا الدعاء والتضرع (Cupped Dua Hands with Divine Blessing Star) */
    val DuaHands: ImageVector by lazy {
        ImageVector.Builder(
            name = "IslamicDuaHands",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            // Blessing medallion above hands
            path(
                fill = SolidColor(Color.Black),
                pathFillType = PathFillType.EvenOdd
            ) {
                moveTo(12.0f, 2.2f)
                curveTo(14.5f, 2.2f, 16.5f, 4.2f, 16.5f, 6.7f)
                curveTo(16.5f, 9.2f, 14.5f, 11.2f, 12.0f, 11.2f)
                curveTo(9.5f, 11.2f, 7.5f, 9.2f, 7.5f, 6.7f)
                curveTo(7.5f, 4.2f, 9.5f, 2.2f, 12.0f, 2.2f)
                close()
                // Inner crescent-like cutout
                moveTo(12.0f, 4.4f)
                curveTo(10.7f, 4.4f, 9.7f, 5.4f, 9.7f, 6.7f)
                curveTo(9.7f, 8.0f, 10.7f, 9.0f, 12.0f, 9.0f)
                curveTo(13.3f, 9.0f, 14.3f, 8.0f, 14.3f, 6.7f)
                curveTo(14.3f, 5.4f, 13.3f, 4.4f, 12.0f, 4.4f)
                close()
            }
            // Left cupped hand
            path(fill = SolidColor(Color.Black)) {
                moveTo(2.8f, 11.5f)
                curveTo(3.8f, 11.5f, 4.6f, 12.3f, 4.8f, 13.5f)
                lineTo(5.4f, 15.8f)
                lineTo(8.2f, 14.0f)
                curveTo(9.2f, 13.4f, 10.4f, 14.0f, 10.8f, 15.0f)
                lineTo(10.8f, 19.2f)
                lineTo(5.2f, 19.2f)
                curveTo(3.5f, 18.2f, 2.4f, 16.2f, 2.4f, 13.5f)
                curveTo(2.4f, 12.3f, 2.5f, 11.5f, 2.8f, 11.5f)
                close()
            }
            // Right cupped hand
            path(fill = SolidColor(Color.Black)) {
                moveTo(21.2f, 11.5f)
                curveTo(20.2f, 11.5f, 19.4f, 12.3f, 19.2f, 13.5f)
                lineTo(18.6f, 15.8f)
                lineTo(15.8f, 14.0f)
                curveTo(14.8f, 13.4f, 13.6f, 14.0f, 13.2f, 15.0f)
                lineTo(13.2f, 19.2f)
                lineTo(18.8f, 19.2f)
                curveTo(20.5f, 18.2f, 21.6f, 16.2f, 21.6f, 13.5f)
                curveTo(21.6f, 12.3f, 21.5f, 11.5f, 21.2f, 11.5f)
                close()
            }
            // Wrist cuffs at bottom
            path(fill = SolidColor(Color.Black)) {
                moveTo(5.0f, 20.4f)
                lineTo(10.6f, 20.4f)
                lineTo(10.6f, 22.0f)
                lineTo(5.0f, 22.0f)
                close()
                moveTo(13.4f, 20.4f)
                lineTo(19.0f, 20.4f)
                lineTo(19.0f, 22.0f)
                lineTo(13.4f, 22.0f)
                close()
            }
        }.build()
    }

    /** 7. سجادة الصلاة والمحراب (Prayer Rug / Sajjadah with Mihrab Arch) */
    val PrayerRug: ImageVector by lazy {
        ImageVector.Builder(
            name = "IslamicPrayerRug",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            // Main rug body with inner mihrab arch cutout
            path(
                fill = SolidColor(Color.Black),
                pathFillType = PathFillType.EvenOdd
            ) {
                moveTo(5.5f, 4.2f)
                lineTo(18.5f, 4.2f)
                lineTo(18.5f, 19.8f)
                lineTo(5.5f, 19.8f)
                close()

                // Inner mihrab arch cutout
                moveTo(8.0f, 17.4f)
                lineTo(8.0f, 10.5f)
                curveTo(8.0f, 8.2f, 9.8f, 6.8f, 12.0f, 6.2f)
                curveTo(14.2f, 6.8f, 16.0f, 8.2f, 16.0f, 10.5f)
                lineTo(16.0f, 17.4f)
                close()
            }
            // Top & bottom fringe tassels
            path(fill = SolidColor(Color.Black)) {
                moveTo(6.5f, 2.0f); lineTo(8.0f, 2.0f); lineTo(8.0f, 3.5f); lineTo(6.5f, 3.5f); close()
                moveTo(9.8f, 2.0f); lineTo(11.3f, 2.0f); lineTo(11.3f, 3.5f); lineTo(9.8f, 3.5f); close()
                moveTo(12.7f, 2.0f); lineTo(14.2f, 2.0f); lineTo(14.2f, 3.5f); lineTo(12.7f, 3.5f); close()
                moveTo(16.0f, 2.0f); lineTo(17.5f, 2.0f); lineTo(17.5f, 3.5f); lineTo(16.0f, 3.5f); close()

                moveTo(6.5f, 20.5f); lineTo(8.0f, 20.5f); lineTo(8.0f, 22.0f); lineTo(6.5f, 22.0f); close()
                moveTo(9.8f, 20.5f); lineTo(11.3f, 20.5f); lineTo(11.3f, 22.0f); lineTo(9.8f, 22.0f); close()
                moveTo(12.7f, 20.5f); lineTo(14.2f, 20.5f); lineTo(14.2f, 22.0f); lineTo(12.7f, 22.0f); close()
                moveTo(16.0f, 20.5f); lineTo(17.5f, 20.5f); lineTo(17.5f, 22.0f); lineTo(16.0f, 22.0f); close()
            }
        }.build()
    }

    /** 8. بوصلة القبلة الدائرية (Qibla Compass Dial & Diamond Needle) */
    val QiblaCompass: ImageVector by lazy {
        ImageVector.Builder(
            name = "IslamicQiblaCompass",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            // Outer compass ring
            path(
                fill = SolidColor(Color.Black),
                pathFillType = PathFillType.EvenOdd
            ) {
                moveTo(12.0f, 2.0f)
                curveTo(17.5f, 2.0f, 22.0f, 6.5f, 22.0f, 12.0f)
                curveTo(22.0f, 17.5f, 17.5f, 22.0f, 12.0f, 22.0f)
                curveTo(6.5f, 22.0f, 2.0f, 17.5f, 2.0f, 12.0f)
                curveTo(2.0f, 6.5f, 6.5f, 2.0f, 12.0f, 2.0f)
                close()

                moveTo(12.0f, 4.6f)
                curveTo(7.9f, 4.6f, 4.6f, 7.9f, 4.6f, 12.0f)
                curveTo(4.6f, 16.1f, 7.9f, 19.4f, 12.0f, 19.4f)
                curveTo(16.1f, 19.4f, 19.4f, 16.1f, 19.4f, 12.0f)
                curveTo(19.4f, 7.9f, 16.1f, 4.6f, 12.0f, 4.6f)
                close()
            }
            // Tilted diamond compass needle with center pivot cutout
            path(
                fill = SolidColor(Color.Black),
                pathFillType = PathFillType.EvenOdd
            ) {
                moveTo(8.0f, 8.0f)
                lineTo(14.2f, 10.2f)
                lineTo(16.0f, 16.0f)
                lineTo(9.8f, 13.8f)
                close()

                moveTo(12.0f, 10.9f)
                curveTo(11.4f, 10.9f, 10.9f, 11.4f, 10.9f, 12.0f)
                curveTo(10.9f, 12.6f, 11.4f, 13.1f, 12.0f, 13.1f)
                curveTo(12.6f, 13.1f, 13.1f, 12.6f, 13.1f, 12.0f)
                curveTo(13.1f, 11.4f, 12.6f, 10.9f, 12.0f, 10.9f)
                close()
            }
        }.build()
    }

    /** 9. التقويم الهجري والإمساكية (Hijri Calendar Page with Crescent) */
    val HijriCalendar: ImageVector by lazy {
        ImageVector.Builder(
            name = "IslamicHijriCalendar",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            // Calendar card with crescent cutout inside
            path(
                fill = SolidColor(Color.Black),
                pathFillType = PathFillType.EvenOdd
            ) {
                moveTo(3.5f, 4.5f)
                lineTo(6.5f, 4.5f)
                lineTo(6.5f, 6.5f)
                lineTo(9.0f, 6.5f)
                lineTo(9.0f, 4.5f)
                lineTo(15.0f, 4.5f)
                lineTo(15.0f, 6.5f)
                lineTo(17.5f, 6.5f)
                lineTo(17.5f, 4.5f)
                lineTo(20.5f, 4.5f)
                lineTo(20.5f, 18.8f)
                lineTo(3.5f, 18.8f)
                close()

                // Crescent cutout inside calendar
                moveTo(13.2f, 8.8f)
                curveTo(10.6f, 8.8f, 8.6f, 10.8f, 8.6f, 13.4f)
                curveTo(8.6f, 15.9f, 10.6f, 17.5f, 13.2f, 17.5f)
                curveTo(14.5f, 17.5f, 15.6f, 16.9f, 16.4f, 16.0f)
                curveTo(14.3f, 16.3f, 12.2f, 14.8f, 12.2f, 12.6f)
                curveTo(12.2f, 11.0f, 13.2f, 9.6f, 14.7f, 9.1f)
                curveTo(14.2f, 8.9f, 13.7f, 8.8f, 13.2f, 8.8f)
                close()
            }
            // Bottom accent bar
            path(fill = SolidColor(Color.Black)) {
                moveTo(3.5f, 20.0f)
                lineTo(20.5f, 20.0f)
                lineTo(20.5f, 21.6f)
                lineTo(3.5f, 21.6f)
                close()
            }
        }.build()
    }

    /** 10. نداء الأذان والمؤذن مع الساعة (Adhan Speaker & Clock Badge) */
    val AdhanSpeaker: ImageVector by lazy {
        ImageVector.Builder(
            name = "IslamicAdhanSpeaker",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            // Megaphone horn body
            path(fill = SolidColor(Color.Black)) {
                moveTo(2.5f, 9.5f)
                lineTo(5.2f, 9.5f)
                lineTo(5.2f, 14.5f)
                lineTo(2.5f, 14.5f)
                close()

                moveTo(6.4f, 9.0f)
                lineTo(16.0f, 5.2f)
                lineTo(16.0f, 12.5f)
                lineTo(12.5f, 14.2f)
                lineTo(11.4f, 18.2f)
                lineTo(7.6f, 18.2f)
                lineTo(8.2f, 14.8f)
                lineTo(6.4f, 14.0f)
                close()
            }
            // Clock badge at bottom right with clock hand cutout
            path(
                fill = SolidColor(Color.Black),
                pathFillType = PathFillType.EvenOdd
            ) {
                moveTo(17.5f, 12.5f)
                curveTo(20.3f, 12.5f, 22.5f, 14.7f, 22.5f, 17.5f)
                curveTo(22.5f, 20.3f, 20.3f, 22.5f, 17.5f, 22.5f)
                curveTo(14.7f, 22.5f, 12.5f, 20.3f, 12.5f, 17.5f)
                curveTo(12.5f, 14.7f, 14.7f, 12.5f, 17.5f, 12.5f)
                close()

                // Clock hands cutout
                moveTo(16.8f, 14.5f)
                lineTo(18.2f, 14.5f)
                lineTo(18.2f, 17.0f)
                lineTo(20.0f, 17.0f)
                lineTo(20.0f, 18.4f)
                lineTo(16.8f, 18.4f)
                close()
            }
        }.build()
    }

    /** 11. نجمة الربع حزب الإسلامية الثمانية (Rub el Hizb 8-Pointed Star Octagram) */
    val RubElHizb: ImageVector by lazy {
        ImageVector.Builder(
            name = "IslamicRubElHizb",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                fill = SolidColor(Color.Black),
                pathFillType = PathFillType.EvenOdd
            ) {
                // 8-pointed star outer contour
                moveTo(12.0f, 1.8f)
                lineTo(14.9f, 4.9f)
                lineTo(19.1f, 4.9f)
                lineTo(19.1f, 9.1f)
                lineTo(22.2f, 12.0f)
                lineTo(19.1f, 14.9f)
                lineTo(19.1f, 19.1f)
                lineTo(14.9f, 19.1f)
                lineTo(12.0f, 22.2f)
                lineTo(9.1f, 19.1f)
                lineTo(4.9f, 19.1f)
                lineTo(4.9f, 14.9f)
                lineTo(1.8f, 12.0f)
                lineTo(4.9f, 9.1f)
                lineTo(4.9f, 4.9f)
                lineTo(9.1f, 4.9f)
                close()

                // Inner ring cutout
                moveTo(12.0f, 7.2f)
                curveTo(9.3f, 7.2f, 7.2f, 9.3f, 7.2f, 12.0f)
                curveTo(7.2f, 14.7f, 9.3f, 16.8f, 12.0f, 16.8f)
                curveTo(14.7f, 16.8f, 16.8f, 14.7f, 16.8f, 12.0f)
                curveTo(16.8f, 9.3f, 14.7f, 7.2f, 12.0f, 7.2f)
                close()
            }
            // Center jewel dot
            path(fill = SolidColor(Color.Black)) {
                moveTo(12.0f, 9.8f)
                curveTo(13.2f, 9.8f, 14.2f, 10.8f, 14.2f, 12.0f)
                curveTo(14.2f, 13.2f, 13.2f, 14.2f, 12.0f, 14.2f)
                curveTo(10.8f, 14.2f, 9.8f, 13.2f, 9.8f, 12.0f)
                curveTo(9.8f, 10.8f, 10.8f, 9.8f, 12.0f, 9.8f)
                close()
            }
        }.build()
    }

    /** 12. المصلي الساجد/الجالس في الصلاة والدعاء (Praying Worshipper Silhouette) */
    val PrayingPerson: ImageVector by lazy {
        ImageVector.Builder(
            name = "IslamicPrayingPerson",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            // Head
            path(fill = SolidColor(Color.Black)) {
                moveTo(11.0f, 3.0f)
                curveTo(12.5f, 3.0f, 13.8f, 4.2f, 13.8f, 5.8f)
                curveTo(13.8f, 7.3f, 12.5f, 8.5f, 11.0f, 8.5f)
                curveTo(9.5f, 8.5f, 8.2f, 7.3f, 8.2f, 5.8f)
                curveTo(8.2f, 4.2f, 9.5f, 3.0f, 11.0f, 3.0f)
                close()
            }
            // Kneeling torso, raised forearm, and folded legs on prayer rug
            path(fill = SolidColor(Color.Black)) {
                moveTo(8.5f, 9.8f)
                curveTo(10.2f, 9.4f, 12.0f, 10.2f, 13.0f, 11.6f)
                lineTo(15.2f, 14.5f)
                lineTo(17.8f, 11.2f)
                curveTo(18.4f, 10.5f, 19.4f, 11.0f, 19.0f, 12.0f)
                lineTo(15.8f, 16.8f)
                curveTo(15.2f, 17.5f, 14.2f, 17.5f, 13.4f, 16.8f)
                lineTo(11.8f, 15.0f)
                lineTo(11.4f, 18.2f)
                lineTo(15.4f, 19.6f)
                curveTo(16.4f, 20.0f, 16.2f, 21.5f, 15.0f, 21.5f)
                lineTo(6.5f, 21.5f)
                curveTo(5.6f, 21.5f, 5.2f, 20.6f, 5.8f, 19.8f)
                lineTo(7.4f, 18.2f)
                lineTo(7.0f, 12.0f)
                curveTo(7.0f, 10.8f, 7.6f, 10.0f, 8.5f, 9.8f)
                close()
            }
        }.build()
    }
}

/**
 * شارة الأيقونة الإسلامية المزخرفة (IslamicMedallionIconBadge):
 * تعرض أيقونة إسلامية داخل ميدالية زمردية/ذهبية مزخرفة بإطار هندسي ثماني (ربع حزب)
 * مستوحى من طراز الأيقونات الإسلامية الفاخرة.
 */
@Composable
fun IslamicMedallionIconBadge(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    iconSize: Dp = (size.value * 0.54f).dp,
    isHighlighted: Boolean = false,
    useGoldTheme: Boolean = false,
    contentDescription: String? = null
) {
    val ext = MaterialTheme.rafiqColors
    val primary = MaterialTheme.colorScheme.primary
    val gold = ext.goldAccent

    val bgBrush = when {
        isHighlighted -> Brush.linearGradient(
            colors = listOf(primary, primary.copy(alpha = 0.85f))
        )
        useGoldTheme -> Brush.linearGradient(
            colors = listOf(ext.goldSoftBg, ext.softAccentBg)
        )
        else -> Brush.linearGradient(
            colors = listOf(ext.softAccentBg, MaterialTheme.colorScheme.surface)
        )
    }

    val iconTint = when {
        isHighlighted -> Color.White
        useGoldTheme -> ext.goldSoftText
        else -> primary
    }

    val ringColor = if (isHighlighted || useGoldTheme) {
        gold.copy(alpha = 0.85f)
    } else {
        gold.copy(alpha = 0.55f)
    }

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        // Subtle 8-pointed Rub el Hizb geometric halo drawn on Canvas
        Canvas(modifier = Modifier.fillMaxSize()) {
            val r = this.size.minDimension / 2f
            val center = Offset(this.size.width / 2f, this.size.height / 2f)

            drawCircle(
                brush = bgBrush,
                radius = r * 0.92f,
                center = center
            )

            // Outer golden ring
            drawCircle(
                color = ringColor,
                radius = r * 0.92f,
                center = center,
                style = Stroke(width = 1.3.dp.toPx())
            )

            // Subtle inner 8-point geometric accents at cardinal & diagonal points
            val innerR = r * 0.78f
            for (angle in 0 until 360 step 45) {
                rotate(degrees = angle.toFloat(), pivot = center) {
                    drawLine(
                        color = ringColor.copy(alpha = 0.45f),
                        start = Offset(center.x, center.y - r * 0.90f),
                        end = Offset(center.x, center.y - innerR),
                        strokeWidth = 1.1.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }
        }

        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = iconTint,
            modifier = Modifier.size(iconSize)
        )
    }
}

/**
 * يختار الأيقونة الإسلامية المناسبة لكل صلاة أو تصنيف بدقة دلالية وبصرية عالية.
 */
fun prayerIslamicIcon(category: String, prayerId: String = ""): ImageVector = when {
    prayerId == "fard_fajr" -> IslamicIcons.Hilal
    prayerId == "fard_dhuhr" || prayerId == "fard_jumuah" -> IslamicIcons.Mosque
    prayerId == "fard_asr" -> IslamicIcons.Mosque
    prayerId == "fard_maghrib" -> IslamicIcons.Lantern
    prayerId == "fard_isha" -> IslamicIcons.Lantern
    prayerId == "nafilah_qiyam" || prayerId == "nafilah_witr" || prayerId == "nafilah_shaf" || prayerId == "nafilah_tarawih" -> IslamicIcons.Lantern
    prayerId == "nafilah_duha" -> IslamicIcons.PrayerRug
    prayerId == "prostration_tilawah" -> IslamicIcons.QuranRehal
    prayerId == "prostration_sahw" || prayerId == "prostration_shukr" -> IslamicIcons.PrayingPerson
    prayerId.contains("istikhara") || prayerId.contains("tawbah") || prayerId.contains("hajah") || prayerId.contains("istisqa") -> IslamicIcons.DuaHands
    prayerId.contains("eid") || prayerId.contains("tahiyyat") -> IslamicIcons.Mosque
    category == "fard" || prayerId.startsWith("fard_") -> IslamicIcons.Mosque
    category == "sunnah_rawatib" -> IslamicIcons.PrayingPerson
    category == "nawafil" -> IslamicIcons.Hilal
    category == "causal" -> IslamicIcons.DuaHands
    else -> IslamicIcons.QuranRehal
}
