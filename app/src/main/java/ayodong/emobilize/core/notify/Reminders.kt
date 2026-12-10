package ayodong.emobilize.core.notify

import androidx.annotation.StringRes
import ayodong.emobilize.R
import ayodong.emobilize.core.domain.TaskBoard
import ayodong.emobilize.core.model.EventType
import ayodong.emobilize.core.model.ReminderOption
import ayodong.emobilize.core.model.Task
import ayodong.emobilize.core.model.TimeBlock
import ayodong.emobilize.core.model.formatBlockTime
import ayodong.emobilize.core.model.hoursToInput
import ayodong.emobilize.core.model.inputToHours
import ayodong.emobilize.core.model.parseDisplayTime
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** One notification to post at [at]. [id] is the task or block id, so a reschedule replaces it. */
/** [textRes] takes [time] as its one format argument. */
data class Reminder(val id: Long, val title: String, @StringRes val textRes: Int, val time: String, val at: LocalDateTime)

// A task with a date but no time is treated as due at 9:00 that morning.
private val DefaultTime: LocalTime = LocalTime.of(9, 0)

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
            dueAt(task)?.let { reminder(task.id, task.name, verb, it, task.reminder) }
        }
    val fromBlocks = blocks.flatMap { (date, list) ->
        list.mapNotNull { block ->
            reminder(block.id, block.title, R.string.reminder_notify_starts, date.atTime(time(block.start)), block.reminder)
        }
    }
    return (fromTasks + fromBlocks).filter { it.at.isAfter(now) }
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

private fun reminder(id: Long, title: String, @StringRes verb: Int, due: LocalDateTime, option: ReminderOption): Reminder? {
    val lead = option.lead ?: return null
    return Reminder(id, title, verb, formatBlockTime(due.hour + due.minute / 60f), due.minus(lead))
}
