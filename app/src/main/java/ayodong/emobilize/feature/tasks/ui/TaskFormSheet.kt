package ayodong.emobilize.feature.tasks.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ayodong.emobilize.R
import ayodong.emobilize.core.model.Category
import ayodong.emobilize.core.ui.component.FormField
import ayodong.emobilize.core.ui.form.SectionLabel
import ayodong.emobilize.core.ui.form.TaskDraft
import ayodong.emobilize.core.ui.theme.LocalPalette
import ayodong.emobilize.core.ui.theme.appStyle

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun TaskFormSheet(
    title: String,
    submitLabel: String,
    draft: TaskDraft,
    canSubmit: Boolean,
    saveColor: Color,
    categories: List<Category>,
    onDismiss: () -> Unit,
    onSubmit: () -> Unit,
) {
    val palette = LocalPalette.current
    val shape = RectangleShape
    val scrimSource = remember { MutableInteractionSource() }
    var showErrors by remember { mutableStateOf(false) }
    Box(
        Modifier
            .fillMaxSize()
            .background(palette.modalBg)
            .imePadding()
            .clickable(interactionSource = scrimSource, indication = null, onClick = onDismiss),
    ) {
        BoxWithConstraints(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                // Swallows taps so they don't reach the scrim, without a semantics node over the form.
                .pointerInput(Unit) { detectTapGestures() },
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = maxHeight)
                    .background(palette.scheme.popover)
                    .border(1.dp, palette.scheme.border)
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(start = 22.dp, end = 22.dp, top = 20.dp, bottom = 36.dp),
            ) {
                Box(
                    Modifier
                        .align(Alignment.CenterHorizontally)
                        .width(36.dp)
                        .height(4.dp)
                        .background(palette.textMuted.copy(alpha = 0.25f)),
                )
                Spacer(Modifier.height(18.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(title, style = appStyle(18.sp, FontWeight.ExtraBold, letterSpacing = (-0.5).sp), color = palette.text)
                }
                Spacer(Modifier.height(20.dp))
                FormField(
                    value = draft.name,
                    onValueChange = { draft.name = it },
                    label = stringResource(R.string.tasks_form_name),
                    error = if (showErrors) draft.titleError()?.let { stringResource(it) } else null,
                    keyboardType = KeyboardType.Text,
                )
                FormField(
                    value = draft.description,
                    onValueChange = { draft.description = it },
                    label = stringResource(R.string.form_description),
                    error = null,
                    keyboardType = KeyboardType.Text,
                    singleLine = false,
                    minLines = 3,
                )
                FormField(
                    value = draft.minutes,
                    onValueChange = { draft.minutes = it },
                    label = stringResource(R.string.form_estimate),
                    error = draft.minutesError()?.let { stringResource(it) },
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Done,
                )
                // The same option rows as the Add card, so a choice can also be cleared here.
                Spacer(Modifier.height(24.dp))
                SectionLabel(stringResource(R.string.form_category))
                Spacer(Modifier.height(8.dp))
                CategoryOptions(draft, categories)
                Spacer(Modifier.height(6.dp))
                SectionLabel(stringResource(R.string.form_priority))
                Spacer(Modifier.height(8.dp))
                PriorityOptions(draft)
                Spacer(Modifier.height(6.dp))
                SectionLabel(stringResource(R.string.form_schedule))
                Spacer(Modifier.height(8.dp))
                ScheduleOptions(draft, showErrors)
                Spacer(Modifier.height(6.dp))
                SectionLabel(stringResource(R.string.form_reminder))
                Spacer(Modifier.height(8.dp))
                ReminderOptions(draft)
                Spacer(Modifier.height(28.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .background(palette.card)
                            .border(2.dp, palette.text, RectangleShape)
                            .clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            stringResource(R.string.common_cancel_upper),
                            style = appStyle(13.sp, FontWeight.ExtraBold, letterSpacing = 1.sp),
                            color = palette.text,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1.4f)
                            .height(52.dp)
                            .background(if (canSubmit) palette.primary else palette.scheme.muted)
                            .border(2.dp, if (canSubmit) palette.primary else palette.scheme.border, RectangleShape)
                            // Stays tappable while invalid: the tap is what reveals the field errors.
                            .clickable {
                                showErrors = true
                                if (canSubmit) onSubmit()
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            submitLabel.uppercase(),
                            style = appStyle(13.sp, FontWeight.ExtraBold, letterSpacing = 1.sp),
                            color = if (canSubmit) palette.onFilled else palette.textMuted,
                        )
                    }
                }
            }
        }
    }
}
