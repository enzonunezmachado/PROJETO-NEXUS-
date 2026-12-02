package com.nexus.app.ui.screens.planning

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.db.entity.GoalMilestoneEntity
import com.nexus.app.domain.model.GoalProgressMode
import com.nexus.app.domain.model.GoalStatus
import com.nexus.app.domain.model.PersonalGoalWithDetails
import com.nexus.app.domain.model.ProjectWithProgress
import com.nexus.app.domain.model.TaskWithDetails
import com.nexus.app.ui.components.ConfirmDangerDialog
import com.nexus.app.ui.components.NexusCard
import com.nexus.app.ui.components.NexusGlassPill
import com.nexus.app.ui.components.NexusGlassSurface
import com.nexus.app.ui.components.NexusHalftoneSphere
import com.nexus.app.ui.components.SectionHeader
import com.nexus.app.ui.components.TaskRowCard
import com.nexus.app.ui.theme.LocalNexusPalette

@Composable
internal fun GoalFullDetailScreen(
    details: PersonalGoalWithDetails,
    allTasks: List<TaskWithDetails>,
    allProjects: List<ProjectWithProgress>,
    onBack: () -> Unit,
    onEditGoal: () -> Unit,
    onUpdateStatus: (GoalStatus) -> Unit,
    onAddProgressLog: (Int, String) -> Unit,
    onDeleteGoal: () -> Unit,
    onSaveMilestone: (id: String?, title: String, description: String, dueAt: Long?) -> Unit,
    onToggleMilestone: (GoalMilestoneEntity) -> Unit,
    onDeleteMilestone: (String) -> Unit,
    onLinkTask: (String) -> Unit,
    onUnlinkTask: (String) -> Unit,
    onLinkProject: (String) -> Unit,
    onUnlinkProject: (String) -> Unit,
    onOpenTask: (String) -> Unit,
    onToggleTaskComplete: (String) -> Unit,
    onOpenProject: (String) -> Unit
) {
    val palette = LocalNexusPalette.current
    val goal = details.goal

    var showDeleteConfirm by remember { mutableStateOf(false) }
    var pendingDeleteMilestone by remember { mutableStateOf<GoalMilestoneEntity?>(null) }
    var showMilestoneEditor by remember { mutableStateOf(false) }
    var editingMilestone by remember { mutableStateOf<GoalMilestoneEntity?>(null) }
    var showTaskPicker by remember { mutableStateOf(false) }
    var showProjectPicker by remember { mutableStateOf(false) }
    var showProgressLogSheet by remember { mutableStateOf(false) }

    BackHandler(onBack = onBack)

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = palette.background,
        contentColor = palette.textPrimary
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(bottom = 32.dp)
            ) {
                // Hero edge-to-edge com Halftone Orbit
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                ) {
                    NexusHalftoneSphere(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = 42.dp, y = (-14).dp)
                            .size(205.dp),
                        spacingDp = 10.5.dp,
                        maxDotRadiusDp = 3.6.dp,
                        minDotRadiusDp = 0.6.dp,
                        animateBreathing = true
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        NexusGlassPill(
                            contentPadding = PaddingValues(horizontal = 13.dp, vertical = 8.dp),
                            onClick = onBack,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                contentDescription = "Voltar",
                                tint = palette.textPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Objetivos", style = MaterialTheme.typography.labelLarge, color = palette.textPrimary)
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            NexusGlassPill(
                                contentPadding = PaddingValues(horizontal = 13.dp, vertical = 8.dp),
                                onClick = onEditGoal,
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Edit,
                                    contentDescription = "Editar objetivo",
                                    tint = palette.textPrimary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("Editar", style = MaterialTheme.typography.labelLarge, color = palette.textPrimary)
                            }
                            NexusGlassPill(
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                onClick = { showDeleteConfirm = true },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = "Excluir objetivo",
                                    tint = palette.danger,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val kicker = buildString {
                            append(if (details.isOverdue) "ATRASADO" else goal.status.label.uppercase())
                            details.category?.let { append(" · ${it.name.uppercase()}") }
                            goal.targetDateAt?.let { append(" · PRAZO ${DateTimeUtils.formatDate(it)}") }
                        }
                        Text(
                            text = kicker,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = if (details.isOverdue) palette.danger else palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = goal.title,
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                            color = palette.textPrimary
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (goal.description.isNotBlank()) {
                        Text(
                            text = goal.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }

                    NexusGlassSurface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        elevated = true,
                        contentPadding = PaddingValues(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (goal.progressMode == GoalProgressMode.AUTO) {
                                    "Progresso (Automático)"
                                } else {
                                    "Progresso (Manual)"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.textPrimary
                            )
                            Text(
                                text = "${details.progressPercent}%",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = if (details.progressPercent >= 100) palette.positive else palette.highlight
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { (details.progressPercent / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = if (details.progressPercent >= 100) palette.positive else palette.highlight,
                            trackColor = palette.border
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(GoalStatus.entries) { st ->
                                val isSel = goal.status == st
                                NexusGlassPill(
                                    selected = isSel,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                                    onClick = { onUpdateStatus(st) }
                                ) {
                                    Text(
                                        text = st.label,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Medium
                                        ),
                                        color = if (isSel) palette.background else palette.textPrimary
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        NexusGlassPill(
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            onClick = { showProgressLogSheet = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.TrendingUp,
                                contentDescription = null,
                                tint = palette.textPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Registrar evolução",
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.textPrimary
                            )
                        }
                    }

                    // Marcos
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Marcos (${details.completedMilestonesCount}/${details.milestones.size})",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textPrimary
                        )
                        TextButton(
                            onClick = {
                                editingMilestone = null
                                showMilestoneEditor = true
                            },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("+ Marco", color = palette.info)
                        }
                    }
                    if (details.milestones.isEmpty()) {
                        NexusCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "Nenhum marco intermediário cadastrado.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                        }
                    } else {
                        details.milestones.forEach { milestone ->
                            NexusCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(
                                        onClick = { onToggleMilestone(milestone) },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (milestone.isCompleted) {
                                                Icons.Outlined.CheckCircle
                                            } else {
                                                Icons.Outlined.RadioButtonUnchecked
                                            },
                                            contentDescription = if (milestone.isCompleted) "Reabrir marco" else "Concluir marco",
                                            tint = if (milestone.isCompleted) palette.positive else palette.textSecondary,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = milestone.title,
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                textDecoration = if (milestone.isCompleted) TextDecoration.LineThrough else null
                                            ),
                                            color = if (milestone.isCompleted) palette.textSecondary else palette.textPrimary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val milestoneMeta = buildList {
                                            add(if (milestone.isCompleted) "Concluído" else "Pendente")
                                            milestone.dueAt?.let { add("Prazo ${DateTimeUtils.formatDate(it)}") }
                                        }.joinToString(" · ")
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = milestoneMeta,
                                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                            color = palette.textSecondary
                                        )
                                    }
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        IconButton(
                                            onClick = {
                                                editingMilestone = milestone
                                                showMilestoneEditor = true
                                            },
                                            modifier = Modifier.size(48.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Edit,
                                                contentDescription = "Editar marco",
                                                tint = palette.textSecondary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = { pendingDeleteMilestone = milestone },
                                            modifier = Modifier.size(48.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.DeleteOutline,
                                                contentDescription = "Remover marco",
                                                tint = palette.danger,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Tarefas vinculadas (botão LinkOff alinhado dentro do card)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Tarefas vinculadas (${details.linkedTasks.size})",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textPrimary
                        )
                        TextButton(
                            onClick = { showTaskPicker = true },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("+ Vincular tarefa", color = palette.info)
                        }
                    }
                    if (details.linkedTasks.isEmpty()) {
                        NexusCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "Nenhuma tarefa vinculada. Conecte tarefas reais sem duplicá-las.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                        }
                    } else {
                        details.linkedTasks.forEach { taskItem ->
                            TaskRowCard(
                                item = taskItem,
                                onClick = { onOpenTask(taskItem.task.id) },
                                onToggleComplete = { onToggleTaskComplete(taskItem.task.id) },
                                trailingAction = {
                                    IconButton(
                                        onClick = { onUnlinkTask(taskItem.task.id) },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.LinkOff,
                                            contentDescription = "Desvincular tarefa",
                                            tint = palette.textSecondary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            )
                        }
                    }

                    // Projetos vinculados (anatomia unificada com célula-ícone 32dp e LinkOff interno)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Projetos vinculados (${details.linkedProjects.size})",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textPrimary
                        )
                        TextButton(
                            onClick = { showProjectPicker = true },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("+ Vincular projeto", color = palette.info)
                        }
                    }
                    if (details.linkedProjects.isEmpty()) {
                        NexusCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "Nenhum projeto vinculado.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                        }
                    } else {
                        details.linkedProjects.forEach { pw ->
                            val iconShape = RoundedCornerShape(10.dp)
                            val accentColor = if (pw.progressPercent >= 100 && pw.totalTasks > 0) {
                                palette.positive
                            } else {
                                palette.highlight
                            }
                            NexusCard(
                                modifier = Modifier.fillMaxWidth(),
                                elevated = true,
                                onClick = { onOpenProject(pw.project.id) }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(iconShape)
                                            .background(accentColor.copy(alpha = 0.08f), iconShape)
                                            .border(BorderStroke(1.dp, palette.border), iconShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.FolderOpen,
                                            contentDescription = "Projeto",
                                            tint = accentColor,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = pw.project.name,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = palette.textPrimary,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = "${pw.progressPercent}%",
                                                style = MaterialTheme.typography.labelLarge.copy(
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontFeatureSettings = "tnum"
                                                ),
                                                color = accentColor
                                            )
                                            IconButton(
                                                onClick = { onUnlinkProject(pw.project.id) },
                                                modifier = Modifier.size(48.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.LinkOff,
                                                    contentDescription = "Desvincular projeto",
                                                    tint = palette.textSecondary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(6.dp))
                                        LinearProgressIndicator(
                                            progress = { pw.progressFraction },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(6.dp)
                                                .clip(RoundedCornerShape(4.dp)),
                                            color = accentColor,
                                            trackColor = palette.border
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = "${pw.project.status.label} · ${pw.completedTasks}/${pw.totalTasks} tarefas",
                                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                            color = palette.textSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Histórico de evolução
                    if (details.progressLogs.isNotEmpty()) {
                        SectionHeader(
                            title = "Histórico de evolução",
                            trailing = "${details.progressLogs.size}"
                        )
                        details.progressLogs.take(10).forEach { log ->
                            NexusCard(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = log.note,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.textPrimary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "${log.progressPercent}%",
                                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                        color = palette.highlight
                                    )
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = DateTimeUtils.formatDateTime(log.recordedAt),
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = palette.textSecondary
                                )
                            }
                        }
                    }

                    if (goal.notes.isNotBlank()) {
                        NexusCard(modifier = Modifier.fillMaxWidth()) {
                            Text("Observações", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(goal.notes, style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }
    }

    if (showDeleteConfirm) {
        ConfirmDangerDialog(
            title = "Excluir objetivo?",
            message = "O objetivo \"${goal.title}\" e seus marcos serão removidos. Tarefas e projetos vinculados serão preservados e apenas desvinculados.",
            confirmLabel = "Excluir objetivo",
            onConfirm = {
                showDeleteConfirm = false
                onDeleteGoal()
            },
            onDismiss = { showDeleteConfirm = false }
        )
    }

    pendingDeleteMilestone?.let { milestone ->
        ConfirmDangerDialog(
            title = "Remover marco?",
            message = "Deseja remover o marco \"${milestone.title}\" do objetivo \"${goal.title}\"?",
            confirmLabel = "Remover marco",
            onConfirm = {
                val targetId = milestone.id
                pendingDeleteMilestone = null
                onDeleteMilestone(targetId)
            },
            onDismiss = { pendingDeleteMilestone = null }
        )
    }

    if (showMilestoneEditor) {
        MilestoneEditorSheet(
            existing = editingMilestone,
            onDismiss = {
                showMilestoneEditor = false
                editingMilestone = null
            },
            onSave = { title, desc, dueAt ->
                onSaveMilestone(editingMilestone?.id, title, desc, dueAt)
                showMilestoneEditor = false
                editingMilestone = null
            }
        )
    }

    if (showProgressLogSheet) {
        ProgressLogSheet(
            initialPercent = details.progressPercent,
            isManualMode = goal.progressMode == GoalProgressMode.MANUAL,
            onDismiss = { showProgressLogSheet = false },
            onSave = { pct, note ->
                onAddProgressLog(pct, note)
                showProgressLogSheet = false
            }
        )
    }

    if (showTaskPicker) {
        val availableTasks = allTasks.filter { it.task.goalId != goal.id }
        GoalLinkPickerSheet(
            title = "Vincular tarefa existente",
            emptyMessage = "Todas as tarefas cadastradas já estão vinculadas a este objetivo ou nenhuma tarefa existe ainda.",
            items = availableTasks,
            titleOf = { it.task.title },
            subtitleOf = { t ->
                buildString {
                    append(t.task.status.label)
                    t.project?.let { append(" · ${it.name}") }
                    if (t.task.goalId != null) append(" · vinculada a outro objetivo")
                }
            },
            onSelect = { t -> onLinkTask(t.task.id) },
            onDismiss = { showTaskPicker = false }
        )
    }

    if (showProjectPicker) {
        val availableProjects = allProjects.filter { it.project.goalId != goal.id }
        GoalLinkPickerSheet(
            title = "Vincular projeto existente",
            emptyMessage = "Todos os projetos cadastrados já estão vinculados a este objetivo ou nenhum projeto existe ainda.",
            items = availableProjects,
            titleOf = { it.project.name },
            subtitleOf = { pw -> "${pw.project.status.label} · ${pw.completedTasks}/${pw.totalTasks} tarefas" },
            onSelect = { pw -> onLinkProject(pw.project.id) },
            onDismiss = { showProjectPicker = false }
        )
    }
}
