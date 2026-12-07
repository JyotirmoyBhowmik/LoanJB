package com.jyotirmoyb.loan.util

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import com.jyotirmoyb.loan.widget.NextEmiWidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Restores scheduled EMI reminders and refreshes the home-screen widget after device reboot,
 * app update, or exact-alarm permission changes on Android 12+.
 */
class EmiReminderBootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val isExactAlarmPermChanged = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            action == AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED
        val shouldReschedule = action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED ||
            isExactAlarmPermChanged
        if (!shouldReschedule) return

        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val appContext = context.applicationContext
                EmiReminderScheduler.rescheduleAllSavedLoans(appContext)
                NextEmiWidgetUpdater.refreshAll(appContext)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
