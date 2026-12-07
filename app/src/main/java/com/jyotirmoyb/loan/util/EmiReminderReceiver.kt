package com.jyotirmoyb.loan.util

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.jyotirmoyb.loan.MainActivity
import com.jyotirmoyb.loan.R
import com.jyotirmoyb.loan.data.LoanDatabase
import com.jyotirmoyb.loan.widget.NextEmiWidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class EmiReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val loanId = intent.getLongExtra(EXTRA_LOAN_ID, 0L)
        if (intent.action == ACTION_MARK_EMI_PAID) {
            val monthNumber = intent.getIntExtra(EXTRA_MONTH_NUMBER, 0)
            if (loanId > 0L && monthNumber > 0) {
                val pendingResult = goAsync()
                CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                    try {
                        markEmiPaidFromNotification(context.applicationContext, loanId, monthNumber)
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
            return
        }

        val title = intent.getStringExtra(EXTRA_TITLE) ?: context.getString(R.string.notif_emi_default_title)
        val body = intent.getStringExtra(EXTRA_BODY) ?: context.getString(R.string.notif_emi_default_body)
        val monthNumber = intent.getIntExtra(EXTRA_MONTH_NUMBER, 0)
        showNotification(context, loanId, title, body, monthNumber)
    }

    private suspend fun markEmiPaidFromNotification(context: Context, loanId: Long, monthNumber: Int) {
        val dao = LoanDatabase.getInstance(context).loanDao()
        val loan = dao.getAllSavedLoansOnce().firstOrNull { it.id == loanId } ?: return
        val paid = loan.paidMonthsCsv.split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .toMutableSet()
        paid.add(monthNumber)
        val updated = loan.copy(paidMonthsCsv = paid.sorted().joinToString(","))
        dao.updateSavedLoan(updated)
        runCatching {
            NotificationManagerCompat.from(context).cancel((loanId % Int.MAX_VALUE).toInt())
        }
        NextEmiWidgetUpdater.refreshAll(context)
        EmiReminderScheduler.rescheduleForLoan(context, updated)
    }

    companion object {
        const val CHANNEL_ID = "loanjb_emi_reminders"
        const val ACTION_MARK_EMI_PAID = "com.jyotirmoyb.loan.ACTION_MARK_EMI_PAID"
        const val EXTRA_LOAN_ID = "extra_loan_id"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_BODY = "extra_body"
        const val EXTRA_MONTH_NUMBER = "extra_month_number"

        fun showNotification(context: Context, loanId: Long, title: String, body: String, monthNumber: Int = 0) {
            ensureChannel(context)
            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val contentPendingIntent = PendingIntent.getActivity(
                context,
                (loanId % Int.MAX_VALUE).toInt(),
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val builder = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setContentIntent(contentPendingIntent)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true)

            if (loanId > 0L && monthNumber > 0) {
                val markPaidIntent = Intent(context, EmiReminderReceiver::class.java).apply {
                    action = ACTION_MARK_EMI_PAID
                    putExtra(EXTRA_LOAN_ID, loanId)
                    putExtra(EXTRA_MONTH_NUMBER, monthNumber)
                }
                val markPaidRequestCode = (((loanId * 31L) + monthNumber) % Int.MAX_VALUE).toInt()
                val markPaidPendingIntent = PendingIntent.getBroadcast(
                    context,
                    markPaidRequestCode,
                    markPaidIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                builder.addAction(
                    android.R.drawable.ic_menu_save,
                    context.getString(R.string.notif_action_mark_paid),
                    markPaidPendingIntent
                )
            }

            @Suppress("MissingPermission")
            runCatching {
                NotificationManagerCompat.from(context).notify((loanId % Int.MAX_VALUE).toInt(), builder.build())
            }
        }

        fun ensureChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    context.getString(R.string.notif_emi_channel_name),
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = context.getString(R.string.notif_emi_channel_desc)
                }
                mgr?.createNotificationChannel(channel)
            }
        }
    }
}
