package com.example.scheduler

import android.app.KeyguardManager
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

/**
 * Dynamic, non-blocking receiver for `Intent.ACTION_USER_PRESENT` (device screen unlock)
 * and `Intent.ACTION_SCREEN_ON` (when phone wakes without a lockscreen PIN/pattern).
 *
 * Designed for zero UI lag and rock-solid reliability:
 * - Uses an atomic in-flight guard and 3-second hardware debounce so rapid unlocks never stack.
 * - Executes strictly on `Dispatchers.IO` after a smooth 1.2s launcher-settling delay.
 * - Also checks & recovers overdue periodic voice alarms if Android/OEM Doze delayed them.
 */
class ScreenUnlockVoiceReminderReceiver : BroadcastReceiver() {

    private val receiverScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_USER_PRESENT && action != Intent.ACTION_SCREEN_ON) return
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
                    settleDelayMs = UNLOCK_SETTLE_DELAY_MS,
                    requireUnlockedCheck = (action == Intent.ACTION_SCREEN_ON),
                    screenInteractiveOverride = null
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
        randomRoll0To99: Int = 0,
        settleDelayMs: Long = 0L,
        screenInteractiveOverride: Boolean? = true,
        requireUnlockedCheck: Boolean = false
    ): Boolean {
        if (settleDelayMs > 0L) {
            delay(settleDelayMs)
        }
        val evalTime = if (settleDelayMs > 0L) System.currentTimeMillis() else nowMillis

        if (requireUnlockedCheck) {
            val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
            if (km?.isKeyguardLocked == true) {
                // Still on lockscreen — ACTION_USER_PRESENT will fire when actually unlocked
                return false
            }
        }

        // Catch up periodic schedule if Doze/OEM delayed an alarm while sleeping
        val nextScheduled = container.voiceReminderScheduler.nextTriggerMillis.value
        val isPeriodicOverdue = nextScheduled in 1L..evalTime

        if (isPeriodicOverdue) {
            val periodicReady = container.voiceReminderScheduler.evaluatePlaybackReadiness(
                nowMillis = evalTime,
                isManualTest = false,
                screenInteractiveOverride = screenInteractiveOverride ?: true
            )
            if (periodicReady.allowed) {
                VoiceReminderPlaybackService.startVoiceReminderSuspending(
                    context = context,
                    isManualTest = false,
                    isScreenUnlock = false
                )
                return true
            }
        }

        val readiness = container.voiceReminderScheduler.evaluateScreenUnlockReadiness(
            nowMillis = evalTime,
            randomRoll0To99 = randomRoll0To99,
            screenInteractiveOverride = screenInteractiveOverride ?: true
        )
        if (!readiness.allowed) {
            if (isPeriodicOverdue) {
                container.voiceReminderScheduler.reschedule(evalTime)
            }
            return false
        }

        VoiceReminderPlaybackService.startVoiceReminderSuspending(
            context = context,
            isManualTest = false,
            isScreenUnlock = true
        )
        return true
    }

    companion object {
        private val isProcessing = AtomicBoolean(false)
        private val lastBroadcastTimestampMs = AtomicLong(0L)
        private const val MIN_BROADCAST_DEBOUNCE_MS = 3_000L
        private const val UNLOCK_SETTLE_DELAY_MS = 650L

        fun registerDynamically(context: Context): ScreenUnlockVoiceReminderReceiver {
            val receiver = ScreenUnlockVoiceReminderReceiver()
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_USER_PRESENT)
                addAction(Intent.ACTION_SCREEN_ON)
            }
            runCatching {
                ContextCompat.registerReceiver(
                    context,
                    receiver,
                    filter,
                    ContextCompat.RECEIVER_EXPORTED
                )
            }
            return receiver
        }
    }
}
