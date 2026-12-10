package ayodong.emobilize.feature.tasks.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ayodong.emobilize.R
import ayodong.emobilize.core.model.Category
import ayodong.emobilize.core.model.DateRange
import ayodong.emobilize.core.model.Priority
import ayodong.emobilize.core.model.ReminderOption
import ayodong.emobilize.core.model.ScheduleMode
import ayodong.emobilize.core.ui.component.FormField
import ayodong.emobilize.core.ui.component.errorInk
import ayodong.emobilize.core.ui.form.DateField
import ayodong.emobilize.core.ui.form.RangeRow
import ayodong.emobilize.core.ui.form.TaskDraft
import ayodong.emobilize.core.ui.form.TimeField
import ayodong.emobilize.core.ui.theme.LocalPalette
import ayodong.emobilize.core.ui.theme.appStyle
import ayodong.emobilize.core.ui.theme.at
import ayodong.emobilize.core.ui.theme.categoryColor
import ayodong.emobilize.core.ui.theme.priorityColor

private enum class AddOption { Category, Priority, Schedule, Reminder }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddTaskCard(
    draft: TaskDraft,
    categories: List<Category>,
    onDismiss: () -> Unit,
    onSubmit: () -> Unit,
) {
    val palette = LocalPalette.current
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val scrimSource = remember { MutableInteractionSource() }
    var option by remember { mutableStateOf<AddOption?>(null) }
    var showErrors by remember { mutableStateOf(false) }
    val shape = RectangleShape

    fun confirm() {
        showErrors = true
        when {
            draft.canSubmitTask() -> onSubmit()
            // The date or range error sits inside the Schedule options, so open them to show it.
            draft.includeSchedule && !scheduleChosen(draft) -> option = AddOption.Schedule
        }
    }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
        keyboard?.show()
    }
    BackHandler(onBack = onDismiss)

    Box(
        Modifier
            .fillMaxSize()
            .background(palette.modalBg)
            .imePadding()
            .navigationBarsPadding()
            .clickable(interactionSource = scrimSource, indication = null, onClick = onDismiss),
    ) {
        BoxWithConstraints(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp)
                // Swallows taps so they don't reach the scrim, without a semantics node over the form.
                .pointerInput(Unit) { detectTapGestures() },
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = maxHeight)
                    .clip(shape)
                    .background(palette.scheme.popover)
                    .border(1.dp, palette.scheme.border, shape)
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 8.dp, top = 14.dp, bottom = 14.dp),
            ) {
                FormField(
                    value = draft.name,
                    onValueChange = { draft.name = it },
                    label = stringResource(R.string.form_title),
                    error = if (showErrors) draft.titleError()?.let { stringResource(it) } else null,
                    keyboardType = KeyboardType.Text,
                    modifier = Modifier
                        .padding(end = 8.dp)
                        .focusRequester(focusRequester),
                )
                FormField(
                    value = draft.description,
                    onValueChange = { draft.description = it },
                    label = stringResource(R.string.form_description),
                    error = null,
                    keyboardType = KeyboardType.Text,
                    singleLine = false,
                    minLines = 3,
                    modifier = Modifier.padding(end = 8.dp),
                )
                FormField(
                    value = draft.minutes,
                    onValueChange = { draft.minutes = it },
                    label = stringResource(R.string.form_estimate),
                    error = draft.minutesError()?.let { stringResource(it) },
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Done,
                    modifier = Modifier.padding(end = 8.dp),
                )
                Spacer(Modifier.height(16.dp))
                when (option) {
                    AddOption.Category -> CategoryOptions(draft, categories)
                    AddOption.Priority -> PriorityOptions(draft)
                    AddOption.Schedule -> ScheduleOptions(draft, showErrors)
                    AddOption.Reminder -> ReminderOptions(draft)
                    null -> Unit
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OptionButton(
                        label = stringResource(R.string.form_category),
                        tint = draft.category?.let { palette.categoryColor(it) }
                            ?: if (option == AddOption.Category) palette.text else palette.textMuted,
                        onClick = { option = if (option == AddOption.Category) null else AddOption.Category },
                    ) { color -> CategoryMark(color) }
                    OptionButton(
                        label = stringResource(R.string.form_priority),
                        tint = draft.priority?.let { palette.priorityColor(it) }
                            ?: if (option == AddOption.Priority) palette.text else palette.textMuted,
                        onClick = { option = if (option == AddOption.Priority) null else AddOption.Priority },
                    ) { color -> PriorityMark(color) }
                    OptionButton(
                        label = stringResource(R.string.form_schedule),
                        tint = if (scheduleChosen(draft) || option == AddOption.Schedule) palette.text else palette.textMuted,
                        onClick = { option = if (option == AddOption.Schedule) null else AddOption.Schedule },
                    ) { color ->
                        Icon(Icons.Filled.DateRange, contentDescription = null, tint = color, modifier = Modifier.size(22.dp))
                    }
                    OptionButton(
                        label = stringResource(R.string.form_reminder),
                        tint = if (draft.reminder != ReminderOption.None || option == AddOption.Reminder) palette.text else palette.textMuted,
                        onClick = { option = if (option == AddOption.Reminder) null else AddOption.Reminder },
                    ) { color ->
                        Icon(Icons.Filled.Notifications, contentDescription = null, tint = color, modifier = Modifier.size(22.dp))
                    }
                    Spacer(Modifier.weight(1f))
                    Text(
                        stringResource(R.string.tasks_add_close),
                        modifier = Modifier
                            .heightIn(min = 44.dp)
                            .clickable(onClick = onDismiss)
                            .padding(horizontal = 10.dp, vertical = 12.dp),
                        style = appStyle(12.sp, FontWeight.ExtraBold, letterSpacing = 1.sp),
                        color = palette.text,
                    )
                }
                Spacer(Modifier.height(12.dp))
                Box(
                    Modifier
                        .padding(end = 8.dp)
                        .fillMaxWidth()
                        .height(52.dp)
                        .background(palette.primary)
                        .border(2.dp, palette.primary)
                        .clickable(onClick = ::confirm),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        stringResource(R.string.tasks_add_submit),
                        style = appStyle(13.sp, FontWeight.ExtraBold, letterSpacing = 1.sp),
                        color = palette.onFilled,
                    )
                }
            }
        }
    }
}

private fun scheduleChosen(draft: TaskDraft): Boolean = when {
    !draft.includeSchedule -> false
    draft.scheduleMode == ScheduleMode.Deadline -> draft.date.isNotBlank()
    else -> draft.rangeValid()
}

@Composable
private fun OptionButton(
    label: String,
    tint: Color,
    onClick: () -> Unit,
    icon: @Composable (Color) -> Unit,
) {
    Box(
        Modifier
            .size(44.dp)
            .semantics { contentDescription = label }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        icon(tint)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CategoryOptions(draft: TaskDraft, categories: List<Category>) {
    val palette = LocalPalette.current
    FlowRow(
        modifier = Modifier.padding(bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        categories.forEach { category ->
            val color = palette.categoryColor(category)
            val selected = draft.category == category
            Text(
                text = category.name.uppercase(),
                modifier = Modifier
                    .selectable(selected, role = Role.RadioButton) { draft.category = if (selected) null else category }
                    .minimumInteractiveComponentSize()
                    .clip(RectangleShape)
                    .background(if (selected) color else color.at(0x18))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                style = appStyle(11.sp, FontWeight.ExtraBold, letterSpacing = 1.sp),
                color = if (selected) palette.onDark else color,
            )
        }
    }
}

@Composable
internal fun PriorityOptions(draft: TaskDraft) {
    val palette = LocalPalette.current
    Row(
        modifier = Modifier.padding(bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Priority.entries.forEach { level ->
            val color = palette.priorityColor(level)
            val selected = draft.priority == level
            Box(
                modifier = Modifier
                    .weight(1f)
                    .selectable(selected, role = Role.RadioButton) { draft.priority = if (selected) null else level }
                    .minimumInteractiveComponentSize()
                    .clip(RectangleShape)
                    .background(if (selected) color else color.at(0x18))
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    stringResource(level.label).uppercase(),
                    style = appStyle(11.sp, FontWeight.ExtraBold, letterSpacing = 1.sp),
                    color = if (selected) palette.onDark else color,
                )
            }
        }
    }
}

@Composable
internal fun ScheduleOptions(draft: TaskDraft, showErrors: Boolean) {
    val palette = LocalPalette.current
    Column(Modifier.padding(bottom = 8.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .border(2.dp, palette.text),
        ) {
            ScheduleMode.entries.forEachIndexed { index, mode ->
                val active = draft.includeSchedule && draft.scheduleMode == mode
                val label = stringResource(if (mode == ScheduleMode.Deadline) R.string.form_deadline else R.string.form_time_range)
                if (index > 0) Box(Modifier.width(2.dp).height(44.dp).background(palette.text))
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .background(if (active) palette.primary else palette.card)
                        .selectable(
                            selected = active,
                            role = Role.Tab,
                            onClick = {
                                if (active) {
                                    draft.includeSchedule = false
                                } else {
                                    draft.includeSchedule = true
                                    draft.scheduleMode = mode
                                }
                            }
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        label.uppercase(),
                        style = appStyle(12.sp, FontWeight.ExtraBold, letterSpacing = 1.sp),
                        color = if (active) palette.onFilled else palette.text,
                    )
                }
            }
        }
        if (draft.includeSchedule && draft.scheduleMode == ScheduleMode.Deadline) {
            Row(
                modifier = Modifier.padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                DateField(
                    value = draft.date,
                    onValue = { draft.date = it },
                    valid = !showErrors || draft.date.isNotBlank(),
                    modifier = Modifier.weight(3f),
                )
                TimeField(
                    value = draft.time,
                    onValue = { draft.time = it },
                    allowClear = true,
                    modifier = Modifier.weight(2f),
                )
            }
            Text(
                stringResource(R.string.form_time_optional),
                modifier = Modifier.padding(top = 5.dp),
                style = appStyle(11.sp),
                color = palette.textMuted,
            )
            if (showErrors && draft.date.isBlank()) {
                Text(
                    stringResource(R.string.form_choose_date),
                    modifier = Modifier.padding(top = 4.dp),
                    style = appStyle(12.sp, FontWeight.Medium),
                    color = errorInk(palette),
                )
            }
        } else if (draft.includeSchedule) {
            RangeRow(stringResource(R.string.form_from), draft.startDate, draft.startTime, minDate = null, rangeValid = true) { date, time ->
                draft.startDate = date
                draft.startTime = time
            }
            val valid = draft.rangeValid()
            RangeRow(stringResource(R.string.form_to), draft.endDate, draft.endTime, minDate = draft.startDate, rangeValid = valid) { date, time ->
                draft.endDate = date
                draft.endTime = time
            }
            if (!valid) {
                Text(
                    stringResource(R.string.form_error_end_before_start),
                    modifier = Modifier.padding(top = 5.dp),
                    style = appStyle(11.sp),
                    color = palette.danger,
                )
            }
        }
    }
}

@Composable
private fun CategoryMark(color: Color) {
    Canvas(Modifier.size(22.dp)) {
        val stroke = 1.6.dp.toPx()
        drawCircle(color = color, style = Stroke(width = stroke))
        drawCircle(color = color, radius = size.minDimension * 0.28f)
    }
}

@Composable
private fun PriorityMark(color: Color) {
    Canvas(Modifier.size(22.dp)) {
        val gap = size.width * 0.16f
        val bar = size.width * 0.18f
        listOf(0.42f, 0.7f, 1f).forEachIndexed { index, height ->
            val left = index * (bar + gap)
            val top = size.height * (1f - height)
            drawRoundRect(
                color = color,
                topLeft = Offset(left, top),
                size = Size(bar, size.height - top),
                cornerRadius = CornerRadius(bar / 2f, bar / 2f),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ReminderOptions(draft: TaskDraft) {
    val palette = LocalPalette.current
    FlowRow(
        modifier = Modifier.padding(bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ReminderOption.entries.forEach { option ->
            val selected = draft.reminder == option
            val bg = if (selected) palette.scheme.primary else palette.scheme.secondary
            val contentColor = if (selected) palette.scheme.primaryForeground else palette.text
            val borderModifier = if (selected) {
                Modifier
            } else {
                Modifier.border(1.dp, palette.scheme.border, RectangleShape)
            }
            Box(
                modifier = Modifier
                    .selectable(selected, role = Role.RadioButton) { draft.reminder = option }
                    .minimumInteractiveComponentSize()
                    .clip(RectangleShape)
                    .then(borderModifier)
                    .background(bg)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(option.label).uppercase(),
                    style = appStyle(11.sp, if (selected) FontWeight.ExtraBold else FontWeight.Bold, letterSpacing = 1.sp),
                    color = contentColor,
                )
            }
        }
    }
}
