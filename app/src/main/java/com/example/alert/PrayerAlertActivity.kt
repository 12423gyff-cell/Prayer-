package com.example.alert

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.MainActivity
import com.example.R
import com.example.RafiqApplication
import com.example.audio.AudioPlaybackPhase
import com.example.audio.AudioPlaybackUiState
import com.example.scheduler.NotificationHelper
import com.example.scheduler.PrayerAlertForegroundService
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.GoldSoftContainer
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.IvoryBackground
import com.example.ui.theme.RafiqTheme
import com.example.ui.theme.SoftMintCard
import com.example.ui.theme.TealPrimary

class PrayerAlertActivity : ComponentActivity() {

    private var notificationId: Int = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        configureLockScreenWindow()

        val app = application as RafiqApplication
        val prayerId = intent.getStringExtra(NotificationHelper.EXTRA_PRAYER_ID) ?: "fard_fajr"
        val prayerName = intent.getStringExtra(NotificationHelper.EXTRA_PRAYER_NAME) ?: "صلاة الفجر"
        val isFard = intent.getBooleanExtra(NotificationHelper.EXTRA_IS_FARD, true)
        val formattedTime = intent.getStringExtra(NotificationHelper.EXTRA_FORMATTED_TIME) ?: ""
        val subtitle = intent.getStringExtra(NotificationHelper.EXTRA_SUBTITLE)
            ?: if (isFard) "حيّ على الصلاة" else ""
        notificationId = intent.getIntExtra(NotificationHelper.EXTRA_NOTIFICATION_ID, 0)

        setContent {
            RafiqTheme(darkTheme = false) {
                val audioState by app.container.audioManager.playbackState.collectAsStateWithLifecycle()

                BackHandler {
                    stopAudioAndFinish()
                }

                PrayerAlertScreen(
                    prayerName = prayerName,
                    isFard = isFard,
                    formattedTime = formattedTime,
                    subtitle = subtitle,
                    audioState = audioState,
                    onOpenDetails = {
                        app.container.audioManager.stop()
                        PrayerAlertForegroundService.stopAlert(this, notificationId)
                        app.container.notificationHelper.cancelNotification(notificationId)
                        val detailPrayerId = if (prayerId == "sunrise") "nafilah_duha" else prayerId
                        val openIntent = Intent(this, MainActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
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

    private fun stopAudioAndFinish() {
        val app = application as? RafiqApplication
        app?.container?.audioManager?.stop()
        PrayerAlertForegroundService.stopAlert(this, notificationId)
        app?.container?.notificationHelper?.cancelNotification(notificationId)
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

@Composable
fun PrayerAlertScreen(
    prayerName: String,
    isFard: Boolean,
    formattedTime: String,
    subtitle: String,
    audioState: AudioPlaybackUiState,
    onOpenDetails: () -> Unit,
    onDismiss: () -> Unit
) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        // Serene modern Islamic Adhan backdrop with translucent arabesque arch & calm waves
        Image(
            painter = painterResource(R.drawable.img_adhan_alert_backdrop),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF04342D).copy(alpha = 0.16f))
        )

        Card(
            modifier = Modifier
                .padding(24.dp)
                .fillMaxWidth()
                .widthIn(max = 420.dp),
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(containerColor = IvoryBackground),
            elevation = CardDefaults.cardElevation(defaultElevation = 10.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 30.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(GoldSoftContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.NotificationsActive,
                        contentDescription = stringResource(R.string.cd_alert_bell),
                        tint = GoldAccent,
                        modifier = Modifier.size(36.dp)
                    )
                }

                Spacer(modifier = Modifier.height(2.dp))

                Text(
                    text = if (isFard) "حان الآن وقت\n$prayerName" else "تذكير بـ\n$prayerName",
                    style = MaterialTheme.typography.headlineMedium,
                    color = InkPrimary,
                    textAlign = TextAlign.Center,
                    lineHeight = 36.sp
                )

                if (formattedTime.isNotBlank()) {
                    Text(
                        text = formattedTime,
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = TealPrimary,
                        textAlign = TextAlign.Center
                    )
                }

                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = InkSecondary,
                        textAlign = TextAlign.Center
                    )
                }

                // Visual 3-stage audio sequence progress bar for Fard & Jumuah
                if (isFard) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("alert_audio_phase_stepper"),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AlertPhaseChip(
                            label = "1. الإعلان",
                            active = audioState.phase == AudioPlaybackPhase.PLAYING_ANNOUNCEMENT,
                            modifier = Modifier.weight(1f)
                        )
                        AlertPhaseChip(
                            label = "2. الأذان",
                            active = audioState.phase == AudioPlaybackPhase.PLAYING_ADHAN,
                            modifier = Modifier.weight(1f)
                        )
                        AlertPhaseChip(
                            label = "3. الدعاء",
                            active = audioState.phase == AudioPlaybackPhase.PLAYING_POST_ADHAN_DUA,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                val statusLabel = when (audioState.phase) {
                    AudioPlaybackPhase.PLAYING_ANNOUNCEMENT ->
                        "جارٍ تشغيل الإعلان: ${audioState.activeTrackLabel.orEmpty()}"
                    AudioPlaybackPhase.PLAYING_ADHAN ->
                        "جارٍ تشغيل الأذان: ${audioState.activeTrackLabel.orEmpty()}"
                    AudioPlaybackPhase.PLAYING_POST_ADHAN_DUA ->
                        "جارٍ تشغيل الدعاء بعد الأذان"
                    AudioPlaybackPhase.PREVIEWING ->
                        "معاينة الصوت: ${audioState.activeTrackLabel.orEmpty()}"
                    AudioPlaybackPhase.IDLE ->
                        "جاهز • تم إيقاف الصوت أو انتهى التشغيل"
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = SoftMintCard
                ) {
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = TealPrimary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                Button(
                    onClick = onOpenDetails,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("alert_open_details_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TealPrimary,
                        contentColor = Color.White
                    )
                ) {
                    Text(
                        text = stringResource(R.string.open_prayer_details),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                }

                Button(
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("alert_dismiss_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFE7EBE9),
                        contentColor = InkPrimary
                    )
                ) {
                    Text(
                        text = stringResource(R.string.close_alert),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }
        }
    }
}

@Composable
private fun AlertPhaseChip(
    label: String,
    active: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = if (active) TealPrimary else SoftMintCard
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (active) Color.White else InkSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp)
        )
    }
}
