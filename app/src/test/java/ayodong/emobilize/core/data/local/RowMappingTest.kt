package ayodong.emobilize.core.data.local

import ayodong.emobilize.core.model.Category
import ayodong.emobilize.core.model.EventType
import ayodong.emobilize.core.model.ReminderOption
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class RowMappingTest {
    private val lines = Category.defaults

    private fun task(id: Long, date: String? = null, priority: String? = null, eventType: String = "Task", reminder: String = "None") =
        TaskRow(id, "t$id", null, date, null, priority, null, null, null, null, eventType, null, reminder, "", null, "Todo", 1)

    private fun block(id: Long, date: String, reminder: String = "None") =
        BlockRow(id, date, "b$id", 9f, 10f, lines.first().id, reminder, updatedAt = 1)

    @Test
    fun malformedTaskRowsDoNotCrashTheBoard() {
        val live = listOf(
            task(1),
            task(2, date = "not-a-date"),
            task(3, eventType = "Webinar"),
            task(4, priority = "Urgent", reminder = "TwoWeeksBefore"),
        )
        val tasks = board(live, lines).tasks
        assertEquals(listOf(1L, 4L), tasks.map { it.id })
        assertNull(tasks[1].priority)
        assertEquals(ReminderOption.None, tasks[1].reminder)
        assertEquals(EventType.Task, tasks[0].eventType)
    }

    @Test
    fun malformedBlockRowsAreSkippedOrDefaulted() {
        val live = listOf(block(1, "2026-11-18", reminder = "Soon"), block(2, "18/11/2026"))
        val blocks = schedule(live, lines)
        assertEquals(setOf(LocalDate.of(2026, 11, 18)), blocks.keys)
        assertEquals(ReminderOption.None, blocks.values.single().single().reminder)
    }
}
