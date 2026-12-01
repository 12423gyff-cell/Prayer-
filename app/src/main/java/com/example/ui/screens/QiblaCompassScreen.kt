package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.domain.DetailedLocationResolver
import com.example.ui.components.EngravedCalligraphyText
import com.example.ui.components.RafiqCard
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.TealPrimary
import com.example.ui.theme.TealPrimaryDark
import com.example.ui.theme.rafiqColors
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private const val KAABA_LAT = 21.422487
private const val KAABA_LON = 39.826206

enum class CompassAccuracyLevel(val labelAr: String, val descriptionAr: String) {
    HIGH("عالية", "المستشعر المغناطيسي مضبوط بدقة عالية وجاهز لتحديد القبلة"),
    MEDIUM("متوسطة", "الدقة جيدة — يُنصح بتحريك الهاتف على شكل رقم 8 بعيداً عن المعادن"),
    LOW("تحتاج معايرة", "يوجد تشويش مغناطيسي قريب — حرّك الهاتف على شكل ∞ للمعايرة"),
    UNAVAILABLE("بدون مستشعر مغناطيسي", "هذا الهاتف لا يحتوي على مستشعر بوصلة؛ تظهر زاوية القبلة الفلكية الدقيقة")
}

/**
 * مرشح التمرير المنخفض الدائري (Circular Low-Pass Filter):
 * يحسب أقصر قوس دوران في النطاق [-180°, +180°] لإزالة اهتزاز القرص المغناطيسي تماماً
 * ومنع الالتفاف العكسي المفاجئ بمقدار 360° عند عبور زاوية الشمال (359° -> 0°).
 */
fun smoothCircularAngle(currentDeg: Float, targetDeg: Float, alpha: Float = 0.14f): Float {
    val normalizedCurrent = ((currentDeg % 360f) + 360f) % 360f
    val normalizedTarget = ((targetDeg % 360f) + 360f) % 360f
    var delta = normalizedTarget - normalizedCurrent
    if (delta > 180f) delta -= 360f
    if (delta < -180f) delta += 360f
    val smoothed = normalizedCurrent + alpha * delta
    return ((smoothed % 360f) + 360f) % 360f
}

/**
 * يحسب أصغر فرق زاوي بين اتجاه الهاتف الحالي وزاوية القبلة بالدرجات [-180°, +180°].
 */
fun shortestAngleDelta(fromDeg: Float, toDeg: Float): Float {
    var diff = ((toDeg - fromDeg) % 360f + 360f) % 360f
    if (diff > 180f) diff -= 360f
    return diff
}

@Composable
fun QiblaCompassScreen(
    cityName: String,
    countryName: String,
    latitude: Double,
    longitude: Double,
    qiblaBearingDegrees: Double,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val ext = MaterialTheme.rafiqColors

    var showCalibrationSheet by remember { mutableStateOf(false) }
    var smoothedHeadingDeg by remember { mutableFloatStateOf(0f) }
    var sensorAccuracy by remember { mutableIntStateOf(SensorManager.SENSOR_STATUS_ACCURACY_HIGH) }
    var hasCompassHardware by remember { mutableStateOf(true) }
    var lastHapticTickMillis by remember { mutableLongStateOf(0L) }

    val distanceToKaabaKm = remember(latitude, longitude) {
        DetailedLocationResolver.haversineDistanceKm(latitude, longitude, KAABA_LAT, KAABA_LON)
    }

    val magneticDeclinationDeg = remember(latitude, longitude) {
        GeomagneticField(
            latitude.toFloat(),
            longitude.toFloat(),
            0f,
            System.currentTimeMillis()
        ).declination
    }

    val qiblaDegFloat = qiblaBearingDegrees.toFloat()
    val relativeQiblaRotation = remember(smoothedHeadingDeg, qiblaDegFloat, hasCompassHardware) {
        if (hasCompassHardware) {
            ((qiblaDegFloat - smoothedHeadingDeg) % 360f + 360f) % 360f
        } else {
            qiblaDegFloat
        }
    }

    val alignmentDelta = remember(smoothedHeadingDeg, qiblaDegFloat, hasCompassHardware) {
        if (hasCompassHardware) {
            abs(shortestAngleDelta(smoothedHeadingDeg, qiblaDegFloat))
        } else {
            999f
        }
    }
    val isAlignedWithQibla = hasCompassHardware && alignmentDelta <= 2.5f

    // Subtle single haptic tick when aligned within ±2.5° with 2.5s debounce
    LaunchedEffect(isAlignedWithQibla) {
        if (isAlignedWithQibla) {
            val now = System.currentTimeMillis()
            if (now - lastHapticTickMillis > 2_500L) {
                lastHapticTickMillis = now
                triggerSubtleHapticTick(context)
            }
        }
    }

    // Strict ON_RESUME / ON_PAUSE sensor lifecycle discipline (0% background battery drain)
    DisposableEffect(lifecycleOwner, latitude, longitude) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val rotationSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
            ?: sensorManager?.getDefaultSensor(Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR)
        val accelSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val magSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)

        val hardwareAvailable = rotationSensor != null || (accelSensor != null && magSensor != null)
        hasCompassHardware = hardwareAvailable

        val accelReading = FloatArray(3)
        val magReading = FloatArray(3)
        var hasAccel = false
        var hasMag = false
        val rotationMatrix = FloatArray(9)
        val orientationAngles = FloatArray(3)

        val sensorListener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                when (event.sensor.type) {
                    Sensor.TYPE_ROTATION_VECTOR, Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR -> {
                        SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                        SensorManager.getOrientation(rotationMatrix, orientationAngles)
                        val magneticAzimuthDeg = Math.toDegrees(orientationAngles[0].toDouble()).toFloat()
                        val trueNorthAzimuth = ((magneticAzimuthDeg + magneticDeclinationDeg) % 360f + 360f) % 360f
                        smoothedHeadingDeg = smoothCircularAngle(smoothedHeadingDeg, trueNorthAzimuth, alpha = 0.16f)
                    }
                    Sensor.TYPE_ACCELEROMETER -> {
                        System.arraycopy(event.values, 0, accelReading, 0, accelReading.size)
                        hasAccel = true
                    }
                    Sensor.TYPE_MAGNETIC_FIELD -> {
                        System.arraycopy(event.values, 0, magReading, 0, magReading.size)
                        hasMag = true
                    }
                }
                if (rotationSensor == null && hasAccel && hasMag) {
                    if (SensorManager.getRotationMatrix(rotationMatrix, null, accelReading, magReading)) {
                        SensorManager.getOrientation(rotationMatrix, orientationAngles)
                        val magneticAzimuthDeg = Math.toDegrees(orientationAngles[0].toDouble()).toFloat()
                        val trueNorthAzimuth = ((magneticAzimuthDeg + magneticDeclinationDeg) % 360f + 360f) % 360f
                        smoothedHeadingDeg = smoothCircularAngle(smoothedHeadingDeg, trueNorthAzimuth, alpha = 0.12f)
                    }
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
                if (sensor?.type == Sensor.TYPE_MAGNETIC_FIELD ||
                    sensor?.type == Sensor.TYPE_ROTATION_VECTOR ||
                    sensor?.type == Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR
                ) {
                    sensorAccuracy = accuracy
                }
            }
        }

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    if (rotationSensor != null) {
                        sensorManager?.registerListener(
                            sensorListener,
                            rotationSensor,
                            SensorManager.SENSOR_DELAY_UI
                        )
                    } else if (accelSensor != null && magSensor != null) {
                        sensorManager?.registerListener(
                            sensorListener,
                            accelSensor,
                            SensorManager.SENSOR_DELAY_UI
                        )
                        sensorManager?.registerListener(
                            sensorListener,
                            magSensor,
                            SensorManager.SENSOR_DELAY_UI
                        )
                    }
                }
                Lifecycle.Event.ON_PAUSE -> {
                    sensorManager?.unregisterListener(sensorListener)
                }
                else -> Unit
            }
        }

        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            sensorManager?.unregisterListener(sensorListener)
        }
    }

    val accuracyLevel = remember(hasCompassHardware, sensorAccuracy) {
        when {
            !hasCompassHardware -> CompassAccuracyLevel.UNAVAILABLE
            sensorAccuracy >= SensorManager.SENSOR_STATUS_ACCURACY_HIGH -> CompassAccuracyLevel.HIGH
            sensorAccuracy == SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM -> CompassAccuracyLevel.MEDIUM
            else -> CompassAccuracyLevel.LOW
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top Bar: Back Button + Engraved Title + Accuracy Toggle Button
            item(key = "qibla_top_bar") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onNavigateBack,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("qibla_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = "رجوع",
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        EngravedCalligraphyText(
                            text = if (showCalibrationSheet) "دقة البوصلة" else "بوصلة القبلة",
                            fontSize = 26.sp,
                            lineHeight = 38.sp,
                            solidColor = MaterialTheme.colorScheme.primary
                        )
                    }

                    Surface(
                        onClick = { showCalibrationSheet = !showCalibrationSheet },
                        shape = RoundedCornerShape(14.dp),
                        color = ext.softAccentBg,
                        border = BorderStroke(0.8.dp, ext.goldAccent.copy(alpha = 0.55f)),
                        modifier = Modifier.testTag("qibla_toggle_calibration_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Tune,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (showCalibrationSheet) "عرض البوصلة" else "دقة البوصلة",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            if (!showCalibrationSheet) {
                // Main Luxury Emerald Qibla Compass Card (Matching Reference Image 1796071961919)
                item(key = "qibla_main_compass_card") {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("qibla_compass_hero_card"),
                        shape = RoundedCornerShape(26.dp),
                        color = TealPrimary,
                        border = BorderStroke(
                            width = if (isAlignedWithQibla) 2.2.dp else 1.2.dp,
                            color = if (isAlignedWithQibla) GoldAccent else GoldAccent.copy(alpha = 0.55f)
                        )
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            TealPrimary,
                                            TealPrimaryDark,
                                            Color(0xFF0A2E27)
                                        )
                                    )
                                )
                                .padding(horizontal = 20.dp, vertical = 24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                // Current Location Pill
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = Color(0x33FFFFFF),
                                    border = BorderStroke(0.8.dp, GoldAccent.copy(alpha = 0.6f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.LocationOn,
                                            contentDescription = null,
                                            tint = GoldAccent,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "$cityName — $countryName",
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                color = Color.White,
                                                fontWeight = FontWeight.Bold
                                            )
                                        )
                                    }
                                }

                                // Kaaba Emblem at Top of Dial
                                KaabaTopBadge(isAligned = isAlignedWithQibla)

                                // Interactive Golden Compass Dial
                                InteractiveGoldenCompassDial(
                                    deviceHeadingDeg = smoothedHeadingDeg,
                                    qiblaAngleDeg = qiblaDegFloat,
                                    relativeQiblaDeg = relativeQiblaRotation,
                                    isAligned = isAlignedWithQibla,
                                    modifier = Modifier
                                        .size(268.dp)
                                        .testTag("qibla_compass_canvas")
                                )

                                // Large Degree Readout (e.g. °135)
                                Text(
                                    text = "${qiblaBearingDegrees.toInt()}°",
                                    style = MaterialTheme.typography.displaySmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 44.sp,
                                        color = if (isAlignedWithQibla) GoldAccent else Color.White
                                    ),
                                    modifier = Modifier.testTag("qibla_degree_readout")
                                )

                                // Subtitle: اتجاه القبلة • مكة المكرمة • مضبوط بدقة
                                Text(
                                    text = if (isAlignedWithQibla) {
                                        "اتجاه القبلة متطابق الآن • الكعبة المشرفة أمامك"
                                    } else {
                                        "اتجاه القبلة • مكة المكرمة • ${accuracyLevel.labelAr}"
                                    },
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        color = if (isAlignedWithQibla) Color(0xFFF7E4B5) else Color.White.copy(alpha = 0.92f),
                                        fontWeight = FontWeight.Bold
                                    ),
                                    textAlign = TextAlign.Center
                                )

                                // Distance & Live Heading Strip
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = Color(0x26FFFFFF),
                                    border = BorderStroke(0.7.dp, GoldAccent.copy(alpha = 0.4f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 12.dp),
                                        horizontalArrangement = Arrangement.SpaceEvenly,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(
                                                text = "المسافة لمكة المكرمة",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White.copy(alpha = 0.78f)
                                            )
                                            Text(
                                                text = String.format(Locale.US, "%,.0f كم", distanceToKaabaKm),
                                                style = MaterialTheme.typography.titleSmall.copy(
                                                    color = Color.White,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            )
                                        }

                                        Box(
                                            modifier = Modifier
                                                .width(1.dp)
                                                .height(28.dp)
                                                .background(GoldAccent.copy(alpha = 0.4f))
                                        )

                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(
                                                text = if (hasCompassHardware) "اتجاه الهاتف الحالي" else "الانحراف المغناطيسي",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White.copy(alpha = 0.78f)
                                            )
                                            Text(
                                                text = if (hasCompassHardware) {
                                                    "${smoothedHeadingDeg.toInt()}° شمال حقيقي"
                                                } else {
                                                    String.format(Locale.US, "%+.1f°", magneticDeclinationDeg)
                                                },
                                                style = MaterialTheme.typography.titleSmall.copy(
                                                    color = GoldAccent,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Sensor Fallback Notice if device lacks magnetometer
                if (!hasCompassHardware) {
                    item(key = "qibla_no_sensor_fallback") {
                        RafiqCard(
                            modifier = Modifier.fillMaxWidth(),
                            containerColor = ext.warningBg
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Warning,
                                        contentDescription = null,
                                        tint = ext.warningText
                                    )
                                    Text(
                                        text = "جهازك لا يحتوي على مستشعر بوصلة مغناطيسي",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = ext.warningText
                                    )
                                }
                                Text(
                                    text = "زاوية القبلة الفلكية لموقعك هي ${String.format(Locale.US, "%.1f°", qiblaBearingDegrees)} من الشمال الحقيقي باتجاه الكعبة المشرفة. يمكنك فتح الاتجاه مباشرة على الخريطة للمعاينة البصرية.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                OutlinedButton(
                                    onClick = {
                                        runCatching {
                                            val mapUri = Uri.parse("geo:$KAABA_LAT,$KAABA_LON?q=$KAABA_LAT,$KAABA_LON(الكعبة المشرفة)")
                                            context.startActivity(Intent(Intent.ACTION_VIEW, mapUri))
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Filled.Map, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("معاينة اتجاه مكة المكرمة على الخريطة")
                                }
                            }
                        }
                    }
                }

                // Calibration Hint Card at bottom of Compass
                item(key = "qibla_calibration_hint_card") {
                    RafiqCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showCalibrationSheet = true }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = ext.softAccentBg,
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Filled.Explore,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                Column {
                                    Text(
                                        text = "دقة البوصلة: ${accuracyLevel.labelAr}",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "اضغط لفتح شاشة معايرة المستشعر وتحريك الهاتف على شكل رقم 8",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Text(
                                text = "معايرة",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            } else {
                // Compass Accuracy & Calibration Screen (Matching Reference Image 1796071955616)
                item(key = "qibla_calibration_screen") {
                    CompassCalibrationContent(
                        accuracyLevel = accuracyLevel,
                        cityName = cityName,
                        countryName = countryName,
                        distanceToKaabaKm = distanceToKaabaKm,
                        qiblaDegrees = qiblaBearingDegrees,
                        magneticDeclination = magneticDeclinationDeg,
                        onRecalibrateDone = {
                            triggerSubtleHapticTick(context)
                            showCalibrationSheet = false
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun KaabaTopBadge(isAligned: Boolean) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isAligned) GoldAccent else Color(0xFF1A2421),
        border = BorderStroke(1.5.dp, GoldAccent),
        modifier = Modifier.size(48.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            // Stylized Kaaba cube with golden Kiswah band
            Canvas(modifier = Modifier.size(26.dp)) {
                val w = size.width
                val h = size.height
                drawRoundRect(
                    color = Color(0xFF141B19),
                    topLeft = Offset(w * 0.1f, h * 0.12f),
                    size = androidx.compose.ui.geometry.Size(w * 0.8f, h * 0.78f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(4f, 4f)
                )
                // Golden Kiswah belt
                drawRect(
                    color = Color(0xFFD8B878),
                    topLeft = Offset(w * 0.1f, h * 0.32f),
                    size = androidx.compose.ui.geometry.Size(w * 0.8f, h * 0.14f)
                )
                // Golden door
                drawRect(
                    color = Color(0xFFD8B878),
                    topLeft = Offset(w * 0.52f, h * 0.56f),
                    size = androidx.compose.ui.geometry.Size(w * 0.16f, h * 0.34f)
                )
            }
        }
    }
}

@Composable
private fun InteractiveGoldenCompassDial(
    deviceHeadingDeg: Float,
    qiblaAngleDeg: Float,
    relativeQiblaDeg: Float,
    isAligned: Boolean,
    modifier: Modifier = Modifier
) {
    val goldColor = Color(0xFFD8B878)
    val deepGoldColor = Color(0xFFC4A46B)
    val dialRingBg = Color(0xFF0A2E27)

    Canvas(modifier = modifier) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val radius = size.minDimension / 2f

        // Outer glowing halo when aligned with Qibla
        if (isAligned) {
            drawCircle(
                color = goldColor.copy(alpha = 0.25f),
                radius = radius,
                center = center
            )
        }

        // Main dark emerald compass盘
        drawCircle(
            color = dialRingBg,
            radius = radius * 0.92f,
            center = center
        )

        // Outer double golden bezel
        drawCircle(
            color = goldColor,
            radius = radius * 0.92f,
            center = center,
            style = Stroke(width = 3.dp.toPx())
        )
        drawCircle(
            color = deepGoldColor.copy(alpha = 0.45f),
            radius = radius * 0.84f,
            center = center,
            style = Stroke(width = 1.2.dp.toPx())
        )

        // Rotate compass tick marks opposite to device heading so North points to True North
        rotate(degrees = -deviceHeadingDeg, pivot = center) {
            for (deg in 0 until 360 step 6) {
                val isCardinal = deg % 90 == 0
                val isMajor = deg % 30 == 0
                val rad = Math.toRadians((deg - 90).toDouble())
                val outerR = radius * 0.82f
                val innerR = when {
                    isCardinal -> radius * 0.68f
                    isMajor -> radius * 0.73f
                    else -> radius * 0.77f
                }
                val start = Offset(
                    x = center.x + (outerR * cos(rad)).toFloat(),
                    y = center.y + (outerR * sin(rad)).toFloat()
                )
                val end = Offset(
                    x = center.x + (innerR * cos(rad)).toFloat(),
                    y = center.y + (innerR * sin(rad)).toFloat()
                )
                drawLine(
                    color = if (deg == 0) Color(0xFFFFD98E) else goldColor.copy(alpha = if (isMajor) 0.85f else 0.4f),
                    start = start,
                    end = end,
                    strokeWidth = if (isCardinal) 3.dp.toPx() else if (isMajor) 1.8.dp.toPx() else 1.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }

        // Rotate Golden Qibla Needle toward relative Qibla angle
        rotate(degrees = relativeQiblaDeg, pivot = center) {
            val tipY = center.y - radius * 0.66f
            val tailY = center.y + radius * 0.42f
            val halfWidth = radius * 0.085f

            // North/Qibla golden pointer triangle
            val qiblaPath = Path().apply {
                moveTo(center.x, tipY)
                lineTo(center.x + halfWidth, center.y)
                lineTo(center.x, center.y - radius * 0.06f)
                lineTo(center.x - halfWidth, center.y)
                close()
            }
            drawPath(
                path = qiblaPath,
                color = if (isAligned) Color(0xFFFFE5A3) else goldColor
            )

            // Tail pointer
            val tailPath = Path().apply {
                moveTo(center.x, tailY)
                lineTo(center.x + halfWidth * 0.65f, center.y)
                lineTo(center.x - halfWidth * 0.65f, center.y)
                close()
            }
            drawPath(
                path = tailPath,
                color = goldColor.copy(alpha = 0.35f)
            )
        }

        // Center golden pivot jewel
        drawCircle(
            color = goldColor,
            radius = radius * 0.09f,
            center = center
        )
        drawCircle(
            color = dialRingBg,
            radius = radius * 0.04f,
            center = center
        )
    }
}

@Composable
private fun CompassCalibrationContent(
    accuracyLevel: CompassAccuracyLevel,
    cityName: String,
    countryName: String,
    distanceToKaabaKm: Double,
    qiblaDegrees: Double,
    magneticDeclination: Float,
    onRecalibrateDone: () -> Unit
) {
    val ext = MaterialTheme.rafiqColors
    val infiniteTransition = rememberInfiniteTransition(label = "figure8Calibration")
    val figure8Phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 6.283185f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "figure8Phase"
    )

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // 1. Live Sensor Accuracy Status Card
        RafiqCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = ext.softAccentBg,
                    border = BorderStroke(1.2.dp, ext.goldAccent),
                    modifier = Modifier.size(64.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }

                Text(
                    text = "دقة البوصلة: ${accuracyLevel.labelAr}",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )

                Text(
                    text = accuracyLevel.descriptionAr,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }

        // 2. Makkah & Kaaba Reference Coordinates Card
        RafiqCard(
            modifier = Modifier.fillMaxWidth(),
            containerColor = ext.softAccentBg
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.LocationOn,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "الكعبة المشرفة — مكة المكرمة",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = "الموقع الحالي: $cityName ($countryName)\n" +
                        "زاوية القبلة الحقيقية: ${String.format(Locale.US, "%.2f°", qiblaDegrees)} من الشمال الحقيقي\n" +
                        "المسافة الكروية للكعبة: ${String.format(Locale.US, "%,.1f كم", distanceToKaabaKm)}\n" +
                        "تصحيح الانحراف المغناطيسي: ${String.format(Locale.US, "%+.2f°", magneticDeclination)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        // 3. Figure-8 Animated Calibration Card + Recalibrate Action
        RafiqCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "طريقة معايرة البوصلة (حركة رقم 8)",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )

                // Animated Figure-8 (∞) infinity path canvas
                val primaryColor = MaterialTheme.colorScheme.primary
                val goldColor = ext.goldAccent
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp)
                ) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val a = size.width * 0.28f
                    val b = size.height * 0.34f

                    val path = Path()
                    val steps = 72
                    for (i in 0..steps) {
                        val t = (i.toFloat() / steps) * 6.283185f
                        val x = cx + a * sin(t)
                        val y = cy + b * sin(t) * cos(t)
                        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    drawPath(
                        path = path,
                        color = primaryColor.copy(alpha = 0.28f),
                        style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                    )

                    val dotX = cx + a * sin(figure8Phase)
                    val dotY = cy + b * sin(figure8Phase) * cos(figure8Phase)
                    drawCircle(
                        color = goldColor,
                        radius = 10.dp.toPx(),
                        center = Offset(dotX, dotY)
                    )
                    drawCircle(
                        color = primaryColor,
                        radius = 5.dp.toPx(),
                        center = Offset(dotX, dotY)
                    )
                }

                Text(
                    text = "أمسك الهاتف بعيداً عن الأغلفة المعدنية أو المغناطيسية، وحرّكه في الهواء على شكل رقم 8 (∞) ثلاث مرات لتحقيق أعلى دقة للمستشعر.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Button(
                    onClick = onRecalibrateDone,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("qibla_recalibrate_confirm_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ext.solidActionBg,
                        contentColor = ext.solidActionContent
                    )
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "إعادة المعايرة والعودة للبوصلة",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }
        }
    }
}

private fun triggerSubtleHapticTick(context: Context) {
    runCatching {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        if (vibrator?.hasVibrator() == true) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                vibrator.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK))
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(18L, VibrationEffect.DEFAULT_AMPLITUDE))
            }
        }
    }
}
