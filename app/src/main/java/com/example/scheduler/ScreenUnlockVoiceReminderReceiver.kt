package com.example.scheduler

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import com.example.AppContainer
import com.example.RafiqApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.random.Random

/**
 * Dynamic, non-blocking receiver for `Intent.ACTION_USER_PRESENT` (device screen unlock).
 *
 * Designed for zero UI lag and zero annoyance:
 * - Uses an atomic in-flight guard and 3-second hardware debounce so rapid unlocks never stack.
 * - Executes strictly on `Dispatchers.IO` after a smooth 1.2s launcher-settling delay.
 * - Evaluates Prayer-Time Quiet Guard (`-5m..+30m`), Night Quiet Hours, Silent/Vibrate mode,
 *   active calls, active video/music playback, and the 45-to-90-minute randomized cooldown
 *   with intentional random skipping so reminders feel spontaneous and welcoming.
 */
class ScreenUnlockVoiceReminderReceiver : BroadcastReceiver() {

    private val receiverScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val isProcessing = AtomicBoolean(false)
    private val lastBroadcastTimestampMs = AtomicLong(0L)

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_USER_PRESENT) return
        val app = context.applicationContext as? RafiqApplication ?: return
        val container = app.container

        val now = System.currentTimeMillis()
        val prev = lastBroadcastTimestampMs.get()
        if (now - prev < MIN_BROADCAST_DEBOUNCE_MS) return
        if (!isProcessing.compareAndSet(false, true)) return
        lastBroadcastTimestampMs.set(now)

        val pendingResult = runCatching { goAsync() }.getOrNull()
        receiverScope.launch {
            try {
                handleScreenUnlock(
                    context = context.applicationContext,
                    container = container,
                    settleDelayMs = UNLOCK_SETTLE_DELAY_MS
                )
            } finally {
                isProcessing.set(false)
                runCatching { pendingResult?.finish() }
            }
        }
    }

    internal suspend fun handleScreenUnlock(
        context: Context,
        container: AppContainer,
        nowMillis: Long = System.currentTimeMillis(),
        randomRoll0To99: Int = Random.nextInt(100),
        settleDelayMs: Long = 0L,
        screenInteractiveOverride: Boolean? = true
    ): Boolean {
        if (settleDelayMs > 0L) {
            delay(settleDelayMs)
        }
        val evalTime = if (settleDelayMs > 0L) System.currentTimeMillis() else nowMillis
        val readiness = container.voiceReminderScheduler.evaluateScreenUnlockReadiness(
            nowMillis = evalTime,
            randomRoll0To99 = randomRoll0To99,
            screenInteractiveOverride = screenInteractiveOverride
        )
        if (!readiness.allowed) {
            return false
        }

        VoiceReminderPlaybackService.startVoiceReminder(
            context = context,
            isManualTest = false,
            isScreenUnlock = true
        )
        return true
    }

    companion object {
        private const val MIN_BROADCAST_DEBOUNCE_MS = 3_000L
        private const val UNLOCK_SETTLE_DELAY_MS = 1_200L

        fun registerDynamically(context: Context): ScreenUnlockVoiceReminderReceiver {
            val receiver = ScreenUnlockVoiceReminderReceiver()
            val filter = IntentFilter(Intent.ACTION_USER_PRESENT)
            runCatching {
                ContextCompat.registerReceiver(
                    context,
                    receiver,
                    filter,
                    ContextCompat.RECEIVER_NOT_EXPORTED
                )
            }
            return receiver
        }
    }
}
