package ayodong.emobilize.core.data

import ayodong.emobilize.core.domain.AppSettingsRepository
import ayodong.emobilize.core.model.AppSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

// In-memory stand-ins for the persisted repositories. Previews and unit tests use them,
// and a feature can build its screen against them before the real data source exists.

class FakeAppSettingsRepository(
    initial: AppSettings = AppSettings(),
) : AppSettingsRepository {
    private val state = MutableStateFlow(initial)

    override val settings: StateFlow<AppSettings> = state.asStateFlow()

    override fun update(settings: AppSettings) {
        state.value = settings
    }
}
