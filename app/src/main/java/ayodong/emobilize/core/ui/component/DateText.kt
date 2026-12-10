package ayodong.emobilize.core.ui.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import ayodong.emobilize.R
import ayodong.emobilize.core.model.Task
import ayodong.emobilize.core.model.isoDate
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val monthDay: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM d", Locale.US)

/** "Today", "Tomorrow", else "Dec 12". */
@Composable
fun formatInputDate(iso: String, today: LocalDate = LocalDate.now()): String {
    val date = LocalDate.parse(iso)
    return when (date) {
        today -> stringResource(R.string.common_today)
        today.plusDays(1) -> stringResource(R.string.common_tomorrow)
        else -> date.format(monthDay)
    }
}

/** The task's date as [formatInputDate] writes it, or empty without a date. Worked out on every call, so "Today" moves on at midnight. */
@Composable
fun Task.deadlineLabel(): String = date?.let { formatInputDate(isoDate(it)) }.orEmpty()
