package com.nexus.app.data.ai

import com.nexus.app.data.ai.NexusOfflineSmartParserHelpers.addHours
import com.nexus.app.data.ai.NexusOfflineSmartParserHelpers.buildChecklist
import com.nexus.app.data.ai.NexusOfflineSmartParserHelpers.cleanEventOrApptTitle
import com.nexus.app.data.ai.NexusOfflineSmartParserHelpers.cleanTaskTitle
import com.nexus.app.data.ai.NexusOfflineSmartParserHelpers.cleanTransactionDescription
import com.nexus.app.data.ai.NexusOfflineSmartParserHelpers.extractLocationText
import com.nexus.app.data.ai.NexusOfflineSmartParserHelpers.extractMoneyCents
import com.nexus.app.data.ai.NexusOfflineSmartParserHelpers.extractParenChecklist
import com.nexus.app.data.ai.NexusOfflineSmartParserHelpers.extractTimeRange
import com.nexus.app.data.ai.NexusOfflineSmartParserHelpers.extractUrl
import com.nexus.app.data.ai.NexusOfflineSmartParserHelpers.matchCategoryName
import com.nexus.app.data.ai.NexusOfflineSmartParserHelpers.matchCreditCardName
import com.nexus.app.data.ai.NexusOfflineSmartParserHelpers.normalizeText
import com.nexus.app.data.ai.NexusOfflineSmartParserHelpers.resolveDateFromClause
import com.nexus.app.data.ai.NexusOfflineSmartParserHelpers.splitIntoSmartClauses
import java.time.LocalDate

/**
 * Motor local 100% offline para estruturar frases e listas multi-itens sem misturar
 * Tarefas, Compromissos, Eventos e Lançamentos Financeiros.
 */
internal object NexusOfflineSmartParser {

    private enum class ExplicitKind { TASK, APPOINTMENT, EVENT, EXPENSE, INCOME }

    private enum class ClauseDomain { NONE, TASK, APPOINTMENT_WORKOUT, APPOINTMENT, EVENT, TRANSACTION }

    fun parseBrazilianAmountCents(raw: String): Long =
        NexusOfflineSmartParserHelpers.parseBrazilianAmountCents(raw)

    fun parse(
        prompt: String,
        today: LocalDate = LocalDate.now(),
        context: AiPromptContext = AiPromptContext()
    ): SmartInputPlan {
        val clean = prompt.trim()
        if (clean.isEmpty()) return SmartInputPlan(source = SmartPlanSource.OFFLINE_FALLBACK)

        val tasks = mutableListOf<SmartTaskDraft>()
        val appointments = mutableListOf<SmartAppointmentDraft>()
        val events = mutableListOf<SmartEventDraft>()
        val transactions = mutableListOf<SmartTransactionDraft>()

        val clauses = splitIntoSmartClauses(clean)
        var lastDomain = ClauseDomain.NONE

        for (rawClause in clauses) {
            val trimmed = rawClause.trim().trimStart('-', '*', '•', '–').trim().trimEnd('.')
            if (trimmed.length < 2) continue

            val (explicitKind, bodyWithoutPrefix) = extractExplicitPrefix(trimmed)
            val workingText = bodyWithoutPrefix.ifBlank { trimmed }
            val extractedUrl = extractUrl(workingText)
            val parenItems = extractParenChecklist(workingText)
            val outsideParens = workingText.replace(Regex("""\([^)]*\)"""), "").trim()
            val outsideNorm = normalizeText(outsideParens)

            val dateResolution = resolveDateFromClause(outsideNorm, today)
            val timeRange = extractTimeRange(outsideNorm)
            val moneyCents = extractMoneyCents(
                norm = outsideNorm,
                forceMoney = explicitKind == ExplicitKind.EXPENSE || explicitKind == ExplicitKind.INCOME
            )
            val matchedCard = matchCreditCardName(outsideNorm, context.creditCardNames)

            val resolvedDomain = when (explicitKind) {
                ExplicitKind.TASK -> ClauseDomain.TASK
                ExplicitKind.APPOINTMENT -> ClauseDomain.APPOINTMENT
                ExplicitKind.EVENT -> ClauseDomain.EVENT
                ExplicitKind.EXPENSE, ExplicitKind.INCOME -> ClauseDomain.TRANSACTION
                null -> classifyWithoutPrefix(
                    norm = outsideNorm,
                    hasMoney = moneyCents != null && moneyCents > 0L,
                    hasExplicitTime = timeRange != null,
                    hasWeekday = dateResolution.weekday != null,
                    previousDomain = lastDomain
                )
            }

            when (resolvedDomain) {
                ClauseDomain.TRANSACTION -> {
                    val cents = moneyCents ?: 0L
                    if (cents > 0L) {
                        val isIncome = explicitKind == ExplicitKind.INCOME ||
                            (explicitKind != ExplicitKind.EXPENSE && hasIncomeSignal(outsideNorm))
                        val paymentMethod = detectPaymentMethod(outsideNorm, matchedCard != null)
                        val status = if (hasPendingFinanceSignal(outsideNorm)) "PENDING" else "SETTLED"
                        val matchedCategory = matchCategoryName(outsideNorm, "FINANCE", context.categoryHints)
                        val cleanDesc = cleanTransactionDescription(outsideParens, matchedCard)
                        transactions.add(
                            SmartTransactionDraft(
                                description = cleanDesc.ifBlank { workingText.replaceFirstChar { it.uppercase() } },
                                type = if (isIncome) "INCOME" else "EXPENSE",
                                amountCents = cents,
                                dateIso = dateResolution.date.toString(),
                                categoryName = matchedCategory,
                                paymentMethod = paymentMethod,
                                creditCardName = matchedCard.orEmpty(),
                                status = status
                            )
                        )
                        lastDomain = ClauseDomain.TRANSACTION
                        continue
                    }
                    tasks.add(buildTaskDraft(workingText, outsideParens, outsideNorm, dateResolution, timeRange, parenItems, context))
                    lastDomain = ClauseDomain.TASK
                }

                ClauseDomain.EVENT -> {
                    val checklist = buildChecklist(parenItems, outsideNorm)
                    val start = timeRange?.first ?: "12:00"
                    val end = timeRange?.second ?: addHours(start, 2)
                    val isMaps = extractedUrl.contains("maps", ignoreCase = true) || extractedUrl.contains("goo.gl", ignoreCase = true)
                    val location = extractLocationText(outsideParens)
                    val matchedCategory = matchCategoryName(outsideNorm, "EVENT", context.categoryHints)
                    val cleanName = cleanEventOrApptTitle(outsideParens, removeLocation = false)
                    events.add(
                        SmartEventDraft(
                            name = cleanName.ifBlank { workingText.replaceFirstChar { it.uppercase() } },
                            dateIso = dateResolution.date.toString(),
                            startTime = start,
                            endTime = end,
                            locationName = location,
                            officialLink = if (!isMaps) extractedUrl else "",
                            mapsUrl = if (isMaps) extractedUrl else "",
                            categoryName = matchedCategory,
                            checklist = checklist,
                            imageKeywords = inferEventImageKeywords(outsideNorm)
                        )
                    )
                    lastDomain = ClauseDomain.EVENT
                }

                ClauseDomain.APPOINTMENT, ClauseDomain.APPOINTMENT_WORKOUT -> {
                    val isRecurring = outsideNorm.contains("recorrente") ||
                        Regex("""\b(toda|todo|todas|todos)\s+(segunda|terca|quarta|quinta|sexta|sabado|domingo)""").containsMatchIn(outsideNorm)
                    val defaultStart = when {
                        outsideNorm.contains("corrida") || outsideNorm.contains("corridinha") -> "07:00"
                        outsideNorm.contains("almoco") -> "12:00"
                        outsideNorm.contains("treino") || outsideNorm.contains("academia") -> "18:00"
                        else -> "09:00"
                    }
                    val start = timeRange?.first ?: defaultStart
                    val end = timeRange?.second ?: addHours(start, 1)
                    val checklist = buildChecklist(parenItems, outsideNorm)
                    val location = extractLocationText(outsideParens)
                    val matchedCategory = matchCategoryName(outsideNorm, "APPOINTMENT", context.categoryHints)
                    val cleanTitle = cleanEventOrApptTitle(
                        raw = outsideParens,
                        removeLocation = location.isNotEmpty() && outsideParens.length > location.length + 12
                    )
                    appointments.add(
                        SmartAppointmentDraft(
                            title = cleanTitle.ifBlank { workingText.replaceFirstChar { it.uppercase() } },
                            dateIso = dateResolution.date.toString(),
                            startTime = start,
                            endTime = end,
                            location = location,
                            link = extractedUrl,
                            categoryName = matchedCategory,
                            checklist = checklist,
                            recurrenceWeeklyDay = if (isRecurring) (dateResolution.weekday ?: dateResolution.date.dayOfWeek).name else null
                        )
                    )
                    lastDomain = if (hasWorkoutSignal(outsideNorm) || resolvedDomain == ClauseDomain.APPOINTMENT_WORKOUT) {
                        ClauseDomain.APPOINTMENT_WORKOUT
                    } else {
                        ClauseDomain.APPOINTMENT
                    }
                }

                ClauseDomain.TASK, ClauseDomain.NONE -> {
                    tasks.add(buildTaskDraft(workingText, outsideParens, outsideNorm, dateResolution, timeRange, parenItems, context))
                    lastDomain = ClauseDomain.TASK
                }
            }
        }

        return SmartInputPlan(
            tasks = tasks,
            appointments = appointments,
            events = events,
            transactions = transactions,
            source = SmartPlanSource.OFFLINE_FALLBACK
        )
    }

    private fun buildTaskDraft(
        workingText: String,
        outsideParens: String,
        outsideNorm: String,
        dateResolution: OfflineDateResolution,
        timeRange: Pair<String, String?>?,
        parenItems: List<String>,
        context: AiPromptContext
    ): SmartTaskDraft {
        val priority = when {
            Regex("""\b(urgente|urgencia|emergencia|critica|critico)\b""").containsMatchIn(outsideNorm) -> "URGENT"
            Regex("""\b(alta|prioridade alta|importante|prova)\b""").containsMatchIn(outsideNorm) -> "HIGH"
            Regex("""\b(baixa|prioridade baixa|quando der|sem pressa)\b""").containsMatchIn(outsideNorm) -> "LOW"
            else -> "NORMAL"
        }
        val matchedCategory = matchCategoryName(outsideNorm, "TASK", context.categoryHints)
        val cleanTitle = cleanTaskTitle(outsideParens)
        return SmartTaskDraft(
            title = cleanTitle.ifBlank { workingText.replaceFirstChar { it.uppercase() } },
            dueDateIso = if (dateResolution.explicit) dateResolution.date.toString() else null,
            dueTime = timeRange?.first,
            priority = priority,
            categoryName = matchedCategory,
            subtasks = parenItems
        )
    }

    private fun extractExplicitPrefix(clause: String): Pair<ExplicitKind?, String> {
        val match = Regex("""^([A-Za-zÀ-ÿ]+(?:\s+[A-Za-zÀ-ÿ]+)?)\s*:\s*(.+)$""").find(clause) ?: return null to clause
        val prefixNorm = normalizeText(match.groupValues[1])
        val rest = match.groupValues[2].trim()
        val kind = when (prefixNorm) {
            "tarefa", "tarefas", "todo", "to do", "fazer", "lembrar", "lembrete", "pendencia" -> ExplicitKind.TASK
            "compromisso", "compromissos", "agenda", "reuniao", "consulta", "horario", "rotina" -> ExplicitKind.APPOINTMENT
            "evento", "eventos", "role", "show", "festa", "viagem", "social" -> ExplicitKind.EVENT
            "gasto", "gastos", "despesa", "despesas", "paguei", "comprei", "conta", "financeiro" -> ExplicitKind.EXPENSE
            "receita", "receitas", "ganho", "ganhos", "recebi", "entrada", "salario" -> ExplicitKind.INCOME
            else -> null
        }
        return if (kind != null) kind to rest else null to clause
    }

    private fun classifyWithoutPrefix(
        norm: String,
        hasMoney: Boolean,
        hasExplicitTime: Boolean,
        hasWeekday: Boolean,
        previousDomain: ClauseDomain
    ): ClauseDomain {
        if (hasMoney && hasTransactionSignal(norm)) return ClauseDomain.TRANSACTION
        if (hasEventSignal(norm)) return ClauseDomain.EVENT
        if (hasWorkoutSignal(norm)) return ClauseDomain.APPOINTMENT_WORKOUT
        if (hasAppointmentSignal(norm)) return ClauseDomain.APPOINTMENT
        if (previousDomain == ClauseDomain.APPOINTMENT_WORKOUT && hasWeekday && !hasTaskVerbSignal(norm)) {
            return ClauseDomain.APPOINTMENT_WORKOUT
        }
        if (hasTaskVerbSignal(norm)) return ClauseDomain.TASK
        if (hasExplicitTime) return ClauseDomain.APPOINTMENT
        return ClauseDomain.TASK
    }

    private fun detectPaymentMethod(norm: String, hasMatchedCard: Boolean): String = when {
        hasMatchedCard || norm.contains("credito") || norm.contains("cartao") -> "CREDIT_CARD"
        norm.contains("debito") -> "DEBIT"
        norm.contains("dinheiro") || norm.contains("especie") -> "CASH"
        norm.contains("boleto") -> "BOLETO"
        norm.contains("transferencia") || norm.contains("ted") || norm.contains("doc") -> "BANK_TRANSFER"
        else -> "PIX"
    }

    private fun hasTransactionSignal(norm: String): Boolean = Regex(
        """\b(gastei|paguei|recebi|ganhei|comprei|gasto|despesa|receita|salario|freela|pix|boleto|fatura|reembolso|transferi|uber|ifood|mercado|supermercado|farmacia|aluguel|reais|real|conto|contos|pila|pilas)\b|r\$"""
    ).containsMatchIn(norm)

    private fun hasIncomeSignal(norm: String): Boolean = Regex(
        """\b(recebi|ganhei|salario|freela|freelance|reembolso|entrada|venda|dividendo|rendimento|pix recebido|bonus)\b"""
    ).containsMatchIn(norm)

    private fun hasPendingFinanceSignal(norm: String): Boolean = Regex(
        """\b(a pagar|a receber|vence|vencimento|pendente|boleto|agendado)\b"""
    ).containsMatchIn(norm)

    private fun hasEventSignal(norm: String): Boolean = Regex(
        """\b(evento|show|festival|festa|aniversario|casamento|formatura|viagem|voo|congresso|feira|palestra|workshop|jogo|cinema|teatro|estreia|churrasco|almoco|jantar|casa da vo|exposicao|passeio|trilha|acampamento|balada)\b"""
    ).containsMatchIn(norm)

    private fun hasWorkoutSignal(norm: String): Boolean = Regex(
        """\b(treino|academia|corrida|corridinha|musculacao|pilates|yoga|natacao|crossfit|cardio)\b"""
    ).containsMatchIn(norm)

    private fun hasAppointmentSignal(norm: String): Boolean = Regex(
        """\b(compromisso|reuniao|call|daily|consulta|dentista|medico|exame|terapia|psicologo|psiquiatra|fisioterapia|aula|curso|entrevista|barbeiro|cabeleireiro|oficina|cartorio|visita|atendimento|plantao)\b"""
    ).containsMatchIn(norm)

    private fun hasTaskVerbSignal(norm: String): Boolean = Regex(
        """\b(fazer|enviar|mandar|responder|estudar|revisar|limpar|arrumar|organizar|comprar|ligar|pagar|agendar|marcar|terminar|finalizar|entregar|preparar|atualizar|baixar|configurar|ler|escrever|pesquisar|imprimir|resolver|validar|montar|criar)\b"""
    ).containsMatchIn(norm)

    private fun inferEventImageKeywords(norm: String): String = when {
        norm.contains("vo") || norm.contains("almoco") || norm.contains("jantar") -> "cozy family lunch coffee table"
        norm.contains("viagem") || norm.contains("praia") || norm.contains("voo") -> "minimalist ocean horizon travel"
        norm.contains("show") || norm.contains("festa") || norm.contains("festival") -> "concert stage lights"
        norm.contains("aniversario") || norm.contains("casamento") -> "celebration candle dinner"
        norm.contains("cinema") || norm.contains("teatro") -> "cinema theater screen"
        else -> "minimalist architecture lifestyle"
    }
}
