package ayodong.emobilize.feature.reminders

import ayodong.emobilize.core.model.Task
import ayodong.emobilize.feature.reminders.ui.DueLabel
import ayodong.emobilize.feature.reminders.ui.Relative
import ayodong.emobilize.feature.reminders.ui.Span
import ayodong.emobilize.feature.reminders.ui.reminderDueLabel
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

class ReminderDueLabelTest {
    private val now = LocalDateTime.of(2026, 12, 10, 9, 0)

    private fun task(date: LocalDate, time: String?) = Task(id = 1L, name = "Call", category = null, date = date, time = time)

    private fun label(relative: Relative?, date: LocalDate, time: String) = DueLabel(relative, date, now.toLocalDate(), time, null)

    @Test
    fun countsDownToTheDueTime() {
        val today = now.toLocalDate()
        assertEquals(
            label(Relative.In(false, Span(ChronoUnit.MINUTES, 30)), today, "9:30 AM"),
            reminderDueLabel(task(today, "9:30 AM"), now),
        )
        assertEquals(
            label(Relative.In(false, Span(ChronoUnit.HOURS, 7)), today, "4 PM"),
            reminderDueLabel(task(today, "4 PM"), now),
        )
        val dec12 = LocalDate.of(2026, 12, 12)
        assertEquals(
            label(Relative.In(false, Span(ChronoUnit.DAYS, 2)), dec12, "9 AM"),
            reminderDueLabel(task(dec12, "9 AM"), now),
        )
    }

    @Test
    fun saysHowLongAgoItPassed() {
        val today = now.toLocalDate()
        assertEquals(
            label(Relative.Ago(Span(ChronoUnit.HOURS, 1)), today, "8 AM"),
            reminderDueLabel(task(today, "8 AM"), now),
        )
    }
}
