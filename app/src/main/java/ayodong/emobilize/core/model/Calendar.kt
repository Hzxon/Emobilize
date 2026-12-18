package ayodong.emobilize.core.model

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale
import kotlin.math.roundToInt

enum class CalView { Month, Week, Day }

data class TimeBlock(
    val id: Long,
    val title: String,
    val start: Float,
    val end: Float,
    val category: Category,
    val reminder: ReminderOption = ReminderOption.None,
    val daysOfWeek: Set<DayOfWeek> = emptySet(),
    val endDate: LocalDate? = null,
)

fun blockOccursOn(block: TimeBlock, startDate: LocalDate, date: LocalDate): Boolean {
    if (date.isBefore(startDate)) return false
    if (block.endDate != null && date.isAfter(block.endDate)) return false
    val days = block.daysOfWeek.ifEmpty { setOf(startDate.dayOfWeek) }
    return date.dayOfWeek in days
}

fun blocksForDate(blocks: Map<LocalDate, List<TimeBlock>>, date: LocalDate): List<TimeBlock> =
    blocks.entries.flatMap { (startDate, list) -> list.filter { blockOccursOn(it, startDate, date) } }

fun encodeDaysOfWeek(days: Set<DayOfWeek>): String =
    days.sortedBy { it.value }.joinToString(",") { it.value.toString() }

fun decodeDaysOfWeek(raw: String): Set<DayOfWeek> =
    raw.split(",")
        .mapNotNull { token ->
            token.trim().toIntOrNull()?.takeIf { it in 1..7 }?.let(DayOfWeek::of)
        }
        .toSet()

fun weekOf(date: LocalDate, firstDay: DayOfWeek = DayOfWeek.MONDAY): List<LocalDate> {
    val daysBack = (date.dayOfWeek.value - firstDay.value + 7) % 7
    val start = date.minusDays(daysBack.toLong())
    return (0..6).map { start.plusDays(it.toLong()) }
}

fun monthCells(month: YearMonth, firstDay: DayOfWeek = DayOfWeek.SUNDAY): List<LocalDate?> {
    val first = month.atDay(1)
    val leading = (first.dayOfWeek.value - firstDay.value + 7) % 7
    val days = (1..month.lengthOfMonth()).map { month.atDay(it) }
    return List(leading) { null } + days
}


fun taskOccursOn(task: Task, date: LocalDate, today: LocalDate = LocalDate.now()): Boolean {
    val range = task.range
    if (range != null) {
        val start = runCatching { LocalDate.parse(range.startDate) }.getOrNull() ?: return false
        val end = runCatching { LocalDate.parse(range.endDate) }.getOrNull() ?: return false
        return !date.isBefore(start) && !date.isAfter(end)
    }
    return task.date == date
}

fun hoursToInput(value: Float): String {
    val hours = value.toInt().coerceIn(0, 23)
    val minutes = ((value - hours) * 60f).roundToInt().coerceIn(0, 59)
    return "%02d:%02d".format(Locale.ROOT, hours, minutes)
}

fun inputToHours(value: String): Float {
    val parts = value.split(":")
    val hours = parts.getOrNull(0)?.toIntOrNull() ?: 0
    val minutes = parts.getOrNull(1)?.toIntOrNull() ?: 0
    return hours + minutes / 60f
}

fun formatBlockTime(value: Float): String {
    val hours = value.toInt()
    val minutes = ((value - hours) * 60f).roundToInt()
    val suffix = if (hours >= 12) "PM" else "AM"
    val display = when {
        hours == 0 -> 12
        hours > 12 -> hours - 12
        else -> hours
    }
    return if (minutes == 0) "$display $suffix" else "$display:${minutes.toString().padStart(2, '0')} $suffix"
}

fun placeSchedule(
    blocks: Map<LocalDate, List<TimeBlock>>,
    block: TimeBlock,
    date: LocalDate,
): Map<LocalDate, List<TimeBlock>> {
    val exists = blocks.values.any { list -> list.any { it.id == block.id } }
    return if (exists) {
        replaceBlock(
            blocks,
            block.id,
            block.title,
            block.category,
            block.start,
            block.end,
            date,
            block.reminder,
            block.daysOfWeek,
            block.endDate,
        )
    } else {
        blocks + (date to (blocks[date].orEmpty() + block))
    }
}

fun replaceBlock(
    blocks: Map<LocalDate, List<TimeBlock>>,
    id: Long,
    title: String,
    category: Category,
    start: Float,
    end: Float,
    target: LocalDate,
    reminder: ReminderOption = ReminderOption.None,
    daysOfWeek: Set<DayOfWeek> = emptySet(),
    endDate: LocalDate? = null,
): Map<LocalDate, List<TimeBlock>> {
    var updated: TimeBlock? = null
    val stripped = blocks.mapValues { (_, list) ->
        list.filter { block ->
            if (block.id == id) {
                updated = block.copy(
                    title = title,
                    category = category,
                    start = start,
                    end = end,
                    reminder = reminder,
                    daysOfWeek = daysOfWeek,
                    endDate = endDate,
                )
                false
            } else {
                true
            }
        }
    }.filterValues { it.isNotEmpty() }
    val block = updated ?: return blocks
    return stripped + (target to (stripped[target].orEmpty() + block))
}

