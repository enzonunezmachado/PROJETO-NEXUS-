package com.nexus.app

import com.nexus.app.data.crm.NotyrCrmLead
import com.nexus.app.data.crm.NotyrPhoneLinks
import com.nexus.app.data.crm.NotyrSheetUrlKind
import com.nexus.app.data.crm.NotyrSheetsCsvParser
import com.nexus.app.data.crm.NotyrSheetsDiagnosticReport
import com.nexus.app.data.crm.NotyrSheetsResponseKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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

    @Test
    fun `parses published web 2PACX links with query and hash gid and output csv`() {
        val pubWithQueryGid = "https://docs.google.com/spreadsheets/d/e/2PACX-1vQwErTy123456789/pub?output=csv&gid=445566"
        val infoQuery = NotyrSheetsCsvParser.parseSheetInput(pubWithQueryGid)
        assertEquals(NotyrSheetUrlKind.PUBLISHED_WEB, infoQuery.kind)
        assertEquals("2PACX-1vQwErTy123456789", infoQuery.id)
        assertEquals("445566", infoQuery.gid)
        assertEquals(
            "https://docs.google.com/spreadsheets/d/e/2PACX-1vQwErTy123456789/pub?gid=445566&single=true&output=csv",
            infoQuery.exportUrl
        )

        val pubWithHashGid = "https://docs.google.com/spreadsheets/d/e/2PACX-1vQwErTy123456789/pubhtml#gid=7788"
        val infoHash = NotyrSheetsCsvParser.parseSheetInput(pubWithHashGid)
        assertEquals(NotyrSheetUrlKind.PUBLISHED_WEB, infoHash.kind)
        assertEquals("7788", infoHash.gid)
        assertEquals(
            "https://docs.google.com/spreadsheets/d/e/2PACX-1vQwErTy123456789/pub?gid=7788&single=true&output=csv",
            infoHash.exportUrl
        )

        val pubNoGid = "https://docs.google.com/spreadsheets/d/e/2PACX-1vQwErTy123456789/pubhtml"
        assertEquals(
            "https://docs.google.com/spreadsheets/d/e/2PACX-1vQwErTy123456789/pub?output=csv",
            NotyrSheetsCsvParser.buildCsvExportUrl(pubNoGid)
        )
    }

    @Test
    fun `detects semicolon delimiter with BOM and finds header row after title lines`() {
        val csv = "\uFEFF" + """
            CRM COMERCIAL - MAIO 2026
            Total ativo: 2 leads

            Estabelecimento;Responsável;Cel;Instagram;Cidade;Situação
            Padaria Sol;João Pedro;(11) 91234-5678;@padariasol;São Paulo;Proposta
            Auto Center Sul;Marcos;21977776666;;Rio de Janeiro;Em contato
        """.trimIndent()

        val result = NotyrSheetsCsvParser.parseCsvDetailed(csv, sourceTab = "Prospecção", sourceGid = "123", nowEpochMillis = 5000L)
        assertEquals(';', result.delimiter)
        assertEquals(3, result.headerRowNumber)
        assertEquals(2, result.leads.size)

        val first = result.leads[0]
        assertEquals("João Pedro", first.name)
        assertEquals("Padaria Sol", first.company)
        assertEquals("(11) 91234-5678", first.phone)
        assertEquals("Proposta", first.status)
        assertTrue(first.notes.contains("Instagram: @padariasol"))
        assertTrue(first.notes.contains("Cidade: São Paulo"))
        assertEquals("123", first.sourceGid)
        assertEquals(4, first.sheetRowNumber)
    }

    @Test
    fun `preserves manual leads, other tabs, and updatedAt when rows are reordered`() {
        val existingManual = NotyrCrmLead(
            id = "manual_1",
            name = "Lead Manual",
            phone = "11900001111",
            sheetRowNumber = null,
            updatedAt = 100L
        )
        val existingOtherTab = NotyrCrmLead(
            id = "sheet_aba_b_999_5511922223333_2",
            name = "Lead Aba B",
            phone = "(11) 92222-3333",
            sourceTab = "Aba B",
            sourceGid = "999",
            sheetRowNumber = 2,
            updatedAt = 200L
        )
        val existingUnchanged = NotyrCrmLead(
            id = "sheet_aba_a_111_5511988887777_2",
            name = "Marina",
            company = "Clínica A",
            phone = "(11) 98888-7777",
            status = "Proposta",
            sourceTab = "Aba A",
            sourceGid = "111",
            sheetRowNumber = 2,
            updatedAt = 300L
        )
        val existingChanged = NotyrCrmLead(
            id = "sheet_aba_a_111_5511977776666_3",
            name = "Carlos",
            company = "Loja B",
            phone = "(11) 97777-6666",
            status = "Novo",
            sourceTab = "Aba A",
            sourceGid = "111",
            sheetRowNumber = 3,
            updatedAt = 400L
        )

        // Incoming reordered (inserted row above Marina + Carlos moved to row 2 and changed status)
        val incoming = listOf(
            NotyrCrmLead(
                id = "sheet_aba_a_111_5511977776666_2",
                name = "Carlos",
                company = "Loja B",
                phone = "(11) 97777-6666",
                status = "Proposta",
                sourceTab = "Aba A",
                sourceGid = "111",
                sheetRowNumber = 2,
                updatedAt = 9999L
            ),
            NotyrCrmLead(
                id = "sheet_aba_a_111_5511988887777_4",
                name = "Marina",
                company = "Clínica A",
                phone = "(11) 98888-7777",
                status = "Proposta",
                sourceTab = "Aba A",
                sourceGid = "111",
                sheetRowNumber = 4,
                updatedAt = 9999L
            )
        )

        val merged = NotyrSheetsCsvParser.mergeImportedLeadsPreservingTimestamps(
            existingLeads = listOf(existingManual, existingOtherTab, existingUnchanged, existingChanged),
            importedLeads = incoming,
            tabLabel = "Aba A",
            sourceGid = "111",
            nowEpochMillis = 9999L
        )

        assertEquals(4, merged.size)
        val marina = merged.first { it.name == "Marina" }
        val carlos = merged.first { it.name == "Carlos" }
        assertEquals(300L, marina.updatedAt)
        assertEquals(existingUnchanged.id, marina.id)
        assertEquals(9999L, carlos.updatedAt)
        assertEquals(existingChanged.id, carlos.id)
        assertTrue(merged.any { it.id == "manual_1" })
        assertTrue(merged.any { it.id == existingOtherTab.id })
    }

    @Test
    fun `classifies login HTML, error HTML, empty body and formats diagnostic text`() {
        val (loginKind, _) = NotyrSheetsCsvParser.classifyResponse(
            200,
            "text/html; charset=utf-8",
            "<!DOCTYPE html><html><script>accounts.google.com/ServiceLogin</script></html>"
        )
        assertEquals(NotyrSheetsResponseKind.GOOGLE_LOGIN_HTML, loginKind)

        val (errorKind, _) = NotyrSheetsCsvParser.classifyResponse(
            200,
            "text/html",
            "<html><body>Page not found</body></html>"
        )
        assertEquals(NotyrSheetsResponseKind.GOOGLE_ERROR_HTML, errorKind)

        val (emptyKind, _) = NotyrSheetsCsvParser.classifyResponse(200, "text/csv", "   ")
        assertEquals(NotyrSheetsResponseKind.EMPTY_BODY, emptyKind)

        val report = NotyrSheetsDiagnosticReport(
            inputUrl = "https://docs.google.com/spreadsheets/d/e/2PACX-abc/pub",
            urlKind = NotyrSheetUrlKind.PUBLISHED_WEB,
            spreadsheetId = "2PACX-abc",
            gid = "0",
            exportUrl = "https://docs.google.com/spreadsheets/d/e/2PACX-abc/pub?gid=0&single=true&output=csv",
            redirectChain = listOf("302 -> doc-0.googleusercontent.com", "200"),
            finalHttpStatus = 200,
            contentType = "text/csv",
            charset = "UTF-8",
            bodyBytes = 120,
            responseKind = NotyrSheetsResponseKind.VALID_CSV,
            summaryMessage = "2 lead(s) pronto(s) para importar.",
            delimiterLabel = "Ponto e vírgula (;)",
            totalRows = 3,
            headerRowNumber = 1,
            detectedHeaders = listOf("Nome", "Cel"),
            importableCount = 2
        )
        val text = report.formatCopyableText()
        assertTrue(text.contains("Publicado na web (2PACX)"))
        assertTrue(text.contains("302 -> doc-0.googleusercontent.com -> 200"))
        assertTrue(text.contains("Importáveis: 2"))
    }
}
