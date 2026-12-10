package ayodong.emobilize.feature.settings

import ayodong.emobilize.core.data.FakeAppSettingsRepository
import ayodong.emobilize.core.data.FakeCategoryRepository
import ayodong.emobilize.core.data.InMemoryScheduleRepository
import ayodong.emobilize.core.data.InMemoryTaskRepository
import ayodong.emobilize.core.model.AppSettings
import ayodong.emobilize.core.model.Category
import ayodong.emobilize.feature.settings.domain.LineEdits
import ayodong.emobilize.feature.settings.domain.SaveResult
import ayodong.emobilize.feature.settings.domain.SaveSettingsUseCase
import ayodong.emobilize.feature.settings.ui.SettingsViewModel
import ayodong.emobilize.feature.settings.ui.message
import ayodong.emobilize.testing.MainDispatcherRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

class SettingsViewModelTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val categories = FakeCategoryRepository()
    private val tasks = InMemoryTaskRepository()
    private val schedule = InMemoryScheduleRepository()
    private val settings = FakeAppSettingsRepository()
    private val viewModel = SettingsViewModel(
        categories, settings, tasks, schedule,
        SaveSettingsUseCase(categories, tasks, schedule, settings),
    )

    @Test
    fun refusedSaveHasAMessageForTheScreen() {
        val clash = Category.defaults.map { if (it.id == Category.Work.id) it.copy(code = "S") else it }
        val result = viewModel.save(AppSettings(), LineEdits(clash))

        assertEquals(SaveResult.DuplicateCode("S"), result)
        assertNotNull(result.message())
        assertNotNull(SaveResult.InvalidLine.message())
        assertNotNull(SaveResult.LastLine.message())
        assertEquals(Category.defaults, categories.categories.value)
    }

    @Test
    fun savedHasNoMessage() {
        assertNull(viewModel.save(AppSettings(), LineEdits(Category.defaults)).message())
    }
}
