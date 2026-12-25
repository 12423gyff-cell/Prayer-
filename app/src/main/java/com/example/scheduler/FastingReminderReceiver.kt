package com.example.scheduler

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.RafiqApplication
import com.example.domain.HijriFastingEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.TimeZone

/**
 * مستقبل تنبيهات الصيام المسنون وأفعال الإشعار التفاعلية:
 * - ACTION_NIGHT_BEFORE_FASTING: يعرض إشعاراً موسّعاً بالحديث النبوي مع أزرار تفاعلية ويشغّل المقطع الصوتي اختيارياً.
 * - ACTION_INTEND_FAST_SUHOOR: يجدول منبه السحور قبل فجر الغد تلقائياً ويلغي إشعار المساء.
 * - ACTION_SNOOZE_ONE_HOUR: يؤجّل تذكير الصيام ساعة كاملة.
 * - ACTION_SUHOOR_ALARM: يعرض تنبيه وقت السحور قبل أذان الفجر.
 */
class FastingReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val app = context.applicationContext as? RafiqApplication ?: return
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val container = app.container
                val settings = container.settingsRepository.getSettingsOnce()
                when (action) {
                    ACTION_NIGHT_BEFORE_FASTING -> {
                        val title = intent.getStringExtra(EXTRA_TITLE_AR).orEmpty()
                            .ifBlank { "تذكير بصيام الغد المسنون" }
                        val hadith = intent.getStringExtra(EXTRA_HADITH_AR).orEmpty()
                        val hijri = intent.getStringExtra(EXTRA_HIJRI_AR).orEmpty()
                        val clipId = intent.getStringExtra(EXTRA_AUDIO_CLIP_ID).orEmpty()
                            .ifBlank { HijriFastingEngine.CLIP_MON_THU_HADITH_ID }
                        val fajrMillis = intent.getLongExtra(EXTRA_FAJR_MILLIS, 0L)
                            .takeIf { it > System.currentTimeMillis() }
                            ?: (System.currentTimeMillis() + 8 * 3_600_000L)

                        val suhoorPi = createSuhoorActionPendingIntent(
                            context = context,
                            fajrMillis = fajrMillis,
                            leadMinutes = settings.suhoorLeadMinutesBeforeFajr
                        )
                        val snoozePi = createSnoozeActionPendingIntent(
                            context = context,
                            titleAr = title,
                            hadithTextAr = hadith,
                            hijriDateAr = hijri,
                            audioClipId = clipId,
                            fastingDayFajrMillis = fajrMillis
                        )
                        val notification = container.notificationHelper.buildFastingReminderNotification(
                            titleAr = title,
                            hadithTextAr = hadith,
                            hijriDateAr = hijri,
                            suhoorPendingIntent = suhoorPi,
                            snoozePendingIntent = snoozePi
                        )
                        container.notificationHelper.showBuiltNotification(
                            NotificationHelper.FASTING_NOTIFICATION_ID,
                            notification
                        )
                        if (settings.playFastingVoiceWithNotification) {
                            val clip = container.voiceReminderRepository.getCatalogSync()
                                .verifiedClips.firstOrNull { it.id == clipId }
                            if (clip != null) {
                                val played = container.audioManager.playVoiceReminderClip(
                                    track = clip.toAudioTrackEntry(),
                                    bypassSilentCheck = false
                                )
                                if (played) {
                                    container.settingsRepository.setLastPlayedVoiceClipId(clip.id)
                                }
                            }
                        }
                        // Roll forward to the next upcoming Sunnah fasting night
                        container.fastingReminderScheduler.rescheduleNextFastingReminder()
                    }

                    ACTION_INTEND_FAST_SUHOOR -> {
                        val fajrMillis = intent.getLongExtra(EXTRA_FAJR_MILLIS, 0L)
                        val leadMinutes = intent.getIntExtra(EXTRA_SUHOOR_LEAD_MIN, settings.suhoorLeadMinutesBeforeFajr)
                        container.notificationHelper.cancelNotification(NotificationHelper.FASTING_NOTIFICATION_ID)
                        if (fajrMillis > System.currentTimeMillis()) {
                            val triggerAt = container.fastingReminderScheduler.scheduleSuhoorForFajr(
                                fajrMillis = fajrMillis,
                                leadMinutes = leadMinutes
                            )
                            val tz = TimeZone.getTimeZone(settings.timeZoneId)
                            val timeStr = container.prayerTimeEngine.formatTime(triggerAt, tz, settings.use24HourFormat)
                            val confirmNotif = container.notificationHelper.buildSuhoorNotification(
                                titleAr = "تقبّل الله نيتك — جُدول منبه السحور",
                                subtitleAr = "سيصلك تنبيه السحور الساعة $timeStr قبل أذان الفجر بـ $leadMinutes دقيقة"
                            )
                            container.notificationHelper.showBuiltNotification(
                                NotificationHelper.SUHOOR_NOTIFICATION_ID,
                                confirmNotif
                            )
                        }
                    }

                    ACTION_SNOOZE_ONE_HOUR -> {
                        val title = intent.getStringExtra(EXTRA_TITLE_AR).orEmpty().ifBlank { "تذكير بصيام الغد المسنون" }
                        val hadith = intent.getStringExtra(EXTRA_HADITH_AR).orEmpty()
                        val hijri = intent.getStringExtra(EXTRA_HIJRI_AR).orEmpty()
                        val clipId = intent.getStringExtra(EXTRA_AUDIO_CLIP_ID).orEmpty()
                        val fajrMillis = intent.getLongExtra(EXTRA_FAJR_MILLIS, 0L)
                        container.notificationHelper.cancelNotification(NotificationHelper.FASTING_NOTIFICATION_ID)
                        container.fastingReminderScheduler.scheduleSnoozeOneHour(
                            titleAr = title,
                            hadithTextAr = hadith,
                            hijriDateAr = hijri,
                            audioClipId = clipId,
                            fastingDayFajrMillis = fajrMillis
                        )
                    }

                    ACTION_SUHOOR_ALARM -> {
                        val title = intent.getStringExtra(EXTRA_TITLE_AR).orEmpty().ifBlank { "حان وقت السحور لصيام اليوم" }
                        val subtitle = intent.getStringExtra(EXTRA_SUBTITLE_AR).orEmpty()
                            .ifBlank { "تسحروا فإن في السحور بركة — اقترب وقت أذان الفجر" }
                        val notif = container.notificationHelper.buildSuhoorNotification(
                            titleAr = title,
                            subtitleAr = subtitle
                        )
                        container.notificationHelper.showBuiltNotification(
                            NotificationHelper.SUHOOR_NOTIFICATION_ID,
                            notif
                        )
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_NIGHT_BEFORE_FASTING = "com.example.ACTION_NIGHT_BEFORE_FASTING"
        const val ACTION_INTEND_FAST_SUHOOR = "com.example.ACTION_INTEND_FAST_SUHOOR"
        const val ACTION_SNOOZE_ONE_HOUR = "com.example.ACTION_SNOOZE_ONE_HOUR"
        const val ACTION_SUHOOR_ALARM = "com.example.ACTION_SUHOOR_ALARM"

        const val EXTRA_TITLE_AR = "extra_fasting_title_ar"
        const val EXTRA_SUBTITLE_AR = "extra_fasting_subtitle_ar"
        const val EXTRA_HADITH_AR = "extra_fasting_hadith_ar"
        const val EXTRA_HIJRI_AR = "extra_fasting_hijri_ar"
        const val EXTRA_AUDIO_CLIP_ID = "extra_fasting_audio_clip_id"
        const val EXTRA_FAJR_MILLIS = "extra_fasting_fajr_millis"
        const val EXTRA_SUHOOR_LEAD_MIN = "extra_suhoor_lead_min"

        fun createSuhoorActionPendingIntent(
            context: Context,
            fajrMillis: Long,
            leadMinutes: Int
        ): PendingIntent {
            val intent = Intent(context, FastingReminderReceiver::class.java).apply {
                action = ACTION_INTEND_FAST_SUHOOR
                putExtra(EXTRA_FAJR_MILLIS, fajrMillis)
                putExtra(EXTRA_SUHOOR_LEAD_MIN, leadMinutes)
            }
            return PendingIntent.getBroadcast(
                context,
                77_310,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        fun createSnoozeActionPendingIntent(
            context: Context,
            titleAr: String,
            hadithTextAr: String,
            hijriDateAr: String,
            audioClipId: String,
            fastingDayFajrMillis: Long
        ): PendingIntent {
            val intent = Intent(context, FastingReminderReceiver::class.java).apply {
                action = ACTION_SNOOZE_ONE_HOUR
                putExtra(EXTRA_TITLE_AR, titleAr)
                putExtra(EXTRA_HADITH_AR, hadithTextAr)
                putExtra(EXTRA_HIJRI_AR, hijriDateAr)
                putExtra(EXTRA_AUDIO_CLIP_ID, audioClipId)
                putExtra(EXTRA_FAJR_MILLIS, fastingDayFajrMillis)
            }
            return PendingIntent.getBroadcast(
                context,
                77_311,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
    }
}
