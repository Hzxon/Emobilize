package ayodong.emobilize.core.navigation

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import ayodong.emobilize.R
import ayodong.emobilize.core.di.AppContainer
import ayodong.emobilize.core.domain.AppSettingsRepository
import ayodong.emobilize.core.domain.ScheduleRepository
import ayodong.emobilize.core.domain.TaskRepository
import ayodong.emobilize.core.model.EventType
import ayodong.emobilize.core.model.TaskStatus
import ayodong.emobilize.core.model.ThemeMode
import ayodong.emobilize.core.ui.dock.FabAction
import ayodong.emobilize.core.ui.dock.NavTab
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ShellUiState(
    val themeMode: ThemeMode = ThemeMode.Light,
    val pendingAction: FabAction? = null,
    val selectedTaskId: Long? = null,
    val selectedBlockId: Long? = null,
    /** Shown in a snackbar with Undo after a radial delete. */
    @StringRes val undoMessage: Int? = null,
)

// App-wide state that no single feature owns: the theme and the radial menu's action mode.
// An Edit, Update or Delete started on one tab stays active on the other, so it lives here.
class ShellViewModel(
    private val tasks: TaskRepository,
    private val schedule: ScheduleRepository,
    settings: AppSettingsRepository,
) : ViewModel() {
    private val mode = MutableStateFlow(ShellUiState())
    private var restore: (() -> Unit)? = null
    private var undoExpiry: Job? = null

    val uiState: StateFlow<ShellUiState> = combine(settings.settings, mode) { settings, mode ->
        mode.copy(themeMode = settings.themeMode)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, ShellUiState(themeMode = settings.settings.value.themeMode))

    fun onFabAction(action: FabAction) {
        if (action == FabAction.Add) return
        mode.update { it.copy(pendingAction = action, selectedTaskId = null) }
    }

    fun selectTask(id: Long) {
        mode.update { if (it.pendingAction == null) it else it.copy(selectedTaskId = id) }
    }

    fun toggleTaskSelection(id: Long) {
        mode.update {
            if (it.pendingAction == null) it else it.copy(selectedTaskId = if (it.selectedTaskId == id) null else id)
        }
    }

    fun clearTaskSelection() {
        mode.update { it.copy(selectedTaskId = null) }
    }

    fun toggleBlockSelection(id: Long) {
        mode.update { it.copy(selectedBlockId = if (it.selectedBlockId == id) null else id) }
    }

    fun clearBlockSelection() {
        mode.update { it.copy(selectedBlockId = null) }
    }

    // The action mode carries over to the other tab, but a selection is only drawn on the tab it
    // was made on, so it is dropped. Calendar has no Update action.
    fun onTabChanged(next: NavTab) {
        mode.update {
            val pending = if (next == NavTab.Calendar && it.pendingAction == FabAction.Update) null else it.pendingAction
            it.copy(pendingAction = pending, selectedTaskId = null, selectedBlockId = null)
        }
    }

    fun clearSelection() {
        mode.update { it.copy(selectedTaskId = null, selectedBlockId = null) }
    }

    fun cancelPending() {
        mode.update { it.copy(pendingAction = null, selectedTaskId = null) }
    }

    fun confirmAction() {
        val current = mode.value
        val id = current.selectedTaskId
        val board = tasks.board.value
        val task = board.tasks.find { it.id == id }
        if (current.pendingAction == FabAction.Delete && task != null) {
            val status = board.statusOf(task.id)
            tasks.delete(task.id)
            offerUndo(R.string.undo_task_deleted) {
                tasks.add(task)
                tasks.setStatus(task.id, status)
            }
        }
        cancelPending()
    }

    fun applyStatus(status: TaskStatus) {
        val id = mode.value.selectedTaskId ?: return
        tasks.setStatus(id, status)
        cancelPending()
    }

    fun deleteSelectedBlock() {
        val id = mode.value.selectedBlockId ?: return
        val placed = schedule.blocks.value.firstNotNullOfOrNull { (date, list) ->
            list.find { it.id == id }?.let { date to it }
        }
        schedule.delete(id)
        if (placed != null) offerUndo(R.string.undo_block_deleted) { schedule.place(placed.second, placed.first) }
        mode.update { it.copy(selectedBlockId = null) }
        cancelPending()
    }

    // Same 30 s window as the board's swipe Undo, so a snackbar left unanswered can't revert later.
    private fun offerUndo(@StringRes message: Int, action: () -> Unit) {
        restore = action
        mode.update { it.copy(undoMessage = message) }
        undoExpiry?.cancel()
        undoExpiry = viewModelScope.launch {
            delay(30_000L)
            dismissUndo()
        }
    }

    fun undo() {
        val action = restore ?: return
        dismissUndo()
        action()
    }

    fun dismissUndo() {
        restore = null
        mode.update { it.copy(undoMessage = null) }
    }

    // Events carry an end time that only the calendar form shows and validates, so they are edited there.
    fun editorRoute(taskId: Long): String {
        val isEvent = tasks.board.value.tasks.find { it.id == taskId }?.eventType == EventType.Event
        return if (isEvent) AppRoute.calendarTask(taskId) else AppRoute.editTask(taskId)
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { ShellViewModel(container.tasks, container.schedule, container.appSettings) }
        }
    }
}
