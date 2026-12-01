package com.nexus.app

import com.nexus.app.ui.components.EventAmbientGlowExtractor
import com.nexus.app.ui.screens.dedupeByIdExcluding
import com.nexus.app.ui.theme.AmbientGlowIntensity
import com.nexus.app.ui.theme.DashboardToneMode
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

class NexusVisualAndBackupTest {

    @Test
    fun ambientGlowFallback_adaptsColorsByEventTheme() {
        val beach = EventAmbientGlowExtractor.fallbackPaletteForEvent("Viagem à Praia Grande")
        val snow = EventAmbientGlowExtractor.fallbackPaletteForEvent("Bariloche Neve 2026")
        val show = EventAmbientGlowExtractor.fallbackPaletteForEvent("Show Rock Festival")
        val defaultPal = EventAmbientGlowExtractor.fallbackPaletteForEvent("Reunião Semanal")

        assertNotEquals(beach.primary, show.primary)
        assertNotEquals(snow.primary, show.primary)
        assertNotEquals(beach.primary, defaultPal.primary)

        val mono = EventAmbientGlowExtractor.desaturateForMonochrome(show.primary)
        assertTrue(kotlin.math.abs(mono.red - mono.green) < 0.05f)
    }

    @Test
    fun visualPreferenceEnums_exposeExpectedLabelsAndMultipliers() {
        assertEquals(3, AmbientGlowIntensity.entries.size)
        assertTrue(AmbientGlowIntensity.SUBTLE.alphaMultiplier < AmbientGlowIntensity.BALANCED.alphaMultiplier)
        assertTrue(AmbientGlowIntensity.BALANCED.alphaMultiplier < AmbientGlowIntensity.VIVID.alphaMultiplier)

        assertEquals(2, DashboardToneMode.entries.size)
    }

    @Test
    fun dedupeByIdExcluding_removesOverdueDuplicatesFromTodayPriorities() {
        val overdueIds = setOf("t1", "t2")
        val priorities = listOf("t1", "t3", "t2", "t4")

        val result = dedupeByIdExcluding(priorities, overdueIds) { it }

        assertEquals(listOf("t3", "t4"), result)
    }

    @Test
    fun testBackupGabriel_hasRealisticDatesStatusesAndCoherentSubtasks() {
        val candidatePaths = listOf(
            File("test-backups/NEXUS_TESTE_GABRIEL_UNIVERSITARIO.json"),
            File("../test-backups/NEXUS_TESTE_GABRIEL_UNIVERSITARIO.json")
        )
        val backupFile = candidatePaths.firstOrNull { it.exists() } ?: return
        val root = Json.parseToJsonElement(backupFile.readText()).jsonObject

        val exportedAt = root["exportedAt"]?.jsonPrimitive?.content.orEmpty()
        assertTrue("exportedAt deve estar em 2026-12", exportedAt.startsWith("2026-12-"))

        val tasks = root["tasks"]?.jsonArray.orEmpty().map { it.jsonObject }
        val subtasks = root["subtasks"]?.jsonArray.orEmpty().map { it.jsonObject }
        assertTrue(tasks.isNotEmpty())

        val refDate = LocalDate.of(2026, 12, 1)
        val overdueTasks = tasks.count { task ->
            val st = task["status"]?.jsonPrimitive?.content
            val due = task["dueAt"]?.jsonPrimitive?.longOrNull
            if (due == null || st == "COMPLETED" || st == "CANCELLED") {
                false
            } else {
                Instant.ofEpochMilli(due).atZone(ZoneOffset.UTC).toLocalDate().isBefore(refDate)
            }
        }
        assertTrue("Backup não deve ter excesso de atrasos: $overdueTasks", overdueTasks <= 2)

        val completedTaskIds = tasks
            .filter { it["status"]?.jsonPrimitive?.content == "COMPLETED" }
            .mapNotNull { it["id"]?.jsonPrimitive?.content }
            .toSet()
        assertTrue(completedTaskIds.isNotEmpty())

        subtasks.forEach { sub ->
            val parentId = sub["taskId"]?.jsonPrimitive?.content
            if (parentId in completedTaskIds) {
                assertEquals(
                    "Subtarefa de tarefa COMPLETED deve estar concluída",
                    true,
                    sub["isCompleted"]?.jsonPrimitive?.booleanOrNull
                )
            }
        }
    }
}
