package com.nexus.app

import com.nexus.app.data.backup.BackupValidationResult
import com.nexus.app.data.backup.NexusBackupPayload
import com.nexus.app.data.backup.validateAndParseBackup
import com.nexus.app.data.crm.NotyrCrmLead
import com.nexus.app.data.crm.NotyrCrmSheetTab
import com.nexus.app.data.crm.NotyrCrmState
import com.nexus.app.data.crm.NotyrCrmStore
import com.nexus.app.data.events.NotyrEventBudgetDraft
import com.nexus.app.data.events.NotyrEventBudgetStore
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NotyrTabsAndBackupUnitTests {

    private val tolerantJson = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        coerceInputValues = true
    }

    @Test
    fun `round-trips CRM state with saved tabs and event budgets through backup validator`() {
        val payload = NexusBackupPayload(
            formatVersion = NexusBackupPayload.CURRENT_FORMAT_VERSION,
            appVersion = "1.0-test",
            exportedAt = "2026-12-19T18:00:00Z",
            notyrCrmState = NotyrCrmState(
                leads = listOf(
                    NotyrCrmLead(
                        id = "lead_1",
                        name = "Lucas Almeida",
                        company = "SGS Studio",
                        phone = "(11) 99999-1234",
                        status = "Proposta"
                    )
                ),
                spreadsheetUrl = "https://docs.google.com/spreadsheets/d/1AbCdEfGhIjKlMnOpQrStUvWxYz0123456/edit#gid=0",
                spreadsheetGid = "0",
                savedTabs = listOf(
                    NotyrCrmSheetTab(label = "Leads SP", gid = "0"),
                    NotyrCrmSheetTab(label = "Sites SGS", gid = "987654")
                )
            ),
            notyrEventBudgets = mapOf(
                "ev_1" to NotyrEventBudgetDraft(plannedBudgetCents = 45000L, notes = "Ingresso + Uber")
            )
        )

        val rawJson = tolerantJson.encodeToString(payload)
        val validation = validateAndParseBackup(rawJson, tolerantJson)

        assertTrue(validation is BackupValidationResult.Valid)
        val valid = validation as BackupValidationResult.Valid
        assertNull(valid.preview.compatibilityNotice)
        assertEquals(1, valid.preview.payload.notyrCrmState?.leads?.size)
        assertEquals(2, valid.preview.payload.notyrCrmState?.savedTabs?.size)
        assertEquals(45000L, valid.preview.payload.notyrEventBudgets["ev_1"]?.plannedBudgetCents)
    }

    @Test
    fun `merges backup CRM leads and event budgets without overwriting existing local items`() {
        NotyrCrmStore.replaceStateFromBackup(
            NotyrCrmState(
                leads = listOf(NotyrCrmLead(id = "l1", name = "Local Name", status = "Em contato")),
                savedTabs = listOf(NotyrCrmSheetTab(label = "Local Tab", gid = "0"))
            )
        )
        NotyrCrmStore.mergeStateFromBackup(
            NotyrCrmState(
                leads = listOf(
                    NotyrCrmLead(id = "l1", name = "Old Backup Name", status = "Novo"),
                    NotyrCrmLead(id = "l2", name = "Imported Lead", status = "Proposta")
                ),
                spreadsheetUrl = "https://docs.google.com/spreadsheets/d/1AbCdEfGhIjKlMnOpQrStUvWxYz0123456/edit",
                savedTabs = listOf(
                    NotyrCrmSheetTab(label = "Local Tab Dup", gid = "0"),
                    NotyrCrmSheetTab(label = "Sites SGS", gid = "12345")
                )
            )
        )

        val mergedCrm = NotyrCrmStore.state.value
        assertEquals(2, mergedCrm.leads.size)
        assertEquals("Local Name", mergedCrm.leads.first { it.id == "l1" }.name)
        assertEquals("Imported Lead", mergedCrm.leads.first { it.id == "l2" }.name)
        assertEquals(2, mergedCrm.savedTabs.size)
        assertTrue(mergedCrm.spreadsheetUrl.isNotBlank())

        NotyrEventBudgetStore.replaceAllFromBackup(
            mapOf("ev_1" to NotyrEventBudgetDraft(plannedBudgetCents = 50000L, notes = "Local"))
        )
        NotyrEventBudgetStore.mergeAllFromBackup(
            mapOf(
                "ev_1" to NotyrEventBudgetDraft(plannedBudgetCents = 10000L, notes = "Backup"),
                "ev_2" to NotyrEventBudgetDraft(plannedBudgetCents = 80000L, notes = "Novo evento")
            )
        )

        val mergedBudgets = NotyrEventBudgetStore.budgets.value
        assertEquals(50000L, mergedBudgets["ev_1"]?.plannedBudgetCents)
        assertEquals(80000L, mergedBudgets["ev_2"]?.plannedBudgetCents)

        // Reset in-memory singletons cleanly after test
        NotyrCrmStore.replaceStateFromBackup(NotyrCrmState())
        NotyrEventBudgetStore.replaceAllFromBackup(emptyMap())
    }
}
