package com.nexus.app

import com.nexus.app.data.backup.NexusBackupPayload
import com.nexus.app.data.wellness.AtomicFileNotyrWellnessRepository
import com.nexus.app.data.wellness.DailyHabitItem
import com.nexus.app.data.wellness.NotyrWellnessDomain
import com.nexus.app.data.wellness.NotyrWellnessState
import com.nexus.app.data.wellness.WorkoutExerciseItem
import com.nexus.app.data.wellness.defaultWeeklyWorkoutSplit
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.time.DayOfWeek
import java.time.LocalDate

class NotyrWellnessUnitTests {

    @Test
    fun postponeWorkout_doesNotOverwriteTomorrowsScheduledWorkout() {
        val monday = LocalDate.of(2026, 6, 8) // Monday
        val tuesday = monday.plusDays(1) // Tuesday
        val initial = NotyrWellnessState()

        val afterPostpone = NotyrWellnessDomain.postponeScheduledWorkoutToTomorrow(initial, today = monday)
        val mondayView = NotyrWellnessDomain.resolveTodayWorkoutView(afterPostpone, today = monday)
        assertTrue(mondayView.isScheduledPostponedToday)
        assertFalse(mondayView.isScheduledCompletedToday)

        val tuesdayView = NotyrWellnessDomain.resolveTodayWorkoutView(afterPostpone, today = tuesday)
        // Treino de terça continua intacto!
        assertEquals("Treino B", tuesdayView.scheduledPlan.title)
        // E o treino adiado de segunda aparece como pendência paralela!
        assertEquals(1, tuesdayView.pendingCarriedOver.size)
        assertEquals("Treino A", tuesdayView.pendingCarriedOver.first().title)

        // Pode concluir o treino adiado E o treino de terça independentemente
        val carriedId = tuesdayView.pendingCarriedOver.first().id
        val bothDone = NotyrWellnessDomain.toggleScheduledWorkoutToday(
            NotyrWellnessDomain.togglePostponedWorkoutCompletion(afterPostpone, carriedId, today = tuesday),
            today = tuesday
        )
        val xp = NotyrWellnessDomain.computeXpSummary(bothDone)
        assertEquals(NotyrWellnessDomain.XP_PER_WORKOUT * 2, xp.totalXp)
    }

    @Test
    fun habitStreak_isFairAndDoesNotBreakWhileTodayIsInProgress() {
        // Mon, Wed, Fri habit; today is Friday (2026-06-12) and Friday is NOT checked in yet
        val friday = LocalDate.of(2026, 6, 12)
        assertEquals(DayOfWeek.FRIDAY, friday.dayOfWeek)
        val habit = DailyHabitItem(
            id = "h1",
            title = "Estudar inglês",
            weekdays = listOf(1, 3, 5), // Seg, Qua, Sex
            completedDatesIso = listOf("2026-06-08", "2026-06-10") // Seg e Qua feitos
        )

        // Sexta ainda em andamento -> streak mantém 2!
        assertEquals(2, NotyrWellnessDomain.computeHabitStreak(habit, today = friday))

        // Ao marcar sexta -> sobe para 3!
        val withFriday = habit.copy(completedDatesIso = habit.completedDatesIso + "2026-06-12")
        assertEquals(3, NotyrWellnessDomain.computeHabitStreak(withFriday, today = friday))

        // Se chegou segunda-feira seguinte (2026-06-15) sem ter feito sexta -> quebra para 0
        val nextMonday = LocalDate.of(2026, 6, 15)
        assertEquals(0, NotyrWellnessDomain.computeHabitStreak(habit, today = nextMonday))
    }

    @Test
    fun xpIsStrictlyReversibleWhenUndoingWorkoutOrHabit() {
        val today = LocalDate.of(2026, 6, 10)
        val base = NotyrWellnessState()
        assertEquals(0, NotyrWellnessDomain.computeXpSummary(base).totalXp)

        val afterWorkout = NotyrWellnessDomain.toggleScheduledWorkoutToday(base, today)
        assertEquals(NotyrWellnessDomain.XP_PER_WORKOUT, NotyrWellnessDomain.computeXpSummary(afterWorkout).totalXp)

        val firstHabitId = afterWorkout.habits.first().id
        val afterHabit = NotyrWellnessDomain.toggleHabitCheckIn(afterWorkout, firstHabitId, today)
        assertEquals(
            NotyrWellnessDomain.XP_PER_WORKOUT + NotyrWellnessDomain.XP_PER_HABIT,
            NotyrWellnessDomain.computeXpSummary(afterHabit).totalXp
        )

        // Desmarca ambos -> volta exatamente para 0 XP
        val undoneHabit = NotyrWellnessDomain.toggleHabitCheckIn(afterHabit, firstHabitId, today)
        val undoneBoth = NotyrWellnessDomain.toggleScheduledWorkoutToday(undoneHabit, today)
        assertEquals(0, NotyrWellnessDomain.computeXpSummary(undoneBoth).totalXp)
    }

    @Test
    fun atomicFileRepository_persistsAndReloadsWorkoutsExercisesAndHabits() {
        val tempDir: File = Files.createTempDirectory("notyr_wellness_test").toFile()
        try {
            val repo = AtomicFileNotyrWellnessRepository(tempDir)
            val customSplit = defaultWeeklyWorkoutSplit().map { day ->
                if (day.dayOfWeek == 1) {
                    day.copy(
                        exercises = listOf(
                            WorkoutExerciseItem(
                                id = "ex1",
                                name = "Supino reto",
                                setsReps = "4x10",
                                loadNote = "40kg"
                            )
                        )
                    )
                } else {
                    day
                }
            }
            val savedState = NotyrWellnessState(
                workoutSplit = customSplit,
                habits = listOf(
                    DailyHabitItem(
                        id = "hab1",
                        title = "Meditar 10min",
                        weekdays = listOf(1, 2, 3, 4, 5),
                        completedDatesIso = listOf("2026-06-10")
                    )
                )
            )
            repo.saveState(savedState)

            assertTrue(File(tempDir, AtomicFileNotyrWellnessRepository.WORKOUTS_FILE_NAME).exists())
            assertTrue(File(tempDir, AtomicFileNotyrWellnessRepository.HABITS_FILE_NAME).exists())

            val reloaded = repo.loadState()
            assertEquals(1, reloaded.schemaVersion)
            assertEquals("Supino reto", reloaded.workoutSplit.first { it.dayOfWeek == 1 }.exercises.first().name)
            assertEquals("Meditar 10min", reloaded.habits.first().title)
            assertEquals(listOf("2026-06-10"), reloaded.habits.first().completedDatesIso)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun backupPayload_remainsBackwardCompatibleWithLegacyBackupsWithoutWellness() {
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        val legacyJson = """{"formatVersion":9,"appVersion":"2.0","exportedAt":"2026-05-01T10:00:00Z"}"""
        val decodedLegacy = json.decodeFromString<NexusBackupPayload>(legacyJson)
        assertNull(decodedLegacy.notyrWellnessState)

        val withWellness = NexusBackupPayload(
            notyrWellnessState = NotyrWellnessState(
                habits = listOf(DailyHabitItem(id = "h_bk", title = "Ler 15min"))
            )
        )
        val encoded = json.encodeToString(withWellness)
        val decodedModern = json.decodeFromString<NexusBackupPayload>(encoded)
        assertEquals("Ler 15min", decodedModern.notyrWellnessState?.habits?.first()?.title)
    }
}
