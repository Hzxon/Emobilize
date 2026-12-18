package ayodong.emobilize.feature.tasks

import ayodong.emobilize.core.data.FakeAppSettingsRepository
import ayodong.emobilize.core.data.InMemoryCategoryRepository
import ayodong.emobilize.core.data.InMemoryTaskRepository
import ayodong.emobilize.core.model.FilterKey
import ayodong.emobilize.core.model.ScheduleMode
import ayodong.emobilize.feature.tasks.domain.BoardFilter
import ayodong.emobilize.feature.tasks.ui.TaskFormViewModel
import ayodong.emobilize.feature.tasks.ui.TasksViewModel
import ayodong.emobilize.testing.MainDispatcherRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

private const val UNDO_WINDOW_MS = 30_000L

class TasksViewModelTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val tasks = InMemoryTaskRepository()
    private val categories = InMemoryCategoryRepository()
    private val settings = FakeAppSettingsRepository()

    @Test
    fun boardOpensOnToday() {
        assertEquals(BoardFilter.Today, TasksViewModel(tasks, settings).uiState.value.filter)
    }

    @Test
    fun filterNarrowsVisibleTasks() {
        val viewModel = TasksViewModel(tasks, settings)
        viewModel.selectFilter(BoardFilter.Upcoming)

        val state = viewModel.uiState.value
        assertEquals(BoardFilter.Upcoming, state.filter)
        assertTrue(state.visibleTasks().isNotEmpty())
        assertTrue(state.visibleTasks().none { it.filterKey() == FilterKey.Today })
    }

    @Test
    fun listSeesTasksAddedByAForm() {
        val list = TasksViewModel(tasks, settings)
        val form = TaskFormViewModel(tasks, categories, settings, taskId = null)
        form.draft.name = "Write tests"
        form.draft.description = "Cover the ViewModels"

        assertTrue(form.submitAdd())
        assertTrue(list.uiState.value.tasks.any { it.name == "Write tests" })
    }

    @Test
    fun addAndEditAllowAnEmptyDescription() {
        val add = TaskFormViewModel(tasks, categories, settings, taskId = null)
        add.draft.name = "No description"
        assertTrue(add.submitAdd())

        val edit = TaskFormViewModel(tasks, categories, settings, taskId = 7L)
        edit.draft.description = ""
        assertTrue(edit.submitEdit())
    }

    @Test
    fun addRefusesATimeWithoutADate() {
        val form = TaskFormViewModel(tasks, categories, settings, taskId = null)
        form.draft.name = "Call the dentist"
        form.draft.description = "Book a check-up"
        form.draft.includeSchedule = true
        form.draft.scheduleMode = ScheduleMode.Deadline
        form.draft.time = "09:30"
        val before = tasks.board.value.tasks.size

        assertFalse(form.submitAdd())
        assertEquals(before, tasks.board.value.tasks.size)
    }

    @Test
    fun editLoadsAndSavesTheTask() {
        val form = TaskFormViewModel(tasks, categories, settings, taskId = 7L)
        assertTrue(form.found)
        assertEquals(ScheduleMode.Range, form.draft.scheduleMode)

        form.draft.name = "Renamed sprint"
        assertTrue(form.submitEdit())
        assertEquals("Renamed sprint", tasks.board.value.tasks.first { it.id == 7L }.name)
    }

    @Test
    fun undoExpiresSoAStaleSnackbarCannotRevertIt() {
        val viewModel = TasksViewModel(tasks, settings)
        val id = tasks.board.value.tasks.first().id
        viewModel.deleteTask(id)
        assertTrue(viewModel.uiState.value.undo != null)

        mainDispatcher.dispatcher.scheduler.advanceTimeBy(UNDO_WINDOW_MS + 1)
        assertEquals(null, viewModel.uiState.value.undo)
        viewModel.undo()
        assertTrue(tasks.board.value.tasks.none { it.id == id })
    }

    @Test
    fun editOfMissingTaskIsNotFound() {
        assertFalse(TaskFormViewModel(tasks, categories, settings, taskId = 999L).found)
    }
}
