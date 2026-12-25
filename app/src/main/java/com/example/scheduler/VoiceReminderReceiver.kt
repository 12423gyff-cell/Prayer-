package com.example.scheduler

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.RafiqApplication
import com.example.audio.VoiceGuardBlockReason
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Receives scheduled Voice Reminder triggers from AlarmManager.
 * Performs a real-time belt-and-suspenders safety check BEFORE starting any playback service:
 * - If inside Prayer Guard (`-5m..+30m`), Night Quiet Hours, Silent/Vibrate, Active Call,
 *   Adhan playing, Screen Locked (when Screen-On-Only is active), or no clips bundled:
 *   silently skips playback without showing any UI or notification, and schedules the next safe slot.
 */
class VoiceReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_VOICE_REMINDER) return
        val app = context.applicationContext as? RafiqApplication ?: return
        val container = app.container

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                handleTrigger(context = context, container = container)
            } finally {
                pendingResult.finish()
            }
        }
    }

    internal suspend fun handleTrigger(
        context: Context,
        container: com.example.AppContainer,
        nowMillis: Long = System.currentTimeMillis(),
        screenInteractiveOverride: Boolean? = null
    ): Boolean {
        val eval = container.voiceReminderScheduler.evaluatePlaybackReadiness(
            nowMillis = nowMillis,
            isManualTest = false,
            screenInteractiveOverride = screenInteractiveOverride
        )
        if (!eval.allowed) {
            container.voiceReminderScheduler.handleBlockedTrigger(
                reason = eval.reason,
                nowMillis = nowMillis
            )
            return false
        }

        VoiceReminderPlaybackService.startVoiceReminderSuspending(context, isManualTest = false)
        return true
    }

    companion object {
        const val ACTION_VOICE_REMINDER = "com.example.ACTION_VOICE_REMINDER"
    }
}
