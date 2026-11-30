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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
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
import com.example.MainActivity
import com.example.R
import com.example.RafiqApplication
import com.example.scheduler.NotificationHelper
import com.example.scheduler.PrayerAlertForegroundService
import com.example.ui.theme.CairoFontFamily
import com.example.ui.theme.RafiqTheme

class PrayerAlertActivity : ComponentActivity() {

    private val prayerIdState = mutableStateOf("fard_fajr")
    private val prayerNameState = mutableStateOf("صلاة الفجر")
    private val isFardState = mutableStateOf(true)
    private val formattedTimeState = mutableStateOf("")
    private val subtitleState = mutableStateOf("حي على الصلاة")
    private val notificationIdState = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        configureLockScreenWindow()
        readAlertExtras(intent)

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
    }

    private fun readAlertExtras(intent: Intent?) {
        val pid = intent?.getStringExtra(NotificationHelper.EXTRA_PRAYER_ID) ?: "fard_fajr"
        val pname = intent?.getStringExtra(NotificationHelper.EXTRA_PRAYER_NAME) ?: "صلاة الفجر"
        val fard = intent?.getBooleanExtra(NotificationHelper.EXTRA_IS_FARD, true) ?: true
        val ftime = intent?.getStringExtra(NotificationHelper.EXTRA_FORMATTED_TIME) ?: ""
        val rawSub = intent?.getStringExtra(NotificationHelper.EXTRA_SUBTITLE).orEmpty()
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
        notificationIdState.intValue = intent?.getIntExtra(NotificationHelper.EXTRA_NOTIFICATION_ID, 0) ?: 0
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

@Composable
fun PrayerAlertScreen(
    prayerName: String,
    isFard: Boolean,
    formattedTime: String,
    subtitle: String,
    onOpenDetails: () -> Unit,
    onDismiss: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF04352E))
            .testTag("prayer_alert_screen"),
        contentAlignment = Alignment.Center
    ) {
        // Full-screen dark emerald satin silk wave background matching reference design
        Image(
            painter = painterResource(R.drawable.img_adhan_alert_backdrop),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        Card(
            modifier = Modifier
                .padding(horizontal = 24.dp, vertical = 24.dp)
                .fillMaxWidth()
                .widthIn(max = 400.dp),
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 14.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Soft golden circle with golden bell icon
                Box(
                    modifier = Modifier
                        .size(76.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFF6E8C8)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.NotificationsActive,
                        contentDescription = stringResource(R.string.cd_alert_bell),
                        tint = Color(0xFFC58F2B),
                        modifier = Modifier.size(38.dp)
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = if (isFard) "حان الآن وقت\n$prayerName" else "تذكير بـ\n$prayerName",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = CairoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 28.sp,
                        lineHeight = 38.sp
                    ),
                    color = Color(0xFF101615),
                    textAlign = TextAlign.Center
                )

                if (formattedTime.isNotBlank()) {
                    Text(
                        text = formattedTime,
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = CairoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 26.sp
                        ),
                        color = Color(0xFF101615),
                        textAlign = TextAlign.Center
                    )
                }

                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = CairoFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 20.sp
                        ),
                        color = Color(0xFF1A2220),
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Button(
                    onClick = onOpenDetails,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("alert_open_details_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF06483E),
                        contentColor = Color.White
                    )
                ) {
                    Text(
                        text = stringResource(R.string.open_prayer_details),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = CairoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp
                        )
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
                        containerColor = Color(0xFFE3E5E4),
                        contentColor = Color(0xFF101615)
                    )
                ) {
                    Text(
                        text = stringResource(R.string.close_alert),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = CairoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp
                        )
                    )
                }
            }
        }
    }
}
