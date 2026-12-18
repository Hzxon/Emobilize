package ayodong.emobilize.feature.settings.ui

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import ayodong.emobilize.R
import ayodong.emobilize.core.model.AppSettings
import ayodong.emobilize.core.model.CalView
import ayodong.emobilize.core.model.Category
import ayodong.emobilize.core.model.Priority
import ayodong.emobilize.core.model.ThemeMode
import ayodong.emobilize.core.model.WeekStart
import ayodong.emobilize.core.ui.component.FormField
import ayodong.emobilize.core.ui.form.SectionLabel
import ayodong.emobilize.core.ui.theme.AppMetrics
import ayodong.emobilize.core.ui.theme.LocalPalette
import ayodong.emobilize.core.ui.theme.lineColor
import ayodong.emobilize.core.ui.theme.ShadcnRadius
import ayodong.emobilize.core.ui.theme.appStyle
import ayodong.emobilize.core.ui.theme.monoStyle
import ayodong.emobilize.feature.settings.domain.LineDeletion
import ayodong.emobilize.feature.settings.domain.LineEdits
import ayodong.emobilize.feature.settings.domain.SaveResult

@Composable
fun SettingsScreen(
    appSettings: AppSettings,
    categories: List<Category>,
    onSave: (AppSettings, LineEdits) -> SaveResult,
    onClose: () -> Unit,
    usage: Map<Long, LineUsage> = emptyMap(),
    accountEmail: String? = null,
    syncLabel: String = stringResource(R.string.sync_label_local_only),
    onAccount: () -> Unit = {},
    notificationsBlocked: Boolean = false,
    onOpenNotificationSettings: () -> Unit = {},
) {
    val palette = LocalPalette.current
    var draftSettings by remember(appSettings) { mutableStateOf(appSettings) }
    var draftCategories by remember(categories) { mutableStateOf(categories.toList()) }
    var deletions by remember(categories) { mutableStateOf(emptyList<LineDeletion>()) }
    var editingCategoryId by remember { mutableStateOf(categories.firstOrNull()?.id) }
    var deletingCategory by remember { mutableStateOf<Category?>(null) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    // Cleared as soon as the user changes anything, so it always describes the drafts on screen.
    var saveError by remember(draftSettings, draftCategories, deletions) { mutableStateOf<SaveResult?>(null) }
    val newLineName = stringResource(R.string.settings_new_line)
    val hasChanges = draftSettings != appSettings || draftCategories != categories || deletions.isNotEmpty()
    val duplicateCodes = draftCategories
        .groupBy { it.code.trim().uppercase() }
        .filterValues { it.size > 1 }
        .keys
    val categoriesValid = draftCategories.isNotEmpty() &&
        duplicateCodes.isEmpty() &&
        draftCategories.all { it.normalized() != null }
    val closeSettings = {
        if (hasChanges) showDiscardDialog = true else onClose()
    }
    BackHandler(enabled = !showDiscardDialog) {
        closeSettings()
    }
    Column(
        Modifier
            .fillMaxSize()
            .background(palette.surface)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = AppMetrics.headerHorizontal),
    ) {
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(top = 12.dp, bottom = 20.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .clickable(onClick = closeSettings),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.common_back), tint = palette.text)
                }
                Text(
                    stringResource(R.string.header_settings),
                    modifier = Modifier.padding(start = 8.dp),
                    style = appStyle(24.sp, FontWeight.SemiBold, lineHeight = 32.sp),
                    color = palette.text,
                )
            }

            Spacer(Modifier.height(20.dp))
            SectionLabel(stringResource(R.string.settings_section_account))
            SettingsCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(accountEmail ?: stringResource(R.string.settings_guest), style = appStyle(14.sp, FontWeight.SemiBold), color = palette.text)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            syncLabel,
                            style = appStyle(12.sp),
                            color = palette.textMuted,
                        )
                    }
                    OptionChip(label = stringResource(if (accountEmail != null) R.string.settings_sign_out else R.string.settings_sign_in), selected = false, onClick = onAccount)
                }
            }

            Spacer(Modifier.height(24.dp))
            SectionLabel(stringResource(R.string.settings_section_appearance))
            SettingsCard {
                SettingHeading(stringResource(R.string.settings_theme), stringResource(R.string.settings_theme_hint))
                ChoiceRow {
                    ThemeMode.entries.forEach { mode ->
                        OptionChip(
                            label = stringResource(themeLabel(mode)),
                            selected = draftSettings.themeMode == mode,
                            onClick = { draftSettings = draftSettings.copy(themeMode = mode) },
                        )
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
            SectionLabel(stringResource(R.string.settings_section_notifications))
            SettingsCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.settings_push), style = appStyle(14.sp, FontWeight.SemiBold), color = palette.text)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            stringResource(if (draftSettings.notificationsEnabled) R.string.settings_push_on else R.string.settings_push_off),
                            style = appStyle(12.sp),
                            color = palette.textMuted,
                        )
                    }
                    Switch(
                        checked = draftSettings.notificationsEnabled,
                        onCheckedChange = { enabled ->
                            draftSettings = draftSettings.copy(notificationsEnabled = enabled)
                        },
                    )
                }
                if (draftSettings.notificationsEnabled && notificationsBlocked) {
                    Spacer(Modifier.height(14.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, palette.danger)
                            .padding(12.dp),
                    ) {
                        Text(
                            stringResource(R.string.reminders_blocked),
                            style = appStyle(13.sp, FontWeight.Medium),
                            color = palette.danger,
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            stringResource(R.string.reminders_allow_in_settings),
                            modifier = Modifier
                                .border(1.dp, palette.text)
                                .clickable(onClick = onOpenNotificationSettings)
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            style = appStyle(12.sp, FontWeight.SemiBold),
                            color = palette.text,
                        )
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
            SectionLabel(stringResource(R.string.settings_section_tasks))
            SettingsCard {
                SettingHeading(stringResource(R.string.settings_default_category), stringResource(R.string.settings_default_category_hint))
                ChoiceRow {
                    OptionChip(
                        label = stringResource(R.string.settings_none),
                        selected = draftSettings.defaultCategoryId == null,
                        onClick = { draftSettings = draftSettings.copy(defaultCategoryId = null) },
                    )
                    draftCategories.forEach { category ->
                        OptionChip(
                            label = category.name,
                            selected = draftSettings.defaultCategoryId == category.id,
                            onClick = { draftSettings = draftSettings.copy(defaultCategoryId = category.id) },
                        )
                    }
                }
                Spacer(Modifier.height(18.dp))
                SettingHeading(stringResource(R.string.settings_default_priority), stringResource(R.string.settings_default_priority_hint))
                ChoiceRow {
                    (listOf(null) + Priority.entries).forEach { priority ->
                        OptionChip(
                            label = stringResource(priority?.label ?: R.string.settings_none),
                            selected = draftSettings.defaultPriority == priority,
                            onClick = { draftSettings = draftSettings.copy(defaultPriority = priority) },
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.settings_show_completed), style = appStyle(14.sp, FontWeight.SemiBold), color = palette.text)
                        Spacer(Modifier.height(2.dp))
                        Text(stringResource(R.string.settings_show_completed_hint), style = appStyle(12.sp), color = palette.textMuted)
                    }
                    Switch(
                        checked = draftSettings.showCompletedTasks,
                        onCheckedChange = { draftSettings = draftSettings.copy(showCompletedTasks = it) },
                    )
                }
            }

            Spacer(Modifier.height(24.dp))
            SectionLabel(stringResource(R.string.settings_section_calendar))
            SettingsCard {
                SettingHeading(stringResource(R.string.settings_default_view), stringResource(R.string.settings_default_view_hint))
                ChoiceRow {
                    listOf(CalView.Week, CalView.Month).forEach { view ->
                        val stored = draftSettings.defaultCalendarView
                        OptionChip(
                            label = stringResource(if (view == CalView.Month) R.string.calendar_view_month else R.string.calendar_view_week),
                            selected = stored == view || (view == CalView.Week && stored == CalView.Day),
                            onClick = { draftSettings = draftSettings.copy(defaultCalendarView = view) },
                        )
                    }
                }
                Spacer(Modifier.height(18.dp))
                SettingHeading(stringResource(R.string.settings_week_starts), stringResource(R.string.settings_week_starts_hint))
                ChoiceRow {
                    WeekStart.entries.forEach { day ->
                        OptionChip(
                            label = stringResource(if (day == WeekStart.Monday) R.string.settings_monday else R.string.settings_sunday),
                            selected = draftSettings.weekStart == day,
                            onClick = { draftSettings = draftSettings.copy(weekStart = day) },
                        )
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
            SectionLabel(stringResource(R.string.settings_section_lines))
            Text(
                stringResource(R.string.settings_lines_hint),
                style = appStyle(13.sp),
                color = palette.textMuted,
            )
            if (draftCategories.any { !Category.isValidName(it.name.trim()) }) {
                Spacer(Modifier.height(6.dp))
                Text(stringResource(R.string.settings_line_name_limit, Category.NameLimit), style = appStyle(12.sp), color = palette.danger)
            }
            Spacer(Modifier.height(12.dp))
            draftCategories.forEach { category ->
                val sharedColor = draftCategories.filter { it.id != category.id && it.color == category.color }
                val codeClash = draftCategories.firstOrNull {
                    it.id != category.id && it.code.trim().equals(category.code.trim(), ignoreCase = true)
                }
                CategoryEditor(
                    category = category,
                    expanded = editingCategoryId == category.id,
                    codeError = codeClash?.let { stringResource(R.string.settings_code_taken_by, category.code.trim(), it.name) },
                    colorHint = sharedColor.takeIf { it.isNotEmpty() }?.let { others ->
                        stringResource(R.string.settings_color_shared, stringResource(lineColorName(category.color)), others.joinToString(stringResource(R.string.settings_list_and)) { it.name })
                    },
                    usage = usage[category.id] ?: LineUsage(),
                    canDelete = draftCategories.size > 1,
                    takenCodes = draftCategories.filter { it.id != category.id }.map { it.code }.toSet(),
                    onToggle = { editingCategoryId = if (editingCategoryId == category.id) null else category.id },
                    onCategory = { updated ->
                        draftCategories = draftCategories.map { current -> if (current.id == updated.id) updated else current }
                    },
                    onDelete = { deletingCategory = category },
                )
                Spacer(Modifier.height(12.dp))
            }
            AddLineRow {
                val taken = draftCategories.map { it.code }.toSet()
                val name = newLineName
                val color = Category.lineColors.firstOrNull { color -> draftCategories.none { it.color == color } }
                    ?: Category.lineColors.first()
                val id = (draftCategories.minOfOrNull { it.id } ?: 0L).coerceAtMost(0L) - 1L
                val line = Category(id, name, color, Category.codeFor(name, taken))
                draftCategories = draftCategories + line
                editingCategoryId = line.id
            }
        }

        if (hasChanges) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(palette.surface)
                    .padding(top = 8.dp, bottom = 12.dp),
            ) {
                saveError?.message()?.let { Text(it, Modifier.padding(bottom = 8.dp), style = appStyle(12.sp), color = palette.danger) }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(RoundedCornerShape(ShadcnRadius.lg))
                        .background(if (categoriesValid) palette.scheme.primary else palette.scheme.muted)
                        .clickable(enabled = categoriesValid) {
                            saveError = onSave(draftSettings, LineEdits(draftCategories, deletions))
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        stringResource(R.string.common_save_changes),
                        style = appStyle(14.sp, FontWeight.Bold),
                        color = if (categoriesValid) palette.scheme.primaryForeground else palette.textMuted,
                    )
                }
            }
        }
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = { Text(stringResource(R.string.settings_discard_title)) },
            text = { Text(stringResource(R.string.settings_discard_text)) },
            confirmButton = {
                TextButton(onClick = {
                    showDiscardDialog = false
                    onClose()
                }) { Text(stringResource(R.string.settings_discard)) }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) { Text(stringResource(R.string.settings_keep_editing)) }
            },
        )
    }

    deletingCategory?.let { line ->
        DeleteLineDialog(
            line = line,
            usage = usage[line.id] ?: LineUsage(),
            remaining = draftCategories.filter { it.id != line.id },
            onDismiss = { deletingCategory = null },
            onConfirm = { replacement ->
                draftCategories = draftCategories.filter { it.id != line.id }
                if (!LineEdits.isNew(line)) deletions = deletions + LineDeletion(line.id, replacement?.id)
                if (draftSettings.defaultCategoryId == line.id) draftSettings = draftSettings.copy(defaultCategoryId = null)
                if (editingCategoryId == line.id) editingCategoryId = null
                deletingCategory = null
            },
        )
    }
}

/** Colour names in [Category.lineColors] order, for the shared-colour hint. */
private val lineColorNames = listOf(
    R.string.settings_color_red, R.string.settings_color_blue, R.string.settings_color_green, R.string.settings_color_purple,
    R.string.settings_color_orange, R.string.settings_color_pink, R.string.settings_color_teal, R.string.settings_color_brown,
    R.string.settings_color_navy, R.string.settings_color_lime, R.string.settings_color_magenta, R.string.settings_color_grey,
)

@StringRes
private fun lineColorName(color: Int): Int =
    lineColorNames.getOrNull(Category.lineColors.indexOf(color)) ?: R.string.settings_color_this

@StringRes
private fun themeLabel(mode: ThemeMode): Int = when (mode) {
    ThemeMode.System -> R.string.settings_theme_system
    ThemeMode.Light -> R.string.settings_theme_light
    ThemeMode.Dark -> R.string.settings_theme_dark
}

@Composable
private fun stopsLabel(usage: LineUsage): String =
    if (usage.stops == 0) stringResource(R.string.settings_stops_none) else pluralStringResource(R.plurals.settings_stops_used, usage.stops, usage.stops)

/** What the screen tells the user when a save was refused; null once saved. */
@Composable
private fun SaveResult.message(): String? = when (this) {
    SaveResult.Saved -> null
    is SaveResult.DuplicateCode -> stringResource(R.string.settings_save_duplicate_code, code)
    SaveResult.InvalidLine -> stringResource(R.string.settings_save_invalid_line)
    SaveResult.LastLine -> stringResource(R.string.settings_save_last_line)
}

/** The station ring from the board: line colour behind a white code. */
@Composable
private fun LineRing(category: Category, modifier: Modifier = Modifier, size: Dp = 28.dp) {
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(lineColor(category.color)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            category.code.trim().ifEmpty { "?" },
            style = monoStyle(if (category.code.trim().length > 1) 11.sp else 13.sp),
            color = Color.White,
            maxLines = 1,
        )
    }
}

@Composable
private fun AddLineRow(onAdd: () -> Unit) {
    val palette = LocalPalette.current
    val shape = RoundedCornerShape(ShadcnRadius.lg)
    val dash = palette.textMuted
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .drawBehind {
                drawRoundRect(
                    color = dash,
                    style = Stroke(width = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))),
                    cornerRadius = CornerRadius(ShadcnRadius.lg.toPx()),
                )
            }
            .clickable(onClick = onAdd)
            .padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .padding(end = 14.dp)
                .size(28.dp)
                .border(1.dp, dash, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.Add, contentDescription = null, tint = dash, modifier = Modifier.size(16.dp))
        }
        Text(stringResource(R.string.settings_add_line), style = appStyle(15.sp, FontWeight.SemiBold), color = palette.textMuted)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DeleteLineDialog(
    line: Category,
    usage: LineUsage,
    remaining: List<Category>,
    onDismiss: () -> Unit,
    onConfirm: (replacement: Category?) -> Unit,
) {
    val palette = LocalPalette.current
    val needsReplacement = usage.blocks > 0
    var replacement by remember(line.id) { mutableStateOf(remaining.firstOrNull()) }
    val message = buildString {
        append(stopsLabel(usage))
        append(". ")
        when {
            usage.stops == 0 -> append(stringResource(R.string.settings_delete_nothing_moves))
            else -> {
                if (usage.tasks > 0) append(pluralStringResource(R.plurals.settings_delete_tasks_lose, usage.tasks, usage.tasks)).append(" ")
                if (needsReplacement) append(pluralStringResource(R.plurals.settings_delete_blocks_move, usage.blocks, usage.blocks))
            }
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_delete_title, line.name.trim())) },
        text = {
            Column {
                Text(message.trim())
                if (needsReplacement) {
                    Spacer(Modifier.height(12.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        remaining.forEach { candidate ->
                            val selected = replacement?.id == candidate.id
                            val shape = RoundedCornerShape(ShadcnRadius.md)
                            Row(
                                Modifier
                                    .clip(shape)
                                    .background(if (selected) palette.scheme.primary else Color.Transparent)
                                    .border(1.dp, if (selected) palette.scheme.primary else palette.scheme.border, shape)
                                    .clickable { replacement = candidate }
                                    .padding(start = 8.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                LineRing(candidate, size = 20.dp)
                                Text(
                                    candidate.name.trim(),
                                    style = appStyle(12.sp, FontWeight.SemiBold),
                                    color = if (selected) palette.scheme.primaryForeground else palette.textMuted,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !needsReplacement || replacement != null,
                onClick = { onConfirm(if (needsReplacement) replacement else null) },
            ) { Text(stringResource(R.string.action_delete), color = palette.danger) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
        },
    )
}

@Composable
private fun SectionLabel(text: String) {
    val palette = LocalPalette.current
    Text(
        text,
        modifier = Modifier.padding(start = 2.dp, bottom = 8.dp),
        style = appStyle(11.sp, FontWeight.Bold, letterSpacing = 0.1.em),
        color = palette.textMuted,
    )
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    val palette = LocalPalette.current
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(AppMetrics.cardRadius))
            .background(palette.card)
            .border(1.dp, palette.scheme.border, RoundedCornerShape(AppMetrics.cardRadius))
            .padding(14.dp),
    ) { content() }
}

@Composable
private fun SettingHeading(title: String, description: String) {
    val palette = LocalPalette.current
    Text(title, style = appStyle(14.sp, FontWeight.SemiBold), color = palette.text)
    Spacer(Modifier.height(2.dp))
    Text(description, style = appStyle(12.sp), color = palette.textMuted)
    Spacer(Modifier.height(10.dp))
}

@Composable
private fun ChoiceRow(content: @Composable () -> Unit) {
    Row(
        Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) { content() }
}

@Composable
private fun OptionChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val palette = LocalPalette.current
    val shape = RoundedCornerShape(ShadcnRadius.md)
    Box(
        Modifier
            .clip(shape)
            .background(if (selected) palette.scheme.primary else Color.Transparent)
            .border(1.dp, if (selected) palette.scheme.primary else palette.scheme.border, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = appStyle(12.sp, FontWeight.SemiBold),
            color = if (selected) palette.scheme.primaryForeground else palette.textMuted,
            maxLines = 1,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategoryEditor(
    category: Category,
    expanded: Boolean,
    codeError: String?,
    colorHint: String?,
    usage: LineUsage,
    canDelete: Boolean,
    takenCodes: Set<String>,
    onToggle: () -> Unit,
    onCategory: (Category) -> Unit,
    onDelete: () -> Unit,
) {
    val palette = LocalPalette.current
    var name by remember(category.id) { mutableStateOf(category.name) }
    var code by remember(category.id) { mutableStateOf(category.code) }
    // A new line's code follows its name until the user types a code of their own.
    var codeFollowsName by remember(category.id) { mutableStateOf(LineEdits.isNew(category)) }
    val shape = RoundedCornerShape(ShadcnRadius.lg)
    if (expanded) {
        SettingsCard {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                FormField(
                    value = name,
                    onValueChange = { next ->
                        name = next
                        if (codeFollowsName && next.isNotBlank()) {
                            code = Category.codeFor(next, takenCodes)
                            onCategory(category.copy(name = next, code = code))
                        } else {
                            onCategory(category.copy(name = next))
                        }
                    },
                    label = stringResource(R.string.settings_line_name),
                    error = if (name.isBlank()) stringResource(R.string.settings_line_name_error) else null,
                    keyboardType = KeyboardType.Text,
                    modifier = Modifier.weight(1f),
                )
                FormField(
                    value = code,
                    onValueChange = { next ->
                        val cleaned = next.filterNot { it.isWhitespace() || it.isISOControl() }.take(Category.CodeLimit)
                        codeFollowsName = false
                        code = cleaned
                        onCategory(category.copy(code = cleaned))
                    },
                    label = stringResource(R.string.settings_code),
                    error = when {
                        code.isEmpty() -> stringResource(R.string.settings_code_hint)
                        codeError != null -> stringResource(R.string.settings_code_taken)
                        else -> null
                    },
                    keyboardType = KeyboardType.Text,
                    modifier = Modifier.width(88.dp),
                    imeAction = ImeAction.Done,
                )
            }
            if (codeError != null) {
                Spacer(Modifier.height(4.dp))
                Text(codeError, style = appStyle(12.sp, FontWeight.Medium), color = palette.danger)
            }
            Spacer(Modifier.height(12.dp))
            Text(stringResource(R.string.settings_color), style = appStyle(13.sp, FontWeight.Medium), color = palette.textMuted)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                Category.lineColors.forEach { color ->
                    val selected = category.color == color
                    Box(
                        Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .clickable { onCategory(category.copy(color = color)) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(lineColor(color))
                                .border(if (selected) 2.dp else 1.dp, if (selected) palette.text else palette.scheme.border, CircleShape),
                        )
                    }
                }
            }
            if (colorHint != null) {
                Spacer(Modifier.height(4.dp))
                Text(colorHint, style = appStyle(12.sp), color = palette.textMuted)
            }
            Spacer(Modifier.height(12.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(palette.scheme.border))
            Row(
                Modifier.fillMaxWidth().padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .clip(RoundedCornerShape(ShadcnRadius.md))
                        .clickable(enabled = canDelete, onClick = onDelete)
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                ) {
                    Text(
                        stringResource(if (canDelete) R.string.settings_delete_line else R.string.settings_keep_one_line),
                        style = appStyle(13.sp, FontWeight.SemiBold),
                        color = if (canDelete) palette.danger else palette.textMuted,
                    )
                }
                Spacer(Modifier.weight(1f))
                Text(stopsLabel(usage), style = appStyle(12.sp), color = palette.textMuted)
            }
        }
    } else {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(palette.card)
                .border(1.dp, palette.scheme.border, shape)
                .clickable(onClick = onToggle)
                .padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LineRing(category, Modifier.padding(end = 14.dp))
            Text(
                category.name.trim().ifEmpty { stringResource(R.string.settings_unnamed_line) },
                modifier = Modifier.weight(1f),
                style = appStyle(15.sp, FontWeight.SemiBold),
                color = palette.text,
            )
            Box(
                Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onToggle),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.settings_edit_line, category.name), tint = palette.textMuted, modifier = Modifier.size(18.dp))
            }
        }
    }
}
