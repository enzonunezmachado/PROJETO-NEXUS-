package com.nexus.app.data.wellness

import android.content.Context
import com.nexus.app.core.DateTimeUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.UUID

@Serializable
data class WorkoutExerciseItem(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "",
    val setsReps: String = "",
    val loadNote: String = ""
)

@Serializable
data class WorkoutDayPlan(
    /** ISO day of week: 1 = Segunda .. 7 = Domingo */
    val dayOfWeek: Int = 1,
    val title: String = "",
    val muscleGroup: String = "",
    val isRestDay: Boolean = false,
    val exercises: List<WorkoutExerciseItem> = emptyList()
)

@Serializable
data class WorkoutCompletionEntry(
    val dateIso: String = "",
    val dayTitle: String = "",
    val muscleGroup: String = "",
    val completedAtMillis: Long = System.currentTimeMillis()
)

@Serializable
data class PostponedWorkoutItem(
    val id: String = UUID.randomUUID().toString(),
    val originalDateIso: String = "",
    val targetDateIso: String = "",
    val title: String = "",
    val muscleGroup: String = "",
    val exercises: List<WorkoutExerciseItem> = emptyList(),
    val completedOnDateIso: String? = null
)

@Serializable
data class DailyHabitItem(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "",
    /** Vazio = Todos os dias; senão dias ISO (1 = Segunda .. 7 = Domingo). */
    val weekdays: List<Int> = emptyList(),
    /** Datas locais (YYYY-MM-DD) em que o hábito foi concluído. */
    val completedDatesIso: List<String> = emptyList(),
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Serializable
data class NotyrWorkoutsFile(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val workoutSplit: List<WorkoutDayPlan> = defaultWeeklyWorkoutSplit(),
    val completedWorkouts: List<WorkoutCompletionEntry> = emptyList(),
    val postponedWorkouts: List<PostponedWorkoutItem> = emptyList(),
    val postponedSourceDatesIso: List<String> = emptyList(),
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
    }
}

@Serializable
data class NotyrHabitsFile(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val habits: List<DailyHabitItem> = defaultDailyHabits(),
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
    }
}

/**
 * Estado unificado (também usado no Backup JSON com campos opcionais e retrocompatíveis).
 */
@Serializable
data class NotyrWellnessState(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val workoutSplit: List<WorkoutDayPlan> = defaultWeeklyWorkoutSplit(),
    val completedWorkouts: List<WorkoutCompletionEntry> = emptyList(),
    val postponedWorkouts: List<PostponedWorkoutItem> = emptyList(),
    val postponedSourceDatesIso: List<String> = emptyList(),
    val habits: List<DailyHabitItem> = defaultDailyHabits(),
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
    }
}

data class NotyrXpSummary(
    val totalXp: Int,
    val level: Int,
    val xpInCurrentLevel: Int,
    val xpForNextLevel: Int,
    val progressFraction: Float
)

data class TodayWorkoutView(
    val todayIso: String,
    val scheduledPlan: WorkoutDayPlan,
    val isScheduledCompletedToday: Boolean,
    val isScheduledPostponedToday: Boolean,
    val postponedTodayItemId: String?,
    val pendingCarriedOver: List<PostponedWorkoutItem>,
    val completedCarriedOverToday: List<PostponedWorkoutItem>
) {
    val allCarriedOverForToday: List<PostponedWorkoutItem>
        get() = pendingCarriedOver + completedCarriedOverToday
}

fun defaultWeeklyWorkoutSplit(): List<WorkoutDayPlan> = listOf(
    WorkoutDayPlan(
        dayOfWeek = DayOfWeek.MONDAY.value,
        title = "Treino A",
        muscleGroup = "Peito e Tríceps"
    ),
    WorkoutDayPlan(
        dayOfWeek = DayOfWeek.TUESDAY.value,
        title = "Treino B",
        muscleGroup = "Costas e Bíceps"
    ),
    WorkoutDayPlan(
        dayOfWeek = DayOfWeek.WEDNESDAY.value,
        title = "Treino C",
        muscleGroup = "Pernas Completo"
    ),
    WorkoutDayPlan(
        dayOfWeek = DayOfWeek.THURSDAY.value,
        title = "Treino D",
        muscleGroup = "Ombros e Abdômen"
    ),
    WorkoutDayPlan(
        dayOfWeek = DayOfWeek.FRIDAY.value,
        title = "Treino E",
        muscleGroup = "Full Body / Cardio"
    ),
    WorkoutDayPlan(
        dayOfWeek = DayOfWeek.SATURDAY.value,
        title = "Cardio / Mobilidade",
        muscleGroup = "Corrida ou Alongamento"
    ),
    WorkoutDayPlan(
        dayOfWeek = DayOfWeek.SUNDAY.value,
        title = "Descanso",
        muscleGroup = "Recuperação ativa",
        isRestDay = true
    )
)

fun defaultDailyHabits(): List<DailyHabitItem> = listOf(
    DailyHabitItem(
        id = "habit_default_water",
        title = "Beber 2,5L de água",
        weekdays = emptyList()
    ),
    DailyHabitItem(
        id = "habit_default_reading",
        title = "Ler 20 minutos",
        weekdays = emptyList()
    ),
    DailyHabitItem(
        id = "habit_default_plan",
        title = "Revisar plano do dia",
        weekdays = listOf(1, 2, 3, 4, 5)
    )
)

fun dayOfWeekShortPtBr(isoDay: Int): String = when (isoDay) {
    1 -> "Seg"
    2 -> "Ter"
    3 -> "Qua"
    4 -> "Qui"
    5 -> "Sex"
    6 -> "Sáb"
    7 -> "Dom"
    else -> "Dia"
}

fun dayOfWeekFullPtBr(isoDay: Int): String = when (isoDay) {
    1 -> "Segunda-feira"
    2 -> "Terça-feira"
    3 -> "Quarta-feira"
    4 -> "Quinta-feira"
    5 -> "Sexta-feira"
    6 -> "Sábado"
    7 -> "Domingo"
    else -> "Dia"
}

/**
 * Regras de domínio puras (100% testáveis em JUnit com qualquer LocalDate local):
 * - Datas sempre locais (YYYY-MM-DD)
 * - Streak justo (nunca zera enquanto o dia atual ainda está em andamento)
 * - XP determinístico e 100% reversível ao desmarcar/desfazer
 * - Adiar treino nunca sobrescreve o treino do dia seguinte
 */
object NotyrWellnessDomain {
    const val XP_PER_WORKOUT = 25
    const val XP_PER_HABIT = 10
    const val XP_PER_LEVEL = 200

    fun isHabitScheduledOn(habit: DailyHabitItem, date: LocalDate): Boolean {
        if (habit.weekdays.isEmpty()) return true
        return date.dayOfWeek.value in habit.weekdays
    }

    fun isHabitCompletedOn(habit: DailyHabitItem, date: LocalDate): Boolean {
        return date.toString() in habit.completedDatesIso
    }

    fun formatHabitScheduleLabel(weekdays: List<Int>): String {
        val clean = weekdays.filter { it in 1..7 }.distinct().sorted()
        if (clean.isEmpty() || clean.size == 7) return "Todos os dias"
        if (clean == listOf(1, 2, 3, 4, 5)) return "Seg a Sex"
        if (clean == listOf(6, 7)) return "Fins de semana"
        return clean.joinToString(" · ") { dayOfWeekShortPtBr(it) }
    }

    /**
     * Streak justo:
     * - Nunca zera enquanto `today` ainda está em andamento!
     * - Se `today` é programado e já foi marcado, soma +1 e caminha para trás.
     * - Se `today` é programado e ainda não foi marcado, começa a contar a partir do
     *   último dia programado anterior; só quebra quando um dia passado fechou sem check-in.
     */
    fun computeHabitStreak(habit: DailyHabitItem, today: LocalDate): Int {
        val completedSet = habit.completedDatesIso.toSet()
        if (completedSet.isEmpty()) return 0

        var streak = 0
        var cursor = today
        var checkedDays = 0

        // Se hoje está agendado e concluído, já conta; se hoje não foi concluído ainda, não quebra.
        if (isHabitScheduledOn(habit, today)) {
            if (today.toString() in completedSet) {
                streak++
            }
            cursor = today.minusDays(1)
        } else if (today.toString() in completedSet) {
            // Check-in extra num dia não obrigatório também soma!
            streak++
            cursor = today.minusDays(1)
        } else {
            cursor = today.minusDays(1)
        }

        while (checkedDays < 365) {
            checkedDays++
            if (isHabitScheduledOn(habit, cursor)) {
                if (cursor.toString() in completedSet) {
                    streak++
                } else {
                    break
                }
            }
            cursor = cursor.minusDays(1)
        }
        return streak
    }

    /**
     * Streak justo de treinos:
     * Conta dias consecutivos de treino (ignorando dias de descanso; nunca zera hoje em andamento).
     */
    fun computeWorkoutStreak(state: NotyrWellnessState, today: LocalDate): Int {
        val completedDates = buildSet {
            state.completedWorkouts.forEach { if (it.dateIso.isNotBlank()) add(it.dateIso) }
            state.postponedWorkouts.forEach { p ->
                p.completedOnDateIso?.takeIf { it.isNotBlank() }?.let { add(it) }
            }
        }
        if (completedDates.isEmpty()) return 0

        val splitByDay = state.workoutSplit.associateBy { it.dayOfWeek }
        var streak = 0
        var cursor = today

        if (today.toString() in completedDates) {
            streak++
        }
        cursor = today.minusDays(1)

        var checked = 0
        while (checked < 365) {
            checked++
            val dayPlan = splitByDay[cursor.dayOfWeek.value]
            val isRest = dayPlan?.isRestDay == true
            val iso = cursor.toString()
            if (iso in completedDates) {
                streak++
            } else if (!isRest) {
                break
            }
            cursor = cursor.minusDays(1)
        }
        return streak
    }

    /**
     * XP 100% reversível e imune a ganho duplicado:
     * calculado diretamente sobre os registros únicos concluídos.
     */
    fun computeXpSummary(state: NotyrWellnessState): NotyrXpSummary {
        val uniqueScheduledWorkouts = state.completedWorkouts
            .map { it.dateIso }
            .filter { it.isNotBlank() }
            .distinct()
            .size
        val completedPostponedWorkouts = state.postponedWorkouts
            .count { !it.completedOnDateIso.isNullOrBlank() }
        val uniqueHabitCheckIns = state.habits.sumOf { habit ->
            habit.completedDatesIso.filter { it.isNotBlank() }.distinct().size
        }

        val totalXp = (uniqueScheduledWorkouts + completedPostponedWorkouts) * XP_PER_WORKOUT +
            uniqueHabitCheckIns * XP_PER_HABIT
        val level = (totalXp / XP_PER_LEVEL) + 1
        val xpInLevel = totalXp % XP_PER_LEVEL
        val fraction = (xpInLevel.toFloat() / XP_PER_LEVEL.toFloat()).coerceIn(0f, 1f)

        return NotyrXpSummary(
            totalXp = totalXp,
            level = level,
            xpInCurrentLevel = xpInLevel,
            xpForNextLevel = XP_PER_LEVEL,
            progressFraction = fraction
        )
    }

    fun resolveTodayWorkoutView(state: NotyrWellnessState, today: LocalDate): TodayWorkoutView {
        val todayIso = today.toString()
        val plan = state.workoutSplit.firstOrNull { it.dayOfWeek == today.dayOfWeek.value }
            ?: defaultWeeklyWorkoutSplit().first { it.dayOfWeek == today.dayOfWeek.value }
        val isCompleted = state.completedWorkouts.any { it.dateIso == todayIso }
        val postponedTodayItem = state.postponedWorkouts.firstOrNull { it.originalDateIso == todayIso }
        val isPostponed = todayIso in state.postponedSourceDatesIso || postponedTodayItem != null

        val pendingCarriedOver = state.postponedWorkouts.filter { item ->
            item.completedOnDateIso == null &&
                item.originalDateIso != todayIso &&
                item.targetDateIso <= todayIso
        }
        val completedCarriedOverToday = state.postponedWorkouts.filter { item ->
            item.completedOnDateIso == todayIso &&
                item.originalDateIso != todayIso
        }

        return TodayWorkoutView(
            todayIso = todayIso,
            scheduledPlan = plan,
            isScheduledCompletedToday = isCompleted,
            isScheduledPostponedToday = isPostponed,
            postponedTodayItemId = postponedTodayItem?.id,
            pendingCarriedOver = pendingCarriedOver,
            completedCarriedOverToday = completedCarriedOverToday
        )
    }

    fun toggleScheduledWorkoutToday(state: NotyrWellnessState, today: LocalDate): NotyrWellnessState {
        val todayIso = today.toString()
        val alreadyDone = state.completedWorkouts.any { it.dateIso == todayIso }
        val updatedCompleted = if (alreadyDone) {
            state.completedWorkouts.filterNot { it.dateIso == todayIso }
        } else {
            val plan = state.workoutSplit.firstOrNull { it.dayOfWeek == today.dayOfWeek.value }
                ?: defaultWeeklyWorkoutSplit().first { it.dayOfWeek == today.dayOfWeek.value }
            state.completedWorkouts + WorkoutCompletionEntry(
                dateIso = todayIso,
                dayTitle = plan.title.ifBlank { "Treino do dia" },
                muscleGroup = plan.muscleGroup
            )
        }
        // Se concluir o treino de hoje depois de ter adiado, limpa o adiamento pendente dele.
        val cleanedPostponed = if (!alreadyDone) {
            state.postponedWorkouts.filterNot { it.originalDateIso == todayIso && it.completedOnDateIso == null }
        } else {
            state.postponedWorkouts
        }
        val cleanedSources = if (!alreadyDone) {
            state.postponedSourceDatesIso.filterNot { it == todayIso }
        } else {
            state.postponedSourceDatesIso
        }
        return state.copy(
            completedWorkouts = updatedCompleted,
            postponedWorkouts = cleanedPostponed,
            postponedSourceDatesIso = cleanedSources,
            updatedAtMillis = System.currentTimeMillis()
        )
    }

    /**
     * Adia o treino de hoje para amanhã SEM sobrescrever nem apagar o treino programado de amanhã.
     */
    fun postponeScheduledWorkoutToTomorrow(state: NotyrWellnessState, today: LocalDate): NotyrWellnessState {
        val todayIso = today.toString()
        val tomorrowIso = today.plusDays(1).toString()
        if (todayIso in state.postponedSourceDatesIso) return state

        val plan = state.workoutSplit.firstOrNull { it.dayOfWeek == today.dayOfWeek.value }
            ?: defaultWeeklyWorkoutSplit().first { it.dayOfWeek == today.dayOfWeek.value }
        if (plan.isRestDay) return state

        // Se já estava concluído hoje, desmarca para não duplicar XP ao adiar.
        val withoutTodayDone = state.completedWorkouts.filterNot { it.dateIso == todayIso }
        val newPending = PostponedWorkoutItem(
            originalDateIso = todayIso,
            targetDateIso = tomorrowIso,
            title = plan.title.ifBlank { "Treino adiado" },
            muscleGroup = plan.muscleGroup,
            exercises = plan.exercises
        )
        return state.copy(
            completedWorkouts = withoutTodayDone,
            postponedWorkouts = state.postponedWorkouts.filterNot { it.originalDateIso == todayIso } + newPending,
            postponedSourceDatesIso = (state.postponedSourceDatesIso + todayIso).distinct(),
            updatedAtMillis = System.currentTimeMillis()
        )
    }

    fun undoPostponeScheduledWorkoutToday(state: NotyrWellnessState, today: LocalDate): NotyrWellnessState {
        val todayIso = today.toString()
        return state.copy(
            postponedWorkouts = state.postponedWorkouts.filterNot { it.originalDateIso == todayIso },
            postponedSourceDatesIso = state.postponedSourceDatesIso.filterNot { it == todayIso },
            updatedAtMillis = System.currentTimeMillis()
        )
    }

    fun togglePostponedWorkoutCompletion(
        state: NotyrWellnessState,
        postponedId: String,
        today: LocalDate
    ): NotyrWellnessState {
        val todayIso = today.toString()
        val updated = state.postponedWorkouts.map { item ->
            if (item.id == postponedId) {
                if (item.completedOnDateIso != null) {
                    item.copy(completedOnDateIso = null)
                } else {
                    item.copy(completedOnDateIso = todayIso)
                }
            } else {
                item
            }
        }
        return state.copy(
            postponedWorkouts = updated,
            updatedAtMillis = System.currentTimeMillis()
        )
    }

    fun dismissPostponedWorkout(state: NotyrWellnessState, postponedId: String): NotyrWellnessState {
        return state.copy(
            postponedWorkouts = state.postponedWorkouts.filterNot { it.id == postponedId },
            updatedAtMillis = System.currentTimeMillis()
        )
    }

    fun toggleHabitCheckIn(state: NotyrWellnessState, habitId: String, date: LocalDate): NotyrWellnessState {
        val dateIso = date.toString()
        val updatedHabits = state.habits.map { habit ->
            if (habit.id == habitId) {
                val updatedDates = if (dateIso in habit.completedDatesIso) {
                    habit.completedDatesIso.filterNot { it == dateIso }
                } else {
                    (habit.completedDatesIso + dateIso).distinct().sorted()
                }
                habit.copy(completedDatesIso = updatedDates)
            } else {
                habit
            }
        }
        return state.copy(
            habits = updatedHabits,
            updatedAtMillis = System.currentTimeMillis()
        )
    }
}

/**
 * Contrato desacoplado de persistência de Treino e Hábitos.
 * Hoje salvo em JSON local atômico; se no futuro migrar para Room, a UI permanece intocada.
 */
interface NotyrWellnessRepository {
    fun loadState(): NotyrWellnessState
    fun saveState(state: NotyrWellnessState)
}

class AtomicFileNotyrWellnessRepository(
    private val storageDir: File
) : NotyrWellnessRepository {
    private val workoutsFile = File(storageDir, WORKOUTS_FILE_NAME)
    private val habitsFile = File(storageDir, HABITS_FILE_NAME)
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = false
    }

    override fun loadState(): NotyrWellnessState {
        ensureDir()
        val workouts = readJsonOrNull<NotyrWorkoutsFile>(workoutsFile)
        val habits = readJsonOrNull<NotyrHabitsFile>(habitsFile)

        if (workouts == null && habits == null) {
            return NotyrWellnessState()
        }
        val normalizedSplit = ensureAllSevenDays(workouts?.workoutSplit ?: defaultWeeklyWorkoutSplit())
        return NotyrWellnessState(
            schemaVersion = NotyrWellnessState.CURRENT_SCHEMA_VERSION,
            workoutSplit = normalizedSplit,
            completedWorkouts = workouts?.completedWorkouts ?: emptyList(),
            postponedWorkouts = workouts?.postponedWorkouts ?: emptyList(),
            postponedSourceDatesIso = workouts?.postponedSourceDatesIso ?: emptyList(),
            habits = habits?.habits ?: defaultDailyHabits(),
            updatedAtMillis = maxOf(workouts?.updatedAtMillis ?: 0L, habits?.updatedAtMillis ?: 0L)
                .takeIf { it > 0L } ?: System.currentTimeMillis()
        )
    }

    override fun saveState(state: NotyrWellnessState) {
        ensureDir()
        val now = state.updatedAtMillis.takeIf { it > 0L } ?: System.currentTimeMillis()
        val workoutsPayload = NotyrWorkoutsFile(
            schemaVersion = NotyrWorkoutsFile.CURRENT_SCHEMA_VERSION,
            workoutSplit = ensureAllSevenDays(state.workoutSplit),
            completedWorkouts = state.completedWorkouts,
            postponedWorkouts = state.postponedWorkouts,
            postponedSourceDatesIso = state.postponedSourceDatesIso,
            updatedAtMillis = now
        )
        val habitsPayload = NotyrHabitsFile(
            schemaVersion = NotyrHabitsFile.CURRENT_SCHEMA_VERSION,
            habits = state.habits,
            updatedAtMillis = now
        )
        writeAtomically(workoutsFile, json.encodeToString(workoutsPayload))
        writeAtomically(habitsFile, json.encodeToString(habitsPayload))
    }

    private fun ensureDir() {
        if (!storageDir.exists()) {
            storageDir.mkdirs()
        }
    }

    private inline fun <reified T> readJsonOrNull(file: File): T? {
        if (!file.exists()) return null
        return runCatching {
            json.decodeFromString<T>(file.readText())
        }.getOrNull()
    }

    /**
     * Escrita atômica: grava integralmente em arquivo temporário e renomeia para o oficial,
     * evitando JSON corrompido em caso de encerramento abrupto do processo.
     */
    private fun writeAtomically(target: File, content: String) {
        val tmp = File(storageDir, "${target.name}.tmp")
        tmp.writeText(content)
        if (!tmp.renameTo(target)) {
            target.writeText(content)
            runCatching { tmp.delete() }
        }
    }

    private fun ensureAllSevenDays(split: List<WorkoutDayPlan>): List<WorkoutDayPlan> {
        val defaults = defaultWeeklyWorkoutSplit().associateBy { it.dayOfWeek }
        val byDay = split.associateBy { it.dayOfWeek }
        return (1..7).map { day -> byDay[day] ?: defaults.getValue(day) }
    }

    companion object {
        const val STORAGE_DIR_NAME = "notyr_wellness"
        const val WORKOUTS_FILE_NAME = "notyr_workouts_v1.json"
        const val HABITS_FILE_NAME = "notyr_habits_v1.json"
    }
}

/**
 * Facade reativa (StateFlow) para UI, Backup e NOTYR IA.
 * Toda persistência é delegada ao `NotyrWellnessRepository`.
 */
object NotyrWellnessStore {
    private val lock = Any()
    private var repository: NotyrWellnessRepository? = null
    private val _state = MutableStateFlow(NotyrWellnessState())
    val state: StateFlow<NotyrWellnessState> = _state.asStateFlow()

    fun init(context: Context) {
        synchronized(lock) {
            if (repository != null) return
            val dir = File(context.applicationContext.filesDir, AtomicFileNotyrWellnessRepository.STORAGE_DIR_NAME)
            val repo = AtomicFileNotyrWellnessRepository(dir)
            repository = repo
            _state.value = repo.loadState()
        }
    }

    internal fun initWithRepository(customRepository: NotyrWellnessRepository) {
        synchronized(lock) {
            repository = customRepository
            _state.value = customRepository.loadState()
        }
    }

    private fun updateAndPersist(transform: (NotyrWellnessState) -> NotyrWellnessState) {
        synchronized(lock) {
            val next = transform(_state.value)
            _state.value = next
            runCatching { repository?.saveState(next) }
        }
    }

    fun toggleScheduledWorkoutToday(today: LocalDate = DateTimeUtils.todayLocalDate()) {
        updateAndPersist { NotyrWellnessDomain.toggleScheduledWorkoutToday(it, today) }
    }

    fun postponeScheduledWorkoutToTomorrow(today: LocalDate = DateTimeUtils.todayLocalDate()) {
        updateAndPersist { NotyrWellnessDomain.postponeScheduledWorkoutToTomorrow(it, today) }
    }

    fun undoPostponeScheduledWorkoutToday(today: LocalDate = DateTimeUtils.todayLocalDate()) {
        updateAndPersist { NotyrWellnessDomain.undoPostponeScheduledWorkoutToday(it, today) }
    }

    fun togglePostponedWorkoutCompletion(postponedId: String, today: LocalDate = DateTimeUtils.todayLocalDate()) {
        updateAndPersist { NotyrWellnessDomain.togglePostponedWorkoutCompletion(it, postponedId, today) }
    }

    fun dismissPostponedWorkout(postponedId: String) {
        updateAndPersist { NotyrWellnessDomain.dismissPostponedWorkout(it, postponedId) }
    }

    fun updateWorkoutDayPlan(updatedDay: WorkoutDayPlan) {
        updateAndPersist { current ->
            val nextSplit = (1..7).map { day ->
                if (day == updatedDay.dayOfWeek) {
                    updatedDay
                } else {
                    current.workoutSplit.firstOrNull { it.dayOfWeek == day }
                        ?: defaultWeeklyWorkoutSplit().first { it.dayOfWeek == day }
                }
            }
            current.copy(
                workoutSplit = nextSplit,
                updatedAtMillis = System.currentTimeMillis()
            )
        }
    }

    fun toggleHabitCheckIn(habitId: String, today: LocalDate = DateTimeUtils.todayLocalDate()) {
        updateAndPersist { NotyrWellnessDomain.toggleHabitCheckIn(it, habitId, today) }
    }

    fun upsertHabit(habit: DailyHabitItem) {
        val cleanTitle = habit.title.trim()
        if (cleanTitle.isEmpty()) return
        val cleanWeekdays = habit.weekdays.filter { it in 1..7 }.distinct().sorted()
        val normalized = habit.copy(
            title = cleanTitle,
            weekdays = if (cleanWeekdays.size == 7) emptyList() else cleanWeekdays
        )
        updateAndPersist { current ->
            val exists = current.habits.any { it.id == normalized.id }
            val nextHabits = if (exists) {
                current.habits.map { if (it.id == normalized.id) normalized else it }
            } else {
                current.habits + normalized
            }
            current.copy(
                habits = nextHabits,
                updatedAtMillis = System.currentTimeMillis()
            )
        }
    }

    fun deleteHabit(habitId: String) {
        updateAndPersist { current ->
            current.copy(
                habits = current.habits.filterNot { it.id == habitId },
                updatedAtMillis = System.currentTimeMillis()
            )
        }
    }

    fun snapshotForBackup(): NotyrWellnessState = _state.value

    fun replaceStateFromBackup(backup: NotyrWellnessState) {
        updateAndPersist {
            backup.copy(
                schemaVersion = NotyrWellnessState.CURRENT_SCHEMA_VERSION,
                updatedAtMillis = System.currentTimeMillis()
            )
        }
    }

    fun mergeStateFromBackup(backup: NotyrWellnessState) {
        updateAndPersist { current ->
            val mergedWorkouts = (current.completedWorkouts + backup.completedWorkouts)
                .distinctBy { it.dateIso }
                .sortedBy { it.dateIso }

            val mergedPostponedById = current.postponedWorkouts.associateBy { it.id }.toMutableMap()
            backup.postponedWorkouts.forEach { incoming ->
                val existing = mergedPostponedById[incoming.id]
                if (existing == null || (existing.completedOnDateIso == null && incoming.completedOnDateIso != null)) {
                    mergedPostponedById[incoming.id] = incoming
                }
            }

            val mergedHabitsById = current.habits.associateBy { it.id }.toMutableMap()
            backup.habits.forEach { incoming ->
                val existing = mergedHabitsById[incoming.id]
                if (existing == null) {
                    mergedHabitsById[incoming.id] = incoming
                } else {
                    val combinedDates = (existing.completedDatesIso + incoming.completedDatesIso).distinct().sorted()
                    mergedHabitsById[incoming.id] = existing.copy(completedDatesIso = combinedDates)
                }
            }

            val mergedSplit = if (backup.workoutSplit.size == 7 && current.workoutSplit == defaultWeeklyWorkoutSplit()) {
                backup.workoutSplit
            } else {
                current.workoutSplit
            }

            current.copy(
                workoutSplit = mergedSplit,
                completedWorkouts = mergedWorkouts,
                postponedWorkouts = mergedPostponedById.values.toList(),
                postponedSourceDatesIso = (current.postponedSourceDatesIso + backup.postponedSourceDatesIso).distinct(),
                habits = mergedHabitsById.values.toList(),
                updatedAtMillis = System.currentTimeMillis()
            )
        }
    }
}
