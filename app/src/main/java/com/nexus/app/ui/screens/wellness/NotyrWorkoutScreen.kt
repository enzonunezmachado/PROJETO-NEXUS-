package com.nexus.app.ui.screens.wellness

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.wellness.NotyrWellnessDomain
import com.nexus.app.data.wellness.NotyrWellnessStore
import com.nexus.app.data.wellness.WorkoutDayPlan
import com.nexus.app.data.wellness.WorkoutExerciseItem
import com.nexus.app.data.wellness.dayOfWeekFullPtBr
import com.nexus.app.data.wellness.dayOfWeekShortPtBr
import com.nexus.app.ui.components.NexusCard
import com.nexus.app.ui.components.NexusGlassPill
import com.nexus.app.ui.screens.more.TopSubScreenBar
import com.nexus.app.ui.theme.LocalNexusPalette
import java.time.LocalDate
import java.util.UUID

@Composable
fun NotyrWorkoutScreen(
    onBack: () -> Unit,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalNexusPalette.current
    val context = LocalContext.current
    LaunchedEffect(context) {
        NotyrWellnessStore.init(context)
    }

    val wellnessState by NotyrWellnessStore.state.collectAsStateWithLifecycle()
    val today = remember { DateTimeUtils.todayLocalDate() }
    val todayView = remember(wellnessState, today) {
        NotyrWellnessDomain.resolveTodayWorkoutView(wellnessState, today)
    }
    val workoutStreak = remember(wellnessState, today) {
        NotyrWellnessDomain.computeWorkoutStreak(wellnessState, today)
    }
    val xpSummary = remember(wellnessState) {
        NotyrWellnessDomain.computeXpSummary(wellnessState)
    }

    var expandedDayOfWeek by remember { mutableStateOf<Int?>(today.dayOfWeek.value) }
    var editingDayPlan by remember { mutableStateOf<WorkoutDayPlan?>(null) }
    var editingExerciseTarget by remember { mutableStateOf<Pair<WorkoutDayPlan, WorkoutExerciseItem?>?>(null) }

    val completedDateSet = remember(wellnessState) {
        buildSet {
            wellnessState.completedWorkouts.forEach { add(it.dateIso) }
            wellnessState.postponedWorkouts.forEach { p ->
                p.completedOnDateIso?.let { add(it) }
            }
        }
    }
    val last7Days = remember(today) { (6 downTo 0).map { today.minusDays(it.toLong()) } }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
    ) {
        TopSubScreenBar(title = "Treino", onBack = onBack)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Card 1: Resumo de Constância + Últimos 7 dias + XP
            item(key = "workout_consistency") {
                NexusCard(elevated = true) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.LocalFireDepartment,
                                contentDescription = null,
                                tint = palette.warning,
                                modifier = Modifier.size(18.dp)
                            )
                            Column {
                                Text(
                                    text = "Constância de Treino",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = "Sequência: $workoutStreak dia(s) · ${wellnessState.completedWorkouts.size} treino(s) feitos",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = palette.accentNeon.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, palette.accentNeon.copy(alpha = 0.35f))
                        ) {
                            Text(
                                text = "Nv ${xpSummary.level} · ${xpSummary.totalXp} XP",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = palette.accentNeon,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        last7Days.forEach { date ->
                            val iso = date.toString()
                            val done = iso in completedDateSet
                            val isToday = date == today
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = dayOfWeekShortPtBr(date.dayOfWeek.value),
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = if (isToday) palette.textPrimary else palette.textSecondary
                                )
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(
                                            when {
                                                done -> palette.positive.copy(alpha = 0.22f)
                                                isToday -> palette.accentNeon.copy(alpha = 0.12f)
                                                else -> palette.background
                                            }
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (done) {
                                        Icon(
                                            imageVector = Icons.Outlined.CheckCircle,
                                            contentDescription = "Treino feito",
                                            tint = palette.positive,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    } else {
                                        Text(
                                            text = "${date.dayOfMonth}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                            color = if (isToday) palette.textPrimary else palette.textSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Card 2: Treino de Hoje + Pendências Adiadas (sem sobrescrever o treino do dia)
            item(key = "workout_today_card") {
                NexusCard(elevated = true) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.FitnessCenter,
                                contentDescription = null,
                                tint = palette.positive,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Treino de Hoje · ${dayOfWeekFullPtBr(today.dayOfWeek.value)}",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = palette.textPrimary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    val plan = todayView.scheduledPlan
                    Text(
                        text = buildString {
                            append(plan.title.ifBlank { "Treino do dia" })
                            if (plan.muscleGroup.isNotBlank()) append(" · ${plan.muscleGroup}")
                        },
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary
                    )
                    if (plan.exercises.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = "${plan.exercises.size} exercício(s) configurado(s) — expanda abaixo para ver séries e cargas",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    if (plan.isRestDay) {
                        Text(
                            text = "Hoje está marcado como dia de descanso na sua divisão semanal.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    } else if (todayView.isScheduledCompletedToday) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.CheckCircle,
                                    contentDescription = null,
                                    tint = palette.positive,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Concluído hoje (+${NotyrWellnessDomain.XP_PER_WORKOUT} XP)",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = palette.positive
                                )
                            }
                            TextButton(
                                onClick = {
                                    NotyrWellnessStore.toggleScheduledWorkoutToday(today)
                                    onNotify("Check-in de treino desfeito (-${NotyrWellnessDomain.XP_PER_WORKOUT} XP).")
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Refresh,
                                    contentDescription = null,
                                    tint = palette.textSecondary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Desfazer", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                            }
                        }
                    } else if (todayView.isScheduledPostponedToday) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Schedule,
                                    contentDescription = null,
                                    tint = palette.warning,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Adiado para amanhã (sem sobrescrever)",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = palette.warning
                                )
                            }
                            TextButton(
                                onClick = {
                                    NotyrWellnessStore.undoPostponeScheduledWorkoutToday(today)
                                    onNotify("Adiamento desfeito.")
                                }
                            ) {
                                Text("Desfazer", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    NotyrWellnessStore.toggleScheduledWorkoutToday(today)
                                    onNotify("Treino concluído! +${NotyrWellnessDomain.XP_PER_WORKOUT} XP")
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = palette.positive,
                                    contentColor = palette.background
                                ),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Concluir", fontWeight = FontWeight.SemiBold)
                            }
                            OutlinedButton(
                                onClick = {
                                    NotyrWellnessStore.postponeScheduledWorkoutToTomorrow(today)
                                    onNotify("Treino adiado para amanhã como pendência paralela.")
                                },
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, palette.border),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Adiar p/ amanhã", color = palette.textPrimary)
                            }
                        }
                    }

                    // Pendências adiadas de dias anteriores (aparecem juntas sem substituir o treino de hoje)
                    if (todayView.allCarriedOverForToday.isNotEmpty()) {
                        HorizontalDivider(
                            color = palette.border.copy(alpha = 0.65f),
                            modifier = Modifier.padding(vertical = 10.dp)
                        )
                        Text(
                            text = "PENDÊNCIA ADIADA",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.7.sp
                            ),
                            color = palette.warning
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        todayView.allCarriedOverForToday.forEach { item ->
                            val done = item.completedOnDateIso != null
                            val origLabel = runCatching {
                                DateTimeUtils.formatDayMonth(LocalDate.parse(item.originalDateIso))
                            }.getOrDefault(item.originalDateIso)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${item.title}${if (item.muscleGroup.isNotBlank()) " · ${item.muscleGroup}" else ""}",
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (done) palette.positive else palette.textPrimary
                                    )
                                    Text(
                                        text = if (done) "Concluído hoje (+${NotyrWellnessDomain.XP_PER_WORKOUT} XP)" else "Adiado de $origLabel",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textSecondary
                                    )
                                }
                                NexusGlassPill(
                                    selected = !done,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                                    onClick = {
                                        NotyrWellnessStore.togglePostponedWorkoutCompletion(item.id, today)
                                        onNotify(if (done) "Treino adiado desmarcado." else "Treino adiado concluído! +${NotyrWellnessDomain.XP_PER_WORKOUT} XP")
                                    }
                                ) {
                                    Text(
                                        text = if (done) "Desfazer" else "Concluir",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (!done) palette.background else palette.textPrimary
                                    )
                                }
                                if (!done) {
                                    IconButton(
                                        onClick = { NotyrWellnessStore.dismissPostponedWorkout(item.id) },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Close,
                                            contentDescription = "Dispensar pendência",
                                            tint = palette.textSecondary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Seção 3: Divisão Semanal Editável + Exercícios Opcionais
            item(key = "split_header") {
                Text(
                    text = "DIVISÃO SEMANAL & EXERCÍCIOS",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    ),
                    color = palette.textSecondary,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                )
            }

            items(wellnessState.workoutSplit.sortedBy { it.dayOfWeek }, key = { it.dayOfWeek }) { dayPlan ->
                val isToday = dayPlan.dayOfWeek == today.dayOfWeek.value
                val isExpanded = expandedDayOfWeek == dayPlan.dayOfWeek
                NexusCard(elevated = isToday) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                expandedDayOfWeek = if (isExpanded) null else dayPlan.dayOfWeek
                            },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isToday) palette.accentNeon.copy(alpha = 0.16f) else palette.background,
                            border = BorderStroke(
                                1.dp,
                                if (isToday) palette.accentNeon.copy(alpha = 0.45f) else palette.border
                            )
                        ) {
                            Text(
                                text = dayOfWeekShortPtBr(dayPlan.dayOfWeek),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (isToday) palette.accentNeon else palette.textPrimary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = dayPlan.title.ifBlank { "Sem título" },
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = buildString {
                                    append(if (dayPlan.isRestDay) "Descanso" else dayPlan.muscleGroup.ifBlank { "Toque para editar" })
                                    if (!dayPlan.isRestDay && dayPlan.exercises.isNotEmpty()) {
                                        append(" · ${dayPlan.exercises.size} exercício(s)")
                                    }
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = { editingDayPlan = dayPlan },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Edit,
                                contentDescription = "Editar dia",
                                tint = palette.textSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Icon(
                            imageVector = if (isExpanded) Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown,
                            contentDescription = null,
                            tint = palette.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    if (isExpanded && !dayPlan.isRestDay) {
                        HorizontalDivider(
                            color = palette.border.copy(alpha = 0.6f),
                            modifier = Modifier.padding(vertical = 10.dp)
                        )
                        if (dayPlan.exercises.isEmpty()) {
                            Text(
                                text = "Nenhum exercício cadastrado (opcional — o 1-toque já funciona mesmo sem lista).",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary
                            )
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                dayPlan.exercises.forEach { ex ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { editingExerciseTarget = dayPlan to ex },
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = ex.name,
                                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = palette.textPrimary
                                            )
                                            val meta = listOf(ex.setsReps.trim(), ex.loadNote.trim())
                                                .filter { it.isNotEmpty() }
                                                .joinToString(" · ")
                                            if (meta.isNotEmpty()) {
                                                Text(
                                                    text = meta,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = palette.textSecondary
                                                )
                                            }
                                        }
                                        IconButton(
                                            onClick = {
                                                val updated = dayPlan.copy(
                                                    exercises = dayPlan.exercises.filterNot { it.id == ex.id }
                                                )
                                                NotyrWellnessStore.updateWorkoutDayPlan(updated)
                                            },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.DeleteOutline,
                                                contentDescription = "Remover exercício",
                                                tint = palette.textSecondary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        NexusGlassPill(
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            onClick = { editingExerciseTarget = dayPlan to null }
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = null,
                                tint = palette.accentNeon,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Adicionar exercício",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.textPrimary
                            )
                        }
                    }
                }
            }
        }
    }

    editingDayPlan?.let { target ->
        WorkoutDayEditorDialog(
            initial = target,
            onDismiss = { editingDayPlan = null },
            onSave = { updated ->
                NotyrWellnessStore.updateWorkoutDayPlan(updated)
                editingDayPlan = null
                onNotify("Treino de ${dayOfWeekFullPtBr(updated.dayOfWeek)} salvo.")
            }
        )
    }

    editingExerciseTarget?.let { (dayPlan, existingExercise) ->
        WorkoutExerciseEditorDialog(
            initial = existingExercise,
            onDismiss = { editingExerciseTarget = null },
            onSave = { saved ->
                val updatedList = if (existingExercise == null) {
                    dayPlan.exercises + saved
                } else {
                    dayPlan.exercises.map { if (it.id == saved.id) saved else it }
                }
                NotyrWellnessStore.updateWorkoutDayPlan(dayPlan.copy(exercises = updatedList))
                editingExerciseTarget = null
            }
        )
    }
}

@Composable
private fun WorkoutDayEditorDialog(
    initial: WorkoutDayPlan,
    onDismiss: () -> Unit,
    onSave: (WorkoutDayPlan) -> Unit
) {
    val palette = LocalNexusPalette.current
    var title by remember(initial) { mutableStateOf(initial.title) }
    var muscleGroup by remember(initial) { mutableStateOf(initial.muscleGroup) }
    var isRestDay by remember(initial) { mutableStateOf(initial.isRestDay) }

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
                Text(
                    text = "Editar ${dayOfWeekFullPtBr(initial.dayOfWeek)}",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = palette.textPrimary
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Nome do treino (ex.: Treino A)") },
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
                OutlinedTextField(
                    value = muscleGroup,
                    onValueChange = { muscleGroup = it },
                    label = { Text("Grupo muscular / foco") },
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Dia de descanso",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textPrimary
                    )
                    Switch(checked = isRestDay, onCheckedChange = { isRestDay = it })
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
                        onClick = {
                            onSave(
                                initial.copy(
                                    title = title.trim().ifEmpty { if (isRestDay) "Descanso" else "Treino" },
                                    muscleGroup = muscleGroup.trim(),
                                    isRestDay = isRestDay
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

@Composable
private fun WorkoutExerciseEditorDialog(
    initial: WorkoutExerciseItem?,
    onDismiss: () -> Unit,
    onSave: (WorkoutExerciseItem) -> Unit
) {
    val palette = LocalNexusPalette.current
    var name by remember(initial) { mutableStateOf(initial?.name.orEmpty()) }
    var setsReps by remember(initial) { mutableStateOf(initial?.setsReps.orEmpty()) }
    var loadNote by remember(initial) { mutableStateOf(initial?.loadNote.orEmpty()) }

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
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (initial == null) "Novo exercício" else "Editar exercício",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = palette.textPrimary
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Exercício (ex.: Supino inclinado)") },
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
                OutlinedTextField(
                    value = setsReps,
                    onValueChange = { setsReps = it },
                    label = { Text("Séries / reps (ex.: 4x10)") },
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
                OutlinedTextField(
                    value = loadNote,
                    onValueChange = { loadNote = it },
                    label = { Text("Carga / observação (ex.: 30kg · drop última)") },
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancelar", color = palette.textSecondary)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        enabled = name.trim().isNotEmpty(),
                        onClick = {
                            onSave(
                                WorkoutExerciseItem(
                                    id = initial?.id ?: UUID.randomUUID().toString(),
                                    name = name.trim(),
                                    setsReps = setsReps.trim(),
                                    loadNote = loadNote.trim()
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
