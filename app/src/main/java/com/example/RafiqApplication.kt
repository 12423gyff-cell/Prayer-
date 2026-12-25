package com.example

import android.app.Application
import android.content.Context
import com.example.audio.AndroidAudioPlaybackBackend
import com.example.audio.AudioManifestRepository
import com.example.audio.PrayerAudioManager
import com.example.audio.VoiceReminderRepository
import com.example.data.local.AppDatabase
import com.example.data.repository.PrayerRepository
import com.example.data.settings.UserSettingsRepository
import com.example.domain.PrayerTimeEngine
import com.example.scheduler.NotificationHelper
import com.example.scheduler.ReminderScheduler
import com.example.scheduler.ScreenUnlockVoiceReminderReceiver
import com.example.scheduler.VoiceReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext
    val database: AppDatabase = AppDatabase.getInstance(appContext)
    val prayerTimeEngine: PrayerTimeEngine = PrayerTimeEngine()
    val settingsRepository: UserSettingsRepository = UserSettingsRepository(appContext)
    val prayerRepository: PrayerRepository = PrayerRepository(appContext, database.prayerDao())
    val audioManifestRepository: AudioManifestRepository = AudioManifestRepository(appContext)
    val voiceReminderRepository: VoiceReminderRepository = VoiceReminderRepository(appContext)
    val audioManager: PrayerAudioManager = PrayerAudioManager(AndroidAudioPlaybackBackend(appContext))
    val notificationHelper: NotificationHelper = NotificationHelper(appContext)
    val reminderScheduler: ReminderScheduler = ReminderScheduler(
        context = appContext,
        prayerRepository = prayerRepository,
        settingsRepository = settingsRepository,
        engine = prayerTimeEngine,
        notificationHelper = notificationHelper
    )
    val voiceReminderScheduler: VoiceReminderScheduler = VoiceReminderScheduler(
        context = appContext,
        settingsRepository = settingsRepository,
        voiceReminderRepository = voiceReminderRepository,
        engine = prayerTimeEngine,
        audioManager = audioManager,
        notificationHelper = notificationHelper
    )
    val screenUnlockReceiver: ScreenUnlockVoiceReminderReceiver =
        ScreenUnlockVoiceReminderReceiver.registerDynamically(appContext)
    val fastingReminderScheduler: com.example.scheduler.FastingReminderScheduler =
        com.example.scheduler.FastingReminderScheduler(
            context = appContext,
            settingsRepository = settingsRepository,
            engine = prayerTimeEngine,
            notificationHelper = notificationHelper
        )
}

class RafiqApplication : Application() {
    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.notificationHelper.ensureChannels()
        appScope.launch {
            container.settingsRepository.ensureDefaultVoiceRemindersActivated()
            container.prayerRepository.ensureSeededFromAssets()
            container.audioManifestRepository.refresh()
            container.voiceReminderRepository.refresh()
            container.reminderScheduler.rescheduleAll()
            container.voiceReminderScheduler.ensureActiveSchedule()
            container.fastingReminderScheduler.rescheduleNextFastingReminder()
            com.example.widget.WidgetUpdateHelper.updateAllWidgets(this@RafiqApplication)
            com.example.scheduler.AlarmWatchdogWorker.schedulePeriodic(this@RafiqApplication)
            val settings = container.settingsRepository.getSettingsOnce()
            com.example.scheduler.VoiceReminderKeeperService.syncWithSettings(this@RafiqApplication, settings)
        }
    }
}
