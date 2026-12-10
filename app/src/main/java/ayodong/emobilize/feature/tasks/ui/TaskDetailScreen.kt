package ayodong.emobilize.feature.tasks.ui

import androidx.annotation.StringRes
import androidx.compose.ui.res.stringResource
import ayodong.emobilize.R
import ayodong.emobilize.core.ui.component.deadlineLabel
import ayodong.emobilize.core.ui.component.formatInputDate
import ayodong.emobilize.core.ui.component.rememberMinuteClock
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ayodong.emobilize.core.model.FilterKey
import ayodong.emobilize.core.model.ReminderOption
import ayodong.emobilize.core.model.Task
import ayodong.emobilize.core.model.formatInputTime
import ayodong.emobilize.core.model.inputToHours
import ayodong.emobilize.core.model.isOverdue
import ayodong.emobilize.core.model.parseDisplayTime
import ayodong.emobilize.core.ui.theme.LocalPalette
import ayodong.emobilize.core.ui.theme.appStyle
import ayodong.emobilize.core.ui.theme.categoryColor
import ayodong.emobilize.core.ui.theme.monoStyle
import ayodong.emobilize.feature.tasks.domain.departureOf
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private val ticketDate: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM", Locale.US)

// Bar widths for the decorative barcode at the foot of the ticket.
private val barWidths = listOf(3, 1, 2, 1, 4, 1, 1, 3, 2, 1, 1, 2, 4, 1, 2, 1, 3, 1, 1, 2, 1, 4, 2, 1, 3, 1, 2, 1, 1, 3, 2, 1)

@Composable
fun TaskDetailScreen(
    task: Task?,
    taskId: Long,
    isDone: Boolean,
    inProgress: Boolean,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    panelModifier: Modifier = Modifier,
) {
    val palette = LocalPalette.current
    val scrimSource = remember { MutableInteractionSource() }
    val now by rememberMinuteClock()
    var lookedUp by remember(taskId) { mutableStateOf(false) }
    LaunchedEffect(taskId) { lookedUp = true }
    BackHandler(onBack = onBack)

    Box(
        Modifier
            .fillMaxSize()
            .background(palette.board.copy(alpha = 0.96f))
            .clickable(interactionSource = scrimSource, indication = null, onClick = onBack),
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    Modifier
                        .heightIn(min = 44.dp)
                        .clickable(onClick = onBack, role = Role.Button)
                        .padding(end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = null, tint = palette.boardText)
                    Text(stringResource(R.string.tasks_ticket_board), style = appStyle(13.sp, FontWeight.Bold, letterSpacing = 1.sp), color = palette.boardText)
                }
                Spacer(Modifier.weight(1f))
                Text(
                    stringResource(R.string.tasks_ticket_header, ticketNumber(taskId), now.format(ticketDate).uppercase(Locale.US)),
                    style = monoStyle(12.sp, FontWeight.Medium),
                    color = palette.boardMuted,
                )
            }
            Spacer(Modifier.height(14.dp))
            Column(
                Modifier
                    .then(panelModifier)
                    .fillMaxWidth()
                    .background(Color.White)
                    // Swallows taps so they don't reach the scrim, without merging the ticket into one node.
                    .pointerInput(Unit) { detectTapGestures() },
            ) {
                when {
                    !lookedUp -> Text(
                        stringResource(R.string.tasks_ticket_loading),
                        modifier = Modifier.padding(18.dp),
                        style = appStyle(16.sp, FontWeight.Medium),
                        color = palette.signalInk,
                    )
                    task == null -> Column(Modifier.padding(18.dp)) {
                        Text(
                            stringResource(R.string.tasks_ticket_invalid),
                            style = appStyle(22.sp, FontWeight.ExtraBold, lineHeight = 28.sp),
                            color = palette.signalInk,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            stringResource(R.string.tasks_ticket_invalid_hint),
                            style = appStyle(14.sp, FontWeight.Medium),
                            color = TicketMuted,
                        )
                    }
                    else -> Ticket(task = task, done = isDone, inProgress = inProgress, now = now)
                }
            }
            Spacer(Modifier.weight(1f))
            if (lookedUp) {
                Spacer(Modifier.height(20.dp))
                if (task != null) {
                    TicketButton(
                        label = stringResource(R.string.tasks_ticket_edit),
                        container = palette.signal,
                        content = palette.signalInk,
                        onClick = onEdit,
                    )
                    Spacer(Modifier.height(10.dp))
                }
                TicketButton(
                    label = stringResource(R.string.tasks_ticket_close),
                    container = Color.Transparent,
                    content = palette.boardText,
                    onClick = onBack,
                )
            }
        }
    }
}

// Ticket paper stays white with black ink in both themes; these are its own tones.
private val TicketInk = Color(0xFF111214)
private val TicketMuted = Color(0xFF4A4D55)
private val TicketRule = Color(0xFFC9CDD3)

private enum class Fact(@StringRes val label: Int) {
    Depart(R.string.tasks_fact_depart),
    Date(R.string.tasks_fact_date),
    Trip(R.string.tasks_fact_trip),
    Platform(R.string.tasks_fact_platform),
    Class(R.string.tasks_fact_class),
    Alert(R.string.tasks_fact_alert),
}

@Composable
private fun Ticket(
    task: Task,
    done: Boolean,
    inProgress: Boolean,
    now: LocalDateTime,
) {
    val palette = LocalPalette.current
    val line = task.category?.let { palette.categoryColor(it) } ?: palette.boardGone
    val overdue = !done && isOverdue(departureOf(task), now.hour + now.minute / 60f, now.toLocalDate())
    val (stamp, stampColor) = when {
        done -> stringResource(R.string.tasks_ticket_arrived) to Color(0xFF0057B8)
        inProgress -> stringResource(R.string.tasks_status_boarding) to Color(0xFF007A4D)
        overdue -> stringResource(R.string.tasks_status_delayed) to Color(0xFFC4161C)
        else -> stringResource(R.string.tasks_status_on_time) to TicketInk
    }
    val statusDescription = stringResource(R.string.tasks_ticket_status, stamp)
    val from = stringResource(if (inProgress) R.string.tasks_ticket_started else R.string.tasks_ticket_todo)
    val journey = stringResource(if (task.range != null) R.string.tasks_ticket_through else R.string.tasks_ticket_single)

    Row(
        Modifier
            .fillMaxWidth()
            .background(line)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier.size(36.dp).clip(CircleShape).background(Color.White),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                task.category?.code ?: "X",
                style = appStyle(17.sp, FontWeight.ExtraBold),
                color = line,
                maxLines = 1,
            )
        }
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(R.string.tasks_ticket_line, (task.category?.name ?: stringResource(R.string.tasks_line_none)).uppercase(Locale.US)),
                style = appStyle(12.sp, FontWeight.Bold, letterSpacing = 1.5.sp),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                listOfNotNull(journey, task.priority?.let { stringResource(R.string.tasks_ticket_priority, stringResource(it.label)) }).joinToString(" · "),
                style = appStyle(13.sp),
                color = Color.White.copy(alpha = 0.9f),
                maxLines = 1,
            )
        }
    }

    Column(Modifier.padding(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.weight(1f)) {
                FactLabel(stringResource(R.string.form_from))
                Text(from, style = appStyle(22.sp, FontWeight.ExtraBold), color = TicketInk)
            }
            Canvas(Modifier.size(width = 40.dp, height = 16.dp)) {
                val stroke = 2.4.dp.toPx()
                val y = size.height / 2f
                drawLine(TicketInk, Offset(2.dp.toPx(), y), Offset(size.width - 4.dp.toPx(), y), stroke)
                drawLine(TicketInk, Offset(size.width - 10.dp.toPx(), 2.dp.toPx()), Offset(size.width - 4.dp.toPx(), y), stroke)
                drawLine(TicketInk, Offset(size.width - 10.dp.toPx(), size.height - 2.dp.toPx()), Offset(size.width - 4.dp.toPx(), y), stroke)
            }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                FactLabel(stringResource(R.string.form_to))
                Text(stringResource(R.string.tasks_ticket_done), style = appStyle(22.sp, FontWeight.ExtraBold), color = TicketInk)
            }
        }
        Spacer(Modifier.height(18.dp))
        Text(
            task.name,
            style = appStyle(30.sp, FontWeight.ExtraBold, letterSpacing = (-1).sp, lineHeight = 32.sp),
            color = if (done) TicketMuted else TicketInk,
            textDecoration = if (done) TextDecoration.LineThrough else null,
        )
        if (task.description.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(
                task.description,
                style = appStyle(15.sp, lineHeight = 21.sp),
                color = TicketMuted,
            )
        }
        Spacer(Modifier.height(18.dp))
        val none = stringResource(R.string.tasks_fact_none)
        val facts = listOf(
            Fact.Depart to (departure(task) ?: stringResource(R.string.tasks_fact_any)),
            Fact.Date to (dateLabel(task) ?: none),
            Fact.Trip to (trip(task) ?: none),
            Fact.Platform to (task.category?.name ?: none),
            Fact.Class to (task.priority?.let { stringResource(it.label) } ?: none),
            Fact.Alert to if (task.reminder == ReminderOption.None) none else stringResource(task.reminder.label),
        )
        facts.chunked(3).forEachIndexed { index, row ->
            if (index > 0) Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { (fact, value) ->
                    Column(
                        Modifier
                            .weight(1f)
                            .semantics(mergeDescendants = true) {},
                    ) {
                        FactLabel(stringResource(fact.label))
                        Spacer(Modifier.height(3.dp))
                        Text(
                            value.uppercase(Locale.US),
                            style = monoStyle(15.sp),
                            color = if (fact == Fact.Depart && overdue) Color(0xFFC4161C) else TicketInk,
                            maxLines = 2,
                        )
                    }
                }
            }
        }
    }

    // Perforation: a dashed tear line between the ticket body and its stub.
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(16.dp)
            .clearAndSetSemantics {},
    ) {
        val y = size.height / 2f
        drawLine(
            TicketRule,
            Offset(20.dp.toPx(), y),
            Offset(size.width - 20.dp.toPx(), y),
            strokeWidth = 2.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx())),
        )
        drawCircle(palette.board, radius = 8.dp.toPx(), center = Offset(0f, y))
        drawCircle(palette.board, radius = 8.dp.toPx(), center = Offset(size.width, y))
    }

    Row(
        Modifier.padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            Modifier
                .weight(1f)
                .height(54.dp)
                .clearAndSetSemantics {},
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            barWidths.forEachIndexed { index, width ->
                Box(
                    Modifier
                        .width(width.dp)
                        .fillMaxHeight()
                        .background(if (index % 2 == 0) TicketInk else Color.White),
                )
            }
        }
        Box(
            Modifier
                .rotate(-6f)
                .size(width = 96.dp, height = 54.dp)
                .border(3.dp, stampColor)
                .semantics { contentDescription = statusDescription },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                stamp,
                style = appStyle(14.sp, FontWeight.ExtraBold, letterSpacing = 1.sp),
                color = stampColor,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun FactLabel(text: String) {
    Text(text, style = appStyle(10.sp, FontWeight.Bold, letterSpacing = 1.5.sp), color = TicketMuted)
}

@Composable
private fun TicketButton(label: String, container: Color, content: Color, onClick: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(56.dp)
            .background(container)
            .then(if (container == Color.Transparent) Modifier.border(2.dp, content) else Modifier)
            .clickable(onClick = onClick, role = Role.Button),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label.uppercase(Locale.US),
            style = appStyle(15.sp, FontWeight.ExtraBold, letterSpacing = 1.sp),
            color = content,
        )
    }
}

// Ids are epoch milliseconds; the last six digits repeat only every ~17 minutes of creation time.
internal fun ticketNumber(id: Long): String = (id % 1_000_000).toString().padStart(4, '0')

private fun clock(hours: Float): String {
    val total = (hours * 60f).roundToInt()
    return "%02d:%02d".format(Locale.ROOT, total / 60, total % 60)
}

internal fun departure(task: Task): String? {
    task.range?.let { return it.startTime }
    return task.time?.takeIf { it.isNotBlank() }?.let { raw ->
        runCatching { parseDisplayTime(raw) }.getOrNull()?.let(::clock)
    }
}

@Composable
private fun dateLabel(task: Task): String? {
    val range = task.range
    return when {
        range != null -> formatInputDate(range.startDate)
        task.filterKey() == FilterKey.Today && task.deadlineLabel().isBlank() -> null
        else -> task.deadlineLabel().takeIf { it.isNotBlank() }
    }
}

@Composable
private fun trip(task: Task): String? {
    val range = task.range
    val minutes = when {
        range != null && range.startDate != range.endDate ->
            return stringResource(R.string.tasks_ticket_trip_to, formatInputDate(range.endDate), formatInputTime(range.endTime))
        range != null -> ((inputToHours(range.endTime) - inputToHours(range.startTime)) * 60f).roundToInt()
        task.estimateMinutes != null -> task.estimateMinutes
        else -> return null
    }
    return formatWait(minutes / 60f)
}
