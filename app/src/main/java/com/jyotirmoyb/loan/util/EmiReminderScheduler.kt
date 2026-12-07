package com.jyotirmoyb.loan.util

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.jyotirmoyb.loan.R
import com.jyotirmoyb.loan.data.AppContainer
import com.jyotirmoyb.loan.data.LoanDatabase
import com.jyotirmoyb.loan.data.SavedLoanEntity
import com.jyotirmoyb.loan.domain.CurrencyFormatter
import com.jyotirmoyb.loan.domain.LoanTrackerEngine
import java.util.Calendar
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.first

enum class ReminderScheduleMode {
    EXACT_ALARM,
    INEXACT_FALLBACK
}

class EmiReminderWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val loanId = inputData.getLong(EmiReminderReceiver.EXTRA_LOAN_ID, 0L)
        val title = inputData.getString(EmiReminderReceiver.EXTRA_TITLE)
            ?: applicationContext.getString(R.string.notif_emi_default_title)
        val body = inputData.getString(EmiReminderReceiver.EXTRA_BODY)
            ?: applicationContext.getString(R.string.notif_emi_default_body)
        val monthNumber = inputData.getInt(EmiReminderReceiver.EXTRA_MONTH_NUMBER, 0)
        EmiReminderReceiver.showNotification(applicationContext, loanId, title, body, monthNumber)
        return Result.success()
    }
}

/**
 * Schedules local EMI due-date notifications with Google Play-compliant exact-alarm fallback:
 * - Clamps due days 29, 30, and 31 to the actual last day of the target month (including leap years).
 * - On Android < 12 or when exact alarms are permitted via SCHEDULE_EXACT_ALARM, uses
 *   setExactAndAllowWhileIdle().
 * - On Android 12+ when exact alarm access is not granted, falls back cleanly to an inexact
 *   setAndAllowWhileIdle() alarm paired with a WorkManager OneTimeWorkRequest (no restricted
 *   USE_EXACT_ALARM permission required).
 */
object EmiReminderScheduler {

    /**
     * Computes the exact reminder trigger [Calendar] at 09:00 local time, clamping [dueDay]
     * to the actual last day of ([dueYear], [dueMonthOneBased]) before subtracting [daysBefore].
     */
    fun computeTriggerCalendar(dueYear: Int, dueMonthOneBased: Int, dueDay: Int, daysBefore: Int): Calendar = Calendar.getInstance().apply {
        // Set DAY_OF_MONTH to 1 first so setting a shorter month (e.g., February) never rolls over.
        set(Calendar.DAY_OF_MONTH, 1)
        set(Calendar.YEAR, dueYear)
        set(Calendar.MONTH, (dueMonthOneBased - 1).coerceIn(0, 11))
        val maxDayInMonth = getActualMaximum(Calendar.DAY_OF_MONTH)
        set(Calendar.DAY_OF_MONTH, dueDay.coerceIn(1, maxDayInMonth))
        set(Calendar.HOUR_OF_DAY, 9)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
        add(Calendar.DAY_OF_YEAR, -daysBefore.coerceIn(0, 14))
    }

    fun scheduleNextReminder(
        context: Context,
        loanId: Long,
        nickname: String,
        emiFormatted: String,
        dueYear: Int,
        dueMonthOneBased: Int,
        dueDay: Int,
        daysBefore: Int,
        autoDebitNach: Boolean = false,
        monthNumber: Int = 0
    ): ReminderScheduleMode {
        EmiReminderReceiver.ensureChannel(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager

        val cal = computeTriggerCalendar(dueYear, dueMonthOneBased, dueDay, daysBefore)
        val now = System.currentTimeMillis()
        val triggerMillis = maxOf(now + 5_000L, cal.timeInMillis)
        val delayMillis = maxOf(5_000L, triggerMillis - now)

        val title = if (autoDebitNach) {
            context.getString(R.string.notif_nach_title, nickname)
        } else {
            context.getString(R.string.notif_emi_due_title, nickname)
        }
        val body = if (autoDebitNach) {
            context.getString(R.string.notif_nach_body, emiFormatted, daysBefore)
        } else {
            context.getString(R.string.notif_emi_due_body, emiFormatted, daysBefore)
        }

        val pendingIntent = buildPendingIntent(
            context = context,
            loanId = loanId,
            title = title,
            body = body,
            monthNumber = monthNumber
        )

        val canScheduleExact = alarmManager != null &&
            (
                Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
                    alarmManager.canScheduleExactAlarms()
                )

        return if (canScheduleExact && alarmManager != null) {
            cancelFallbackWork(context, loanId)
            runCatching {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pendingIntent)
                ReminderScheduleMode.EXACT_ALARM
            }.getOrElse {
                scheduleInexactFallback(context, alarmManager, loanId, triggerMillis, delayMillis, title, body, monthNumber, pendingIntent)
                ReminderScheduleMode.INEXACT_FALLBACK
            }
        } else {
            scheduleInexactFallback(context, alarmManager, loanId, triggerMillis, delayMillis, title, body, monthNumber, pendingIntent)
            ReminderScheduleMode.INEXACT_FALLBACK
        }
    }

    fun cancelReminder(context: Context, loanId: Long) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
        val pendingIntent = buildPendingIntent(context, loanId, "", "", 0)
        alarmManager?.cancel(pendingIntent)
        cancelFallbackWork(context, loanId)
    }

    /**
     * Re-schedules reminders for all saved loans with reminders enabled (called after device
     * reboot, app update, or exact-alarm permission change).
     */
    suspend fun rescheduleAllSavedLoans(context: Context) {
        val appContext = context.applicationContext
        val loans = LoanDatabase.getInstance(appContext).loanDao().getAllSavedLoansOnce()
        if (loans.isEmpty()) return
        val repository = AppContainer.provideRepository(appContext)
        val catalog = repository.catalogFlow.first()
        val prefs = repository.preferencesFlow.first()

        for (entity in loans) {
            if (!entity.reminderEnabled) continue
            val input = repository.parseInput(entity.inputJson)
            val category = catalog.categories.firstOrNull { it.id == entity.categoryId }
            val summary = LoanTrackerEngine.evaluateTrackedLoan(entity, input, category)
            val nextRow = summary.result.schedule.firstOrNull { it.monthNumber == summary.nextDueMonthNumber }
                ?: continue
            scheduleNextReminder(
                context = appContext,
                loanId = entity.id,
                nickname = entity.nickname,
                emiFormatted = CurrencyFormatter.format(nextRow.emiPaid, prefs.currency, false),
                dueYear = summary.nextDueYear,
                dueMonthOneBased = summary.nextDueMonth,
                dueDay = summary.emiDayOfMonth,
                daysBefore = entity.reminderDaysBefore,
                autoDebitNach = entity.autoDebitNach,
                monthNumber = nextRow.monthNumber
            )
        }
    }

    suspend fun rescheduleForLoan(context: Context, entity: SavedLoanEntity) {
        val appContext = context.applicationContext
        if (!entity.reminderEnabled) {
            cancelReminder(appContext, entity.id)
            return
        }
        val repository = AppContainer.provideRepository(appContext)
        val catalog = repository.catalogFlow.first()
        val prefs = repository.preferencesFlow.first()
        val input = repository.parseInput(entity.inputJson)
        val category = catalog.categories.firstOrNull { it.id == entity.categoryId }
        val summary = LoanTrackerEngine.evaluateTrackedLoan(entity, input, category)
        val nextRow = summary.result.schedule.firstOrNull { it.monthNumber == summary.nextDueMonthNumber }
        if (nextRow == null) {
            cancelReminder(appContext, entity.id)
            return
        }
        scheduleNextReminder(
            context = appContext,
            loanId = entity.id,
            nickname = entity.nickname,
            emiFormatted = CurrencyFormatter.format(nextRow.emiPaid, prefs.currency, false),
            dueYear = summary.nextDueYear,
            dueMonthOneBased = summary.nextDueMonth,
            dueDay = summary.emiDayOfMonth,
            daysBefore = entity.reminderDaysBefore,
            autoDebitNach = entity.autoDebitNach,
            monthNumber = nextRow.monthNumber
        )
    }

    private fun scheduleInexactFallback(
        context: Context,
        alarmManager: AlarmManager?,
        loanId: Long,
        triggerMillis: Long,
        delayMillis: Long,
        title: String,
        body: String,
        monthNumber: Int,
        pendingIntent: PendingIntent
    ) {
        // Use inexact alarm if available, plus WorkManager one-time fallback for Doze reliability
        runCatching {
            alarmManager?.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pendingIntent)
        }
        runCatching {
            val data = Data.Builder()
                .putLong(EmiReminderReceiver.EXTRA_LOAN_ID, loanId)
                .putString(EmiReminderReceiver.EXTRA_TITLE, title)
                .putString(EmiReminderReceiver.EXTRA_BODY, body)
                .putInt(EmiReminderReceiver.EXTRA_MONTH_NUMBER, monthNumber)
                .build()
            val request = OneTimeWorkRequestBuilder<EmiReminderWorker>()
                .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
                .setInputData(data)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                uniqueWorkName(loanId),
                ExistingWorkPolicy.REPLACE,
                request
            )
        }
    }

    private fun cancelFallbackWork(context: Context, loanId: Long) {
        runCatching {
            WorkManager.getInstance(context).cancelUniqueWork(uniqueWorkName(loanId))
        }
    }

    private fun uniqueWorkName(loanId: Long): String = "loanjb_emi_reminder_$loanId"

    private fun buildPendingIntent(context: Context, loanId: Long, title: String, body: String, monthNumber: Int): PendingIntent {
        val intent = Intent(context, EmiReminderReceiver::class.java).apply {
            putExtra(EmiReminderReceiver.EXTRA_LOAN_ID, loanId)
            putExtra(EmiReminderReceiver.EXTRA_TITLE, title)
            putExtra(EmiReminderReceiver.EXTRA_BODY, body)
            putExtra(EmiReminderReceiver.EXTRA_MONTH_NUMBER, monthNumber)
        }
        return PendingIntent.getBroadcast(
            context,
            (loanId % Int.MAX_VALUE).toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
