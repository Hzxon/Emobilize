package ayodong.emobilize.feature.calendar

import ayodong.emobilize.core.model.Task
import ayodong.emobilize.feature.calendar.ui.taskSort
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class CalendarTaskSortTest {
    private val day = LocalDate.of(2026, 12, 4)

    @Test
    fun taskSortFallsBackForMalformedTime() {
        assertEquals(48f, taskSort(Task(1L, "Bad", null, day, "abc"), day), 0.001f)
        assertEquals(48f, taskSort(Task(2L, "Blank", null, day, "   "), day), 0.001f)
        assertEquals(48f, taskSort(Task(3L, "None", null, day, null), day), 0.001f)
        assertEquals(16.5f, taskSort(Task(4L, "Valid", null, day, "4:30 PM"), day), 0.001f)
    }
}
