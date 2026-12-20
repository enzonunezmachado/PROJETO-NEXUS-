package com.nexus.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material.icons.outlined.ViewWeek
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nexus.app.domain.model.ProjectWithProgress
import com.nexus.app.domain.model.TaskPriority
import com.nexus.app.domain.model.TaskWithDetails
import com.nexus.app.domain.rules.AgendaEngine
import com.nexus.app.ui.TasksTabMode
import com.nexus.app.ui.components.NexusCard
import com.nexus.app.ui.components.formatContextualDueDate
import com.nexus.app.ui.theme.LocalNexusPalette
import java.time.LocalDate

private enum class RetractableTaskCapsule {
    NONE,
    VIEW,
    PROJECT,
    CREATE
}

private enum class TasksPrimaryView(val label: String, val icon: ImageVector) {
    LIST("Lista", Icons.Outlined.TaskAlt),
    KANBAN("Kanban", Icons.Outlined.ViewWeek),
    PROJECTS("Projetos", Icons.Outlined.FolderOpen),
    GOALS("Objetivos", Icons.Outlined.Flag)
}

@Composable
internal fun TasksMorphingCommandBar(
    currentTabMode: TasksTabMode,
    lastListSubMode: TasksTabMode,
    projects: List<ProjectWithProgress>,
    selectedProjectId: String?,
    onTabChange: (TasksTabMode) -> Unit,
    onProjectFilterChange: (String?) -> Unit,
    onCreateTask: () -> Unit,
    onCreateProject: () -> Unit,
    onOpenPlanning: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val palette = LocalNexusPalette.current
    var openCapsule by remember { mutableStateOf(RetractableTaskCapsule.NONE) }

    val activeView = when (currentTabMode) {
        TasksTabMode.KANBAN -> TasksPrimaryView.KANBAN
        TasksTabMode.PROJECTS -> TasksPrimaryView.PROJECTS
        else -> TasksPrimaryView.LIST
    }
    val activeProject = remember(projects, selectedProjectId) {
        projects.firstOrNull { it.project.id == selectedProjectId }
    }
    val showProjectCapsule = activeView != TasksPrimaryView.PROJECTS && projects.isNotEmpty()
    val capsuleBg = if (palette.isDark) palette.surfaceElevated else palette.surface
    val capsuleBorder = palette.border
    val springSpec = spring<androidx.compose.ui.unit.IntSize>(
        dampingRatio = 0.78f,
        stiffness = Spring.StiffnessMedium
    )

    fun toggleCapsule(target: RetractableTaskCapsule) {
        openCapsule = if (openCapsule == target) RetractableTaskCapsule.NONE else target
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 1. Retractable View Switcher Capsule (Lista · Kanban · Projetos · Objetivos)
        Surface(
            shape = CircleShape,
            color = capsuleBg,
            border = BorderStroke(1.dp, capsuleBorder),
            modifier = Modifier.animateContentSize(animationSpec = springSpec)
        ) {
            AnimatedContent(
                targetState = openCapsule == RetractableTaskCapsule.VIEW,
                transitionSpec = {
                    fadeIn(tween(150)) togetherWith fadeOut(tween(100))
                },
                label = "ViewCapsuleTransition"
            ) { expanded ->
                Row(
                    modifier = Modifier.padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (expanded) {
                        val viewOptions = buildList {
                            add(TasksPrimaryView.LIST)
                            add(TasksPrimaryView.KANBAN)
                            add(TasksPrimaryView.PROJECTS)
                            if (onOpenPlanning != null) add(TasksPrimaryView.GOALS)
                        }
                        viewOptions.forEach { option ->
                            val isSelected = activeView == option
                            CapsuleSegmentChip(
                                icon = option.icon,
                                label = option.label,
                                selected = isSelected,
                                onClick = {
                                    openCapsule = RetractableTaskCapsule.NONE
                                    when (option) {
                                        TasksPrimaryView.LIST -> onTabChange(lastListSubMode)
                                        TasksPrimaryView.KANBAN -> onTabChange(TasksTabMode.KANBAN)
                                        TasksPrimaryView.PROJECTS -> onTabChange(TasksTabMode.PROJECTS)
                                        TasksPrimaryView.GOALS -> onOpenPlanning?.invoke()
                                    }
                                }
                            )
                        }
                    } else {
                        CapsuleSegmentChip(
                            icon = activeView.icon,
                            label = activeView.label,
                            selected = true,
                            showChevron = true,
                            onClick = { toggleCapsule(RetractableTaskCapsule.VIEW) }
                        )
                        val quickTarget = if (activeView == TasksPrimaryView.KANBAN) {
                            TasksPrimaryView.LIST
                        } else {
                            TasksPrimaryView.KANBAN
                        }
                        CapsuleSegmentChip(
                            icon = quickTarget.icon,
                            label = quickTarget.label,
                            selected = false,
                            onClick = {
                                openCapsule = RetractableTaskCapsule.NONE
                                if (quickTarget == TasksPrimaryView.KANBAN) {
                                    onTabChange(TasksTabMode.KANBAN)
                                } else {
                                    onTabChange(lastListSubMode)
                                }
                            }
                        )
                    }
                }
            }
        }

        // 2. Retractable Project Filter Capsule (expands horizontally on tap)
        if (showProjectCapsule) {
            Surface(
                shape = CircleShape,
                color = capsuleBg,
                border = BorderStroke(
                    1.dp,
                    if (activeProject != null) palette.info.copy(alpha = 0.55f) else capsuleBorder
                ),
                modifier = Modifier.animateContentSize(animationSpec = springSpec)
            ) {
                AnimatedContent(
                    targetState = openCapsule == RetractableTaskCapsule.PROJECT,
                    transitionSpec = {
                        fadeIn(tween(150)) togetherWith fadeOut(tween(100))
                    },
                    label = "ProjectCapsuleTransition"
                ) { expanded ->
                    Row(
                        modifier = Modifier.padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (expanded) {
                            CapsuleTextChip(
                                label = "Todos",
                                selected = selectedProjectId == null,
                                onClick = {
                                    onProjectFilterChange(null)
                                    openCapsule = RetractableTaskCapsule.NONE
                                }
                            )
                            projects.forEach { proj ->
                                val isSelected = selectedProjectId == proj.project.id
                                CapsuleTextChip(
                                    label = "${proj.project.name} (${proj.totalTasks})",
                                    selected = isSelected,
                                    onClick = {
                                        onProjectFilterChange(proj.project.id)
                                        openCapsule = RetractableTaskCapsule.NONE
                                    }
                                )
                            }
                        } else {
                            CapsuleSegmentChip(
                                icon = Icons.Outlined.FolderOpen,
                                label = activeProject?.project?.name ?: "Projeto",
                                selected = activeProject != null,
                                showChevron = true,
                                onClick = { toggleCapsule(RetractableTaskCapsule.PROJECT) }
                            )
                        }
                    }
                }
            }
        }

        // 3. Retractable "+" Split Create Capsule (expands horizontally into Tarefa · Projeto)
        Surface(
            shape = CircleShape,
            color = palette.highlight,
            modifier = Modifier.animateContentSize(animationSpec = springSpec)
        ) {
            AnimatedContent(
                targetState = openCapsule == RetractableTaskCapsule.CREATE,
                transitionSpec = {
                    fadeIn(tween(150)) togetherWith fadeOut(tween(100))
                },
                label = "CreateCapsuleTransition"
            ) { expanded ->
                val onHighlight = if (palette.isDark) palette.background else Color.White
                Row(
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (expanded) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable {
                                    openCapsule = RetractableTaskCapsule.NONE
                                    onCreateTask()
                                }
                                .padding(horizontal = 11.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = "Tarefa",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = onHighlight,
                                maxLines = 1
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable {
                                    openCapsule = RetractableTaskCapsule.NONE
                                    onCreateProject()
                                }
                                .padding(horizontal = 11.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = "Projeto",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = onHighlight,
                                maxLines = 1
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { openCapsule = RetractableTaskCapsule.NONE }
                                .padding(6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "Fechar",
                                tint = onHighlight.copy(alpha = 0.8f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { toggleCapsule(RetractableTaskCapsule.CREATE) }
                                .padding(horizontal = 11.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = "Criar tarefa ou projeto",
                                tint = onHighlight,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Novo",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = onHighlight,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CapsuleSegmentChip(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    showChevron: Boolean = false,
    onClick: () -> Unit
) {
    val palette = LocalNexusPalette.current
    val bgColor = if (selected) {
        if (palette.isDark) Color.White else palette.highlight
    } else {
        Color.Transparent
    }
    val contentColor = if (selected) {
        if (palette.isDark) palette.background else Color.White
    } else {
        palette.textSecondary
    }
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(bgColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(15.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (showChevron) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = contentColor.copy(alpha = 0.72f),
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

@Composable
private fun CapsuleTextChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalNexusPalette.current
    val bgColor = if (selected) {
        if (palette.isDark) Color.White else palette.highlight
    } else {
        Color.Transparent
    }
    val contentColor = if (selected) {
        if (palette.isDark) palette.background else Color.White
    } else {
        palette.textSecondary
    }
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(bgColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                fontFeatureSettings = "tnum"
            ),
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun TasksGroupedSectionCard(
    title: String,
    accentColor: Color,
    items: List<TaskWithDetails>,
    nowMillis: Long,
    today: LocalDate,
    onOpenTask: (String) -> Unit,
    onToggleTaskComplete: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalNexusPalette.current
    NexusCard(
        modifier = modifier.fillMaxWidth(),
        elevated = true
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(accentColor)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary
                )
            }
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = accentColor.copy(alpha = if (palette.isDark) 0.16f else 0.12f)
            ) {
                Text(
                    text = "${items.size}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = accentColor,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        items.forEachIndexed { index, taskItem ->
            if (index > 0) {
                HorizontalDivider(
                    color = palette.border.copy(alpha = 0.65f),
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            }
            GroupedTaskListItemRow(
                item = taskItem,
                isOverdue = AgendaEngine.isTaskOverdue(taskItem.task, nowMillis, today),
                today = today,
                onClick = { onOpenTask(taskItem.task.id) },
                onToggleComplete = { onToggleTaskComplete(taskItem.task.id) }
            )
        }
    }
}

@Composable
private fun GroupedTaskListItemRow(
    item: TaskWithDetails,
    isOverdue: Boolean,
    today: LocalDate,
    onClick: () -> Unit,
    onToggleComplete: () -> Unit
) {
    val palette = LocalNexusPalette.current
    val isDone = item.isCompleted
    val priorityColor = when (item.task.priority) {
        TaskPriority.URGENT -> palette.danger
        TaskPriority.HIGH -> palette.warning
        TaskPriority.NORMAL -> palette.info
        TaskPriority.LOW -> palette.textSecondary
    }
    val metaParts = buildList {
        item.task.dueAt?.let { add(formatContextualDueDate(it, item.task.hasDueTime, today)) }
        item.project?.let { add(it.name) }
        if (item.subtasks.isNotEmpty()) add("${item.completedSubtasksCount}/${item.subtasks.size} itens")
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = if (isDone) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
            contentDescription = if (isDone) "Concluída" else "Concluir tarefa",
            tint = when {
                isDone -> palette.positive
                isOverdue -> palette.danger
                else -> palette.textSecondary
            },
            modifier = Modifier
                .size(21.dp)
                .clip(CircleShape)
                .clickable(onClick = onToggleComplete)
        )
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = item.task.title,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.Medium,
                        textDecoration = if (isDone) TextDecoration.LineThrough else TextDecoration.None
                    ),
                    color = if (isDone) palette.textSecondary else palette.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (item.recurrence != null) {
                    Icon(
                        imageVector = Icons.Outlined.Repeat,
                        contentDescription = "Recorrente",
                        tint = palette.accentNeon,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
            if (metaParts.isNotEmpty()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = metaParts.joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = if (isOverdue && !isDone) palette.danger else palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (!isDone && (item.task.priority == TaskPriority.URGENT || item.task.priority == TaskPriority.HIGH)) {
            Spacer(modifier = Modifier.width(4.dp))
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(priorityColor)
            )
        }
    }
}
