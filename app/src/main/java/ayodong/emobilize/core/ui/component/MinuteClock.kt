package ayodong.emobilize.core.ui.component

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import kotlinx.coroutines.delay
import java.time.LocalDateTime

// Current date and time, refreshed on each minute boundary, so "today" and "now" never go stale
// while a screen stays open (including past midnight).
@Composable
fun rememberMinuteClock(): State<LocalDateTime> = produceState(minuteNow()) {
    while (true) {
        val current = LocalDateTime.now()
        delay(((60 - current.second) * 1000L - current.nano / 1_000_000L).coerceAtLeast(1L))
        value = minuteNow()
    }
}

private fun minuteNow(): LocalDateTime = LocalDateTime.now().withSecond(0).withNano(0)
