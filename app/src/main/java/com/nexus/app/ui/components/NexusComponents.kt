package com.nexus.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nexus.app.ui.theme.rememberNexusLayoutMetrics
import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.repository.NexusRepository
import com.nexus.app.domain.model.TaskPriority
import com.nexus.app.domain.model.TaskStatus
import com.nexus.app.domain.model.TaskWithDetails
import com.nexus.app.domain.rules.RecurrenceEngine
import com.nexus.app.ui.theme.ColoredBorderRole
import com.nexus.app.ui.theme.LocalNexusPalette
import com.nexus.app.ui.theme.coloredBorder
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter

@Composable
fun NexusCard(
    modifier: Modifier = Modifier,
    elevated: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    NexusGlassSurface(
        modifier = modifier,
        shape = RoundedCornerShape(22.dp),
        elevated = elevated,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        onClick = onClick,
        content = content
    )
}

@Composable
fun SectionHeader(
    title: String,
    trailing: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalNexusPalette.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 40.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (trailing != null) {
                Text(
                    text = trailing,
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = palette.textSecondary,
                    maxLines = 1
                )
            }
        }
        if (actionLabel != null && onAction != null) {
            TextButton(
                onClick = onAction,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.info,
                    maxLines = 1
                )
            }
        }
    }
}

private fun buildNexusN1Path(): Path = Path().apply {
    // N-1 Monolito Chanfrado (coordenadas exatas do viewBox 0 0 318 64)
    moveTo(12f, 54f)
    lineTo(12f, 17f)
    lineTo(19f, 10f)
    lineTo(24.8f, 10f)
    lineTo(44.8f, 38.6f)
    lineTo(46.5f, 38.6f)
    lineTo(46.5f, 13.5f)
    lineTo(56f, 10f)
    lineTo(56f, 47f)
    lineTo(49f, 54f)
    lineTo(43.2f, 54f)
    lineTo(23.2f, 25.4f)
    lineTo(21.5f, 25.4f)
    lineTo(21.5f, 50.5f)
    close()
}

private fun buildNotyrWordmarkPaths(): Pair<Path, Path> {
    val mainPath = Path().apply {
        // N — Chamfered Monolith inherited from N-1
        addPath(buildNexusN1Path())

        // T — Angled tip bar + 3.5u surgical Kinetik separation above stem
        moveTo(134f, 10f)
        lineTo(178f, 10f)
        lineTo(174.5f, 18.5f)
        lineTo(134f, 18.5f)
        close()

        moveTo(151.2f, 22f)
        lineTo(160.8f, 22f)
        lineTo(160.8f, 50.5f)
        lineTo(151.2f, 54f)
        close()

        // Y — Continuous monolith spine + detached right upper arm
        moveTo(190f, 10f)
        lineTo(201.5f, 10f)
        lineTo(218f, 33.5f)
        lineTo(218f, 54f)
        lineTo(208.2f, 54f)
        lineTo(208.2f, 35.2f)
        close()

        moveTo(224.5f, 10f)
        lineTo(236f, 10f)
        lineTo(223.8f, 27.6f)
        lineTo(218.2f, 20.4f)
        close()

        // R — Separated stem + smooth 12u bowl + crisp stepped leg
        moveTo(250f, 10f)
        lineTo(259.5f, 10f)
        lineTo(259.5f, 54f)
        lineTo(250f, 54f)
        close()

        moveTo(263f, 10f)
        lineTo(283f, 10f)
        quadraticTo(296f, 10f, 296f, 22f)
        lineTo(296f, 25f)
        quadraticTo(296f, 36.5f, 283f, 36.5f)
        lineTo(263f, 36.5f)
        lineTo(263f, 28f)
        lineTo(282f, 28f)
        quadraticTo(286.5f, 28f, 286.5f, 24f)
        lineTo(286.5f, 22.5f)
        quadraticTo(286.5f, 18.5f, 282f, 18.5f)
        lineTo(263f, 18.5f)
        close()

        moveTo(275.5f, 40f)
        lineTo(286.5f, 40f)
        lineTo(298f, 54f)
        lineTo(286f, 54f)
        close()
    }

    // O — Geometric Squircle with selective top-right Kinetik notch
    val oOuter = Path().apply {
        moveTo(84f, 10f)
        lineTo(108f, 10f)
        quadraticTo(120f, 10f, 120f, 22f)
        lineTo(120f, 42f)
        quadraticTo(120f, 54f, 108f, 54f)
        lineTo(84f, 54f)
        quadraticTo(72f, 54f, 72f, 42f)
        lineTo(72f, 22f)
        quadraticTo(72f, 10f, 84f, 10f)
        close()
    }
    val oInner = Path().apply {
        moveTo(86f, 18.5f)
        quadraticTo(81.5f, 18.5f, 81.5f, 23f)
        lineTo(81.5f, 41f)
        quadraticTo(81.5f, 45.5f, 86f, 45.5f)
        lineTo(106f, 45.5f)
        quadraticTo(110.5f, 45.5f, 110.5f, 41f)
        lineTo(110.5f, 23f)
        quadraticTo(110.5f, 18.5f, 106f, 18.5f)
        close()
    }
    val oNotch = Path().apply {
        moveTo(104f, 8f)
        lineTo(111.5f, 8f)
        lineTo(107f, 20.5f)
        lineTo(99.5f, 20.5f)
        close()
    }
    val oRing = Path.combine(PathOperation.Difference, oOuter, oInner)
    val oPath = Path.combine(PathOperation.Difference, oRing, oNotch)
    return mainPath to oPath
}

private val NexusN1VectorPath = buildNexusN1Path()

@Composable
fun NexusWordmark(
    modifier: Modifier = Modifier,
    height: Dp = 18.dp,
    color: Color = LocalNexusPalette.current.highlight
) {
    val (mainPath, oPath) = remember { buildNotyrWordmarkPaths() }
    val width = height * (310f / 64f)
    Canvas(
        modifier = modifier
            .width(width)
            .height(height)
            .semantics { contentDescription = "NOTYR" }
    ) {
        withTransform({
            scale(scaleX = size.width / 310f, scaleY = size.height / 64f, pivot = Offset.Zero)
        }) {
            drawPath(path = mainPath, color = color)
            drawPath(path = oPath, color = color)
        }
    }
}

@Composable
fun NexusMonogramIcon(
    size: Dp = 20.dp,
    tint: Color = LocalNexusPalette.current.highlight,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = "NOTYR" }
    ) {
        val canvasSize = this.size
        withTransform({
            translate(
                left = -6f * (canvasSize.width / 56f),
                top = -4f * (canvasSize.height / 56f)
            )
            scale(
                scaleX = canvasSize.width / 56f,
                scaleY = canvasSize.height / 56f,
                pivot = Offset.Zero
            )
        }) {
            drawPath(path = NexusN1VectorPath, color = tint)
        }
    }
}

@Composable
fun MonthYearSelectorBar(
    currentMonth: YearMonth,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onResetToCurrentMonth: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalNexusPalette.current
    val formatter = DateTimeFormatter.ofPattern("MMMM 'de' yyyy", DateTimeUtils.LOCALE_PT_BR)
    val label = currentMonth.atDay(1).format(formatter)
        .replaceFirstChar { it.titlecase(DateTimeUtils.LOCALE_PT_BR) }
    val isCurrent = currentMonth == YearMonth.from(DateTimeUtils.todayLocalDate())

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = palette.surfaceElevated,
        border = BorderStroke(1.dp, palette.border)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onPreviousMonth,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.ChevronLeft,
                    contentDescription = "Mês anterior",
                    tint = palette.textPrimary
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .then(
                        if (!isCurrent && onResetToCurrentMonth != null) {
                            Modifier.clickable(onClick = onResetToCurrentMonth)
                        } else {
                            Modifier
                        }
                    )
                    .padding(horizontal = 8.dp)
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!isCurrent && onResetToCurrentMonth != null) {
                    Text(
                        text = "Hoje",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.accentNeon,
                        maxLines = 1
                    )
                }
            }
            IconButton(
                onClick = onNextMonth,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.ChevronRight,
                    contentDescription = "Próximo mês",
                    tint = palette.textPrimary
                )
            }
        }
    }
}

enum class AlertSeverity {
    INFO,
    WARNING,
    DANGER
}

@Composable
fun AlertBannerCard(
    title: String,
    subtitle: String,
    severity: AlertSeverity,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalNexusPalette.current
    val accent = when (severity) {
        AlertSeverity.INFO -> palette.info
        AlertSeverity.WARNING -> palette.warning
        AlertSeverity.DANGER -> palette.danger
    }
    val icon = when (severity) {
        AlertSeverity.INFO -> Icons.Outlined.Info
        AlertSeverity.WARNING -> Icons.Outlined.WarningAmber
        AlertSeverity.DANGER -> Icons.Outlined.ErrorOutline
    }
    val shape = RoundedCornerShape(12.dp)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clip(shape).clickable(onClick = onClick) else Modifier),
        shape = shape,
        color = palette.surfaceElevated,
        border = palette.coloredBorder(accent, ColoredBorderRole.ALERT_BANNER_LARGE)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(18.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.textPrimary
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun NexusEmptyState(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalNexusPalette.current
    NexusCard(
        modifier = modifier.fillMaxWidth(),
        elevated = false
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = palette.textSecondary,
                modifier = Modifier.size(32.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = palette.textPrimary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary,
                textAlign = TextAlign.Center
            )
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(16.dp))
                NexusSecondaryButton(
                    text = actionLabel,
                    onClick = onAction
                )
            }
        }
    }
}

@Composable
fun TaskRowCard(
    item: TaskWithDetails,
    onClick: () -> Unit,
    onToggleComplete: () -> Unit,
    modifier: Modifier = Modifier,
    trailingAction: (@Composable () -> Unit)? = null
) {
    val palette = LocalNexusPalette.current
    val task = item.task
    val isCompleted = task.status == TaskStatus.COMPLETED
    val isOverdue = NexusRepository.isTaskOverdue(task)
    val today = DateTimeUtils.todayLocalDate()

    NexusCard(
        modifier = modifier.fillMaxWidth(),
        elevated = true,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            IconButton(
                onClick = onToggleComplete,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = if (isCompleted) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                    contentDescription = if (isCompleted) "Reabrir tarefa" else "Concluir tarefa",
                    tint = if (isCompleted) palette.positive else palette.textSecondary,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Text(
                        text = task.title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            textDecoration = if (isCompleted) TextDecoration.LineThrough else TextDecoration.None
                        ),
                        color = if (isCompleted) palette.textSecondary else palette.textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (trailingAction != null) {
                        trailingAction()
                    }
                }

                val activeRecurrence = item.recurrence?.takeIf { it.isActive }
                val metaParts = buildList {
                    add(task.status.label)
                    item.project?.let { add(it.name) }
                    task.dueAt?.let { due ->
                        add(formatContextualDueDate(due, task.hasDueTime, today))
                    }
                    activeRecurrence?.let { rec ->
                        add(RecurrenceEngine.formatRecurrenceSummary(rec))
                    }
                    if (item.subtasks.isNotEmpty()) {
                        add("${item.completedSubtasksCount}/${item.subtasks.size} subtarefas")
                    }
                    if (item.totalExpenseCents > 0L) {
                        add("Gasto: ${DateTimeUtils.formatBrl(item.totalExpenseCents)}")
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (isOverdue) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(palette.danger)
                        )
                        Text(
                            text = "Atrasada",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.danger
                        )
                    } else {
                        PriorityIndicatorDot(priority = task.priority)
                    }
                    if (activeRecurrence != null) {
                        Icon(
                            imageVector = Icons.Outlined.Repeat,
                            contentDescription = "Tarefa recorrente",
                            tint = palette.accentNeon,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Text(
                        text = metaParts.joinToString(" · "),
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = palette.textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

fun formatContextualDueDate(
    dueAt: Long,
    hasDueTime: Boolean,
    today: LocalDate = DateTimeUtils.todayLocalDate()
): String {
    val dueDate = DateTimeUtils.toLocalDate(dueAt)
    val dateLabel = when (dueDate) {
        today -> "Hoje"
        today.plusDays(1) -> "Amanhã"
        today.minusDays(1) -> "Ontem"
        else -> if (dueDate.year == today.year) {
            DateTimeUtils.formatDayMonth(dueDate)
        } else {
            DateTimeUtils.formatDate(dueDate)
        }
    }
    val formattedTime = DateTimeUtils.formatTime(dueAt)
    return if (hasDueTime && formattedTime != "00:00") "$dateLabel, às $formattedTime" else dateLabel
}

@Composable
fun PriorityIndicatorDot(priority: TaskPriority) {
    val palette = LocalNexusPalette.current
    val color = when (priority) {
        TaskPriority.LOW -> palette.textSecondary
        TaskPriority.NORMAL -> palette.textPrimary
        TaskPriority.HIGH -> palette.warning
        TaskPriority.URGENT -> palette.danger
    }
    Box(
        modifier = Modifier
            .size(7.dp)
            .clip(CircleShape)
            .background(color)
    )
}

fun parseHexColorOrDefault(hex: String?, fallback: Color): Color {
    if (hex.isNullOrBlank()) return fallback
    return try {
        Color(android.graphics.Color.parseColor(hex))
    } catch (_: Throwable) {
        fallback
    }
}

@Composable
fun ConfirmDangerDialog(
    title: String,
    message: String,
    confirmLabel: String = "Excluir",
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalNexusPalette.current
    NexusDialog(
        title = title,
        onDismiss = onDismiss,
        icon = Icons.Outlined.WarningAmber,
        iconTint = palette.danger,
        confirmLabel = confirmLabel,
        isDestructive = true,
        onConfirm = onConfirm
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.textSecondary
        )
    }
}

@Composable
fun ConfirmDiscardChangesDialog(
    onConfirmDiscard: () -> Unit,
    onContinueEditing: () -> Unit
) {
    val palette = LocalNexusPalette.current
    NexusDialog(
        title = "Descartar alterações?",
        onDismiss = onContinueEditing,
        icon = Icons.Outlined.WarningAmber,
        iconTint = palette.warning,
        dismissLabel = "Continuar",
        confirmLabel = "Descartar",
        isDestructive = true,
        onConfirm = onConfirmDiscard
    ) {
        Text(
            text = "Existem alterações não salvas neste formulário. Deseja sair sem salvar?",
            style = MaterialTheme.typography.bodyMedium,
            color = palette.textSecondary
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NexusDatePickerDialog(
    initialDate: LocalDate,
    onDateSelected: (LocalDate) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalNexusPalette.current
    val initialMillis = DateTimeUtils.epochToDatePickerMillis(DateTimeUtils.startOfDayEpoch(initialDate))
    val state = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
    val containerColor = if (palette.isDark) Color(0xFF121216) else palette.surface
    val selectedDayText = if (palette.isDark) palette.background else Color.White
    val pickerColors = DatePickerDefaults.colors(
        containerColor = containerColor,
        titleContentColor = palette.textSecondary,
        headlineContentColor = palette.textPrimary,
        weekdayContentColor = palette.textSecondary,
        subheadContentColor = palette.textPrimary,
        navigationContentColor = palette.textPrimary,
        yearContentColor = palette.textSecondary,
        currentYearContentColor = palette.highlight,
        selectedYearContentColor = selectedDayText,
        selectedYearContainerColor = palette.highlight,
        dayContentColor = palette.textPrimary,
        selectedDayContentColor = selectedDayText,
        selectedDayContainerColor = palette.highlight,
        todayContentColor = palette.highlight,
        todayDateBorderColor = palette.highlight,
        dividerColor = palette.border
    )

    DatePickerDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        colors = pickerColors,
        confirmButton = {
            TextButton(
                onClick = {
                    val millis = state.selectedDateMillis
                    if (millis != null) {
                        val pickedEpoch = DateTimeUtils.datePickerMillisToEpoch(millis, keepTimeFrom = null)
                        onDateSelected(DateTimeUtils.toLocalDate(pickedEpoch))
                    }
                    onDismiss()
                },
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(
                    text = "Confirmar",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.highlight
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(
                    text = "Cancelar",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.textSecondary
                )
            }
        }
    ) {
        DatePicker(
            state = state,
            colors = pickerColors
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NexusTimePickerDialog(
    initialTime: LocalTime,
    onTimeSelected: (LocalTime) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalNexusPalette.current
    val state = rememberTimePickerState(
        initialHour = initialTime.hour,
        initialMinute = initialTime.minute,
        is24Hour = true
    )
    val selectedTextColor = if (palette.isDark) palette.background else Color.White
    val dialColor = if (palette.isDark) Color(0xFF1A1A20) else palette.surfaceElevated
    val unselectedFieldColor = if (palette.isDark) Color(0xFF17171D) else palette.surfaceElevated
    val timePickerColors = TimePickerDefaults.colors(
        clockDialColor = dialColor,
        clockDialSelectedContentColor = selectedTextColor,
        clockDialUnselectedContentColor = palette.textPrimary,
        selectorColor = palette.highlight,
        containerColor = if (palette.isDark) Color(0xFF121216) else palette.surface,
        periodSelectorBorderColor = palette.border,
        periodSelectorSelectedContainerColor = palette.highlight,
        periodSelectorUnselectedContainerColor = unselectedFieldColor,
        periodSelectorSelectedContentColor = selectedTextColor,
        periodSelectorUnselectedContentColor = palette.textPrimary,
        timeSelectorSelectedContainerColor = palette.highlight.copy(alpha = if (palette.isDark) 0.18f else 0.14f),
        timeSelectorUnselectedContainerColor = unselectedFieldColor,
        timeSelectorSelectedContentColor = palette.textPrimary,
        timeSelectorUnselectedContentColor = palette.textSecondary
    )

    NexusDialog(
        title = "Selecionar horário (24h)",
        onDismiss = onDismiss,
        confirmLabel = "Confirmar",
        onConfirm = {
            onTimeSelected(LocalTime.of(state.hour, state.minute))
            onDismiss()
        }
    ) {
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            TimePicker(
                state = state,
                colors = timePickerColors
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReminderLeadTimeSelector(
    selectedMinutes: Int?,
    onSelectMinutes: (Int?) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalNexusPalette.current
    val options: List<Pair<Int?, String>> = listOf(
        null to "Padrão",
        0 to "Na hora",
        15 to "15 min",
        30 to "30 min",
        60 to "1 hora",
        -1 to "Sem lembrete"
    )
    val presetValues = setOf<Int?>(null, 0, 15, 30, 60, -1)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "Lembrete local",
            style = MaterialTheme.typography.titleMedium,
            color = palette.textPrimary
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            options.forEach { (value, label) ->
                val isSelected = selectedMinutes == value
                NexusGlassPill(
                    selected = isSelected,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    onClick = { onSelectMinutes(value) }
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                        ),
                        color = if (isSelected) {
                            if (palette.isDark) palette.background else Color.White
                        } else {
                            palette.textPrimary
                        },
                        maxLines = 1
                    )
                }
            }
            if (selectedMinutes != null && selectedMinutes !in presetValues && selectedMinutes > 0) {
                val customLabel = when {
                    selectedMinutes % 1440 == 0 -> "${selectedMinutes / 1440} dia(s) antes"
                    selectedMinutes % 60 == 0 -> "${selectedMinutes / 60} h antes"
                    else -> "$selectedMinutes min antes"
                }
                NexusGlassPill(
                    selected = true,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    onClick = { onSelectMinutes(selectedMinutes) }
                ) {
                    Text(
                        text = "Configurado: $customLabel",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = if (palette.isDark) palette.background else Color.White,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun NexusPageHeader(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {}
) {
    val palette = LocalNexusPalette.current
    val metrics = rememberNexusLayoutMetrics()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                horizontal = metrics.horizontalPadding,
                vertical = if (metrics.isShortLandscape) 6.dp else 10.dp
            )
            .heightIn(min = 48.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = if (metrics.isUltraCompactPhone) {
                    MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold)
                } else {
                    MaterialTheme.typography.headlineMedium
                },
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = actions
        )
    }
}

