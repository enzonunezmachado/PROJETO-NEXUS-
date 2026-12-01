package com.nexus.app

import com.nexus.app.data.backup.EventBackupDto
import com.nexus.app.data.db.NexusDatabase
import com.nexus.app.data.db.NexusMigrations
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EventCoverBackupUnitTests {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun legacyEventBackupJsonDeserializesWithSafeCoverDefaults() {
        val legacyJson = """
            {
              "id": "ev-legacy-1",
              "name": "Kickoff Hackathon",
              "startAt": 1733351400000,
              "endAt": 1733356800000
            }
        """.trimIndent()

        val dto = json.decodeFromString<EventBackupDto>(legacyJson)
        assertEquals("ev-legacy-1", dto.id)
        assertEquals("Kickoff Hackathon", dto.name)
        assertNull(dto.coverUri)
        assertTrue(dto.coverTintMonochrome)
    }

    @Test
    fun eventBackupDtoPreservesCoverUriAndMonochromeFlagOnRoundtrip() {
        val original = EventBackupDto(
            id = "ev-cover-1",
            name = "Viagem na Praia",
            startAt = 1734000000000,
            endAt = 1734172800000,
            coverUri = "/data/user/0/com.nexus.app/files/event_covers/beach.jpg",
            coverTintMonochrome = false
        )

        val encoded = json.encodeToString(original)
        val decoded = json.decodeFromString<EventBackupDto>(encoded)
        assertEquals(original.coverUri, decoded.coverUri)
        assertFalse(decoded.coverTintMonochrome)
    }

    @Test
    fun databaseVersionIs9WithMigration8To9Registered() {
        assertEquals(9, NexusDatabase.DATABASE_VERSION)
        assertTrue(
            NexusMigrations.ALL_MIGRATIONS.any { it.startVersion == 8 && it.endVersion == 9 }
        )
    }
}
