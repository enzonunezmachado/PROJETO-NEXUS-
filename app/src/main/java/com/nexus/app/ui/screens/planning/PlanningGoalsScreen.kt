package com.nexus.app.ui.screens.planning

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.db.entity.CategoryEntity
import com.nexus.app.data.db.entity.GoalMilestoneEntity
import com.nexus.app.data.db.entity.PersonalGoalEntity
import com.nexus.app.domain.model.GoalProgressMode
import com.nexus.app.domain.model.GoalStatus
import com.nexus.app.domain.model.GoalStatusFilter
import com.nexus.app.domain.model.PersonalGoalWithDetails
import com.nexus.app.domain.model.ProjectWithProgress
import com.nexus.app.domain.model.TaskWithDetails
import com.nexus.app.ui.GoalsFilterState
import com.nexus.app.ui.components.NexusCard
import com.nexus.app.ui.components.NexusEmptyState
import com.nexus.app.ui.components.NexusGlassPill
import com.nexus.app.ui.components.NexusGlassSurface
import com.nexus.app.ui.components.NexusHalftoneSphere
import com.nexus.app.ui.components.NexusTextField
import com.nexus.app.ui.components.SectionHeader
import com.nexus.app.ui.screens.more.TopSubScreenBar
import com.nexus.app.ui.theme.LocalNexusPalette

@Composable
fun PlanningGoalsScreen(
    goals: List<PersonalGoalWithDetails>,
    allGoals: List<PersonalGoalWithDetails>,
    categories: List<CategoryEntity>,
    allTasks: List<TaskWithDetails>,
    allProjects: List<ProjectWithProgress>,
    filter: GoalsFilterState,
    initialSelectedGoalId: String? = null,
    onBack: () -> Unit,
    onStatusFilterChange: (GoalStatusFilter) -> Unit,
    onCategoryFilterChange: (String?) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSaveGoal: (
        id: String?,
        title: String,
        description: String,
        categoryId: String?,
        targetDateAt: Long?,
        status: GoalStatus,
        progressMode: GoalProgressMode,
        manualProgressPercent: Int,
        notes: String
    ) -> Unit,
    onUpdateGoalStatus: (String, GoalStatus) -> Unit,
    onAddProgressLog: (String, Int, String) -> Unit,
    onDeleteGoal: (String) -> Unit,
    onSaveMilestone: (id: String?, goalId: String, title: String, description: String, dueAt: Long?) -> Unit,
    onToggleMilestone: (GoalMilestoneEntity) -> Unit,
    onDeleteMilestone: (String) -> Unit,
    onLinkTaskToGoal: (String, String?) -> Unit,
    onLinkProjectToGoal: (String, String?) -> Unit,
    onOpenTask: (String) -> Unit,
    onToggleTaskComplete: (String) -> Unit,
    onOpenProject: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalNexusPalette.current
    var selectedGoalId by remember(initialSelectedGoalId) { mutableStateOf(initialSelectedGoalId) }
    var showGoalEditor by remember { mutableStateOf(false) }
    var editingGoal by remember { mutableStateOf<PersonalGoalEntity?>(null) }

    val selectedGoalDetails = remember(allGoals, selectedGoalId) {
        selectedGoalId?.let { id -> allGoals.firstOrNull { it.goal.id == id } }
    }

    Box(modifier = modifier.fillMaxSize()) {
        NexusHalftoneSphere(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = 46.dp, y = (-14).dp)
                .size(210.dp),
            spacingDp = 10.5.dp,
            maxDotRadiusDp = 3.6.dp,
            minDotRadiusDp = 0.6.dp,
            animateBreathing = true
        )

        Column(modifier = Modifier.fillMaxSize()) {
            TopSubScreenBar(title = "Planejamento e Objetivos", onBack = onBack)

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val isWide = maxWidth >= 680.dp

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 116.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        NexusGlassSurface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(22.dp),
                            elevated = true,
                            contentPadding = PaddingValues(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                NexusTextField(
                                    value = filter.searchQuery,
                                    onValueChange = onSearchQueryChange,
                                    label = "Buscar objetivos",
                                    placeholder = "Título, descrição ou categoria...",
                                    leadingIcon = {
                                        Icon(
                                            Icons.Outlined.Search,
                                            contentDescription = null,
                                            tint = palette.textSecondary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    trailingIcon = if (filter.searchQuery.isNotEmpty()) {
                                        {
                                            IconButton(
                                                onClick = { onSearchQueryChange("") },
                                                modifier = Modifier.size(48.dp)
                                            ) {
                                                Icon(Icons.Outlined.Close, contentDescription = "Limpar busca")
                                            }
                                        }
                                    } else {
                                        null
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                NexusGlassPill(
                                    selected = true,
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                                    onClick = {
                                        editingGoal = null
                                        showGoalEditor = true
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Icon(
                                        Icons.Outlined.Add,
                                        contentDescription = "Novo objetivo",
                                        tint = palette.background,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Novo",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                        color = palette.background
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(GoalStatusFilter.entries) { stFilter ->
                                    val isSel = filter.statusFilter == stFilter
                                    NexusGlassPill(
                                        selected = isSel,
                                        contentPadding = PaddingValues(horizontal = 13.dp, vertical = 7.dp),
                                        onClick = { onStatusFilterChange(stFilter) }
                                    ) {
                                        Text(
                                            text = stFilter.label,
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Medium
                                            ),
                                            color = if (isSel) palette.background else palette.textPrimary
                                        )
                                    }
                                }
                            }

                            if (categories.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    item {
                                        val allCats = filter.categoryFilterId == null
                                        NexusGlassPill(
                                            selected = allCats,
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                            onClick = { onCategoryFilterChange(null) }
                                        ) {
                                            Text(
                                                text = "Todas categorias",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontWeight = if (allCats) FontWeight.SemiBold else FontWeight.Medium
                                                ),
                                                color = if (allCats) palette.background else palette.textSecondary
                                            )
                                        }
                                    }
                                    items(categories, key = { "cat_filter_${it.id}" }) { cat ->
                                        val isSel = filter.categoryFilterId == cat.id
                                        NexusGlassPill(
                                            selected = isSel,
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                            onClick = {
                                                onCategoryFilterChange(if (isSel) null else cat.id)
                                            }
                                        ) {
                                            Text(
                                                text = cat.name,
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Medium
                                                ),
                                                color = if (isSel) palette.background else palette.textPrimary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        SectionHeader(
                            title = "Objetivos (${filter.statusFilter.label})",
                            trailing = "${goals.size}"
                        )
                    }

                    if (goals.isEmpty()) {
                        item {
                            NexusEmptyState(
                                icon = Icons.Outlined.Flag,
                                title = if (allGoals.isEmpty()) "Nenhum objetivo cadastrado" else "Nenhum objetivo neste filtro",
                                subtitle = if (allGoals.isEmpty()) {
                                    "Crie objetivos pessoais de médio ou longo prazo, acompanhe marcos e conecte tarefas e projetos existentes sem duplicação."
                                } else {
                                    "Altere o filtro ou adicione um novo objetivo pessoal."
                                },
                                actionLabel = "Novo objetivo",
                                onAction = {
                                    editingGoal = null
                                    showGoalEditor = true
                                }
                            )
                        }
                    } else if (!isWide) {
                        items(goals, key = { it.goal.id }) { item ->
                            PersonalGoalCard(
                                item = item,
                                onClick = { selectedGoalId = item.goal.id }
                            )
                        }
                    } else {
                        items(
                            items = goals.chunked(2),
                            key = { row -> "pg_row_${row.first().goal.id}" }
                        ) { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(modifier = Modifier.weight(1f)) {
                                    PersonalGoalCard(
                                        item = pair[0],
                                        onClick = { selectedGoalId = pair[0].goal.id }
                                    )
                                }
                                if (pair.size > 1) {
                                    Box(modifier = Modifier.weight(1f)) {
                                        PersonalGoalCard(
                                            item = pair[1],
                                            onClick = { selectedGoalId = pair[1].goal.id }
                                        )
                                    }
                                } else {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    selectedGoalDetails?.let { details ->
        GoalFullDetailScreen(
            details = details,
            allTasks = allTasks,
            allProjects = allProjects,
            onBack = { selectedGoalId = null },
            onEditGoal = {
                editingGoal = details.goal
                showGoalEditor = true
            },
            onUpdateStatus = { st -> onUpdateGoalStatus(details.goal.id, st) },
            onAddProgressLog = { pct, note -> onAddProgressLog(details.goal.id, pct, note) },
            onDeleteGoal = {
                selectedGoalId = null
                onDeleteGoal(details.goal.id)
            },
            onSaveMilestone = { mId, title, desc, dueAt ->
                onSaveMilestone(mId, details.goal.id, title, desc, dueAt)
            },
            onToggleMilestone = onToggleMilestone,
            onDeleteMilestone = onDeleteMilestone,
            onLinkTask = { taskId -> onLinkTaskToGoal(taskId, details.goal.id) },
            onUnlinkTask = { taskId -> onLinkTaskToGoal(taskId, null) },
            onLinkProject = { projId -> onLinkProjectToGoal(projId, details.goal.id) },
            onUnlinkProject = { projId -> onLinkProjectToGoal(projId, null) },
            onOpenTask = onOpenTask,
            onToggleTaskComplete = onToggleTaskComplete,
            onOpenProject = onOpenProject
        )
    }

    if (showGoalEditor) {
        PersonalGoalEditorSheet(
            existing = editingGoal,
            categories = categories,
            onDismiss = {
                showGoalEditor = false
                editingGoal = null
            },
            onSave = { id, title, desc, catId, targetAt, status, mode, manualPct, notes ->
                onSaveGoal(id, title, desc, catId, targetAt, status, mode, manualPct, notes)
                showGoalEditor = false
                editingGoal = null
            }
        )
    }
}

@Composable
fun PersonalGoalCard(
    item: PersonalGoalWithDetails,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalNexusPalette.current
    val goal = item.goal
    val iconShape = RoundedCornerShape(10.dp)
    val accentColor = when {
        item.isOverdue -> palette.danger
        goal.status == GoalStatus.COMPLETED -> palette.positive
        goal.status == GoalStatus.PAUSED -> palette.warning
        else -> palette.highlight
    }
    val progressColor = when {
        item.isOverdue -> palette.danger
        item.progressPercent >= 100 -> palette.positive
        else -> palette.highlight
    }

    NexusCard(
        modifier = modifier.fillMaxWidth(),
        elevated = true,
        onClick = onClick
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
                    imageVector = Icons.Outlined.Flag,
                    contentDescription = "Objetivo",
                    tint = accentColor,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Text(
                        text = goal.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "${item.progressPercent}%",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = progressColor
                    )
                }

                if (goal.description.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = goal.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { (item.progressPercent / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = progressColor,
                    trackColor = palette.border
                )

                Spacer(modifier = Modifier.height(8.dp))
                val meta = buildList {
                    add(if (item.isOverdue) "Atrasado" else goal.status.label)
                    item.category?.let { add(it.name) }
                    goal.targetDateAt?.let { add("Prazo ${DateTimeUtils.formatDate(it)}") }
                    add("${item.completedMilestonesCount}/${item.milestones.size} marcos")
                    if (item.linkedTasks.isNotEmpty()) add("${item.linkedTasks.size} tarefa(s)")
                    if (item.linkedProjects.isNotEmpty()) add("${item.linkedProjects.size} projeto(s)")
                }.joinToString(" · ")

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (item.isOverdue || goal.status == GoalStatus.PAUSED) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(if (item.isOverdue) palette.danger else palette.warning)
                        )
                    }
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = if (item.isOverdue) palette.danger else palette.textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
