package sk.rezo.mesec

import android.Manifest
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
import androidx.annotation.StringRes
import sk.rezo.mesec.data.Category
import sk.rezo.mesec.data.Plan
import sk.rezo.mesec.data.UsageMode
import java.time.LocalDateTime
import java.time.ZoneId

/** Jedna pripomienka podľa spôsobu používania: denne večer, raz za pol roka alebo raz ročne. */
object Reminders {
    private const val CHANNEL = "reminders"
    private const val NOTIFICATION_ID = 1

    /** Ďalší termín po now: denne o 20:00, inak o 6 alebo 12 mesiacov o 18:00. */
    fun next(mode: UsageMode, now: LocalDateTime): LocalDateTime = when (mode) {
        UsageMode.DAILY -> now.toLocalDate().atTime(20, 0).let { if (it.isAfter(now)) it else it.plusDays(1) }
        UsageMode.HALF_YEAR -> now.toLocalDate().plusMonths(6).atTime(18, 0)
        UsageMode.YEARLY -> now.toLocalDate().plusYears(1).atTime(18, 0)
    }

    /** Nastaví alarm na uložený termín. reset (zmena spôsobu, odoslaná pripomienka) vypočíta nový termín. */
    fun sync(context: Context, plan: Plan, reset: Boolean = false) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        val intent = PendingIntent.getBroadcast(
            context, 0, Intent(context, ReminderReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val mode = plan.state.value.mode
        if (mode == null) {
            alarms.cancel(intent)
            plan.nextReminder = 0
            return
        }
        val now = LocalDateTime.now()
        var at = plan.nextReminder
        // Zmeškaný večer (vypnutý telefón) nedoháňame; zmeškaný polročný prehľad príde hneď.
        if (reset || at == 0L || (mode == UsageMode.DAILY && at <= System.currentTimeMillis())) {
            at = next(mode, now).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        }
        plan.nextReminder = at
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent)
    }

    fun show(context: Context, mode: UsageMode) {
        val daily = mode == UsageMode.DAILY
        Notifications.post(
            context, CHANNEL, R.string.channel_reminders, NOTIFICATION_ID,
            context.getString(if (daily) R.string.notif_daily_title else R.string.notif_review_title),
            context.getString(if (daily) R.string.notif_daily_text else R.string.notif_review_text),
            NotificationCompat.CATEGORY_REMINDER,
        )
    }
}

/** Odoslanie notifikácie; bez povolenia (Android 13+) potichu nič. */
object Notifications {
    private const val LIMITS = "limits"

    /** Upozornenie na limit kategórie; id podľa kategórie, aby nové nahradilo staré. */
    fun limit(context: Context, category: Category, title: String, text: String) =
        post(context, LIMITS, R.string.channel_limits, 100 + category.ordinal, title, text, NotificationCompat.CATEGORY_STATUS)

    fun post(context: Context, channel: String, @StringRes channelName: Int, id: Int, title: String, text: String, category: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(channel, context.getString(channelName), NotificationManager.IMPORTANCE_DEFAULT),
        )
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(open)
            .setAutoCancel(true)
            .setCategory(category)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(id, notification)
        } catch (_: SecurityException) {
            // povolenie mohlo byť odobraté medzi kontrolou a odoslaním
        }
    }
}

/** Neexportovaný: dostáva len vlastný alarm z Reminders.sync. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val plan = (context.applicationContext as MesecApp).plan
        val mode = plan.state.value.mode ?: return
        Reminders.show(context, mode)
        Reminders.sync(context, plan, reset = true)
    }
}

/** Reštart aj aktualizácia appky zmažú alarmy, preto ich nastav znova. Exportovaný kvôli systému, iné akcie ignoruje. */
class RescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        Reminders.sync(context, (context.applicationContext as MesecApp).plan)
    }
}
