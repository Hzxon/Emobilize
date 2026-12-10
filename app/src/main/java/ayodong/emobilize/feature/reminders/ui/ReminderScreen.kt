package ayodong.emobilize.feature.reminders.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ayodong.emobilize.core.model.ReminderOption
import ayodong.emobilize.core.model.Task
import ayodong.emobilize.core.model.deadlineRank
import ayodong.emobilize.core.model.formatInputDate
import ayodong.emobilize.core.model.isoDate
import ayodong.emobilize.core.model.parseDisplayTime
import ayodong.emobilize.core.model.isOverdue
import ayodong.emobilize.core.ui.component.rememberMinuteClock
import ayodong.emobilize.core.ui.theme.AppMetrics
import ayodong.emobilize.core.ui.theme.LocalPalette
import ayodong.emobilize.core.ui.theme.appStyle
import java.time.Duration
import java.time.LocalDateTime
import kotlin.math.roundToLong

@Composable
fun ReminderScreen(
    tasks: List<Task>,
    doneIds: Set<Long>,
    notificationsEnabled: Boolean,
    systemBlocked: Boolean,
    onOpenSystemSettings: () -> Unit,
    onBack: () -> Unit,
    onMarkDone: (Long) -> Unit,
    onReschedule: (Long) -> Unit,
) {
    val palette = LocalPalette.current
    val now by rememberMinuteClock()
    val today = now.toLocalDate()
    val nowHours = now.hour + now.minute / 60f
    val reminders = tasks
        .filter { task -> task.id !in doneIds && (task.reminder != ReminderOption.None || !task.time.isNullOrBlank()) }
        .sortedWith(compareBy({ task -> if (isOverdue(task, nowHours, today)) 0 else 1 }, { task -> deadlineRank(task, today) }))
    BackHandler(onBack = onBack)
    Column(
        Modifier
            .fillMaxSize()
            .background(palette.surface)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = AppMetrics.pageHorizontal),
    ) {
        Row(
            Modifier.padding(top = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = palette.text)
            }
            Text(
                "Reminders",
                modifier = Modifier.padding(start = 8.dp),
                style = appStyle(24.sp, FontWeight.SemiBold, lineHeight = 32.sp),
                color = palette.text,
            )
        }
        if (notificationsEnabled && systemBlocked) {
            // Android drops our notifications, so the reminders below would never fire.
            Text(
                "Android blocks notifications for Emobilize, so these reminders will not ring.",
                modifier = Modifier.padding(top = 28.dp),
                style = appStyle(15.sp, FontWeight.Medium),
                color = palette.danger,
            )
            Text(
                "ALLOW IN SETTINGS",
                modifier = Modifier
                    .padding(top = 12.dp)
                    .border(2.dp, palette.text)
                    .clickable(role = Role.Button, onClick = onOpenSystemSettings)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                style = appStyle(13.sp, FontWeight.SemiBold),
                color = palette.text,
            )
        }
        if (!notificationsEnabled) {
            Text(
                "Notifications are off. Turn them on to preview reminders.",
                modifier = Modifier.padding(top = 28.dp),
                style = appStyle(15.sp, FontWeight.Medium),
                color = palette.textMuted,
            )
        } else if (reminders.isEmpty()) {
            Text(
                "No reminders right now.",
                modifier = Modifier.padding(top = 28.dp),
                style = appStyle(15.sp, FontWeight.Medium),
                color = palette.textMuted,
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(top = 20.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(reminders, key = { it.id }) { task ->
                    val overdue = isOverdue(task, nowHours, today)
                    val dueLabel = reminderDueLabel(task, now)
                    ExpandableReminderCard(
                        task = task,
                        isOverdue = overdue,
                        dueLabel = dueLabel,
                        onMarkDone = { onMarkDone(task.id) },
                        onReschedule = { onReschedule(task.id) },
                    )
                }
            }
        }
    }
}

// "Due in 25 mins" or "Passed 2 hrs ago" counted from [now], then the due day and time, then
// the reminder lead when one is set. Without a time there is nothing to count down to.
internal fun reminderDueLabel(task: Task, now: LocalDateTime): String {
    val date = task.date
    val due = listOfNotNull(
        date?.let { formatInputDate(isoDate(it), now.toLocalDate()) },
        task.time?.takeIf { it.isNotBlank() },
    ).joinToString(", ")
    val reminder = task.reminder.takeIf { it != ReminderOption.None }?.label
    val hours = task.time?.let { runCatching { parseDisplayTime(it) }.getOrNull() }
    val relative = when {
        date == null -> null
        hours == null -> if (date < now.toLocalDate()) "Deadline passed" else null
        else -> {
            val minutes = Duration.between(now, date.atStartOfDay().plusMinutes((hours * 60f).roundToLong())).toMinutes()
            when {
                minutes > 0 -> "Due in ${span(minutes)}"
                minutes == 0L -> "Due now"
                else -> "Passed ${span(-minutes)} ago"
            }
        }
    }
    return listOfNotNull(relative, due.ifBlank { null }, reminder).joinToString(" • ")
}

private fun span(minutes: Long): String = when {
    minutes < 60 -> count(minutes, "min")
    minutes < 24 * 60 -> count(minutes / 60, "hr")
    else -> count(minutes / (24 * 60), "day")
}

private fun count(n: Long, unit: String) = if (n == 1L) "$n $unit" else "$n ${unit}s"
