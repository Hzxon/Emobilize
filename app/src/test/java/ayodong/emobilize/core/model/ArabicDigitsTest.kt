package ayodong.emobilize.core.model

import ayodong.emobilize.core.domain.TaskBoard
import ayodong.emobilize.core.notify.upcomingReminders
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.util.Locale

class ArabicDigitsTest {
    private val saved = Locale.getDefault()

    @Before fun useArabicDigits() = Locale.setDefault(Locale.forLanguageTag("ar-EG"))

    @After fun restore() = Locale.setDefault(saved)

    @Test
    fun timeStringsStayAscii() {
        assertEquals("09:30", hoursToInput(9.5f))
        assertEquals("09:30", displayTimeToInput("9:30 AM"))
    }

    @Test
    fun blockReminderDoesNotThrow() {
        val today = LocalDate.of(2026, 11, 18)
        val block = TimeBlock(1, "Study", 9.5f, 10.5f, Category.defaults.first(), ReminderOption.TenMinutesBefore)
        val reminder = upcomingReminders(TaskBoard(emptyList(), emptySet(), emptySet()), mapOf(today to listOf(block)), today.atTime(8, 0)).single()
        assertEquals(today.atTime(9, 20), reminder.at)
    }
}
