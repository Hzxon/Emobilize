package ayodong.emobilize.feature.reminders

import ayodong.emobilize.core.model.Task
import ayodong.emobilize.feature.reminders.ui.reminderDueLabel
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class ReminderDueLabelTest {
    private val now = LocalDateTime.of(2026, 12, 10, 9, 0)

    private fun task(date: LocalDate, time: String?) = Task(id = 1L, name = "Call", category = null, date = date, time = time)

    @Test
    fun countsDownToTheDueTime() {
        assertEquals("Due in 30 mins • Today, 9:30 AM", reminderDueLabel(task(now.toLocalDate(), "9:30 AM"), now))
        assertEquals("Due in 7 hrs • Today, 4 PM", reminderDueLabel(task(now.toLocalDate(), "4 PM"), now))
        assertEquals("Due in 2 days • Dec 12, 9 AM", reminderDueLabel(task(LocalDate.of(2026, 12, 12), "9 AM"), now))
    }

    @Test
    fun saysHowLongAgoItPassed() {
        assertEquals("Passed 1 hr ago • Today, 8 AM", reminderDueLabel(task(now.toLocalDate(), "8 AM"), now))
    }
}
