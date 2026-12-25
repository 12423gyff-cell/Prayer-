package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.mutableStateOf
import com.example.scheduler.NotificationHelper
import com.example.ui.RafiqApp
import com.example.ui.RafiqViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: RafiqViewModel by viewModels {
        RafiqViewModel.Factory((application as RafiqApplication).container)
    }

    private val deepLinkPrayerId = mutableStateOf<String?>(null)
    private val deepLinkRoute = mutableStateOf<String?>(null)
    private val openMonthWheelTrigger = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        consumeIntentExtras(intent)

        setContent {
            RafiqApp(
                viewModel = viewModel,
                initialPrayerId = deepLinkPrayerId.value,
                initialRoute = deepLinkRoute.value,
                openMonthWheelInitially = openMonthWheelTrigger.value,
                onConsumeInitialPrayerId = {
                    deepLinkPrayerId.value = null
                },
                onConsumeInitialRoute = {
                    deepLinkRoute.value = null
                },
                onConsumeMonthWheelTrigger = {
                    openMonthWheelTrigger.value = false
                }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        consumeIntentExtras(intent)
    }

    private fun consumeIntentExtras(intent: Intent?) {
        deepLinkPrayerId.value = intent?.getStringExtra(NotificationHelper.EXTRA_PRAYER_ID)
        deepLinkRoute.value = intent?.getStringExtra(NotificationHelper.EXTRA_OPEN_ROUTE)
        if (intent?.getBooleanExtra(NotificationHelper.EXTRA_OPEN_MONTH_WHEEL, false) == true) {
            openMonthWheelTrigger.value = true
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshPermissionStatus()
        viewModel.ensureVoiceRemindersScheduled()
    }
}
