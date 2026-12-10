package ayodong.emobilize.feature.tasks

import ayodong.emobilize.core.model.Task
import ayodong.emobilize.feature.tasks.ui.departure
import ayodong.emobilize.feature.tasks.ui.startHours
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class TaskTimeParsingTest {
    private val day = LocalDate.of(2026, 12, 4)

    @Test
    fun startHoursReturnsNullForMalformedTime() {
        assertNull(startHours(Task(1L, "Bad", null, day, "abc")))
        assertNull(startHours(Task(2L, "Blank", null, day, "   ")))
        assertNull(startHours(Task(3L, "None", null, day, null)))
        assertEquals(9.5f, startHours(Task(4L, "Valid", null, day, "9:30 AM")) ?: -1f, 0.001f)
    }

    @Test
    fun departureReturnsNullForMalformedTime() {
        assertNull(departure(Task(1L, "Bad", null, day, "abc")))
        assertNull(departure(Task(2L, "Blank", null, day, "")))
        assertNull(departure(Task(3L, "None", null, day, null)))
        assertEquals("09:30", departure(Task(4L, "Valid", null, day, "9:30 AM")))
    }
}
