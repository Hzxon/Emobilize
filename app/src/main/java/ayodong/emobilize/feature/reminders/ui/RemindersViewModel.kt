package ayodong.emobilize.feature.reminders.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ayodong.emobilize.core.domain.AppSettingsRepository
import ayodong.emobilize.core.domain.ScheduleRepository
import ayodong.emobilize.core.domain.TaskRepository
import ayodong.emobilize.core.model.Task
import ayodong.emobilize.core.model.TaskStatus
import ayodong.emobilize.core.model.TimeBlock
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate

data class RemindersUiState(
    val tasks: List<Task> = emptyList(),
    val doneIds: Set<Long> = emptySet(),
    val blocks: Map<LocalDate, List<TimeBlock>> = emptyMap(),
    val notificationsEnabled: Boolean = true,
)

class RemindersViewModel(
    private val tasks: TaskRepository,
    schedule: ScheduleRepository,
    settings: AppSettingsRepository,
) : ViewModel() {
    val uiState: StateFlow<RemindersUiState> = combine(tasks.board, schedule.blocks, settings.settings) { board, blocks, settings ->
        RemindersUiState(board.tasks, board.doneIds, blocks, settings.notificationsEnabled)
    }.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        RemindersUiState(
            tasks.board.value.tasks,
            tasks.board.value.doneIds,
            schedule.blocks.value,
            settings.settings.value.notificationsEnabled,
        ),
    )

    fun markDone(id: Long) {
        tasks.setStatus(id, TaskStatus.Done)
    }
}
