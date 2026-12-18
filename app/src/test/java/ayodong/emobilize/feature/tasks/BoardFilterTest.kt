package ayodong.emobilize.feature.tasks

import ayodong.emobilize.core.data.sampleTasks
import ayodong.emobilize.core.model.DateRange
import ayodong.emobilize.core.model.FilterKey
import ayodong.emobilize.core.model.Task
import ayodong.emobilize.core.model.deadlineRank
import ayodong.emobilize.core.model.isOverdue
import ayodong.emobilize.feature.tasks.domain.BoardFilter
import ayodong.emobilize.feature.tasks.domain.boardTasks
import ayodong.emobilize.feature.tasks.domain.departureDate
import ayodong.emobilize.feature.tasks.domain.departureOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class BoardFilterTest {
    private val today = LocalDate.of(2026, 10, 26)
    private val tasks = sampleTasks(today)

    private fun ids(filter: BoardFilter) = boardTasks(tasks, filter, today).map { it.id }.toSet()

    @Test
    fun rangeSortsAndRunsLateByItsStart() {
        val day = today.toString()
        val range = Task(1L, "Shift", null, today, "6 PM", range = DateRange(day, "09:00", day, "18:00"))
        val noon = Task(2L, "Lunch", null, today, "12 PM")

        val order = listOf(noon, range).sortedBy { deadlineRank(departureOf(it), today) }
        assertEquals(listOf(1L, 2L), order.map { it.id })
        assertTrue(isOverdue(departureOf(range), nowHours = 10f, today = today))
        assertEquals(noon, departureOf(noon))
    }

    @Test
    fun everyTaskLandsInExactlyOneTab() {
        val tabs = BoardFilter.entries.map(::ids)
        assertEquals(tasks.map { it.id }.toSet(), tabs.flatten().toSet())
        assertEquals(tasks.size, tabs.sumOf { it.size })
    }

    @Test
    fun rangeRunningTodayStaysInToday() {
        // Task 7 runs from today 13:00 to tomorrow 15:00.
        assertTrue(7L in ids(BoardFilter.Today))
        assertTrue(7L !in ids(BoardFilter.Upcoming))
    }

    @Test
    fun rangeStartingLaterIsUpcoming() {
        val start = today.plusDays(2).toString()
        val trip = Task(
            id = 50,
            name = "Field trip",
            category = null,
            date = null,
            range = DateRange(start, "09:00", start, "17:00"),
        )
        assertEquals(listOf(trip), boardTasks(listOf(trip), BoardFilter.Upcoming, today))
        assertEquals(start, departureDate(trip, today))
    }

    @Test
    fun undatedTasksOnlyShowInNoDate() {
        assertEquals(setOf(9L), ids(BoardFilter.NoDate))
        assertNull(departureDate(tasks.first { it.id == 9L }, today))
    }

    @Test
    fun deadlineNextYearKeepsItsYear() {
        val task = Task(60, "New year essay", null, LocalDate.of(today.year + 1, 1, 5))
        assertEquals("${today.year + 1}-01-05", departureDate(task, today))
    }

    @Test
    fun pastTasksStayInTodayAsOverdue() {
        val single = Task(61, "Yesterday's errand", null, today.minusDays(1))
        val day = today.minusDays(3).toString()
        val range = Task(62, "Last week's trip", null, null, range = DateRange(day, "09:00", day, "17:00"))
        val past = listOf(single, range)

        assertEquals(past, boardTasks(past, BoardFilter.Today, today))
        assertTrue(boardTasks(past, BoardFilter.Upcoming, today).isEmpty())
    }

    @Test
    fun pastTasksDoNotShowInUpcoming() {
        val past = Task(62, "Old task", null, today.minusDays(5))
        assertTrue(boardTasks(listOf(past), BoardFilter.Upcoming, today).isEmpty())
    }
}
