package com.example.scheduler

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import android.text.TextUtils
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import com.example.MainActivity
import com.example.R
import com.example.alert.PrayerAlertActivity
import kotlin.math.ceil

class NotificationHelper(private val context: Context) {

    @Volatile
    private var cachedAppTypeface: Typeface? = null

    @Volatile
    private var cachedEmblemBitmap: Bitmap? = null

    companion object {
        const val CHANNEL_FARD_ID = "rafiq_fard_alerts"
        const val CHANNEL_TIME_ENTRY_SILENT_ID = "rafiq_time_entry_silent"
        const val CHANNEL_IQAMAH_ID = "rafiq_iqamah_alerts"
        const val CHANNEL_SUNRISE_ISHRAQ_ID = "rafiq_sunrise_ishraq"
        const val CHANNEL_SUNNAH_ID = "rafiq_sunnah_reminders"
        const val CHANNEL_VOICE_REMINDER_ID = "rafiq_voice_reminder_heads_up_v2"
        const val CHANNEL_KEEPER_ID = "rafiq_background_keeper_min"
        const val CHANNEL_FASTING_ID = "rafiq_fasting_reminders"
        const val CHANNEL_SUHOOR_ID = "rafiq_suhoor_alarm"
        const val VOICE_REMINDER_NOTIFICATION_ID = 88_420
        const val VOICE_REMINDER_FGS_NOTIFICATION_ID = 88_421
        const val VOICE_KEEPER_NOTIFICATION_ID = 88_430
        const val FASTING_NOTIFICATION_ID = 88_450
        const val SUHOOR_NOTIFICATION_ID = 88_451
        const val EXTRA_PRAYER_ID = "extra_prayer_id"
        const val EXTRA_PRAYER_NAME = "extra_prayer_name"
        const val EXTRA_IS_FARD = "extra_is_fard"
        const val EXTRA_FORMATTED_TIME = "extra_formatted_time"
        const val EXTRA_SUBTITLE = "extra_subtitle"
        const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
        const val EXTRA_DATE_KEY = "extra_date_key"
        const val EXTRA_IS_TEST_ALARM = "extra_is_test_alarm"
        const val EXTRA_MUEZZIN_NAME = "extra_muezzin_name"
        const val EXTRA_OPEN_ROUTE = "extra_open_route"
        const val EXTRA_OPEN_MONTH_WHEEL = "extra_open_month_wheel"

        private const val NOTIF_TEXT_CANVAS_WIDTH_PX = 580
    }

    fun notificationIdFor(prayerId: String, isTestAlarm: Boolean = false): Int {
        val base = (prayerId.hashCode() and 0x7FFF) + 1000
        return if (isTestAlarm) base + 5000 else base
    }

    fun ensureChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val fardChannel = NotificationChannel(
            CHANNEL_FARD_ID,
            context.getString(R.string.notification_channel_fard_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.notification_channel_fard_desc)
            enableVibration(true)
            setSound(null, null)
            setShowBadge(true)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        val silentEntryChannel = NotificationChannel(
            CHANNEL_TIME_ENTRY_SILENT_ID,
            "دخول وقت الصلاة بدون صوت",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "إشعار هادئ عند دخول وقت الصلاة عندما يكون الصوت مكتوماً"
            enableVibration(false)
            setSound(null, null)
            setShowBadge(true)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        val iqamahChannel = NotificationChannel(
            CHANNEL_IQAMAH_ID,
            "تنبيهات الإقامة",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "تنبيه عند اكتمال وقت انتظار الإقامة بعد الأذان"
            enableVibration(true)
            setSound(null, null)
            setShowBadge(true)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        val sunriseIshraqChannel = NotificationChannel(
            CHANNEL_SUNRISE_ISHRAQ_ID,
            "تنبيهات الشروق وصلاة الإشراق",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "تنبيه وقت شروق الشمس ووقت صلاة الإشراق"
            enableVibration(true)
            setSound(null, null)
            setShowBadge(true)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        val sunnahChannel = NotificationChannel(
            CHANNEL_SUNNAH_ID,
            context.getString(R.string.notification_channel_sunnah_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.notification_channel_sunnah_desc)
            enableVibration(true)
            setSound(null, null)
            setShowBadge(true)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        val voiceReminderChannel = NotificationChannel(
            CHANNEL_VOICE_REMINDER_ID,
            "إشعارات الأذكار والتذكير الصوتي",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "إشعار أنيق يعرض عنوان التذكير والنص المكتوب للذكر الصوتي ويبقى في لوحة الإشعارات حتى يُفتح أو يُزال"
            enableVibration(false)
            enableLights(true)
            setSound(null, null)
            setShowBadge(true)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        val keeperChannel = NotificationChannel(
            CHANNEL_KEEPER_ID,
            "حارس التذكيرات الصوتية وفتح القفل",
            NotificationManager.IMPORTANCE_MIN
        ).apply {
            description = "إشعار صامت ومصغّر يُبقي التذكيرات الصوتية والصلاة على النبي ﷺ عند فتح القفل تعمل بدقة في الخلفية"
            enableVibration(false)
            enableLights(false)
            setSound(null, null)
            setShowBadge(false)
            lockscreenVisibility = Notification.VISIBILITY_SECRET
        }

        val fastingChannel = NotificationChannel(
            CHANNEL_FASTING_ID,
            "تذكيرات الصيام المسنون",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "تنبيه مسائي في الليلة السابقة لصيام الإثنين والخميس والأيام البيض وعرفة وعاشوراء"
            enableVibration(true)
            enableLights(true)
            setSound(null, null)
            setShowBadge(true)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        val suhoorChannel = NotificationChannel(
            CHANNEL_SUHOOR_ID,
            "منبه السحور قبل الفجر",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "منبه السحور المفعّل عند نية الصيام قبل أذان الفجر"
            enableVibration(true)
            enableLights(true)
            setShowBadge(true)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        nm.createNotificationChannel(fardChannel)
        nm.createNotificationChannel(silentEntryChannel)
        nm.createNotificationChannel(iqamahChannel)
        nm.createNotificationChannel(sunriseIshraqChannel)
        nm.createNotificationChannel(sunnahChannel)
        nm.createNotificationChannel(voiceReminderChannel)
        nm.createNotificationChannel(keeperChannel)
        nm.createNotificationChannel(fastingChannel)
        nm.createNotificationChannel(suhoorChannel)
    }

    fun buildPrayerNotification(
        prayerId: String,
        prayerName: String,
        isFard: Boolean,
        formattedTime: String,
        subtitle: String,
        customAudioPlaying: Boolean,
        notificationId: Int = notificationIdFor(prayerId),
        isTestAlarm: Boolean = false
    ): Notification {
        ensureChannels()
        val status = PermissionStatusChecker.check(context)

        val alertIntent = Intent(context, PrayerAlertActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_PRAYER_ID, prayerId)
            putExtra(EXTRA_PRAYER_NAME, prayerName)
            putExtra(EXTRA_IS_FARD, isFard)
            putExtra(EXTRA_FORMATTED_TIME, formattedTime)
            putExtra(EXTRA_SUBTITLE, subtitle)
            putExtra(EXTRA_NOTIFICATION_ID, notificationId)
            putExtra(EXTRA_IS_TEST_ALARM, isTestAlarm)
        }

        val fullScreenPendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            alertIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val detailPrayerId = if (prayerId == ReminderScheduler.PRAYER_ID_SUNRISE) "nafilah_duha" else prayerId
        val detailIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_PRAYER_ID, detailPrayerId)
        }
        val detailPendingIntent = PendingIntent.getActivity(
            context,
            notificationId + 1,
            detailIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val dismissIntent = Intent(context, PrayerAlarmReceiver::class.java).apply {
            action = PrayerAlarmReceiver.ACTION_DISMISS_ALERT
            putExtra(EXTRA_NOTIFICATION_ID, notificationId)
        }
        val dismissPendingIntent = PendingIntent.getBroadcast(
            context,
            notificationId + 2,
            dismissIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val baseHeadline = if (isFard) "حان الآن وقت $prayerName" else "تذكير بـ $prayerName"
        val headline = if (isTestAlarm) "اختبار: $baseHeadline" else baseHeadline
        val bodyText = if (formattedTime.isNotBlank()) "$formattedTime • $subtitle" else subtitle
        val channelId = if (isFard) CHANNEL_FARD_ID else CHANNEL_SUNNAH_ID
        val emblem = loadRoundedEmblemBitmap(96)

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_stat_rafiq)
            .setColor(0xFF0B5544.toInt())
            .setContentTitle(headline)
            .setContentText(bodyText)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(if (isFard) NotificationCompat.CATEGORY_ALARM else NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setContentIntent(fullScreenPendingIntent)
            .setDeleteIntent(dismissPendingIntent)
            .addAction(0, context.getString(R.string.open_prayer_details), detailPendingIntent)
            .addAction(0, context.getString(R.string.close_alert), dismissPendingIntent)

        if (emblem != null) {
            builder.setLargeIcon(emblem)
        }

        val customCollapsed = buildLightReminderRemoteViews(
            title = headline,
            body = bodyText,
            emblem = emblem,
            expanded = false
        )
        val customExpanded = buildLightReminderRemoteViews(
            title = headline,
            body = bodyText,
            emblem = emblem,
            expanded = true
        )
        if (customCollapsed != null && customExpanded != null) {
            builder
                .setCustomContentView(customCollapsed)
                .setCustomBigContentView(customExpanded)
                .setStyle(NotificationCompat.DecoratedCustomViewStyle())
        } else {
            builder.setStyle(NotificationCompat.BigTextStyle().bigText(bodyText))
        }

        // When our own AudioManager is playing verified audio, keep notification silent to avoid overlap
        if (customAudioPlaying) {
            builder.setSilent(true)
        }

        // Only attach fullScreenIntent if Android allows it; otherwise gracefully fall back to standard notification
        if (status.canUseFullScreenIntent) {
            builder.setFullScreenIntent(fullScreenPendingIntent, true)
        }

        return builder.build()
    }

    /**
     * Clean, light-themed notification card rendered with the app's official Khalid Art Bold
     * typeface displaying both the reminder category and full vocalized Arabic Dhikr text.
     * When [timeoutMs] <= 0L, remains in the notification shade until tapped or dismissed.
     */
    fun buildVoiceReminderTransientNotification(
        clipTitle: String,
        categoryLabel: String = "ذكر وتذكير",
        timeoutMs: Long = 0L
    ): Notification {
        ensureChannels()
        val displayTitle = categoryLabel.ifBlank { "ذكر وتذكير" }
        val displayBody = clipTitle.ifBlank { "اللَّهُمَّ صَلِّ وَسَلِّمْ عَلَى نَبِيِّنَا مُحَمَّدٍ ﷺ" }
        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            VOICE_REMINDER_NOTIFICATION_ID,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val emblem = loadRoundedEmblemBitmap(96)
        val builder = NotificationCompat.Builder(context, CHANNEL_VOICE_REMINDER_ID)
            .setSmallIcon(R.drawable.ic_stat_rafiq)
            .setColor(0xFF0B5544.toInt())
            .setContentTitle(displayTitle)
            .setContentText(displayBody)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setDefaults(0)
            .setOnlyAlertOnce(false)
            .setOngoing(false)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)

        if (emblem != null) {
            builder.setLargeIcon(emblem)
        }

        if (timeoutMs > 0L) {
            builder.setTimeoutAfter(timeoutMs.coerceIn(5_000L, 18_000L))
        }

        val customCollapsed = buildLightReminderRemoteViews(
            title = displayTitle,
            body = displayBody,
            emblem = emblem,
            expanded = false
        )
        val customExpanded = buildLightReminderRemoteViews(
            title = displayTitle,
            body = displayBody,
            emblem = emblem,
            expanded = true
        )

        if (customCollapsed != null && customExpanded != null) {
            builder
                .setCustomContentView(customCollapsed)
                .setCustomBigContentView(customExpanded)
                .setStyle(NotificationCompat.DecoratedCustomViewStyle())
        } else {
            builder.setStyle(NotificationCompat.BigTextStyle().bigText(displayBody))
        }

        return builder.build()
    }

    fun showVoiceReminderBanner(
        clipTitle: String,
        categoryLabel: String = "ذكر وتذكير",
        timeoutMs: Long = 0L
    ) {
        val notification = buildVoiceReminderTransientNotification(
            clipTitle = clipTitle,
            categoryLabel = categoryLabel,
            timeoutMs = timeoutMs
        )
        showBuiltNotification(VOICE_REMINDER_NOTIFICATION_ID, notification)
    }

    fun cancelVoiceReminderBanner() {
        cancelNotification(VOICE_REMINDER_NOTIFICATION_ID)
    }

    fun buildKeeperNotification(nextReminderTimeLabel: String = ""): Notification {
        ensureChannels()
        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            VOICE_KEEPER_NOTIFICATION_ID,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val subtitle = if (nextReminderTimeLabel.isNotBlank()) {
            "التذكير الصوتي وفتح القفل نشطان • القادم: $nextReminderTimeLabel"
        } else {
            "الصلاة على النبي ﷺ عند فتح القفل والتذكير الدوري نشطان"
        }
        return NotificationCompat.Builder(context, CHANNEL_KEEPER_ID)
            .setSmallIcon(R.drawable.ic_stat_rafiq)
            .setColor(0xFF0B5544.toInt())
            .setContentTitle("رفيق الصلاة والسنن")
            .setContentText(subtitle)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setSilent(true)
            .setOngoing(true)
            .setShowWhen(false)
            .setContentIntent(pendingIntent)
            .build()
    }

    private fun buildLightReminderRemoteViews(
        title: String,
        body: String,
        emblem: Bitmap?,
        expanded: Boolean
    ): RemoteViews? {
        return runCatching {
            val layoutId = if (expanded) {
                R.layout.notification_rafiq_reminder_expanded
            } else {
                R.layout.notification_rafiq_reminder_collapsed
            }
            val textBitmap = renderNotificationTextBitmap(
                title = title,
                body = body,
                expanded = expanded
            ) ?: return null

            RemoteViews(context.packageName, layoutId).apply {
                if (emblem != null) {
                    setImageViewBitmap(R.id.notif_emblem, emblem)
                } else {
                    setImageViewResource(R.id.notif_emblem, R.mipmap.ic_launcher_round)
                }
                setImageViewBitmap(R.id.notif_text_bitmap, textBitmap)
            }
        }.getOrNull()
    }

    private fun renderNotificationTextBitmap(
        title: String,
        body: String,
        expanded: Boolean
    ): Bitmap? {
        val widthPx = NOTIF_TEXT_CANVAS_WIDTH_PX
        val typeface = loadAppTypeface()

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            this.typeface = typeface
            textSize = if (expanded) 31f else 28f
            color = Color.parseColor("#0B5544")
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            this.typeface = typeface
            textSize = if (expanded) 35f else 32f
            color = Color.parseColor("#132822")
        }
        val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#DFC88E")
            strokeWidth = 2f
        }

        val styledTitle = "✦  $title"
        val titleLayout = StaticLayout.Builder
            .obtain(styledTitle, 0, styledTitle.length, titlePaint, widthPx)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setTextDirection(TextDirectionHeuristics.RTL)
            .setMaxLines(1)
            .setEllipsize(TextUtils.TruncateAt.END)
            .setIncludePad(true)
            .build()

        val bodyLayout = StaticLayout.Builder
            .obtain(body, 0, body.length, bodyPaint, widthPx)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setTextDirection(TextDirectionHeuristics.RTL)
            .setLineSpacing(0f, if (expanded) 1.28f else 1.20f)
            .setMaxLines(if (expanded) 7 else 2)
            .setEllipsize(TextUtils.TruncateAt.END)
            .setIncludePad(true)
            .build()

        val topPad = 4f
        val gapAfterTitle = if (expanded) 8f else 4f
        val dividerGap = if (expanded) 10f else 5f
        val bottomPad = 6f
        val totalHeight = ceil(
            topPad + titleLayout.height + gapAfterTitle + dividerGap + bodyLayout.height + bottomPad
        ).toInt().coerceAtLeast(32)

        val bitmap = Bitmap.createBitmap(widthPx, totalHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        canvas.save()
        canvas.translate(0f, topPad)
        titleLayout.draw(canvas)
        canvas.restore()

        val dividerY = topPad + titleLayout.height + (gapAfterTitle * 0.6f)
        canvas.drawLine(widthPx * 0.32f, dividerY, widthPx.toFloat(), dividerY, dividerPaint)

        canvas.save()
        canvas.translate(0f, topPad + titleLayout.height + gapAfterTitle + dividerGap)
        bodyLayout.draw(canvas)
        canvas.restore()

        return bitmap
    }

    private fun loadAppTypeface(): Typeface {
        cachedAppTypeface?.let { return it }
        val loaded = runCatching {
            ResourcesCompat.getFont(context, R.font.khalid_art_bold)
        }.getOrNull() ?: Typeface.DEFAULT_BOLD
        cachedAppTypeface = loaded
        return loaded
    }

    private fun loadRoundedEmblemBitmap(sizePx: Int): Bitmap? {
        cachedEmblemBitmap?.let { if (!it.isRecycled && it.width == sizePx) return it }
        return runCatching {
            val raw = BitmapFactory.decodeResource(context.resources, R.mipmap.ic_launcher)
                ?: return null
            val out = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            val rect = RectF(0f, 0f, sizePx.toFloat(), sizePx.toFloat())
            val radius = sizePx * 0.28f

            canvas.drawRoundRect(rect, radius, radius, paint)
            paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
            canvas.drawBitmap(raw, Rect(0, 0, raw.width, raw.height), rect, paint)
            paint.xfermode = null

            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2.5f
                color = Color.parseColor("#D4B056")
            }
            val inset = 1.5f
            canvas.drawRoundRect(
                RectF(inset, inset, sizePx - inset, sizePx - inset),
                radius,
                radius,
                borderPaint
            )

            if (raw != out) {
                raw.recycle()
            }
            cachedEmblemBitmap = out
            out
        }.getOrNull()
    }

    fun showBuiltNotification(notificationId: Int, notification: Notification) {
        val status = PermissionStatusChecker.check(context)
        if (!status.canPostNotifications) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        } catch (_: SecurityException) {
            // Gracefully ignore if notification permission was revoked concurrently.
        }
    }

    fun showPrayerNotification(
        prayerId: String,
        prayerName: String,
        isFard: Boolean,
        formattedTime: String,
        subtitle: String,
        customAudioPlaying: Boolean,
        isTestAlarm: Boolean = false
    ): Int {
        val notificationId = notificationIdFor(prayerId, isTestAlarm)
        val notification = buildPrayerNotification(
            prayerId = prayerId,
            prayerName = prayerName,
            isFard = isFard,
            formattedTime = formattedTime,
            subtitle = subtitle,
            customAudioPlaying = customAudioPlaying,
            notificationId = notificationId,
            isTestAlarm = isTestAlarm
        )
        showBuiltNotification(notificationId, notification)
        return notificationId
    }

    fun buildFastingReminderNotification(
        titleAr: String,
        hadithTextAr: String,
        hijriDateAr: String,
        suhoorPendingIntent: PendingIntent,
        snoozePendingIntent: PendingIntent
    ): Notification {
        ensureChannels()
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_ROUTE, "monthly_timetable")
        }
        val openPending = PendingIntent.getActivity(
            context,
            FASTING_NOTIFICATION_ID,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val fullBody = buildString {
            append(hadithTextAr)
            if (hijriDateAr.isNotBlank()) {
                append("\n")
                append("غداً: ")
                append(hijriDateAr)
            }
        }
        val emblem = loadRoundedEmblemBitmap(96)
        return NotificationCompat.Builder(context, CHANNEL_FASTING_ID)
            .setSmallIcon(R.drawable.ic_stat_rafiq)
            .setColor(0xFF185A4E.toInt())
            .setContentTitle(titleAr)
            .setContentText(hadithTextAr)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .setBigContentTitle(titleAr)
                    .bigText(fullBody)
                    .setSummaryText("رفيق الصلاة والسنن • تذكير الصيام")
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setContentIntent(openPending)
            .addAction(0, "نويت الصيام — ذكّرني بالسحور", suhoorPendingIntent)
            .addAction(0, "تأجيل ساعة", snoozePendingIntent)
            .apply { if (emblem != null) setLargeIcon(emblem) }
            .build()
    }

    fun buildSuhoorNotification(titleAr: String, subtitleAr: String): Notification {
        ensureChannels()
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_ROUTE, "monthly_timetable")
        }
        val openPending = PendingIntent.getActivity(
            context,
            SUHOOR_NOTIFICATION_ID,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val emblem = loadRoundedEmblemBitmap(96)
        return NotificationCompat.Builder(context, CHANNEL_SUHOOR_ID)
            .setSmallIcon(R.drawable.ic_stat_rafiq)
            .setColor(0xFFC4A46B.toInt())
            .setContentTitle(titleAr)
            .setContentText(subtitleAr)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .setBigContentTitle(titleAr)
                    .bigText(subtitleAr)
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setContentIntent(openPending)
            .apply { if (emblem != null) setLargeIcon(emblem) }
            .build()
    }

    fun cancelNotification(notificationId: Int) {
        if (notificationId <= 0) return
        runCatching {
            NotificationManagerCompat.from(context).cancel(notificationId)
        }
    }
}
