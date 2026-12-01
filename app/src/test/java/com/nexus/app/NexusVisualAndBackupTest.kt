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
        assertEquals(4, AmbientGlowIntensity.entries.size)
        assertTrue(AmbientGlowIntensity.SUBTLE.alphaMultiplier < AmbientGlowIntensity.BALANCED.alphaMultiplier)
        assertTrue(AmbientGlowIntensity.BALANCED.alphaMultiplier < AmbientGlowIntensity.VIVID.alphaMultiplier)
        assertTrue(AmbientGlowIntensity.VIVID.alphaMultiplier < AmbientGlowIntensity.INTENSE.alphaMultiplier)
        assertEquals(AmbientGlowIntensity.INTENSE, AmbientGlowIntensity.closestTo(2.1f))
        assertEquals(AmbientGlowIntensity.valueOf("VIVID"), AmbientGlowIntensity.VIVID)

        assertEquals(2, DashboardToneMode.entries.size)
    }

    @Test
    fun ambientGlowExtractor_darkSceneWithYellowLeftAndBlueRight_projectsEachSide() {
        val w = 32
        val h = 32
        val dark = 0xFF14110F.toInt()
        val pixels = IntArray(w * h) { dark }
        for (y in 6 until 26) for (x in 2 until 9) pixels[y * w + x] = 0xFFFFC21A.toInt()
        for (y in 4 until 22) for (x in 24 until 30) pixels[y * w + x] = 0xFF18C8FF.toInt()

        val p = EventAmbientGlowExtractor.extractFromArgbPixels(pixels, w, h, "Workshop")

        assertTrue("primary deve ser amarelo/quente", p.primary.red > p.primary.blue + 0.3f)
        assertTrue("secondary deve ser azul/ciano", p.secondary.blue > p.secondary.red + 0.3f)
        assertTrue("brilho emissivo", maxOf(p.primary.red, p.primary.green) >= 0.85f)
        assertTrue("cena escura recebe compensação", p.sceneBoost > 1.1f)
    }

    @Test
    fun ambientGlowExtractor_fullyGrayDarkImage_usesLiftedNeutralNotMud() {
        val pixels = IntArray(16 * 16) { 0xFF404040.toInt() }
        val p = EventAmbientGlowExtractor.extractFromArgbPixels(pixels, 16, 16, "Reunião")
        assertTrue(p.primary.red >= 0.65f)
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
