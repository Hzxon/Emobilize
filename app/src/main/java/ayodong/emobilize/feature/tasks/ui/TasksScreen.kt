package ayodong.emobilize.feature.tasks.ui

import androidx.annotation.StringRes
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import ayodong.emobilize.R
import ayodong.emobilize.core.ui.component.UndoSnackbar
import ayodong.emobilize.core.ui.component.deadlineLabel
import ayodong.emobilize.core.ui.component.formatInputDate
import ayodong.emobilize.core.ui.component.rememberMinuteClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ayodong.emobilize.core.model.FilterKey
import ayodong.emobilize.core.model.Task
import ayodong.emobilize.core.model.TaskStatus
import ayodong.emobilize.core.model.deadlineRank
import ayodong.emobilize.core.model.inputToHours
import ayodong.emobilize.core.model.isOverdue
import ayodong.emobilize.core.model.parseDisplayTime
import ayodong.emobilize.core.ui.dock.FabAction
import ayodong.emobilize.core.ui.theme.AppMetrics
import ayodong.emobilize.core.ui.theme.LocalPalette
import ayodong.emobilize.core.ui.theme.NeutralDark
import ayodong.emobilize.core.ui.theme.appStyle
import ayodong.emobilize.core.ui.theme.categoryColor
import ayodong.emobilize.core.ui.theme.menuColor
import ayodong.emobilize.core.ui.theme.monoStyle
import ayodong.emobilize.feature.tasks.domain.BoardFilter
import ayodong.emobilize.feature.tasks.domain.departureDate
import ayodong.emobilize.feature.tasks.domain.departureOf
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlinx.coroutines.delay

private val filters = listOf(
    BoardFilter.Today to R.string.tasks_filter_today,
    BoardFilter.Upcoming to R.string.tasks_filter_upcoming,
    BoardFilter.NoDate to R.string.tasks_filter_no_date,
)

private val dividerDate: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE d MMM", Locale.US)

private val boardClock: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.US)

// Column widths of the departure board, shared by the header row and every task row.
private val TimeColumn = 52.dp
private val LineColumn = 30.dp
private val StatusColumn = 78.dp

// Single-line labels in fixed-width slots shrink, down to 8sp, instead of clipping or wrapping
// when the user picks a large font or display size.
private fun fitTo(size: TextUnit) = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = size)

// Below 360dp (a small phone, or a large Display size setting) the board has no room for every
// column: the header drops its title and each row shows its status under the name.
@Composable
private fun compactBoard(): Boolean = LocalConfiguration.current.screenWidthDp < 360
private val ColumnGap = 10.dp

@Composable
fun TasksScreen(
    state: TasksUiState,
    pending: FabAction?,
    selectedTaskId: Long?,
    onSelectFilter: (BoardFilter) -> Unit,
    onOpenTask: (Long) -> Unit,
    onEditTask: (Long) -> Unit,
    onSelectTask: (Long) -> Unit,
    onCancelPending: () -> Unit,
    onConfirmDelete: () -> Unit,
    onApplyStatus: (TaskStatus) -> Unit,
    onAddTask: () -> Unit,
    onCompleteTask: (Long) -> Unit,
    onDeleteTask: (Long) -> Unit,
    onUndo: () -> Unit,
    onDismissUndo: () -> Unit,
    modifier: Modifier = Modifier,
    // Header buttons from the shell (Reminders, Settings), drawn at the right of the clock row.
    headerActions: @Composable () -> Unit = {},
    // Lets the shell wrap each card (for the shared transition into the detail sheet) without the
    // list knowing about navigation or animation scopes.
    cardContainer: @Composable (taskId: Long, content: @Composable () -> Unit) -> Unit = { _, content -> content() },
) {
    val palette = LocalPalette.current
    val haptics = LocalHapticFeedback.current
    val now by rememberMinuteClock()
    val today = now.toLocalDate()
    val visible = remember(state.tasks, state.filter, today) { state.visibleTasks(today) }
    val doneIds = state.doneIds
    val progressIds = state.progressIds
    val doneCount = visible.count { it.id in doneIds }
    val nowHours = now.hour + now.minute / 60f
    // Board order stays as before: to-do, then in progress, then done, each by deadline.
    val rows = remember(visible, doneIds, progressIds, state.showCompletedTasks, today) {
        listOf(TaskStatus.Todo, TaskStatus.Progress, TaskStatus.Done).flatMap { status ->
            val group = visible.filter { task ->
                when (status) {
                    TaskStatus.Done -> task.id in doneIds
                    TaskStatus.Progress -> task.id !in doneIds && task.id in progressIds
                    TaskStatus.Todo -> task.id !in doneIds && task.id !in progressIds
                }
            }
            when {
                status == TaskStatus.Done && !state.showCompletedTasks -> emptyList()
                status == TaskStatus.Done -> group
                else -> group.sortedBy { deadlineRank(departureOf(it), today) }
            }
        }
    }
    // Upcoming splits the board by departure day (ISO date, null for no divider); the other tabs
    // are one run of rows.
    val sections: List<Pair<String?, List<Task>>> = remember(rows, state.filter, today) {
        if (state.filter == BoardFilter.Upcoming) {
            rows.groupBy { departureDate(it, today) }
                .toSortedMap(compareBy { it ?: "9999" })
                .toList()
        } else {
            listOf(null to rows)
        }
    }
    val next = state.todayTasks(today)
        .filter { it.id !in doneIds }
        .mapNotNull { task -> startHours(task)?.let { task to it } }
        .filter { it.second >= nowHours }
        .minByOrNull { it.second }

    val snackbarHost = remember { SnackbarHostState() }
    val undo = state.undo
    val undoText = undo?.let { stringResource(it.message) }
    val undoLabel = stringResource(R.string.common_undo)
    val markDoneLabel = stringResource(R.string.tasks_mark_done)
    val deleteLabel = stringResource(R.string.action_delete)
    LaunchedEffect(undo) {
        if (undoText == null) {
            snackbarHost.currentSnackbarData?.dismiss()
            return@LaunchedEffect
        }
        val result = snackbarHost.showSnackbar(
            message = undoText,
            actionLabel = undoLabel,
            duration = SnackbarDuration.Short,
        )
        if (result == SnackbarResult.ActionPerformed) onUndo() else onDismissUndo()
    }

    Column(modifier.fillMaxSize()) {
        // Board clock: one band on the page colour, flush with the status bar like the Route map
        // header. The clock is the station's LED clock in signal yellow (ink in the light theme,
        // where yellow on the pale wall is unreadable), the screen name and date sit beside it,
        // and the shell's buttons occupy the right edge of the band without boxes.
        Row(
            Modifier
                .fillMaxWidth()
                .height(AppMetrics.boardHeaderHeight)
                .background(palette.surface)
                .padding(start = AppMetrics.headerHorizontal, end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = now.format(boardClock),
                style = monoStyle(26.sp, letterSpacing = (-0.5).sp),
                color = if (palette.id == NeutralDark.id) palette.signal else palette.text,
                maxLines = 1,
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (!compactBoard()) Text(
                    text = stringResource(R.string.tasks_departures),
                    style = appStyle(11.sp, FontWeight.ExtraBold, letterSpacing = 1.5.sp),
                    color = palette.text,
                    maxLines = 1,
                    autoSize = fitTo(11.sp),
                )
                Text(
                    text = today.format(dividerDate).uppercase(Locale.US),
                    style = appStyle(11.sp, FontWeight.Bold, letterSpacing = 1.sp),
                    color = palette.textMuted,
                    maxLines = 1,
                    autoSize = fitTo(11.sp),
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(Modifier.height(AppMetrics.boardHeaderHeight), verticalAlignment = Alignment.CenterVertically) { headerActions() }
        }

        Row(
            Modifier
                .padding(start = AppMetrics.pageHorizontal, end = AppMetrics.pageHorizontal, top = 12.dp)
                .fillMaxWidth()
                .border(2.dp, palette.text),
        ) {
            filters.forEachIndexed { index, (key, label) ->
                val active = state.filter == key
                if (index > 0) Box(Modifier.width(2.dp).height(44.dp).background(palette.text))
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .background(if (active) palette.primary else palette.card)
                        .selectable(selected = active, role = Role.Tab) { onSelectFilter(key) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(label).uppercase(),
                        style = appStyle(13.sp, FontWeight.Bold, letterSpacing = 1.sp),
                        color = if (active) palette.onFilled else palette.text,
                        maxLines = 1,
                        autoSize = fitTo(13.sp),
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
            }
        }

        pending?.let { action ->
            SelectionBanner(
                action = action,
                onCancel = onCancelPending,
                modifier = Modifier.padding(start = AppMetrics.pageHorizontal, end = AppMetrics.pageHorizontal, top = 10.dp),
            )
        }

        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(start = AppMetrics.pageHorizontal, end = AppMetrics.pageHorizontal, top = 14.dp, bottom = 14.dp),
        ) {
            val allDone = visible.isNotEmpty() && visible.all { it.id in doneIds }
            if (rows.isEmpty() && allDone && state.filter == BoardFilter.Today) {
                LastService(count = visible.size, onAddTask = onAddTask)
            } else Column(Modifier.fillMaxSize().background(palette.board)) {
                BoardHeader()
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    if (rows.isEmpty()) {
                        EmptyBoard(
                            filter = state.filter,
                            hasAnyTask = state.tasks.isNotEmpty(),
                            allDone = allDone,
                            onAddTask = onAddTask,
                        )
                    } else LazyColumn(Modifier.fillMaxSize()) {
                        sections.forEach { (date, sectionRows) ->
                        if (date != null) {
                            // The label has no year, so two dates a year apart would share it.
                            item(key = "day-$date") { Box(Modifier.animateItem()) { DayDivider(dayLabel(date, today)) } }
                        }
                        items(sectionRows, key = { it.id }) { task ->
                            val isDone = task.id in doneIds
                            val complete = {
                                haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                                onCompleteTask(task.id)
                            }
                            val delete = {
                                haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                                onDeleteTask(task.id)
                            }
                            // The swipes, for users who can't swipe (TalkBack actions menu).
                            val swipeActions = if (pending != null) emptyList() else listOfNotNull(
                                CustomAccessibilityAction(markDoneLabel) { complete(); true }.takeIf { !isDone },
                                CustomAccessibilityAction(deleteLabel) { delete(); true },
                            )
                            Box(Modifier.animateItem()) {
                                cardContainer(task.id) {
                                    SwipeableTaskCard(
                                        task = task,
                                        isDone = isDone,
                                        enabled = pending == null,
                                        onComplete = complete,
                                        onDelete = delete,
                                    ) {
                                        BoardRow(
                                            task = task,
                                            status = when {
                                                isDone -> BoardStatus.Departed
                                                task.id in progressIds -> BoardStatus.Boarding
                                                isOverdue(departureOf(task), nowHours) -> BoardStatus.Delayed
                                                startHours(task) != null -> BoardStatus.OnTime
                                                else -> BoardStatus.AnyTime
                                            },
                                            isSelected = selectedTaskId == task.id,
                                            pending = pending,
                                            swipeActions = swipeActions,
                                            onClick = {
                                                if (pending == null) onOpenTask(task.id)
                                                else onSelectTask(task.id)
                                            },
                                        )
                                    }
                                }
                            }
                        }
                        }
                    }
                }
                NextStrip(next = next?.first, nowHours = nowHours, doneCount = doneCount, total = visible.size)
            }
            // Outside the board/LastService switch: a swipe that finishes the day still gets its Undo.
            SnackbarHost(
                hostState = snackbarHost,
                modifier = Modifier.align(Alignment.BottomCenter),
            ) { data -> UndoSnackbar(data) }
        }

        val selected = selectedTaskId
        if (pending != null && selected != null && pending != FabAction.Update) {
            val delete = pending == FabAction.Delete
            BoardButton(
                label = stringResource(if (delete) R.string.tasks_delete_task else R.string.tasks_edit_task),
                container = if (delete) palette.danger else palette.card,
                content = if (delete) palette.scheme.destructiveForeground else palette.text,
                modifier = Modifier
                    .padding(start = AppMetrics.pageHorizontal, end = AppMetrics.pageHorizontal, bottom = 12.dp)
                    .fillMaxWidth(),
                onClick = {
                    val id = selectedTaskId ?: return@BoardButton
                    if (delete) {
                        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                        onConfirmDelete()
                    } else {
                        onEditTask(id)
                    }
                },
            )
        }
        if (pending == FabAction.Update && selected != null) {
            Row(
                Modifier.padding(start = AppMetrics.pageHorizontal, end = AppMetrics.pageHorizontal, bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                BoardButton(
                    label = stringResource(R.string.tasks_start),
                    container = palette.card,
                    content = palette.text,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                        onApplyStatus(TaskStatus.Progress)
                    },
                )
                BoardButton(
                    label = stringResource(R.string.tasks_mark_done),
                    container = palette.signal,
                    content = palette.signalInk,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                        onApplyStatus(TaskStatus.Done)
                    },
                )
            }
        }
    }
}

private enum class BoardStatus(@StringRes val label: Int) {
    Departed(R.string.tasks_status_departed),
    Boarding(R.string.tasks_status_boarding),
    Delayed(R.string.tasks_status_delayed),
    OnTime(R.string.tasks_status_on_time),
    AnyTime(R.string.tasks_status_any_time),
}

// Day break inside the Upcoming board, set like a timetable heading.
@Composable
private fun DayDivider(label: String) {
    val palette = LocalPalette.current
    Column(Modifier.fillMaxWidth().background(palette.board)) {
        Text(
            text = label,
            modifier = Modifier
                .fillMaxWidth()
                .semantics { heading() }
                .padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 6.dp),
            style = monoStyle(12.sp, letterSpacing = 1.5.sp),
            color = palette.signal,
        )
        Box(Modifier.fillMaxWidth().height(1.dp).background(palette.boardRule))
    }
}

@Composable
private fun dayLabel(iso: String?, today: LocalDate): String {
    val date = iso?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return stringResource(R.string.tasks_day_no_date)
    val name = date.format(dividerDate).uppercase(Locale.US)
    return if (date == today.plusDays(1)) stringResource(R.string.tasks_day_tomorrow, name) else name
}

@Composable
private fun BoardHeader() {
    val palette = LocalPalette.current
    Column {
        Row(
            Modifier.padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(ColumnGap),
        ) {
            val style = appStyle(11.sp, FontWeight.Bold, letterSpacing = 1.5.sp)
            val fit = fitTo(11.sp)
            Text(stringResource(R.string.tasks_column_time), Modifier.width(TimeColumn), style = style, color = palette.boardMuted, maxLines = 1, autoSize = fit)
            Text(stringResource(R.string.tasks_column_destination), Modifier.weight(1f), style = style, color = palette.boardMuted, maxLines = 1, autoSize = fit)
            Text(stringResource(R.string.tasks_column_line), Modifier.width(LineColumn), style = style, color = palette.boardMuted, maxLines = 1, autoSize = fit)
            if (!compactBoard()) Text(
                stringResource(R.string.tasks_column_status),
                Modifier.width(StatusColumn),
                style = style,
                color = palette.boardMuted,
                textAlign = TextAlign.End,
                maxLines = 1,
                autoSize = fit,
            )
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(palette.boardRule))
    }
}

@Composable
private fun BoardRow(
    task: Task,
    status: BoardStatus,
    isSelected: Boolean,
    pending: FabAction?,
    swipeActions: List<CustomAccessibilityAction>,
    onClick: () -> Unit,
) {
    val palette = LocalPalette.current
    val gone = status == BoardStatus.Departed
    val compact = compactBoard()
    val menu = if (isSelected) pending?.let { palette.menuColor(it) } else null
    val statusColor = when (status) {
        BoardStatus.Departed -> palette.boardGone
        BoardStatus.Boarding -> palette.boardBoarding
        BoardStatus.Delayed -> palette.boardDelayed
        BoardStatus.OnTime, BoardStatus.AnyTime -> palette.signal
    }
    val rowBg = when {
        menu != null -> menu.copy(alpha = 0.28f)
        status == BoardStatus.Boarding -> palette.boardBoardingRow
        else -> palette.board
    }
    Column(
        Modifier
            .fillMaxWidth()
            .alpha(if (pending != null && !isSelected) 0.6f else 1f)
            .background(rowBg)
            .then(if (menu != null) Modifier.border(2.dp, menu) else Modifier)
            .clickable(onClick = onClick, role = Role.Button)
            .semantics { customActions = swipeActions },
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(ColumnGap),
        ) {
            Text(
                text = boardTime(task) ?: "--:--",
                modifier = Modifier.width(TimeColumn),
                style = monoStyle(15.sp),
                color = if (gone) palette.boardGone else palette.signal,
                maxLines = 1,
                autoSize = fitTo(15.sp),
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = task.name,
                    style = appStyle(15.sp, FontWeight.SemiBold),
                    color = if (gone) palette.boardGone else palette.boardText,
                    textDecoration = if (gone) TextDecoration.LineThrough else null,
                    maxLines = if (compact) 2 else 1,
                    overflow = TextOverflow.Ellipsis,
                )
                via(task)?.let { line ->
                    Text(
                        text = line,
                        style = appStyle(12.sp),
                        color = palette.boardMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (compact) StatusLabel(status, statusColor)
            }
            Box(Modifier.width(LineColumn), contentAlignment = Alignment.CenterStart) {
                LineDot(task)
            }
            if (!compact) StatusLabel(status, statusColor, Modifier.width(StatusColumn), TextAlign.End)
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(palette.boardRule))
    }
}

@Composable
private fun StatusLabel(status: BoardStatus, color: Color, modifier: Modifier = Modifier, align: TextAlign? = null) {
    Text(
        text = stringResource(status.label),
        modifier = modifier,
        style = monoStyle(11.sp, letterSpacing = 0.5.sp),
        color = color,
        textAlign = align,
        maxLines = 1,
        autoSize = fitTo(11.sp),
    )
}

// The category drawn as a round line badge with its line code; tasks without one ride the grey line.
@Composable
private fun LineDot(task: Task) {
    val palette = LocalPalette.current
    val category = task.category
    val color = category?.let { palette.categoryColor(it) } ?: palette.boardGone
    val lineDescription = stringResource(R.string.tasks_line_description, category?.name ?: stringResource(R.string.tasks_line_none))
    Box(
        Modifier
            .size(26.dp)
            .clip(CircleShape)
            .background(color)
            .semantics { contentDescription = lineDescription },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = category?.code ?: "X",
            style = appStyle(12.sp, FontWeight.ExtraBold),
            color = Color.White,
            maxLines = 1,
        )
    }
}

@Composable
private fun NextStrip(next: Task?, nowHours: Float, doneCount: Int, total: Int) {
    val palette = LocalPalette.current
    val text = if (next != null) {
        val wait = ((startHours(next) ?: nowHours) - nowHours).coerceAtLeast(0f)
        val line = next.category?.code
        listOfNotNull(stringResource(R.string.tasks_next, next.name), line, formatWait(wait)).joinToString(" \u00B7 ")
    } else {
        stringResource(R.string.tasks_departed_count, doneCount, total)
    }
    Row(
        Modifier
            .fillMaxWidth()
            .background(palette.signal)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        ClockIcon(palette.signalInk)
        Text(
            text = text,
            style = appStyle(13.sp, FontWeight.Bold),
            color = palette.signalInk,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

// Nothing on the board for this filter: a yellow notice in the board's own type.
@Composable
private fun EmptyBoard(
    filter: BoardFilter,
    hasAnyTask: Boolean,
    allDone: Boolean,
    onAddTask: () -> Unit,
) {
    val palette = LocalPalette.current
    val (title, body) = when {
        !hasAnyTask -> R.string.tasks_empty_none_title to R.string.tasks_empty_none_body
        allDone -> R.string.tasks_empty_all_done_title to R.string.tasks_empty_all_done_body
        filter == BoardFilter.Today -> R.string.tasks_empty_today_title to R.string.tasks_empty_today_body
        filter == BoardFilter.Upcoming -> R.string.tasks_empty_upcoming_title to R.string.tasks_empty_upcoming_body
        filter == BoardFilter.NoDate -> R.string.tasks_empty_no_date_title to R.string.tasks_empty_no_date_body
        else -> R.string.tasks_empty_else_title to R.string.tasks_empty_else_body
    }
    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(stringResource(title), style = monoStyle(14.sp), color = palette.signal, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(
            stringResource(body),
            style = appStyle(13.sp, FontWeight.Medium, lineHeight = 18.sp),
            color = palette.boardMuted,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(16.dp))
        BoardButton(
            label = stringResource(if (hasAnyTask) R.string.tasks_add_task else R.string.tasks_add_first_task),
            container = palette.signal,
            content = palette.signalInk,
            onClick = onAddTask,
        )
    }
}

// Every task in view is done: the station closes for the day.
@Composable
private fun LastService(count: Int, onAddTask: () -> Unit) {
    val palette = LocalPalette.current
    val routeComplete = stringResource(R.string.tasks_route_complete)
    Column(
        Modifier
            .fillMaxSize()
            .background(palette.signal)
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
    ) {
        Row(Modifier.fillMaxWidth().semantics { contentDescription = routeComplete }, verticalAlignment = Alignment.CenterVertically) {
            repeat(3) {
                Box(Modifier.size(22.dp).clip(CircleShape).background(palette.signalInk).padding(5.dp).clip(CircleShape).background(palette.signal))
                Box(Modifier.weight(1f).height(8.dp).background(palette.signalInk))
            }
            Box(Modifier.size(44.dp).clip(CircleShape).background(palette.signalInk).padding(6.dp).clip(CircleShape).background(Color.White))
        }
        Spacer(Modifier.height(28.dp))
        Text(
            stringResource(R.string.tasks_last_service),
            style = appStyle(40.sp, FontWeight.ExtraBold, letterSpacing = (-1.5).sp, lineHeight = 40.sp),
            color = palette.signalInk,
        )
        Spacer(Modifier.height(14.dp))
        Text(
            pluralStringResource(R.plurals.tasks_last_service_done, count, count),
            style = appStyle(17.sp, FontWeight.Medium, lineHeight = 24.sp),
            color = palette.signalInk,
        )
        Spacer(Modifier.height(24.dp))
        BoardButton(
            label = stringResource(R.string.tasks_schedule_new),
            container = palette.signalInk,
            content = palette.signal,
            modifier = Modifier.fillMaxWidth(),
            onClick = onAddTask,
        )
    }
}

// Square action button with the board's bold uppercase label.
@Composable
private fun BoardButton(
    label: String,
    container: Color,
    content: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val palette = LocalPalette.current
    Box(
        modifier = modifier
            .heightIn(min = 52.dp)
            .background(container)
            .then(if (container == palette.card) Modifier.border(2.dp, palette.text) else Modifier)
            .clickable(onClick = onClick, role = Role.Button)
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label.uppercase(),
            style = appStyle(14.sp, FontWeight.ExtraBold, letterSpacing = 1.sp),
            color = content,
            maxLines = 1,
        )
    }
}

// Swipe right marks the task done, swipe left deletes it. The card springs back and the list
// animates the change, and the snackbar offers Undo. The radial Update and Delete modes stay
// as the non-gesture path. A plain draggable is used instead of SwipeToDismissBox, whose
// anchors produce NaN under the shared-transition lookahead pass and crash.
@Composable
private fun SwipeableTaskCard(
    task: Task,
    isDone: Boolean,
    enabled: Boolean,
    onComplete: () -> Unit,
    onDelete: () -> Unit,
    content: @Composable () -> Unit,
) {
    val palette = LocalPalette.current
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val threshold = with(density) { 96.dp.toPx() }
    val limit = with(density) { 160.dp.toPx() }
    // The finger position is plain state written synchronously per delta, and the spring-back is a
    // separate Animatable. Snapping the Animatable from a launched coroutine per delta let the
    // last delta land after onDragStopped had started animateTo(0f), cancel it, and leave the
    // card stuck at the released offset.
    var drag by remember(task.id) { mutableFloatStateOf(0f) }
    val settle = remember(task.id) { Animatable(0f) }
    var settling by remember(task.id) { mutableStateOf(false) }
    var armed by remember { mutableStateOf(false) }
    val dragState = rememberDraggableState { delta ->
        // A drag that starts mid-spring continues from where the spring is, and takes over.
        val base = if (settling) settle.value else drag
        settling = false
        val next = (base + delta).coerceIn(-limit, if (isDone) 0f else limit)
        val nowArmed = abs(next) >= threshold
        if (nowArmed && !armed) haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
        armed = nowArmed
        drag = next
    }
    // Read only inside layout and draw lambdas, so a drag recomposes only when its direction flips.
    fun offsetNow() = if (settling) settle.value else drag
    val direction by remember(task.id) { derivedStateOf { sign(offsetNow()) } }
    Box(Modifier.fillMaxWidth()) {
        if (direction != 0f) {
            val toDone = direction > 0f
            val color = if (toDone) palette.boardBoarding else palette.boardDelayed
            Row(
                Modifier
                    .matchParentSize()
                    .background(color)
                    .padding(horizontal = 20.dp)
                    .graphicsLayer { alpha = (abs(offsetNow()) / threshold).coerceIn(0.3f, 1f) },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = if (toDone) Arrangement.Start else Arrangement.End,
            ) {
                Text(
                    stringResource(if (toDone) R.string.tasks_swipe_departed else R.string.tasks_swipe_cancel),
                    style = monoStyle(12.sp, letterSpacing = 1.sp),
                    color = palette.signalInk,
                )
            }
        }
        Box(
            Modifier
                .offset { IntOffset(offsetNow().roundToInt(), 0) }
                .draggable(
                    state = dragState,
                    orientation = Orientation.Horizontal,
                    enabled = enabled,
                    onDragStopped = {
                        val released = drag
                        armed = false
                        when {
                            released >= threshold -> onComplete()
                            released <= -threshold -> onDelete()
                        }
                        settle.snapTo(released)
                        settling = true
                        settle.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow))
                        // A new drag during the spring clears settling, so only an
                        // uninterrupted spring resets the finger position.
                        if (settling) {
                            drag = 0f
                            settling = false
                        }
                    },
                ),
        ) {
            content()
        }
    }
}

@Composable
private fun SelectionBanner(
    action: FabAction,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalPalette.current
    val color = palette.menuColor(action)
    val message = stringResource(
        when (action) {
            FabAction.Edit -> R.string.tasks_select_edit
            FabAction.Delete -> R.string.tasks_select_delete
            FabAction.Update -> R.string.tasks_select_update
            else -> R.string.tasks_select_card
        },
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(palette.signal)
            .border(2.dp, palette.signalInk)
            .padding(start = 14.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(12.dp).background(color))
        Spacer(Modifier.width(10.dp))
        Text(
            text = message,
            modifier = Modifier.weight(1f),
            style = appStyle(13.sp, FontWeight.Bold),
            color = palette.signalInk,
        )
        Text(
            text = stringResource(R.string.common_cancel_upper),
            modifier = Modifier
                .clickable(onClick = onCancel, role = Role.Button)
                .minimumInteractiveComponentSize()
                .padding(horizontal = 8.dp),
            style = appStyle(12.sp, FontWeight.ExtraBold, letterSpacing = 1.sp),
            color = palette.signalInk,
        )
    }
}

@Composable
private fun ClockIcon(color: Color) {
    Canvas(Modifier.size(18.dp)) {
        val stroke = 2.4f * size.minDimension / 24f
        drawCircle(color = color, radius = size.minDimension * 9f / 24f, style = Stroke(width = stroke))
        val center = Offset(size.width / 2f, size.height / 2f)
        drawLine(color, center, Offset(center.x, size.height * 7f / 24f), strokeWidth = stroke, cap = StrokeCap.Square)
        drawLine(color, center, Offset(size.width * 15f / 24f, size.height * 15f / 24f), strokeWidth = stroke, cap = StrokeCap.Square)
    }
}

// Start of the task in hours since midnight, or null when it has no time on the clock.
internal fun startHours(task: Task): Float? {
    task.range?.let { return inputToHours(it.startTime) }
    return task.time?.takeIf { it.isNotBlank() }?.let {
        runCatching { parseDisplayTime(it) }.getOrNull()
    }
}

private fun clock(hours: Float): String {
    val total = (hours * 60f).roundToInt()
    return "%02d:%02d".format(Locale.ROOT, total / 60, total % 60)
}

private fun boardTime(task: Task): String? = startHours(task)?.let(::clock)

@Composable
internal fun formatWait(hours: Float): String {
    val minutes = (hours * 60f).roundToInt()
    return when {
        minutes < 60 -> stringResource(R.string.tasks_wait_minutes, minutes)
        minutes % 60 == 0 -> stringResource(R.string.tasks_wait_hours, minutes / 60)
        else -> stringResource(R.string.tasks_wait_hours_minutes, minutes / 60, minutes % 60)
    }
}

// Second line of a row: priority, then the trip length or the day it runs when not today.
@Composable
private fun via(task: Task): String? {
    val range = task.range
    val trip = when {
        range != null && range.startDate != range.endDate ->
            stringResource(R.string.tasks_until, formatInputDate(range.endDate), range.endTime)
        range != null -> formatWait(inputToHours(range.endTime) - inputToHours(range.startTime))
        task.estimateMinutes != null -> formatWait(task.estimateMinutes / 60f)
        else -> null
    }
    val day = when {
        task.filterKey() == FilterKey.Today -> null
        range != null -> formatInputDate(range.startDate)
        else -> task.deadlineLabel().takeIf { it.isNotBlank() }
    }
    return listOfNotNull(task.priority?.let { stringResource(it.label) }, trip, day).joinToString(" \u00B7 ").ifBlank { null }
}
