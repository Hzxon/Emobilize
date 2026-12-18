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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ayodong.emobilize.R
import ayodong.emobilize.core.domain.TaskBoard
import ayodong.emobilize.core.model.ReminderOption
import ayodong.emobilize.core.model.Task
import ayodong.emobilize.core.model.TimeBlock
import ayodong.emobilize.core.model.deadlineRank
import ayodong.emobilize.core.model.formatBlockTime
import ayodong.emobilize.core.model.isoDate
import ayodong.emobilize.core.model.parseDisplayTime
import ayodong.emobilize.core.model.isOverdue
import ayodong.emobilize.core.notify.upcomingReminders
import ayodong.emobilize.core.ui.component.formatInputDate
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
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.common_back), tint = palette.text)
            }
            Text(
                stringResource(R.string.header_reminders),
                modifier = Modifier.padding(start = 8.dp),
                style = appStyle(24.sp, FontWeight.SemiBold, lineHeight = 32.sp),
                color = palette.text,
            )
        }
        if (notificationsEnabled && systemBlocked) {
            // Android drops our notifications, so the reminders below would never fire.
            Text(
                stringResource(R.string.reminders_blocked),
                modifier = Modifier.padding(top = 28.dp),
                style = appStyle(15.sp, FontWeight.Medium),
                color = palette.danger,
            )
            Text(
                stringResource(R.string.reminders_allow_in_settings),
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
                stringResource(R.string.reminders_off),
                modifier = Modifier.padding(top = 28.dp),
                style = appStyle(15.sp, FontWeight.Medium),
                color = palette.textMuted,
            )
        } else if (reminders.isEmpty()) {
            Text(
                stringResource(R.string.reminders_empty),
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
                        dueLabel = item.dueLabel.text(),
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
    val dueLabel: DueLabel,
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
    val upcoming = upcomingReminders(TaskBoard(emptyList(), emptySet(), emptySet()), blocks, now)
        .associateBy { it.id }
    val fromBlocks = blocks.flatMap { (_, list) ->
        list.mapNotNull { block ->
            val reminder = upcoming[block.id] ?: return@mapNotNull null
            val lead = block.reminder.lead ?: return@mapNotNull null
            val dueDate = reminder.at.plus(lead).toLocalDate()
            val rank = ChronoUnit.DAYS.between(today, dueDate).toInt() * 24 * 60 + (block.start * 60f).roundToInt()
            Triple(1, rank, ReminderItem("block-${block.id}", block.title, blockDueLabel(dueDate, block, now), false, null))
        }
    }
    return (fromTasks + fromBlocks).sortedWith(compareBy({ it.first }, { it.second })).map { it.third }
}

/** What a reminder card says about when it is due; [text] turns it into words. */
internal data class DueLabel(
    val relative: Relative?,
    val date: LocalDate?,
    val today: LocalDate,
    val time: String?,
    val lead: ReminderOption?,
)

internal data class Span(val unit: ChronoUnit, val count: Long)

internal sealed interface Relative {
    data class In(val starts: Boolean, val span: Span) : Relative
    data class Now(val starts: Boolean) : Relative
    data class Ago(val span: Span) : Relative
    data object DeadlinePassed : Relative
}

// "Due in 25 mins" or "Passed 2 hrs ago" counted from [now], then the due day and time, then
// the reminder lead when one is set. Without a time there is nothing to count down to.
internal fun reminderDueLabel(task: Task, now: LocalDateTime): DueLabel =
    dueLabel(task.date, task.time?.takeIf { it.isNotBlank() }, task.reminder, now, starts = false)

/** The same label for a time block on [date], counting down to its start. */
internal fun blockDueLabel(date: LocalDate, block: TimeBlock, now: LocalDateTime): DueLabel =
    dueLabel(date, formatBlockTime(block.start), block.reminder, now, starts = true)

private fun dueLabel(date: LocalDate?, time: String?, option: ReminderOption, now: LocalDateTime, starts: Boolean): DueLabel {
    val hours = time?.let { runCatching { parseDisplayTime(it) }.getOrNull() }
    val relative = when {
        date == null -> null
        hours == null -> if (date < now.toLocalDate()) Relative.DeadlinePassed else null
        else -> {
            val minutes = Duration.between(now, date.atStartOfDay().plusMinutes((hours * 60f).roundToLong())).toMinutes()
            when {
                minutes > 0 -> Relative.In(starts, span(minutes))
                minutes == 0L -> Relative.Now(starts)
                else -> Relative.Ago(span(-minutes))
            }
        }
    }
    return DueLabel(relative, date, now.toLocalDate(), time, option.takeIf { it != ReminderOption.None })
}

private fun span(minutes: Long): Span = when {
    minutes < 60 -> Span(ChronoUnit.MINUTES, minutes)
    minutes < 24 * 60 -> Span(ChronoUnit.HOURS, minutes / 60)
    else -> Span(ChronoUnit.DAYS, minutes / (24 * 60))
}

@Composable
internal fun Span.text(): String {
    val plural = when (unit) {
        ChronoUnit.MINUTES -> R.plurals.reminders_span_minutes
        ChronoUnit.HOURS -> R.plurals.reminders_span_hours
        else -> R.plurals.reminders_span_days
    }
    return pluralStringResource(plural, count.toInt(), count.toInt())
}

@Composable
internal fun DueLabel.text(): String {
    val due = listOfNotNull(date?.let { formatInputDate(isoDate(it), today) }, time).joinToString(", ")
    val relativeText = when (relative) {
        null -> null
        is Relative.In -> stringResource(if (relative.starts) R.string.reminders_starts_in else R.string.reminders_due_in, relative.span.text())
        is Relative.Now -> stringResource(if (relative.starts) R.string.reminders_starts_now else R.string.reminders_due_now)
        is Relative.Ago -> stringResource(R.string.reminders_passed_ago, relative.span.text())
        Relative.DeadlinePassed -> stringResource(R.string.reminders_deadline_passed)
    }
    return listOfNotNull(relativeText, due.ifBlank { null }, lead?.let { stringResource(it.label) }).joinToString(" • ")
}
