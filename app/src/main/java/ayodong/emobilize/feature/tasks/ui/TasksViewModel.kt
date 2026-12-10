package ayodong.emobilize.feature.tasks.ui

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ayodong.emobilize.R
import ayodong.emobilize.core.domain.AppSettingsRepository
import ayodong.emobilize.core.domain.TaskRepository
import ayodong.emobilize.core.model.Task
import ayodong.emobilize.core.model.TaskStatus
import ayodong.emobilize.feature.tasks.domain.BoardFilter
import ayodong.emobilize.feature.tasks.domain.boardTasks
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class TasksUiState(
    val tasks: List<Task> = emptyList(),
    val filter: BoardFilter = BoardFilter.Today,
    val doneIds: Set<Long> = emptySet(),
    val progressIds: Set<Long> = emptySet(),
    val showCompletedTasks: Boolean = true,
    val undo: UndoEntry? = null,
) {
    fun visibleTasks(today: LocalDate = LocalDate.now()): List<Task> = boardTasks(tasks, filter, today)

    /** Today's tasks whatever tab is open, for the Next strip. */
    fun todayTasks(today: LocalDate = LocalDate.now()): List<Task> = boardTasks(tasks, BoardFilter.Today, today)

    fun task(id: Long): Task? = tasks.find { it.id == id }
}

/** A swipe action the user can take back from the snackbar. */
data class UndoEntry(
    val id: Long,
    @StringRes val message: Int,
    val task: Task? = null,
    val previousStatus: TaskStatus = TaskStatus.Todo,
)

class TasksViewModel(
    private val tasks: TaskRepository,
    settings: AppSettingsRepository,
) : ViewModel() {
    private val filter = MutableStateFlow(BoardFilter.Today)
    private val undo = MutableStateFlow<UndoEntry?>(null)
    private var undoExpiry: Job? = null

    val uiState: StateFlow<TasksUiState> = combine(tasks.board, filter, settings.settings, undo) { board, filter, settings, undo ->
        TasksUiState(board.tasks, filter, board.doneIds, board.progressIds, settings.showCompletedTasks, undo)
    }.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        tasks.board.value.let { board ->
            TasksUiState(board.tasks, filter.value, board.doneIds, board.progressIds, settings.settings.value.showCompletedTasks)
        },
    )

    fun selectFilter(next: BoardFilter) {
        filter.value = next
    }

    /** Swipe right: mark done, remembering the status it had so Undo can put it back. */
    fun completeTask(id: Long) {
        val board = tasks.board.value
        if (id in board.doneIds) return
        val previous = if (id in board.progressIds) TaskStatus.Progress else TaskStatus.Todo
        tasks.setStatus(id, TaskStatus.Done)
        offerUndo(UndoEntry(id, R.string.undo_task_done, previousStatus = previous))
    }

    /** Swipe left: delete, keeping a copy so Undo can add it back. */
    fun deleteTask(id: Long) {
        val board = tasks.board.value
        val task = board.tasks.find { it.id == id } ?: return
        val previous = board.statusOf(id)
        tasks.delete(id)
        offerUndo(UndoEntry(id, R.string.undo_task_deleted, task = task, previousStatus = previous))
    }

    // An Undo the user never answered (the board was left mid-snackbar) lapses, so it can't come
    // back later and revert a swipe the user has long moved on from. Longer than a Short snackbar.
    private fun offerUndo(entry: UndoEntry) {
        undo.value = entry
        undoExpiry?.cancel()
        undoExpiry = viewModelScope.launch {
            delay(30_000L)
            undo.value = null
        }
    }

    fun undo() {
        val entry = undo.value ?: return
        undo.value = null
        entry.task?.let { tasks.add(it) }
        tasks.setStatus(entry.id, entry.previousStatus)
    }

    fun dismissUndo() {
        undo.value = null
    }
}
