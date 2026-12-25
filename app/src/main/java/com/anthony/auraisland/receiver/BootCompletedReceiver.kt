package com.anthony.auraisland.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Settings
import com.anthony.auraisland.AuraIslandApp
import com.anthony.auraisland.service.DynamicIslandService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class BootCompletedReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_LOCKED_BOOT_COMPLETED &&
            action != "android.intent.action.QUICKBOOT_POWERON" &&
            action != "com.htc.intent.action.QUICKBOOT_POWERON"
        ) {
            return
        }

        val app = context.applicationContext as? AuraIslandApp ?: return
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                app.taskRepository.rescheduleAllPendingAlarms()
                val settings = app.settingsDataStore.settingsFlow.first()
                if (settings.isIslandEnabled && Settings.canDrawOverlays(context)) {
                    DynamicIslandService.start(context)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
