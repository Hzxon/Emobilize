package ayodong.emobilize.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class TaskTest {
    private val fixedToday = LocalDate.of(2026, 12, 4)

    @Test
    fun deadlineRankTreatsBadTimeAsNoTime() {
        val timed = Task(1L, "Timed", null, fixedToday, "9 AM")
        val noTime = Task(2L, "No time", null, fixedToday, null)
        val emptyTime = Task(3L, "Empty", null, fixedToday, "")
        val badTime = Task(4L, "Bad", null, fixedToday, "abc")

        val expectedNoTimeRank = deadlineRank(noTime, fixedToday)
        assertEquals(expectedNoTimeRank, deadlineRank(emptyTime, fixedToday))
        assertEquals(expectedNoTimeRank, deadlineRank(badTime, fixedToday))
        assertTrue(deadlineRank(timed, fixedToday) < expectedNoTimeRank)
        assertEquals(
            listOf(timed, badTime, emptyTime),
            listOf(badTime, emptyTime, timed).sortedBy { deadlineRank(it, fixedToday) },
        )
    }

    @Test
    fun deadlineRankSurvivesMalformedRangeEndTime() {
        fun ranged(endTime: String) = Task(
            1L, "Range", null, null, null,
            range = DateRange("2026-12-01", "08:00", fixedToday.toString(), endTime),
        )

        listOf("9:00 PM", "ab:cd", "").forEach { deadlineRank(ranged(it), fixedToday) }
        assertEquals(540, deadlineRank(ranged("9:00"), fixedToday))
        assertEquals(540, deadlineRank(ranged("09:00"), fixedToday))
    }

    @Test
    fun formatInputTimeReturnsInputWhenHourIsNotANumber() {
        assertEquals("ab:cd", formatInputTime("ab:cd"))
        assertEquals("", formatInputTime(""))
        assertEquals("9 PM", formatInputTime("21:00"))
    }

    @Test
    fun isOverdueReturnsFalseForBadTime() {
        val today = LocalDate.now()
        val emptyTime = Task(1L, "Empty", null, today, "")
        val badTime = Task(2L, "Bad", null, today, "abc")
        val timed = Task(3L, "Timed", null, today, "9 AM")

        assertFalse(isOverdue(emptyTime, 23f))
        assertFalse(isOverdue(badTime, 23f))
        assertTrue(isOverdue(timed, 10f))
        assertFalse(isOverdue(timed, 8f))
    }

    @Test
    fun displayTimeToInputReturnsEmptyForBadTime() {
        assertEquals("", displayTimeToInput(null))
        assertEquals("", displayTimeToInput(""))
        assertEquals("", displayTimeToInput("   "))
        assertEquals("", displayTimeToInput("abc"))
        assertEquals("09:00", displayTimeToInput("9 AM"))
        assertEquals("16:30", displayTimeToInput("4:30 PM"))
    }

    @Test
    fun pastTasksAreOverdueAndRankFirst() {
        val yesterday = Task(1L, "Yesterday", null, fixedToday.minusDays(1), "11 PM")
        val untimedLastWeek = Task(2L, "Last week", null, fixedToday.minusDays(7), null)
        val laterToday = Task(3L, "Later today", null, fixedToday, "11 PM")

        assertTrue(isOverdue(yesterday, nowHours = 0f, today = fixedToday))
        assertTrue(isOverdue(untimedLastWeek, nowHours = 0f, today = fixedToday))
        assertFalse(isOverdue(laterToday, nowHours = 9f, today = fixedToday))
        assertEquals(
            listOf(untimedLastWeek, yesterday, laterToday),
            listOf(laterToday, yesterday, untimedLastWeek).sortedBy { deadlineRank(it, fixedToday) },
        )
    }
}
