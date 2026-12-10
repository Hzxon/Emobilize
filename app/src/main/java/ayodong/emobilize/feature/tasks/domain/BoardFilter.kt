package ayodong.emobilize.feature.tasks.domain

import ayodong.emobilize.core.model.Task
import ayodong.emobilize.core.model.formatInputTime
import ayodong.emobilize.core.model.isoDate
import java.time.LocalDate

/**
 * The three tabs of the departure board. Each task lands in exactly one:
 * departed by today (on the clock, or overdue), dated after today, or not dated at all.
 * A time range counts by its start, so a range already running or already over stays in Today.
 */
enum class BoardFilter { Today, Upcoming, NoDate }

/** ISO date the task departs on, or null when it has no date. */
fun departureDate(task: Task, today: LocalDate = LocalDate.now()): String? {
    task.range?.let { return it.startDate }
    return task.date?.let(::isoDate)
}

/**
 * The task as the board times it. A range shows its start, so it also sorts and runs late by its
 * start: it becomes a deadline at that moment. (Reminders still fire by a range's end.)
 */
fun departureOf(task: Task): Task {
    val range = task.range ?: return task
    return task.copy(
        range = null,
        date = runCatching { LocalDate.parse(range.startDate) }.getOrNull(),
        time = formatInputTime(range.startTime),
    )
}

fun boardTasks(
    tasks: List<Task>,
    filter: BoardFilter,
    today: LocalDate = LocalDate.now(),
): List<Task> {
    val todayIso = isoDate(today)
    return tasks.filter { task ->
        val date = departureDate(task, today)
        when (filter) {
            BoardFilter.NoDate -> date == null
            BoardFilter.Today -> date != null && date <= todayIso
            BoardFilter.Upcoming -> date != null && date > todayIso
        }
    }
}
