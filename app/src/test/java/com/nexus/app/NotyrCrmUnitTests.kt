package com.nexus.app

import com.nexus.app.data.crm.NotyrPhoneLinks
import com.nexus.app.data.crm.NotyrSheetsCsvParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NotyrCrmUnitTests {

    @Test
    fun `normalizes Brazilian mobile phones and builds WhatsApp and native dialer URIs`() {
        assertEquals("5511987654321", NotyrPhoneLinks.normalizeDigits("(11) 98765-4321"))
        assertEquals("5511987654321", NotyrPhoneLinks.normalizeDigits("011 98765-4321"))
        assertEquals("5511987654321", NotyrPhoneLinks.normalizeDigits("+55 11 98765-4321"))

        assertEquals(
            "https://wa.me/5511987654321",
            NotyrPhoneLinks.buildWhatsAppUrl("(11) 98765-4321")
        )
        assertEquals(
            "tel:+5511987654321",
            NotyrPhoneLinks.buildDialUri("(11) 98765-4321")
        )
        assertEquals(
            "(11) 98765-4321",
            NotyrPhoneLinks.formatDisplayPhone("5511987654321")
        )
    }

    @Test
    fun `rejects invalid short phone numbers`() {
        assertNull(NotyrPhoneLinks.buildWhatsAppUrl("12345"))
        assertNull(NotyrPhoneLinks.buildDialUri("999"))
    }

    @Test
    fun `extracts spreadsheet id, gid and builds CSV export url`() {
        val url = "https://docs.google.com/spreadsheets/d/1AbCdEfGhIjKlMnOpQrStUvWxYz0123456/edit#gid=987654"
        assertEquals("1AbCdEfGhIjKlMnOpQrStUvWxYz0123456", NotyrSheetsCsvParser.extractSpreadsheetId(url))
        assertEquals("987654", NotyrSheetsCsvParser.extractGid(url))
        assertEquals(
            "https://docs.google.com/spreadsheets/d/1AbCdEfGhIjKlMnOpQrStUvWxYz0123456/export?format=csv&gid=987654",
            NotyrSheetsCsvParser.buildCsvExportUrl(url)
        )
    }

    @Test
    fun `parses RFC-4180 CSV with quoted commas into CRM leads`() {
        val csv = """
            Nome,Empresa,WhatsApp,Status,Próximo Passo,Observações
            "Marina Silva","Clínica Odonto, Centro",(11) 99888-7766,Proposta,Enviar orçamento,"Interessada em site, retorno sexta"
            Carlos Souza,Barbearia Norte,21988776655,Em contato,Ligar amanhã,
        """.trimIndent()

        val leads = NotyrSheetsCsvParser.mapCsvToLeads(csv, sourceTab = "Leads SP", nowEpochMillis = 1000L)

        assertEquals(2, leads.size)
        assertEquals("Marina Silva", leads[0].name)
        assertEquals("Clínica Odonto, Centro", leads[0].company)
        assertEquals("(11) 99888-7766", leads[0].phone)
        assertEquals("Proposta", leads[0].status)
        assertEquals("Enviar orçamento", leads[0].nextStep)
        assertEquals("Interessada em site, retorno sexta", leads[0].notes)
        assertEquals(2, leads[0].sheetRowNumber)

        assertEquals("Carlos Souza", leads[1].name)
        assertEquals("21988776655", leads[1].phone)
        assertEquals(3, leads[1].sheetRowNumber)
    }
}
