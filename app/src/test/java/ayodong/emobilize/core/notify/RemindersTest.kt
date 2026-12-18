package ayodong.emobilize.core.notify

import ayodong.emobilize.R
import ayodong.emobilize.core.domain.TaskBoard
import ayodong.emobilize.core.model.Category
import ayodong.emobilize.core.model.DateRange
import ayodong.emobilize.core.model.EventType
import ayodong.emobilize.core.model.ReminderOption
import ayodong.emobilize.core.model.Task
import ayodong.emobilize.core.model.TimeBlock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class RemindersTest {
    private val today = LocalDate.of(2026, 11, 18)
    private val now = today.atTime(8, 0)

    private fun board(vararg tasks: Task, done: Set<Long> = emptySet()) = TaskBoard(tasks.toList(), done, emptySet())

    @Test
    fun timedTaskFiresLeadBeforeDeadline() {
        val task = Task(1, "Essay", null, today, "4:30 PM", reminder = ReminderOption.TenMinutesBefore)
        val reminder = upcomingReminders(board(task), emptyMap(), now).single()
        assertEquals(today.atTime(16, 20), reminder.at)
        assertEquals(R.string.reminder_notify_due, reminder.textRes)
        assertEquals("4:30 PM", reminder.time)
    }

    @Test
    fun dateOnlyTaskCountsAsDueAtNine() {
        val task = Task(2, "Pay rent", null, today.plusDays(1), reminder = ReminderOption.OneDayBefore)
        assertEquals(today.atTime(9, 0), upcomingReminders(board(task), emptyMap(), now).single().at)
    }

    @Test
    fun rangeIsDueWhenItEnds() {
        val task = Task(
            3, "Sprint", null, today.plusDays(1),
            range = DateRange(today.toString(), "13:00", today.plusDays(1).toString(), "15:00"),
            reminder = ReminderOption.OneHourBefore,
        )
        assertEquals(today.plusDays(1).atTime(14, 0), upcomingReminders(board(task), emptyMap(), now).single().at)
    }

    @Test
    fun eventSaysStarts() {
        val task = Task(4, "Dentist", null, today, "2 PM", eventType = EventType.Event, reminder = ReminderOption.AtDeadline)
        val reminder = upcomingReminders(board(task), emptyMap(), now).single()
        assertEquals(R.string.reminder_notify_starts, reminder.textRes)
        assertEquals("2 PM", reminder.time)
    }

    @Test
    fun timeBlockFiresBeforeItsStart() {
        val block = TimeBlock(5, "Lecture", 10.5f, 12f, Category.Study, ReminderOption.TenMinutesBefore)
        val reminder = upcomingReminders(board(), mapOf(today to listOf(block)), now).single()
        assertEquals(today.atTime(10, 20), reminder.at)
    }

    @Test
    fun recurringBlockSchedulesNextMatchingDayAndStopsAfterEndDate() {
        // today is Wednesday 2026-11-18
        val block = TimeBlock(
            id = 51L,
            title = "Gym",
            start = 18f,
            end = 19f,
            category = Category.Health,
            reminder = ReminderOption.TenMinutesBefore,
            daysOfWeek = setOf(DayOfWeek.FRIDAY),
            endDate = today.plusDays(4),
        )
        val friday = today.plusDays(2) // 2026-11-20
        val reminder = upcomingReminders(board(), mapOf(today.minusWeeks(1) to listOf(block)), now).single()
        assertEquals(friday.atTime(17, 50), reminder.at)

        val afterEnd = upcomingReminders(board(), mapOf(today.minusWeeks(1) to listOf(block)), friday.plusDays(3).atTime(8, 0))
        assertTrue(afterEnd.isEmpty())
    }

    @Test
    fun skipsDonePastAndUnsetReminders() {
        val done = Task(6, "Done", null, today, "6 PM", reminder = ReminderOption.AtDeadline)
        val past = Task(7, "Past", null, today, "7 AM", reminder = ReminderOption.AtDeadline)
        val none = Task(8, "None", null, today, "6 PM")
        val undated = Task(9, "Undated", null, null, reminder = ReminderOption.AtDeadline)
        assertTrue(upcomingReminders(board(done, past, none, undated, done = setOf(6L)), emptyMap(), now).isEmpty())
    }

    @Test
    fun malformedTimeYieldsNoReminder() {
        val empty = Task(10, "Empty", null, today, "", reminder = ReminderOption.AtDeadline)
        val junk = Task(11, "Junk", null, today, "abc", reminder = ReminderOption.AtDeadline)
        assertTrue(upcomingReminders(board(empty, junk), emptyMap(), now).isEmpty())
    }

    @Test
    fun reminderCarriesDepartureLineAndClockFields() {
        val legacyStudy = Category(12L, "Study", 0xFFE76E50.toInt(), "S")
        val task = Task(12, "Essay", legacyStudy, today, "4:30 PM", reminder = ReminderOption.TenMinutesBefore)
        val taskReminder = upcomingReminders(board(task), emptyMap(), now).single()
        assertEquals("S", taskReminder.lineCode)
        assertEquals("STUDY", taskReminder.lineName)
        assertEquals(Category.Study.color, taskReminder.lineColor)
        assertEquals("16:30", taskReminder.dueTime)
        assertEquals("DEPARTURE", taskReminder.kicker)
        assertEquals("IN 10 MIN", taskReminder.statusLabel)
        assertEquals("", taskReminder.dueDateLabel)

        val uncategorizedEvent = Task(13, "Dentist", null, today, "2 PM", eventType = EventType.Event, reminder = ReminderOption.AtDeadline)
        val eventReminder = upcomingReminders(board(uncategorizedEvent), emptyMap(), now).single()
        assertEquals("X", eventReminder.lineCode)
        assertEquals("NO LINE", eventReminder.lineName)
        assertEquals(DefaultLineColor, eventReminder.lineColor)
        assertEquals("14:00", eventReminder.dueTime)
        assertEquals("EVENT", eventReminder.kicker)
        assertEquals("STARTS NOW", eventReminder.statusLabel)
        assertEquals("", eventReminder.dueDateLabel)

        val block = TimeBlock(14, "Lecture", 10.5f, 12f, Category.Work, ReminderOption.TenMinutesBefore)
        val blockReminder = upcomingReminders(board(), mapOf(today to listOf(block)), now).single()
        assertEquals("W", blockReminder.lineCode)
        assertEquals("WORK", blockReminder.lineName)
        assertEquals(Category.Work.color, blockReminder.lineColor)
        assertEquals("10:30", blockReminder.dueTime)
        assertEquals("REGULAR SCHEDULE", blockReminder.kicker)
        assertEquals("IN 10 MIN", blockReminder.statusLabel)
        assertEquals("", blockReminder.dueDateLabel)

        val tomorrowTask = Task(15, "Pay rent", Category.Study, today.plusDays(1), reminder = ReminderOption.OneDayBefore)
        val tomorrowReminder = upcomingReminders(board(tomorrowTask), emptyMap(), now).single()
        assertEquals("09:00", tomorrowReminder.dueTime)
        assertEquals("TOMORROW", tomorrowReminder.statusLabel)
        assertEquals("THU 19 NOV", tomorrowReminder.dueDateLabel)
    }
}
