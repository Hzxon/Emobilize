package ayodong.emobilize.core.notify

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import ayodong.emobilize.EmobilizeApplication
import ayodong.emobilize.MainActivity
import ayodong.emobilize.R
import java.util.Locale

/** Posts a due reminder, and sets every alarm again. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        // A reboot clears every alarm, and a weekly block that just fired needs its next one.
        (context.applicationContext as EmobilizeApplication).container.reminders.reschedule()
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) return
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(ReminderScheduler.Channel, context.getString(R.string.notify_channel_reminders), NotificationManager.IMPORTANCE_HIGH),
        )
        // False when the user denied the notification permission or blocked the channel.
        if (!manager.areNotificationsEnabled()) return

        val title = intent.getStringExtra(ReminderScheduler.ExtraTitle).orEmpty()
        val text = intent.getStringExtra(ReminderScheduler.ExtraText).orEmpty()
        val lineCode = intent.getStringExtra(ReminderScheduler.ExtraLineCode) ?: "X"
        val lineName = intent.getStringExtra(ReminderScheduler.ExtraLineName) ?: "NO LINE"
        val lineColor = intent.getIntExtra(ReminderScheduler.ExtraLineColor, DefaultLineColor)
        val dueTime = intent.getStringExtra(ReminderScheduler.ExtraDueTime).orEmpty()
        val kicker = intent.getStringExtra(ReminderScheduler.ExtraKicker) ?: "DEPARTURE"
        val statusLabel = intent.getStringExtra(ReminderScheduler.ExtraStatusLabel)?.takeIf { it.isNotBlank() } ?: "ON TIME"
        val dueDateLabel = intent.getStringExtra(ReminderScheduler.ExtraDueDateLabel).orEmpty()

        val collapsed = buildDepartureView(
            packageName = context.packageName,
            layoutId = R.layout.notification_departure_collapsed,
            title = title,
            dueTime = dueTime,
            lineCode = lineCode,
            lineColor = lineColor,
        ).apply {
            val subtitle = listOfNotNull(
                statusLabel,
                dueDateLabel.takeIf { it.isNotBlank() },
                lineName,
            ).joinToString(" · ")
            setTextViewText(R.id.notif_subtitle, subtitle)
        }

        val expanded = buildDepartureView(
            packageName = context.packageName,
            layoutId = R.layout.notification_departure_expanded,
            title = title,
            dueTime = dueTime,
            lineCode = lineCode,
            lineColor = lineColor,
        ).apply {
            setTextViewText(R.id.notif_kicker, "$kicker · $lineName")
            setTextViewText(R.id.notif_status, statusLabel)
            val dayText = dueDateLabel.ifBlank { "TODAY" }
            setTextViewText(R.id.notif_strip, "$dayText · TAP TO OPEN BOARD")
        }

        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, ReminderScheduler.Channel)
            .setSmallIcon(R.drawable.ic_stat_reminder)
            .setContentTitle(title)
            .setContentText(text)
            .setSubText(lineName)
            .setColor(if (lineColor != DefaultLineColor) lineColor else 0xFF111214.toInt())
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setCustomContentView(collapsed)
            .setCustomBigContentView(expanded)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        manager.notify(intent.getLongExtra(ReminderScheduler.ExtraId, 0).hashCode(), notification)
    }

    private fun buildDepartureView(
        packageName: String,
        layoutId: Int,
        title: String,
        dueTime: String,
        lineCode: String,
        lineColor: Int,
    ): RemoteViews = RemoteViews(packageName, layoutId).apply {
        setViewVisibility(R.id.notif_time, if (dueTime.isNotBlank()) View.VISIBLE else View.GONE)
        setTextViewText(R.id.notif_time, dueTime)
        setTextViewText(R.id.notif_title, title)
        setTextViewText(R.id.notif_line_code, lineCode)
        setInt(R.id.notif_line_bg, "setColorFilter", lineColor)
    }
}
