package ayodong.emobilize.feature.reminders

import ayodong.emobilize.core.data.FakeAppSettingsRepository
import ayodong.emobilize.core.data.InMemoryScheduleRepository
import ayodong.emobilize.core.data.InMemoryTaskRepository
import ayodong.emobilize.core.domain.TaskBoard
import ayodong.emobilize.core.model.Category
import ayodong.emobilize.core.model.ReminderOption
import ayodong.emobilize.core.model.Task
import ayodong.emobilize.core.model.TimeBlock
import ayodong.emobilize.feature.reminders.ui.DueLabel
import ayodong.emobilize.feature.reminders.ui.Relative
import ayodong.emobilize.feature.reminders.ui.RemindersViewModel
import ayodong.emobilize.feature.reminders.ui.Span
import ayodong.emobilize.feature.reminders.ui.reminderItems
import ayodong.emobilize.testing.MainDispatcherRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

class ReminderItemsTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val now = LocalDateTime.of(2026, 12, 10, 9, 0)
    private val today = now.toLocalDate()

    @Test
    fun upcomingBlockRemindersSortWithTasksByDueTime() {
        val tasks = InMemoryTaskRepository(
            TaskBoard(
                tasks = listOf(
                    Task(1L, "Call", null, today, "4 PM"),
                    Task(2L, "Late", null, today, "8 AM"),
                ),
                doneIds = emptySet(),
                progressIds = emptySet(),
            ),
        )
        val schedule = InMemoryScheduleRepository(
            mapOf(
                today to listOf(
                    TimeBlock(201L, "Standup", 11f, 11.5f, Category.Work, ReminderOption.TenMinutesBefore),
                    TimeBlock(202L, "No reminder", 10f, 11f, Category.Work),
                    // Its reminder time is now, so the notifier no longer counts it as upcoming.
                    TimeBlock(203L, "Started", 9f, 10f, Category.Work, ReminderOption.AtDeadline, endDate = today),
                ),
                today.minusDays(1) to listOf(
                    TimeBlock(204L, "Yesterday", 11f, 12f, Category.Work, ReminderOption.AtDeadline, endDate = today.minusDays(1)),
                ),
            ),
        )
        val state = RemindersViewModel(tasks, schedule, FakeAppSettingsRepository()).uiState.value

        val items = reminderItems(state.tasks, state.doneIds, state.blocks, now)

        assertEquals(listOf("task-2", "block-201", "task-1"), items.map { it.key })
        val block = items[1]
        assertEquals("Standup", block.title)
        assertEquals(
            DueLabel(Relative.In(true, Span(ChronoUnit.HOURS, 2)), today, today, "11 AM", ReminderOption.TenMinutesBefore),
            block.dueLabel,
        )
        assertNull(block.taskId)
    }
}
