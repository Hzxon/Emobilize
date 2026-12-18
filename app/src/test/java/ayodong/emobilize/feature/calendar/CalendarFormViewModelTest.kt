package ayodong.emobilize.feature.calendar

import ayodong.emobilize.core.data.FakeAppSettingsRepository
import ayodong.emobilize.core.data.InMemoryCategoryRepository
import ayodong.emobilize.core.data.InMemoryScheduleRepository
import ayodong.emobilize.core.data.InMemoryTaskRepository
import ayodong.emobilize.core.model.Category
import ayodong.emobilize.core.model.EventType
import ayodong.emobilize.core.model.blocksForDate
import ayodong.emobilize.feature.calendar.ui.CalendarFormTarget
import ayodong.emobilize.feature.calendar.ui.CalendarFormViewModel
import ayodong.emobilize.testing.MainDispatcherRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class CalendarFormViewModelTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val tasks = InMemoryTaskRepository()
    private val schedule = InMemoryScheduleRepository()

    private fun form(target: CalendarFormTarget) =
        CalendarFormViewModel(tasks, schedule, InMemoryCategoryRepository(), FakeAppSettingsRepository(), target)

    @Test
    fun newEntryStartsAsAnEvent() {
        val viewModel = form(CalendarFormTarget.New())
        assertEquals(EventType.Event, viewModel.draft.eventType)
        assertFalse(viewModel.editing)
    }

    @Test
    fun editingABlockWritesItBack() {
        val (date, blocks) = schedule.blocks.value.entries.first()
        val block = blocks.first()
        val viewModel = form(CalendarFormTarget.EditBlock(block.id, date.toString()))
        assertTrue(viewModel.found)

        viewModel.draft.name = "Moved block"
        assertTrue(viewModel.submit())
        assertEquals("Moved block", schedule.blocks.value.values.flatten().first { it.id == block.id }.title)
    }

    @Test
    fun newEntryStartsOnThePickedDay() {
        val draft = form(CalendarFormTarget.New("2026-12-24")).draft
        assertEquals("2026-12-24", draft.date)
        assertEquals("2026-12-24", draft.startDate)
        assertEquals("2026-12-24", draft.endDate)
    }

    @Test
    fun overnightBlockIsRejected() {
        val viewModel = form(CalendarFormTarget.New())
        val today = LocalDate.now()
        viewModel.draft.eventType = EventType.RegularSchedule
        viewModel.draft.name = "Night shift"
        viewModel.draft.startDate = today.toString()
        viewModel.draft.startTime = "22:00"
        viewModel.draft.endDate = today.plusDays(1).toString()
        viewModel.draft.endTime = "06:00"

        assertFalse(viewModel.submit())
        assertTrue(schedule.blocks.value.values.flatten().none { it.title == "Night shift" })
    }

    @Test
    fun badBlockDateIsNotFound() {
        assertFalse(form(CalendarFormTarget.EditBlock(101L, "not-a-date")).found)
    }

    @Test
    fun creatingMultiDayRegularScheduleRepeatsAcrossFutureWeeksAndRespectsEndDate() {
        val viewModel = form(CalendarFormTarget.New())
        val start = LocalDate.of(2026, 12, 7) // Monday
        val end = start.plusWeeks(2)
        viewModel.draft.eventType = EventType.RegularSchedule
        viewModel.draft.name = "Morning Run"
        viewModel.draft.startDate = start.toString()
        viewModel.draft.scheduleEndDate = end.toString()
        viewModel.draft.daysOfWeek = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY)
        viewModel.draft.startTime = "06:30"
        viewModel.draft.endTime = "07:30"
        viewModel.draft.category = Category.Health

        assertTrue(viewModel.canSubmit())
        assertTrue(viewModel.submit())

        assertTrue(blocksForDate(schedule.blocks.value, start).any { it.title == "Morning Run" })
        assertTrue(blocksForDate(schedule.blocks.value, start.plusDays(2)).any { it.title == "Morning Run" })
        assertTrue(blocksForDate(schedule.blocks.value, start.plusWeeks(1).plusDays(2)).any { it.title == "Morning Run" })
        assertTrue(blocksForDate(schedule.blocks.value, end).any { it.title == "Morning Run" })
        assertFalse(blocksForDate(schedule.blocks.value, end.plusDays(2)).any { it.title == "Morning Run" })
    }

    @Test
    fun editingRegularScheduleFromFutureOccurrencePreservesStartDate() {
        val (startDate, blocks) = schedule.blocks.value.entries.first()
        val block = blocks.first()
        val futureOccurrence = startDate.plusWeeks(3)
        val viewModel = form(CalendarFormTarget.EditBlock(block.id, futureOccurrence.toString()))
        assertTrue(viewModel.found)
        assertEquals(startDate.toString(), viewModel.draft.startDate)

        viewModel.draft.daysOfWeek = setOf(DayOfWeek.TUESDAY, DayOfWeek.THURSDAY)
        viewModel.draft.scheduleEndDate = startDate.plusWeeks(5).toString()
        viewModel.draft.category = Category.Study
        assertTrue(viewModel.submit())

        val updated = schedule.blocks.value[startDate].orEmpty().first { it.id == block.id }
        assertEquals(setOf(DayOfWeek.TUESDAY, DayOfWeek.THURSDAY), updated.daysOfWeek)
        assertEquals(startDate.plusWeeks(5), updated.endDate)
        assertEquals(Category.Study, updated.category)
    }

    @Test
    fun regularScheduleValidationRejectsEmptyDaysBadTimesAndBadEndDate() {
        val viewModel = form(CalendarFormTarget.New())
        viewModel.draft.eventType = EventType.RegularSchedule
        viewModel.draft.name = "Lecture"
        viewModel.draft.startDate = "2026-12-07"
        viewModel.draft.startTime = "09:00"
        viewModel.draft.endTime = "10:00"

        viewModel.draft.daysOfWeek = emptySet()
        assertFalse(viewModel.canSubmit())

        viewModel.draft.daysOfWeek = setOf(DayOfWeek.MONDAY)
        viewModel.draft.endTime = "09:00"
        assertFalse(viewModel.canSubmit())

        viewModel.draft.endTime = "10:00"
        viewModel.draft.scheduleEndDate = "2026-12-06"
        assertFalse(viewModel.canSubmit())

        viewModel.draft.scheduleEndDate = "2026-12-14"
        assertTrue(viewModel.canSubmit())
    }
}
