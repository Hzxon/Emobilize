package ayodong.emobilize.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class CalendarRecurrenceTest {
    private val monday = LocalDate.of(2026, 12, 7)

    @Test
    fun legacyBlockWithEmptyDaysRepeatsWeeklyOnStartDayOfWeek() {
        val block = TimeBlock(1L, "Standup", 9f, 10f, Category.Work)
        assertTrue(blockOccursOn(block, monday, monday))
        assertFalse(blockOccursOn(block, monday, monday.plusDays(1)))
        assertTrue(blockOccursOn(block, monday, monday.plusWeeks(1)))
        assertTrue(blockOccursOn(block, monday, monday.plusWeeks(4)))
        assertFalse(blockOccursOn(block, monday, monday.minusWeeks(1)))
    }

    @Test
    fun multiDayBlockRepeatsOnSelectedDaysWithinDateBounds() {
        val end = monday.plusWeeks(2).plusDays(2) // Wednesday of week +2
        val block = TimeBlock(
            id = 2L,
            title = "Gym",
            start = 17f,
            end = 18f,
            category = Category.Health,
            daysOfWeek = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY),
            endDate = end,
        )
        val stored = mapOf(monday to listOf(block))

        assertEquals(listOf(block), blocksForDate(stored, monday))
        assertEquals(emptyList<TimeBlock>(), blocksForDate(stored, monday.plusDays(1)))
        assertEquals(listOf(block), blocksForDate(stored, monday.plusDays(2)))
        assertEquals(listOf(block), blocksForDate(stored, monday.plusWeeks(1).plusDays(4)))
        assertEquals(listOf(block), blocksForDate(stored, end))
        assertEquals(emptyList<TimeBlock>(), blocksForDate(stored, end.plusDays(2)))
    }

    @Test
    fun encodeAndDecodeDaysOfWeekRoundTripsAndIgnoresInvalidTokens() {
        val days = setOf(DayOfWeek.FRIDAY, DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY)
        val encoded = encodeDaysOfWeek(days)
        assertEquals("1,3,5", encoded)
        assertEquals(days, decodeDaysOfWeek(encoded))
        assertEquals(setOf(DayOfWeek.TUESDAY), decodeDaysOfWeek(" ,0, 2 ,8,abc"))
        assertTrue(decodeDaysOfWeek("").isEmpty())
    }

    @Test
    fun placeAndReplacePreserveRecurrenceFields() {
        val block = TimeBlock(
            id = 10L,
            title = "Class",
            start = 8f,
            end = 10f,
            category = Category.Study,
            daysOfWeek = setOf(DayOfWeek.TUESDAY, DayOfWeek.THURSDAY),
            endDate = monday.plusMonths(1),
        )
        val placed = placeSchedule(emptyMap(), block, monday)
        val updated = block.copy(
            title = "Lab",
            daysOfWeek = setOf(DayOfWeek.WEDNESDAY),
            endDate = null,
        )
        val replaced = placeSchedule(placed, updated, monday.plusDays(1))
        val stored = replaced[monday.plusDays(1)].orEmpty().single()
        assertEquals("Lab", stored.title)
        assertEquals(setOf(DayOfWeek.WEDNESDAY), stored.daysOfWeek)
        assertEquals(null, stored.endDate)
    }
}
