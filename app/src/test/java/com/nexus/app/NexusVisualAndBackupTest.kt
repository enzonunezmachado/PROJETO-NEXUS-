package com.nexus.app

import com.nexus.app.ui.components.EventAmbientGlowExtractor
import com.nexus.app.ui.screens.home.dedupeByIdExcluding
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
    fun ambientGlowExtractor_darkBackgroundWithCentralGoldenTree_projectsWarmAtmosphereWithoutMudOrNeon() {
        val w = 32
        val h = 32
        val darkNight = 0xFF0E0E10.toInt()
        val pixels = IntArray(w * h) { darkNight }
        for (y in 7 until 25) {
            for (x in 11 until 21) {
                pixels[y * w + x] = 0xFFFFC83D.toInt()
            }
        }

        val p = EventAmbientGlowExtractor.extractFromArgbPixels(pixels, w, h, "Evento")

        // Deve extrair o dourado quente (não o fundo preto) em toda a atmosfera ao redor
        assertTrue("primary deve ser dourado quente", p.primary.red > p.primary.blue + 0.22f)
        assertTrue("secondary também recebe o dourado central", p.secondary.red > p.secondary.blue + 0.22f)
        assertTrue("não deve escurecer em lama", p.primary.red >= 0.62f)

        // Sem aspecto neon: saturação controlada (<= 0.75f) e brilho contido (<= 0.86f)
        val maxC = maxOf(p.primary.red, p.primary.green, p.primary.blue)
        val minC = minOf(p.primary.red, p.primary.green, p.primary.blue)
        val sat = if (maxC > 0f) (maxC - minC) / maxC else 0f
        assertTrue("saturação elegante sem neon: $sat", sat <= 0.75f)
        assertTrue("brilho atmosférico sem estourar: $maxC", maxC <= 0.86f)
        assertTrue("cena escura recebe presença ambiental suave", p.ambientPresence > 1.05f)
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

        assertTrue("primary deve ser amarelo/dourado", p.primary.red > p.primary.blue + 0.20f)
        assertTrue("secondary deve ser azul/frio", p.secondary.blue > p.secondary.red + 0.20f)
        assertTrue("luminosidade atmosférica calibrada", maxOf(p.primary.red, p.primary.green) in 0.64f..0.86f)
        assertTrue("cena escura recebe compensação suave", p.ambientPresence > 1.05f)
    }

    @Test
    fun ambientGlowExtractor_coldImage_projectsCoolAtmosphereWithoutNeon() {
        val pixels = IntArray(24 * 24) { 0xFF0F4BC8.toInt() }
        val p = EventAmbientGlowExtractor.extractFromArgbPixels(pixels, 24, 24, "Hackathon")

        assertTrue("predominância fria azul", p.primary.blue > p.primary.red + 0.25f)
        val maxC = maxOf(p.primary.red, p.primary.green, p.primary.blue)
        val minC = minOf(p.primary.red, p.primary.green, p.primary.blue)
        val sat = (maxC - minC) / maxC
        assertTrue("sem saturação neon", sat <= 0.75f)
    }

    @Test
    fun ambientGlowExtractor_fullyGrayDarkImage_usesLiftedNeutralNotMud() {
        val pixels = IntArray(16 * 16) { 0xFF404040.toInt() }
        val p = EventAmbientGlowExtractor.extractFromArgbPixels(pixels, 16, 16, "Reunião")
        assertTrue(p.primary.red in 0.60f..0.82f)
    }

    @Test
    fun dedupeByIdExcluding_removesOverdueDuplicatesFromTodayPriorities() {
        val overdueIds = setOf("t1", "t2")
        val priorities = listOf("t1", "t3", "t2", "t4")

        val result = dedupeByIdExcluding(priorities, overdueIds) { it }

        assertEquals(listOf("t3", "t4"), result)
    }

    @Test
    fun dedupeByIdExcluding_removesNextAppointmentFromTodayAgendaSection() {
        val nextId = setOf("appt-1")
        val todayAppts = listOf("appt-1", "appt-2", "appt-3")

        val remaining = dedupeByIdExcluding(todayAppts, nextId) { it }

        assertEquals(listOf("appt-2", "appt-3"), remaining)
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
