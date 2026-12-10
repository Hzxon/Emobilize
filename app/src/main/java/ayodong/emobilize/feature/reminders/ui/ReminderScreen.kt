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
import ayodong.emobilize.core.domain.TaskBoard
import ayodong.emobilize.core.model.ReminderOption
import ayodong.emobilize.core.model.Task
import ayodong.emobilize.core.model.TimeBlock
import ayodong.emobilize.core.model.deadlineRank
import ayodong.emobilize.core.model.formatBlockTime
import ayodong.emobilize.core.model.formatInputDate
import ayodong.emobilize.core.model.isoDate
import ayodong.emobilize.core.model.parseDisplayTime
import ayodong.emobilize.core.model.isOverdue
import ayodong.emobilize.core.notify.upcomingReminders
import ayodong.emobilize.core.ui.component.rememberMinuteClock
import ayodong.emobilize.core.ui.theme.AppMetrics
import ayodong.emobilize.core.ui.theme.LocalPalette
import ayodong.emobilize.core.ui.theme.appStyle
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt
import kotlin.math.roundToLong

@Composable
fun ReminderScreen(
    tasks: List<Task>,
    doneIds: Set<Long>,
    blocks: Map<LocalDate, List<TimeBlock>>,
    notificationsEnabled: Boolean,
    systemBlocked: Boolean,
    onOpenSystemSettings: () -> Unit,
    onBack: () -> Unit,
    onMarkDone: (Long) -> Unit,
    onReschedule: (Long) -> Unit,
) {
    val palette = LocalPalette.current
    val now by rememberMinuteClock()
    val reminders = reminderItems(tasks, doneIds, blocks, now)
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
                items(reminders, key = { it.key }) { item ->
                    ExpandableReminderCard(
                        title = item.title,
                        isOverdue = item.overdue,
                        dueLabel = item.dueLabel,
                        onMarkDone = item.taskId?.let { { onMarkDone(it) } },
                        onReschedule = item.taskId?.let { { onReschedule(it) } },
                    )
                }
            }
        }
    }
}

/** One card on the list. [taskId] is null for a time block, which can't be marked done or rescheduled. */
internal data class ReminderItem(
    val key: String,
    val title: String,
    val dueLabel: String,
    val overdue: Boolean,
    val taskId: Long?,
)

// Overdue tasks first, then tasks and time blocks together by due time. Blocks are listed only while
// their reminder is still to come, the same rule the notifier uses, so a past block never shows.
internal fun reminderItems(
    tasks: List<Task>,
    doneIds: Set<Long>,
    blocks: Map<LocalDate, List<TimeBlock>>,
    now: LocalDateTime,
): List<ReminderItem> {
    val today = now.toLocalDate()
    val nowHours = now.hour + now.minute / 60f
    val fromTasks = tasks
        .filter { task -> task.id !in doneIds && (task.reminder != ReminderOption.None || !task.time.isNullOrBlank()) }
        .map { task ->
            val overdue = isOverdue(task, nowHours, today)
            val item = ReminderItem("task-${task.id}", task.name, reminderDueLabel(task, now), overdue, task.id)
            Triple(if (overdue) 0 else 1, deadlineRank(task, today), item)
        }
    val upcoming = upcomingReminders(TaskBoard(emptyList(), emptySet(), emptySet()), blocks, now).mapTo(HashSet()) { it.id }
    val fromBlocks = blocks.flatMap { (date, list) ->
        list.filter { it.id in upcoming }.map { block ->
            val rank = ChronoUnit.DAYS.between(today, date).toInt() * 24 * 60 + (block.start * 60f).roundToInt()
            Triple(1, rank, ReminderItem("block-${block.id}", block.title, blockDueLabel(date, block, now), false, null))
        }
    }
    return (fromTasks + fromBlocks).sortedWith(compareBy({ it.first }, { it.second })).map { it.third }
}

// "Due in 25 mins" or "Passed 2 hrs ago" counted from [now], then the due day and time, then
// the reminder lead when one is set. Without a time there is nothing to count down to.
internal fun reminderDueLabel(task: Task, now: LocalDateTime): String =
    dueLabel(task.date, task.time?.takeIf { it.isNotBlank() }, task.reminder, now, "Due")

/** The same label for a time block on [date], counting down to its start. */
internal fun blockDueLabel(date: LocalDate, block: TimeBlock, now: LocalDateTime): String =
    dueLabel(date, formatBlockTime(block.start), block.reminder, now, "Starts")

private fun dueLabel(date: LocalDate?, time: String?, option: ReminderOption, now: LocalDateTime, verb: String): String {
    val due = listOfNotNull(
        date?.let { formatInputDate(isoDate(it), now.toLocalDate()) },
        time,
    ).joinToString(", ")
    val reminder = option.takeIf { it != ReminderOption.None }?.label
    val hours = time?.let { runCatching { parseDisplayTime(it) }.getOrNull() }
    val relative = when {
        date == null -> null
        hours == null -> if (date < now.toLocalDate()) "Deadline passed" else null
        else -> {
            val minutes = Duration.between(now, date.atStartOfDay().plusMinutes((hours * 60f).roundToLong())).toMinutes()
            when {
                minutes > 0 -> "$verb in ${span(minutes)}"
                minutes == 0L -> "$verb now"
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
