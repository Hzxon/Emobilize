package ayodong.emobilize.core.notify

import androidx.annotation.StringRes
import ayodong.emobilize.R
import ayodong.emobilize.core.domain.TaskBoard
import ayodong.emobilize.core.model.Category
import ayodong.emobilize.core.model.EventType
import ayodong.emobilize.core.model.ReminderOption
import ayodong.emobilize.core.model.Task
import ayodong.emobilize.core.model.TimeBlock
import ayodong.emobilize.core.model.blockOccursOn
import ayodong.emobilize.core.model.formatBlockTime
import ayodong.emobilize.core.model.hoursToInput
import ayodong.emobilize.core.model.inputToHours
import ayodong.emobilize.core.model.parseDisplayTime
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

const val DefaultLineColor: Int = 0xFF8A8D93.toInt()

/** One notification to post at [at]. [id] is the task or block id, so a reschedule replaces it. */
/** [textRes] takes [time] as its one format argument. */
data class Reminder(
    val id: Long,
    val title: String,
    @StringRes val textRes: Int,
    val time: String,
    val at: LocalDateTime,
    val lineCode: String = "X",
    val lineName: String = "NO LINE",
    val lineColor: Int = DefaultLineColor,
    val dueTime: String = "",
    val kicker: String = "DEPARTURE",
    val statusLabel: String = "ON TIME",
    val dueDateLabel: String = "",
)

// A task with a date but no time is treated as due at 9:00 that morning.
private val DefaultTime: LocalTime = LocalTime.of(9, 0)
private val ClockFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.US)
private val DateFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE d MMM", Locale.US)

/** Reminders still to come: open tasks and time blocks whose reminder time is after [now]. */
fun upcomingReminders(
    board: TaskBoard,
    blocks: Map<LocalDate, List<TimeBlock>>,
    now: LocalDateTime,
): List<Reminder> {
    val fromTasks = board.tasks
        .filter { it.id !in board.doneIds }
        .mapNotNull { task ->
            val verb = if (task.eventType == EventType.Event) R.string.reminder_notify_starts else R.string.reminder_notify_due
            val kicker = if (task.eventType == EventType.Event) "EVENT" else "DEPARTURE"
            dueAt(task)?.let { reminder(task.id, task.name, verb, it, task.reminder, task.category, kicker) }
        }
    val fromBlocks = blocks.flatMap { (startDate, list) ->
        list.mapNotNull { block ->
            nextBlockReminder(block, startDate, now)
        }
    }
    return (fromTasks + fromBlocks).filter { it.at.isAfter(now) }
}

private fun nextBlockReminder(
    block: TimeBlock,
    startDate: LocalDate,
    now: LocalDateTime,
): Reminder? {
    val lead = block.reminder.lead ?: return null
    val startTime = time(block.start)
    val base = maxOf(startDate, now.toLocalDate())
    for (offset in 0L..13L) {
        val candidate = base.plusDays(offset)
        if (block.endDate != null && candidate.isAfter(block.endDate)) break
        if (blockOccursOn(block, startDate, candidate)) {
            val due = candidate.atTime(startTime)
            if (due.minus(lead).isAfter(now)) {
                return reminder(block.id, block.title, R.string.reminder_notify_starts, due, block.reminder, block.category, "REGULAR SCHEDULE")
            }
        }
    }
    return null
}

/** When the task is due: a range ends, an event starts, a deadline falls. Null without a date. */
private fun dueAt(task: Task): LocalDateTime? {
    val range = task.range
    if (range != null) {
        val end = runCatching { LocalDate.parse(range.endDate) }.getOrNull() ?: return null
        return end.atTime(time(inputToHours(range.endTime)))
    }
    val date = task.date ?: return null
    val text = task.time ?: return date.atTime(DefaultTime)
    // A malformed time (e.g. synced from Supabase) gets no reminder instead of crashing the scheduler.
    return runCatching { date.atTime(time(parseDisplayTime(text))) }.getOrNull()
}

private fun time(hours: Float): LocalTime = LocalTime.parse(hoursToInput(hours))

private fun statusLabel(option: ReminderOption, @StringRes verb: Int): String = when (option) {
    ReminderOption.AtDeadline -> if (verb == R.string.reminder_notify_starts) "STARTS NOW" else "DUE NOW"
    ReminderOption.TenMinutesBefore -> "IN 10 MIN"
    ReminderOption.OneHourBefore -> "IN 1 HR"
    ReminderOption.OneDayBefore -> "TOMORROW"
    ReminderOption.None -> "ON TIME"
}

private fun reminder(
    id: Long,
    title: String,
    @StringRes verb: Int,
    due: LocalDateTime,
    option: ReminderOption,
    category: Category?,
    kicker: String,
): Reminder? {
    val lead = option.lead ?: return null
    val fireAt = due.minus(lead)
    return Reminder(
        id = id,
        title = title,
        textRes = verb,
        time = formatBlockTime(due.hour + due.minute / 60f),
        at = fireAt,
        lineCode = category?.code ?: "X",
        lineName = category?.name?.uppercase(Locale.US) ?: "NO LINE",
        lineColor = category?.let { Category.legacyLineColors[it.color] ?: it.color } ?: DefaultLineColor,
        dueTime = due.toLocalTime().format(ClockFormat),
        kicker = kicker,
        statusLabel = statusLabel(option, verb),
        dueDateLabel = if (due.toLocalDate() != fireAt.toLocalDate()) {
            due.toLocalDate().format(DateFormat).uppercase(Locale.US)
        } else {
            ""
        },
    )
}
