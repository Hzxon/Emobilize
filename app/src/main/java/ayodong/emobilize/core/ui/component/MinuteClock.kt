package ayodong.emobilize.core.ui.component

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

// Current date and time, refreshed on each minute boundary, so "today" and "now" never go stale
// while a screen stays open (including past midnight). The ticker runs only while resumed and
// reads the time again on resume, since a delay loop can wake late after the phone sleeps.
@Composable
fun rememberMinuteClock(): State<LocalDateTime> {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    return produceState(LocalDateTime.now().truncatedTo(ChronoUnit.MINUTES), lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                val current = LocalDateTime.now()
                value = current.truncatedTo(ChronoUnit.MINUTES)
                delay(((60 - current.second) * 1000L - current.nano / 1_000_000L).coerceAtLeast(1L))
            }
        }
    }
}
