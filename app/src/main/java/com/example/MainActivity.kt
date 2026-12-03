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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        deepLinkPrayerId.value = intent?.getStringExtra(NotificationHelper.EXTRA_PRAYER_ID)

        setContent {
            RafiqApp(
                viewModel = viewModel,
                initialPrayerId = deepLinkPrayerId.value,
                onConsumeInitialPrayerId = {
                    deepLinkPrayerId.value = null
                }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        deepLinkPrayerId.value = intent.getStringExtra(NotificationHelper.EXTRA_PRAYER_ID)
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshPermissionStatus()
        viewModel.ensureVoiceRemindersScheduled()
    }
}
