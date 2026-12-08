package com.example.alert

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import com.example.MainActivity
import com.example.R
import com.example.RafiqApplication
import com.example.scheduler.NotificationHelper
import com.example.scheduler.PrayerAlertForegroundService
import com.example.ui.components.EmeraldRichMid
import com.example.ui.components.GlowingGoldenBellBadge
import com.example.ui.components.GoldOrnamentMid
import com.example.ui.components.GoldenMihrabCard
import com.example.ui.components.IslamicEmeraldGeometricBackdrop
import com.example.ui.theme.KhalidArtBoldFontFamily
import com.example.ui.theme.RafiqTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class PrayerAlertActivity : ComponentActivity() {

    private val prayerIdState = mutableStateOf("fard_fajr")
    private val prayerNameState = mutableStateOf("صلاة الفجر")
    private val isFardState = mutableStateOf(true)
    private val formattedTimeState = mutableStateOf("")
    private val subtitleState = mutableStateOf("حي على الصلاة")
    private val muezzinNameState = mutableStateOf("")
    private val notificationIdState = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        configureLockScreenWindow()
        readAlertExtras(intent)
        resolveActiveMuezzinName()

        val app = application as RafiqApplication

        setContent {
            RafiqTheme(darkTheme = false) {
                BackHandler {
                    stopAudioAndFinish()
                }

                PrayerAlertScreen(
                    prayerName = prayerNameState.value,
                    isFard = isFardState.value,
                    formattedTime = formattedTimeState.value,
                    subtitle = subtitleState.value,
                    muezzinName = muezzinNameState.value,
                    onOpenDetails = {
                        val currentNotifId = notificationIdState.intValue
                        val currentPrayerId = prayerIdState.value
                        app.container.audioManager.stop()
                        PrayerAlertForegroundService.stopAlert(this, currentNotifId)
                        app.container.notificationHelper.cancelNotification(currentNotifId)
                        val detailPrayerId = if (currentPrayerId == "sunrise") "nafilah_duha" else currentPrayerId
                        val openIntent = Intent(this, MainActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                            putExtra(NotificationHelper.EXTRA_PRAYER_ID, detailPrayerId)
                        }
                        startActivity(openIntent)
                        finish()
                    },
                    onDismiss = {
                        stopAudioAndFinish()
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        readAlertExtras(intent)
        resolveActiveMuezzinName()
    }

    private fun readAlertExtras(intent: Intent?) {
        val pid = intent?.getStringExtra(NotificationHelper.EXTRA_PRAYER_ID) ?: "fard_fajr"
        val pname = intent?.getStringExtra(NotificationHelper.EXTRA_PRAYER_NAME) ?: "صلاة الفجر"
        val fard = intent?.getBooleanExtra(NotificationHelper.EXTRA_IS_FARD, true) ?: true
        val ftime = intent?.getStringExtra(NotificationHelper.EXTRA_FORMATTED_TIME) ?: ""
        val rawSub = intent?.getStringExtra(NotificationHelper.EXTRA_SUBTITLE).orEmpty()
        val extraMuezzin = intent?.getStringExtra(NotificationHelper.EXTRA_MUEZZIN_NAME).orEmpty()
        val cleanSubtitle = when {
            fard && (rawSub.isBlank() || rawSub.startsWith("اختبار") || rawSub.startsWith("معاينة")) -> "حي على الصلاة"
            rawSub.isNotBlank() -> rawSub
            fard -> "حي على الصلاة"
            else -> ""
        }
        prayerIdState.value = pid
        prayerNameState.value = pname
        isFardState.value = fard
        formattedTimeState.value = ftime
        subtitleState.value = cleanSubtitle
        muezzinNameState.value = extraMuezzin
        notificationIdState.intValue = intent?.getIntExtra(NotificationHelper.EXTRA_NOTIFICATION_ID, 0) ?: 0
    }

    private fun resolveActiveMuezzinName() {
        if (!isFardState.value || muezzinNameState.value.isNotBlank()) return
        val app = application as? RafiqApplication ?: return
        val currentPrayerId = prayerIdState.value
        lifecycleScope.launch {
            val resolved = withContext(Dispatchers.IO) {
                runCatching {
                    val settings = app.container.settingsRepository.getSettingsOnce()
                    if (!settings.adhanEnabled) return@runCatching ""
                    val prayerState = app.container.prayerRepository.getPrayerWithStateOnce(currentPrayerId)
                    val chosenId = prayerState?.userState?.selectedAudioId?.ifBlank { settings.selectedMuezzinId }
                        ?: settings.selectedMuezzinId
                    val manifest = app.container.audioManifestRepository.refresh()
                    manifest.findEffectiveMuezzin(chosenId)?.displayName.orEmpty()
                }.getOrDefault("")
            }
            if (resolved.isNotBlank()) {
                muezzinNameState.value = resolved
            }
        }
    }

    private fun stopAudioAndFinish() {
        val currentNotifId = notificationIdState.intValue
        val app = application as? RafiqApplication
        app?.container?.audioManager?.stop()
        PrayerAlertForegroundService.stopAlert(this, currentNotifId)
        app?.container?.notificationHelper?.cancelNotification(currentNotifId)
        finish()
    }

    private fun configureLockScreenWindow() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
    }
}

private fun vocalizedPrayerTitle(prayerName: String, isFard: Boolean): String {
    if (!isFard) return "تَذْكِيرٌ بِوَقْتِ\n$prayerName"
    val clean = prayerName.trim()
    val vocalized = when {
        clean.contains("الفجر") -> "صَلَاةِ الفَجْرِ"
        clean.contains("الظهر") -> "صَلَاةِ الظُّهْرِ"
        clean.contains("العصر") -> "صَلَاةِ العَصْرِ"
        clean.contains("المغرب") -> "صَلَاةِ المَغْرِبِ"
        clean.contains("العشاء") -> "صَلَاةِ العِشَاءِ"
        clean.contains("الجمعة") -> "صَلَاةِ الجُمُعَةِ"
        clean.startsWith("صلاة ") -> clean
        else -> "صلاة $clean"
    }
    return "حَانَ الآنَ وَقْتُ\n$vocalized"
}

@Composable
fun PrayerAlertScreen(
    prayerName: String,
    isFard: Boolean,
    formattedTime: String,
    subtitle: String,
    muezzinName: String = "",
    onOpenDetails: () -> Unit,
    onDismiss: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag("prayer_alert_screen"),
        contentAlignment = Alignment.Center
    ) {
        // Full-screen emerald Islamic geometric lattice backdrop matching reference design
        IslamicEmeraldGeometricBackdrop()

        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 22.dp, vertical = 20.dp),
            contentAlignment = Alignment.Center
        ) {
            GoldenMihrabCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 390.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Glowing golden ringing bell icon with animated acoustic waves
                    GlowingGoldenBellBadge(
                        contentDescription = stringResource(R.string.cd_alert_bell)
                    )

                    Spacer(modifier = Modifier.height(2.dp))

                    // Bold vocalized Arabic headline
                    Text(
                        text = vocalizedPrayerTitle(prayerName, isFard),
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontFamily = KhalidArtBoldFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 29.sp,
                            lineHeight = 46.sp,
                            platformStyle = PlatformTextStyle(includeFontPadding = true),
                            lineHeightStyle = LineHeightStyle(
                                alignment = LineHeightStyle.Alignment.Center,
                                trim = LineHeightStyle.Trim.None
                            )
                        ),
                        color = Color(0xFF101715),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag("alert_headline_text")
                    )

                    // Prominent emerald formatted prayer time
                    if (formattedTime.isNotBlank()) {
                        Text(
                            text = formattedTime,
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontFamily = KhalidArtBoldFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 40.sp,
                                lineHeight = 52.sp,
                                platformStyle = PlatformTextStyle(includeFontPadding = true)
                            ),
                            color = EmeraldRichMid,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            modifier = Modifier.testTag("alert_time_text")
                        )
                    }

                    // Active Adhan Muezzin row with acoustic waveform icon (or subtitle for non-Fard)
                    val audioCaption = when {
                        isFard && muezzinName.isNotBlank() -> "صوت الأذان: $muezzinName"
                        subtitle.isNotBlank() -> subtitle
                        else -> ""
                    }
                    if (audioCaption.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                                .testTag("alert_muezzin_row")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.GraphicEq,
                                contentDescription = null,
                                tint = EmeraldRichMid,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = audioCaption,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = KhalidArtBoldFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 15.sp
                                ),
                                color = Color(0xFF33433E),
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Warm golden primary CTA: فتح التفاصيل
                    Button(
                        onClick = onOpenDetails,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("alert_open_details_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = GoldOrnamentMid,
                            contentColor = Color.White
                        ),
                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 2.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.open_prayer_details),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = KhalidArtBoldFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp
                            )
                        )
                    }

                    // Clean ivory outlined secondary CTA: إغلاق التنبيه
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("alert_dismiss_button"),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.1.dp, Color(0xFFD5CEBE)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = Color(0xFFFAF8F3),
                            contentColor = Color(0xFF18221F)
                        )
                    ) {
                        Text(
                            text = stringResource(R.string.close_alert),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = KhalidArtBoldFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp
                            )
                        )
                    }
                }
            }
        }
    }
}
