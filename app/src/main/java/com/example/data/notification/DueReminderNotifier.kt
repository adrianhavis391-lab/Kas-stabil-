package com.example.data.notification

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.core.content.edit
import com.example.MainActivity
import com.example.R
import com.example.domain.DebtCalculator
import com.example.domain.model.DebtKind
import com.example.domain.model.DebtRecord
import com.example.domain.util.CurrencyFormatter
import com.example.domain.util.DateUtils
import java.util.Calendar

object DueReminderNotifier {

    const val CHANNEL_ID = "kas_stabil_due_reminder"
    private const val PREFS_NAME = "kas_stabil_due_alarms"
    private const val KEY_REQUEST_CODES = "scheduled_codes"
    private const val MAX_SCHEDULED_ALARMS = 60
    private const val REMINDER_HOUR = 8

    private const val EXTRA_PERSON = "extra_person"
    private const val EXTRA_KIND = "extra_kind"
    private const val EXTRA_REMAINING = "extra_remaining"
    private const val EXTRA_DAYS_BEFORE = "extra_days_before"
    private const val EXTRA_NOTIF_ID = "extra_notif_id"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    context.getString(R.string.due_notification_channel_name),
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = context.getString(R.string.due_notification_channel_desc)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    fun rescheduleAll(
        context: Context,
        debts: List<DebtRecord>,
        todayIso: String,
        enabled: Boolean
    ) {
        cancelAll(context)
        if (!enabled || !WeeklyBackupNotifier.hasNotificationPermission(context)) return

        ensureChannel(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val nowMs = System.currentTimeMillis()
        val targets = DebtCalculator.upcomingReminderTargets(debts, todayIso)
            .take(MAX_SCHEDULED_ALARMS)

        val scheduledCodes = HashSet<String>()
        for (target in targets) {
            val ymd = DateUtils.parseIso(target.triggerDate) ?: continue
            val cal = Calendar.getInstance().apply {
                set(Calendar.YEAR, ymd.year)
                set(Calendar.MONTH, ymd.month - 1)
                set(Calendar.DAY_OF_MONTH, ymd.day)
                set(Calendar.HOUR_OF_DAY, REMINDER_HOUR)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            if (cal.timeInMillis <= nowMs) continue

            val requestCode = stableRequestCode(target.debtId, target.daysBefore)
            val intent = Intent(context, DueReminderReceiver::class.java).apply {
                putExtra(EXTRA_PERSON, target.person)
                putExtra(EXTRA_KIND, target.kind.wireValue)
                putExtra(EXTRA_REMAINING, target.remainingAmount)
                putExtra(EXTRA_DAYS_BEFORE, target.daysBefore)
                putExtra(EXTRA_NOTIF_ID, requestCode)
            }
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            try {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    cal.timeInMillis,
                    pendingIntent
                )
                scheduledCodes.add(requestCode.toString())
            } catch (_: SecurityException) {
                // Izin alarm tidak tersedia
            }
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit { putStringSet(KEY_REQUEST_CODES, scheduledCodes) }
    }

    fun cancelAll(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val existing = prefs.getStringSet(KEY_REQUEST_CODES, emptySet()).orEmpty()
        if (existing.isEmpty()) return

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        for (codeStr in existing) {
            val code = codeStr.toIntOrNull() ?: continue
            val intent = Intent(context, DueReminderReceiver::class.java)
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                code,
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (pendingIntent != null) {
                alarmManager.cancel(pendingIntent)
                pendingIntent.cancel()
            }
        }
        prefs.edit { remove(KEY_REQUEST_CODES) }
    }

    fun showDueNotification(context: Context, intent: Intent?) {
        if (intent == null) return
        ensureChannel(context)
        if (!WeeklyBackupNotifier.hasNotificationPermission(context)) return

        val person = intent.getStringExtra(EXTRA_PERSON).orEmpty()
        val kind = DebtKind.fromWire(intent.getStringExtra(EXTRA_KIND)) ?: DebtKind.DEBT
        val remaining = intent.getLongExtra(EXTRA_REMAINING, 0L)
        val daysBefore = intent.getIntExtra(EXTRA_DAYS_BEFORE, 0)
        val notifId = intent.getIntExtra(EXTRA_NOTIF_ID, 5200)

        val kindLabel = if (kind == DebtKind.DEBT) {
            context.getString(R.string.debt_tab_debt)
        } else {
            context.getString(R.string.debt_tab_receivable)
        }
        val title = when (daysBefore) {
            0 -> context.getString(R.string.due_notification_title_today, kindLabel, person)
            1 -> context.getString(R.string.due_notification_title_h1, kindLabel, person)
            else -> context.getString(R.string.due_notification_title_h3, kindLabel, person, daysBefore)
        }
        val body = context.getString(
            R.string.due_notification_body,
            CurrencyFormatter.formatRupiah(remaining)
        )

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            notifId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(contentPendingIntent)
            .setAutoCancel(true)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        try {
            NotificationManagerCompat.from(context).notify(notifId, notification)
        } catch (_: SecurityException) {
            // Izin notifikasi dicabut saat runtime
        }
    }

    private fun stableRequestCode(debtId: String, daysBefore: Int): Int {
        val raw = ("$debtId:$daysBefore").hashCode() and 0x0FFFFFFF
        return 10_000 + raw
    }
}

class DueReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        DueReminderNotifier.showDueNotification(context, intent)
    }
}
