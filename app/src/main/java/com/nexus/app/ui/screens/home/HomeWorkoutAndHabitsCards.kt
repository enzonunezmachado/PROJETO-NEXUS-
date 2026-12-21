package com.nexus.app.ui.screens.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.wellness.DailyHabitItem
import com.nexus.app.data.wellness.NotyrWellnessDomain
import com.nexus.app.data.wellness.NotyrWellnessState
import com.nexus.app.data.wellness.NotyrWellnessStore
import com.nexus.app.data.wellness.dayOfWeekShortPtBr
import com.nexus.app.domain.attention.AttentionSeverity
import com.nexus.app.ui.components.AttentionIconMotion
import com.nexus.app.ui.components.NexusCard
import com.nexus.app.ui.components.NexusGlassPill
import com.nexus.app.ui.theme.LocalNexusPalette
import java.time.LocalDate
import java.util.UUID

/**
 * Card agrupado "Treino de Hoje" na Home:
 * - 1-toque Concluir / Adiar + Desfazer imediato
 * - Exibe pendências adiadas de dias anteriores junto do treino de hoje sem sobrescrever nada.
 */
@Composable
internal fun HomeWorkoutTodayCard(
    wellnessState: NotyrWellnessState,
    today: LocalDate,
    onOpenWorkout: () -> Unit,
    attentionSeverity: AttentionSeverity = AttentionSeverity.NONE,
    modifier: Modifier = Modifier
) {
    val palette = LocalNexusPalette.current
    val todayView = remember(wellnessState, today) {
        NotyrWellnessDomain.resolveTodayWorkoutView(wellnessState, today)
    }
    val workoutStreak = remember(wellnessState, today) {
        NotyrWellnessDomain.computeWorkoutStreak(wellnessState, today)
    }
    val plan = todayView.scheduledPlan

    NexusCard(
        modifier = modifier.fillMaxWidth(),
        elevated = true
    ) {
        HomeCardHeader(
            icon = Icons.Outlined.FitnessCenter,
            iconTint = palette.positive,
            title = "Treino de Hoje",
            badgeText = if (workoutStreak > 0) "${workoutStreak}d" else null,
            badgeColor = palette.warning,
            actionLabel = "Abrir",
            onAction = onOpenWorkout,
            attentionSeverity = attentionSeverity,
            attentionMotion = AttentionIconMotion.LIFT_VERTICAL
        )

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpenWorkout),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = buildString {
                        append(plan.title.ifBlank { "Treino do dia" })
                        if (plan.muscleGroup.isNotBlank()) append(" · ${plan.muscleGroup}")
                    },
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val sub = when {
                    plan.isRestDay -> "Dia de descanso programado"
                    todayView.isScheduledCompletedToday -> "Concluído hoje (+${NotyrWellnessDomain.XP_PER_WORKOUT} XP)"
                    todayView.isScheduledPostponedToday -> "Adiado para amanhã (sem sobrescrever)"
                    plan.exercises.isNotEmpty() -> "${plan.exercises.size} exercício(s) · toque para ver lista"
                    else -> "${dayOfWeekShortPtBr(today.dayOfWeek.value)} · pronto em 1 toque"
                }
                Text(
                    text = sub,
                    style = MaterialTheme.typography.labelSmall,
                    color = when {
                        todayView.isScheduledCompletedToday -> palette.positive
                        todayView.isScheduledPostponedToday -> palette.warning
                        else -> palette.textSecondary
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (!plan.isRestDay) {
                when {
                    todayView.isScheduledCompletedToday -> {
                        NexusGlassPill(
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            onClick = { NotyrWellnessStore.toggleScheduledWorkoutToday(today) }
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = "Desfazer treino",
                                tint = palette.textSecondary,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Desfazer",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.textPrimary
                            )
                        }
                    }
                    todayView.isScheduledPostponedToday -> {
                        NexusGlassPill(
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            onClick = { NotyrWellnessStore.undoPostponeScheduledWorkoutToday(today) }
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = "Desfazer adiamento",
                                tint = palette.warning,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Desfazer",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.textPrimary
                            )
                        }
                    }
                    else -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            NexusGlassPill(
                                contentPadding = PaddingValues(horizontal = 9.dp, vertical = 6.dp),
                                onClick = { NotyrWellnessStore.postponeScheduledWorkoutToTomorrow(today) }
                            ) {
                                Text(
                                    text = "Adiar",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = palette.textSecondary
                                )
                            }
                            NexusGlassPill(
                                selected = true,
                                contentPadding = PaddingValues(horizontal = 11.dp, vertical = 6.dp),
                                onClick = { NotyrWellnessStore.toggleScheduledWorkoutToday(today) }
                            ) {
                                Text(
                                    text = "Concluir",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = palette.background
                                )
                            }
                        }
                    }
                }
            }
        }

        // Pendência(s) adiada(s) de dias anteriores aparecem juntas sem apagar o treino de hoje
        if (todayView.allCarriedOverForToday.isNotEmpty()) {
            HorizontalDivider(
                color = palette.border.copy(alpha = 0.6f),
                modifier = Modifier.padding(vertical = 10.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                todayView.allCarriedOverForToday.forEach { carried ->
                    val done = carried.completedOnDateIso != null
                    val origDate = runCatching {
                        DateTimeUtils.formatDayMonth(LocalDate.parse(carried.originalDateIso))
                    }.getOrDefault(carried.originalDateIso)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (done) Icons.Outlined.CheckCircle else Icons.Outlined.Schedule,
                            contentDescription = null,
                            tint = if (done) palette.positive else palette.warning,
                            modifier = Modifier.size(16.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${carried.title}${if (carried.muscleGroup.isNotBlank()) " · ${carried.muscleGroup}" else ""}",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (done) "Adiado concluído hoje (+${NotyrWellnessDomain.XP_PER_WORKOUT} XP)" else "Adiado de $origDate",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (done) palette.positive else palette.warning
                            )
                        }
                        NexusGlassPill(
                            selected = !done,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                            onClick = { NotyrWellnessStore.togglePostponedWorkoutCompletion(carried.id, today) }
                        ) {
                            Text(
                                text = if (done) "Desfazer" else "Concluir",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (!done) palette.background else palette.textPrimary
                            )
                        }
                        if (!done) {
                            IconButton(
                                onClick = { NotyrWellnessStore.dismissPostponedWorkout(carried.id) },
                                modifier = Modifier.size(26.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = "Dispensar treino adiado",
                                    tint = palette.textSecondary,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Seção de Hábitos Diários + Streak Justo + Barra de XP Reversível,
 * embutida no card agrupado "Hábitos & Metas" da Home.
 */
@Composable
internal fun HomeDailyHabitsEmbeddedSection(
    wellnessState: NotyrWellnessState,
    today: LocalDate
) {
    val palette = LocalNexusPalette.current
    val xpSummary = remember(wellnessState) { NotyrWellnessDomain.computeXpSummary(wellnessState) }
    val scheduledToday = remember(wellnessState.habits, today) {
        wellnessState.habits.filter { NotyrWellnessDomain.isHabitScheduledOn(it, today) }
    }
    val completedTodayCount = remember(scheduledToday, today) {
        scheduledToday.count { NotyrWellnessDomain.isHabitCompletedOn(it, today) }
    }

    var editingHabit by remember { mutableStateOf<DailyHabitItem?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Barra compacta de Nível & XP + botão + Hábito
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Nível ${xpSummary.level} · ${xpSummary.totalXp} XP",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = palette.textPrimary
                    )
                    Text(
                        text = "$completedTodayCount/${scheduledToday.size} hoje",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                }
                LinearProgressIndicator(
                    progress = { xpSummary.progressFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = palette.warning,
                    trackColor = palette.border.copy(alpha = 0.55f)
                )
            }
            NexusGlassPill(
                contentPadding = PaddingValues(horizontal = 9.dp, vertical = 5.dp),
                onClick = { showCreateDialog = true }
            ) {
                Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = "Novo hábito",
                    tint = palette.warning,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                    text = "Hábito",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary
                )
            }
        }

        if (scheduledToday.isEmpty()) {
            Text(
                text = if (wellnessState.habits.isEmpty()) {
                    "Nenhum hábito criado. Toque em + Hábito para começar."
                } else {
                    "Nenhum hábito programado especificamente para hoje."
                },
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                scheduledToday.forEach { habit ->
                    val doneToday = NotyrWellnessDomain.isHabitCompletedOn(habit, today)
                    val streak = NotyrWellnessDomain.computeHabitStreak(habit, today)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { NotyrWellnessStore.toggleHabitCheckIn(habit.id, today) }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (doneToday) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                            contentDescription = if (doneToday) "Desmarcar hábito" else "Concluir hábito",
                            tint = if (doneToday) palette.positive else palette.textSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = habit.title,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = FontWeight.Medium,
                                    textDecoration = if (doneToday) TextDecoration.LineThrough else TextDecoration.None
                                ),
                                color = if (doneToday) palette.textSecondary else palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = NotyrWellnessDomain.formatHabitScheduleLabel(habit.weekdays),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = palette.textSecondary
                            )
                        }
                        if (streak > 0) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(palette.warning.copy(alpha = 0.14f))
                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.LocalFireDepartment,
                                    contentDescription = null,
                                    tint = palette.warning,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = "${streak}d",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = palette.warning
                                )
                            }
                        }
                        TextButton(
                            onClick = { editingHabit = habit },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "Editar",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        HabitEditorDialog(
            initial = null,
            onDismiss = { showCreateDialog = false },
            onSave = { created ->
                NotyrWellnessStore.upsertHabit(created)
                showCreateDialog = false
            },
            onDelete = null
        )
    }

    editingHabit?.let { target ->
        HabitEditorDialog(
            initial = target,
            onDismiss = { editingHabit = null },
            onSave = { updated ->
                NotyrWellnessStore.upsertHabit(updated)
                editingHabit = null
            },
            onDelete = {
                NotyrWellnessStore.deleteHabit(target.id)
                editingHabit = null
            }
        )
    }
}

@Composable
private fun HabitEditorDialog(
    initial: DailyHabitItem?,
    onDismiss: () -> Unit,
    onSave: (DailyHabitItem) -> Unit,
    onDelete: (() -> Unit)?
) {
    val palette = LocalNexusPalette.current
    var title by remember(initial) { mutableStateOf(initial?.title.orEmpty()) }
    var everyDay by remember(initial) { mutableStateOf(initial?.weekdays.isNullOrEmpty()) }
    var selectedDays by remember(initial) {
        mutableStateOf(
            if (initial == null || initial.weekdays.isEmpty()) setOf(1, 2, 3, 4, 5)
            else initial.weekdays.toSet()
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .widthIn(max = 480.dp),
            shape = RoundedCornerShape(22.dp),
            color = palette.surfaceElevated,
            border = BorderStroke(1.dp, palette.border)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (initial == null) "Novo hábito" else "Editar hábito",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = palette.textPrimary
                    )
                    if (onDelete != null) {
                        IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = "Remover hábito",
                                tint = palette.danger,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Nome do hábito (ex.: Beber 2,5L de água)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.highlight.copy(alpha = 0.6f),
                        unfocusedBorderColor = palette.border,
                        focusedTextColor = palette.textPrimary,
                        unfocusedTextColor = palette.textPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "Frequência",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NexusGlassPill(
                        selected = everyDay,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                        onClick = { everyDay = true }
                    ) {
                        Text(
                            text = "Todos os dias",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = if (everyDay) palette.background else palette.textPrimary
                        )
                    }
                    NexusGlassPill(
                        selected = !everyDay,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                        onClick = { everyDay = false }
                    ) {
                        Text(
                            text = "Dias específicos",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = if (!everyDay) palette.background else palette.textPrimary
                        )
                    }
                }

                if (!everyDay) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        (1..7).forEach { day ->
                            val active = day in selectedDays
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(if (active) palette.accentNeon else palette.background)
                                    .clickable {
                                        selectedDays = if (active && selectedDays.size > 1) {
                                            selectedDays - day
                                        } else {
                                            selectedDays + day
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = dayOfWeekShortPtBr(day).take(1),
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = if (active) palette.onAccentNeon else palette.textSecondary
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancelar", color = palette.textSecondary)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        enabled = title.trim().isNotEmpty(),
                        onClick = {
                            val weekdays = if (everyDay) emptyList() else selectedDays.sorted()
                            onSave(
                                DailyHabitItem(
                                    id = initial?.id ?: UUID.randomUUID().toString(),
                                    title = title.trim(),
                                    weekdays = weekdays,
                                    completedDatesIso = initial?.completedDatesIso ?: emptyList(),
                                    createdAtMillis = initial?.createdAtMillis ?: System.currentTimeMillis()
                                )
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accentNeon,
                            contentColor = palette.onAccentNeon
                        )
                    ) {
                        Text("Salvar", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}
