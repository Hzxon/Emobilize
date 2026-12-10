package ayodong.emobilize.core.ui.component

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarData
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.unit.dp
import ayodong.emobilize.core.ui.theme.LocalPalette

/** The signal-yellow snackbar that offers Undo after a delete or a swipe. */
@Composable
fun UndoSnackbar(data: SnackbarData) {
    val palette = LocalPalette.current
    Snackbar(
        snackbarData = data,
        shape = RectangleShape,
        containerColor = palette.signal,
        contentColor = palette.signalInk,
        actionColor = palette.signalInk,
        modifier = Modifier.padding(8.dp),
    )
}
