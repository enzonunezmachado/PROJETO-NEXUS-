package com.nexus.app.data.ai

import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.crm.NotyrCrmStore
import com.nexus.app.data.repository.NexusRepository
import com.nexus.app.data.wellness.NotyrWellnessDomain
import com.nexus.app.data.wellness.NotyrWellnessStore
import com.nexus.app.domain.model.FinancialStatus
import com.nexus.app.domain.model.TaskPriority
import com.nexus.app.domain.model.TaskStatus
import com.nexus.app.domain.model.TransactionType
import com.nexus.app.domain.rules.AgendaEngine
import com.nexus.app.domain.rules.AgendaFilters
import com.nexus.app.domain.rules.AgendaOccurrenceKind
import com.nexus.app.domain.rules.DateRange
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.text.Normalizer
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

internal data class LocalToolExecutionResult(
    val responsePayload: JsonObject,
    val badge: AiExecutedToolBadge,
    val maskedCount: Int
)

/**
 * Executor local e cirúrgico de ferramentas (Function Calling).
 * Busca no Room APENAS o recorte solicitado pela pergunta e aplica o Escudo de Discrição
 * antes de serializar o retorno enviado ao Gemini.
 */
internal class NexusAiQueryTools(
    private val repository: NexusRepository
) {
    suspend fun execute(
        toolName: String,
        args: JsonObject,
        today: LocalDate,
        discretionConfig: AiDiscretionConfig
    ): LocalToolExecutionResult = when (toolName) {
        TOOL_AGENDA_PERIODO -> executeAgendaPeriod(args, today, discretionConfig)
        TOOL_HORARIOS_LIVRES -> executeFreeSlots(args, today, discretionConfig)
        TOOL_RESUMO_FINANCEIRO -> executeFinanceSummary(args, today, discretionConfig)
        TOOL_TAREFAS_FILTRO -> executeTasksFilter(args, today, discretionConfig)
        TOOL_CRM_LEADS -> executeCrmLeads(args, discretionConfig)
        TOOL_TREINO_HABITOS -> executeWorkoutAndHabits(today)
        else -> LocalToolExecutionResult(
            responsePayload = buildJsonObject {
                put("erro", "Ferramenta local desconhecida: $toolName")
            },
            badge = AiExecutedToolBadge(toolName, "Ferramenta não suportada"),
            maskedCount = 0
        )
    }

    private fun executeCrmLeads(
        args: JsonObject,
        discretionConfig: AiDiscretionConfig
    ): LocalToolExecutionResult {
        val statusFilter = args.str("statusFiltro").trim()
        val leads = NotyrCrmStore.state.value.leads
        val filtered = leads.filter { lead ->
            if (statusFilter.isBlank() || statusFilter.equals("ALL", ignoreCase = true)) {
                !lead.status.equals("Fechado", ignoreCase = true) &&
                    !lead.status.equals("Perdido", ignoreCase = true)
            } else {
                lead.status.equals(statusFilter, ignoreCase = true)
            }
        }
        val limited = filtered.take(15)
        var maskedCount = 0
        val payload = buildJsonObject {
            put("totalLeadsCadastrados", leads.size)
            put("totalAtivosFiltrados", filtered.size)
            put("leads", buildJsonArray {
                limited.forEach { lead ->
                    val (safeName, wasMasked) = AiPrivacyMasker.maskTitle(
                        originalTitle = lead.name,
                        secondaryText = "${lead.company} ${lead.nextStep}",
                        categoryName = "CRM",
                        fallbackLabel = "Contato CRM privado",
                        config = discretionConfig
                    )
                    if (wasMasked) maskedCount++
                    add(buildJsonObject {
                        put("nome", safeName)
                        if (!wasMasked && lead.company.isNotBlank()) put("empresa", lead.company)
                        put("status", lead.status.ifBlank { "Novo" })
                        if (!wasMasked && lead.nextStep.isNotBlank()) put("proximoPasso", lead.nextStep)
                    })
                }
            })
        }
        return LocalToolExecutionResult(
            responsePayload = payload,
            badge = AiExecutedToolBadge(
                toolName = TOOL_CRM_LEADS,
                summaryLabel = "CRM (${filtered.size} lead(s))"
            ),
            maskedCount = maskedCount
        )
    }

    private fun executeWorkoutAndHabits(today: LocalDate): LocalToolExecutionResult {
        val wellness = NotyrWellnessStore.state.value
        val todayWorkout = NotyrWellnessDomain.resolveTodayWorkoutView(wellness, today)
        val workoutStreak = NotyrWellnessDomain.computeWorkoutStreak(wellness, today)
        val xp = NotyrWellnessDomain.computeXpSummary(wellness)

        val scheduledHabits = wellness.habits.filter { NotyrWellnessDomain.isHabitScheduledOn(it, today) }
        val completedHabits = scheduledHabits.filter { NotyrWellnessDomain.isHabitCompletedOn(it, today) }
        val pendingHabits = scheduledHabits.filterNot { NotyrWellnessDomain.isHabitCompletedOn(it, today) }

        val workoutStatus = when {
            todayWorkout.scheduledPlan.isRestDay -> "DESCANSO"
            todayWorkout.isScheduledCompletedToday -> "CONCLUIDO"
            todayWorkout.isScheduledPostponedToday -> "ADIADO_PARA_AMANHA"
            else -> "PENDENTE"
        }

        val payload = buildJsonObject {
            put("data", today.toString())
            put("treinoHoje", buildJsonObject {
                put("titulo", todayWorkout.scheduledPlan.title)
                put("grupoMuscular", todayWorkout.scheduledPlan.muscleGroup)
                put("status", workoutStatus)
                put("quantidadeExercicios", todayWorkout.scheduledPlan.exercises.size)
                put("sequenciaTreinoDias", workoutStreak)
            })
            put("treinosAdiadosPendentes", buildJsonArray {
                todayWorkout.pendingCarriedOver.forEach { item ->
                    add(buildJsonObject {
                        put("titulo", item.title)
                        put("grupoMuscular", item.muscleGroup)
                        put("adiadoDe", item.originalDateIso)
                    })
                }
            })
            put("habitosHojeResumo", "${completedHabits.size}/${scheduledHabits.size} concluídos")
            put("habitosPendentesHoje", buildJsonArray {
                pendingHabits.forEach { h ->
                    add(buildJsonObject {
                        put("titulo", h.title)
                        put("streakDias", NotyrWellnessDomain.computeHabitStreak(h, today))
                    })
                }
            })
            put("habitosConcluidosHoje", buildJsonArray {
                completedHabits.forEach { h ->
                    add(JsonPrimitive(h.title))
                }
            })
            put("nivelXp", "Nível ${xp.level} (${xp.totalXp} XP)")
        }

        return LocalToolExecutionResult(
            responsePayload = payload,
            badge = AiExecutedToolBadge(
                toolName = TOOL_TREINO_HABITOS,
                summaryLabel = "Treino & Hábitos (${pendingHabits.size} pend.)"
            ),
            maskedCount = 0
        )
    }

    private suspend fun executeAgendaPeriod(
        args: JsonObject,
        today: LocalDate,
        discretionConfig: AiDiscretionConfig
    ): LocalToolExecutionResult {
        val startDate = parseDateOrDefault(args.str("dataInicioIso"), today)
        val rawEnd = parseDateOrDefault(args.str("dataFimIso"), startDate)
        val maxEnd = startDate.plusDays(62)
        val endDate = when {
            rawEnd.isBefore(startDate) -> startDate
            rawEnd.isAfter(maxEnd) -> maxEnd
            else -> rawEnd
        }
        val tipoFiltro = args.str("tipoFiltro").uppercase()
        val kindFilter = when (tipoFiltro) {
            "APPOINTMENT", "COMPROMISSO" -> AgendaOccurrenceKind.APPOINTMENT
            "EVENT", "EVENTO" -> AgendaOccurrenceKind.EVENT
            "TASK", "TAREFA" -> AgendaOccurrenceKind.TASK
            "FINANCE", "FINANCEIRO" -> AgendaOccurrenceKind.FINANCE
            else -> null
        }

        val categoriesById = repository.observeCategories().first().associateBy { it.id }
        val occurrences = repository.observeAgendaOccurrences(
            filtersFlow = flowOf(AgendaFilters(kindFilter = kindFilter, showPaid = false)),
            windowFlow = flowOf(DateRange(startDate, endDate))
        ).first()
            .filter { it.occurrenceDate in DateRange(startDate, endDate) }
            .sortedBy { it.sortEpochMillis }

        val limited = occurrences.take(MAX_AGENDA_ITEMS)
        var maskedCount = 0

        val payload = buildJsonObject {
            put("periodoInicio", startDate.toString())
            put("periodoFim", endDate.toString())
            put("totalEncontrado", occurrences.size)
            put("exibindo", limited.size)
            put("itens", buildJsonArray {
                limited.forEach { occ ->
                    val catName = occ.categoryId?.let { categoriesById[it]?.name }.orEmpty()
                    val fallbackLabel = when (occ.kind) {
                        AgendaOccurrenceKind.APPOINTMENT -> "Compromisso privado"
                        AgendaOccurrenceKind.EVENT -> "Evento privado"
                        AgendaOccurrenceKind.TASK -> "Tarefa privada"
                        AgendaOccurrenceKind.FINANCE -> "Conta/Lançamento privado"
                        AgendaOccurrenceKind.PROJECT -> "Projeto privado"
                    }
                    val (safeTitle, wasMasked) = AiPrivacyMasker.maskTitle(
                        originalTitle = occ.title,
                        secondaryText = occ.subtitle,
                        categoryName = catName,
                        fallbackLabel = fallbackLabel,
                        config = discretionConfig
                    )
                    if (wasMasked) maskedCount++

                    add(buildJsonObject {
                        put("data", occ.occurrenceDateIso)
                        put("tipo", occ.kind.label)
                        put("titulo", safeTitle)
                        put("diaInteiro", occ.isAllDay)
                        if (!occ.isAllDay) {
                            put("horaInicio", DateTimeUtils.formatTime(occ.startAt))
                            occ.endAt?.let { put("horaFim", DateTimeUtils.formatTime(it)) }
                        }
                        if (!wasMasked && catName.isNotBlank()) put("categoria", catName)
                        if (occ.isOverdue) put("atrasado", true)
                        if (occ.isDoneOrSettled) put("concluido", true)
                    })
                }
            })
        }

        val rangeLabel = if (startDate == endDate) {
            DateTimeUtils.formatDayMonth(startDate)
        } else {
            "${DateTimeUtils.formatDayMonth(startDate)}–${DateTimeUtils.formatDayMonth(endDate)}"
        }
        return LocalToolExecutionResult(
            responsePayload = payload,
            badge = AiExecutedToolBadge(TOOL_AGENDA_PERIODO, "Agenda $rangeLabel · ${occurrences.size} item(ns)"),
            maskedCount = maskedCount
        )
    }

    private suspend fun executeFreeSlots(
        args: JsonObject,
        today: LocalDate,
        discretionConfig: AiDiscretionConfig
    ): LocalToolExecutionResult {
        val targetDate = parseDateOrDefault(args.str("dataIso"), today)
        val dayStart = NexusAiService.parseHhMm(args.str("horaInicioDia")) ?: LocalTime.of(8, 0)
        val dayEnd = NexusAiService.parseHhMm(args.str("horaFimDia")) ?: LocalTime.of(22, 0)

        val categoriesById = repository.observeCategories().first().associateBy { it.id }
        val occurrences = repository.observeAgendaOccurrences(
            filtersFlow = flowOf(AgendaFilters(showPaid = false)),
            windowFlow = flowOf(DateRange(targetDate, targetDate))
        ).first()
            .filter {
                it.occurrenceDate == targetDate &&
                    (it.kind == AgendaOccurrenceKind.APPOINTMENT || it.kind == AgendaOccurrenceKind.EVENT)
            }
            .sortedBy { it.startAt }

        val busyBlocks = mutableListOf<Pair<LocalTime, LocalTime>>()
        var hasAllDayBlock = false
        var maskedCount = 0

        val busyJson = buildJsonArray {
            occurrences.forEach { occ ->
                val catName = occ.categoryId?.let { categoriesById[it]?.name }.orEmpty()
                val fallback = if (occ.kind == AgendaOccurrenceKind.EVENT) "Evento privado" else "Compromisso privado"
                val (safeTitle, wasMasked) = AiPrivacyMasker.maskTitle(
                    originalTitle = occ.title,
                    secondaryText = occ.subtitle,
                    categoryName = catName,
                    fallbackLabel = fallback,
                    config = discretionConfig
                )
                if (wasMasked) maskedCount++

                if (occ.isAllDay) {
                    hasAllDayBlock = true
                    add(buildJsonObject {
                        put("horario", "Dia inteiro")
                        put("titulo", safeTitle)
                    })
                } else {
                    val s = DateTimeUtils.epochToLocalTime(occ.startAt)
                    val e = occ.endAt?.let { DateTimeUtils.epochToLocalTime(it) } ?: s.plusHours(1)
                    if (e.isAfter(s)) {
                        busyBlocks.add(s to e)
                    }
                    add(buildJsonObject {
                        put("horario", "${s.format(HH_MM)}-${e.format(HH_MM)}")
                        put("titulo", safeTitle)
                    })
                }
            }
        }

        val freeSlots = computeFreeSlots(
            busyBlocks = busyBlocks,
            dayStart = dayStart,
            dayEnd = dayEnd,
            allDayBlocked = hasAllDayBlock
        )

        val payload = buildJsonObject {
            put("data", targetDate.toString())
            put("janelaAnalisada", "${dayStart.format(HH_MM)}-${dayEnd.format(HH_MM)}")
            put("ocupados", busyJson)
            put("horariosLivres", buildJsonArray {
                freeSlots.forEach { (start, end) ->
                    add(JsonPrimitive("${start.format(HH_MM)}-${end.format(HH_MM)}"))
                }
            })
        }

        return LocalToolExecutionResult(
            responsePayload = payload,
            badge = AiExecutedToolBadge(
                TOOL_HORARIOS_LIVRES,
                "Livres em ${DateTimeUtils.formatDayMonth(targetDate)} · ${freeSlots.size} janela(s)"
            ),
            maskedCount = maskedCount
        )
    }

    private suspend fun executeFinanceSummary(
        args: JsonObject,
        today: LocalDate,
        discretionConfig: AiDiscretionConfig
    ): LocalToolExecutionResult {
        val startDate = parseDateOrDefault(args.str("dataInicioIso"), today.minusDays(6))
        val rawEnd = parseDateOrDefault(args.str("dataFimIso"), today)
        val endDate = if (rawEnd.isBefore(startDate)) startDate else rawEnd
        val typeFilter = args.str("tipo").uppercase()
        val categoryFilterNorm = normalize(args.str("categoriaNome"))

        val allTx = repository.observeTransactionsWithDetails().first()
        val filtered = allTx.filter { item ->
            val tx = item.transaction
            if (tx.status == FinancialStatus.CANCELLED) return@filter false
            val txDate = DateTimeUtils.toLocalDate(tx.occurredAt)
            if (txDate.isBefore(startDate) || txDate.isAfter(endDate)) return@filter false
            if (typeFilter == "EXPENSE" && tx.type != TransactionType.EXPENSE) return@filter false
            if (typeFilter == "INCOME" && tx.type != TransactionType.INCOME) return@filter false
            if (categoryFilterNorm.isNotEmpty()) {
                val catNorm = normalize(item.category?.name.orEmpty())
                if (catNorm.isEmpty() || (!catNorm.contains(categoryFilterNorm) && !categoryFilterNorm.contains(catNorm))) {
                    return@filter false
                }
            }
            true
        }

        val totalExpensesCents = filtered.filter { it.transaction.type == TransactionType.EXPENSE }
            .sumOf { it.transaction.amountCents }
        val totalIncomeCents = filtered.filter { it.transaction.type == TransactionType.INCOME }
            .sumOf { it.transaction.amountCents }
        val pendingExpensesCents = filtered.filter {
            it.transaction.type == TransactionType.EXPENSE && it.transaction.status != FinancialStatus.SETTLED
        }.sumOf { it.transaction.amountCents }

        val byCategory = filtered
            .filter { it.transaction.type == TransactionType.EXPENSE }
            .groupBy { it.category?.name ?: "Sem categoria" }
            .mapValues { (_, list) -> list.sumOf { it.transaction.amountCents } }
            .entries
            .sortedByDescending { it.value }
            .take(8)

        var maskedCount = 0
        val topItems = filtered
            .sortedByDescending { it.transaction.amountCents }
            .take(8)

        val payload = buildJsonObject {
            put("periodoInicio", startDate.toString())
            put("periodoFim", endDate.toString())
            put("quantidadeLancamentos", filtered.size)
            put("totalDespesasFormatado", DateTimeUtils.formatBrl(totalExpensesCents))
            put("totalDespesasCentavos", totalExpensesCents)
            put("totalReceitasFormatado", DateTimeUtils.formatBrl(totalIncomeCents))
            put("totalReceitasCentavos", totalIncomeCents)
            put("saldoPeriodoFormatado", DateTimeUtils.formatBrl(totalIncomeCents - totalExpensesCents))
            put("despesasPendentesFormatado", DateTimeUtils.formatBrl(pendingExpensesCents))
            put("despesasPorCategoria", buildJsonArray {
                byCategory.forEach { (catName, cents) ->
                    val isSensitiveCat = discretionConfig.sensitiveCategoryNames.any { normalize(it) == normalize(catName) }
                    add(buildJsonObject {
                        put("categoria", if (discretionConfig.discreetModeEnabled || isSensitiveCat) "Categoria privada" else catName)
                        put("valorFormatado", DateTimeUtils.formatBrl(cents))
                    })
                }
            })
            put("principaisLancamentos", buildJsonArray {
                topItems.forEach { item ->
                    val tx = item.transaction
                    val catName = item.category?.name.orEmpty()
                    val fallback = if (tx.type == TransactionType.INCOME) "Receita privada" else "Despesa privada"
                    val (safeDesc, wasMasked) = AiPrivacyMasker.maskTitle(
                        originalTitle = tx.description,
                        secondaryText = tx.notes,
                        categoryName = catName,
                        fallbackLabel = fallback,
                        config = discretionConfig
                    )
                    if (wasMasked) maskedCount++
                    add(buildJsonObject {
                        put("data", DateTimeUtils.toLocalDate(tx.occurredAt).toString())
                        put("tipo", tx.type.label)
                        put("descricao", safeDesc)
                        put("valorFormatado", DateTimeUtils.formatBrl(tx.amountCents))
                        put("status", tx.status.label)
                        if (!wasMasked && catName.isNotBlank()) put("categoria", catName)
                    })
                }
            })
        }

        val rangeLabel = "${DateTimeUtils.formatDayMonth(startDate)}–${DateTimeUtils.formatDayMonth(endDate)}"
        return LocalToolExecutionResult(
            responsePayload = payload,
            badge = AiExecutedToolBadge(TOOL_RESUMO_FINANCEIRO, "Financeiro $rangeLabel · ${filtered.size} lanç."),
            maskedCount = maskedCount
        )
    }

    private suspend fun executeTasksFilter(
        args: JsonObject,
        today: LocalDate,
        discretionConfig: AiDiscretionConfig
    ): LocalToolExecutionResult {
        val statusFilter = args.str("statusFiltro").uppercase()
        val startDate = args.str("dataInicioIso").takeIf { it.isNotBlank() }?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        val endDate = args.str("dataFimIso").takeIf { it.isNotBlank() }?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        val priorityFilter = args.str("prioridade").uppercase().takeIf { it.isNotBlank() }
            ?.let { runCatching { TaskPriority.valueOf(it) }.getOrNull() }
        val onlyOverdue = args.bool("apenasAtrasadas")

        val allTasks = repository.observeTasksWithDetails().first()
        val nowEpoch = DateTimeUtils.nowEpochMillis()

        val filtered = allTasks.filter { details ->
            val task = details.task
            val isOverdue = AgendaEngine.isTaskOverdue(task, nowEpoch, today)
            if (onlyOverdue && !isOverdue) return@filter false

            when (statusFilter) {
                "OPEN", "ABERTAS", "PENDENTES", "" -> if (task.status.isTerminal) return@filter false
                "COMPLETED", "CONCLUIDAS" -> if (task.status != TaskStatus.COMPLETED) return@filter false
                "ALL", "TODAS" -> Unit
                else -> {
                    val exactStatus = runCatching { TaskStatus.valueOf(statusFilter) }.getOrNull()
                    if (exactStatus != null && task.status != exactStatus) return@filter false
                }
            }

            if (priorityFilter != null && task.priority != priorityFilter) return@filter false

            if (startDate != null || endDate != null) {
                val dueEpoch = task.dueAt ?: return@filter false
                val dueDate = DateTimeUtils.toLocalDate(dueEpoch)
                if (startDate != null && dueDate.isBefore(startDate)) return@filter false
                if (endDate != null && dueDate.isAfter(endDate)) return@filter false
            }
            true
        }.sortedWith(
            compareBy<com.nexus.app.domain.model.TaskWithDetails> { it.task.dueAt ?: Long.MAX_VALUE }
                .thenByDescending { it.task.priority.sortRank }
        )

        val limited = filtered.take(MAX_TASK_ITEMS)
        var maskedCount = 0

        val payload = buildJsonObject {
            put("totalEncontrado", filtered.size)
            put("exibindo", limited.size)
            put("tarefas", buildJsonArray {
                limited.forEach { details ->
                    val task = details.task
                    val catName = details.category?.name.orEmpty()
                    val (safeTitle, wasMasked) = AiPrivacyMasker.maskTitle(
                        originalTitle = task.title,
                        secondaryText = "${task.description} ${task.notes}",
                        categoryName = catName,
                        fallbackLabel = "Tarefa privada",
                        config = discretionConfig
                    )
                    if (wasMasked) maskedCount++

                    add(buildJsonObject {
                        put("titulo", safeTitle)
                        put("prioridade", task.priority.label)
                        put("status", task.status.label)
                        task.dueAt?.let { due ->
                            put("dataVencimento", DateTimeUtils.toLocalDate(due).toString())
                            if (task.hasDueTime) put("horaVencimento", DateTimeUtils.formatTime(due))
                        }
                        if (AgendaEngine.isTaskOverdue(task, nowEpoch, today)) put("atrasada", true)
                        if (!wasMasked && catName.isNotBlank()) put("categoria", catName)
                        if (details.subtasks.isNotEmpty()) {
                            put("subtarefasConcluidas", "${details.completedSubtasksCount}/${details.subtasks.size}")
                        }
                    })
                }
            })
        }

        return LocalToolExecutionResult(
            responsePayload = payload,
            badge = AiExecutedToolBadge(TOOL_TAREFAS_FILTRO, "Tarefas · ${filtered.size} encontrada(s)"),
            maskedCount = maskedCount
        )
    }

    private fun parseDateOrDefault(raw: String, default: LocalDate): LocalDate =
        runCatching { LocalDate.parse(raw.trim()) }.getOrDefault(default)

    private fun JsonObject.str(key: String): String =
        (this[key] as? JsonPrimitive)?.content?.trim().orEmpty()

    private fun JsonObject.bool(key: String): Boolean =
        (this[key] as? JsonPrimitive)?.content?.equals("true", ignoreCase = true) == true

    private fun normalize(raw: String): String {
        val nfd = Normalizer.normalize(raw.trim().lowercase(), Normalizer.Form.NFD)
        return Regex("""\p{InCombiningDiacriticalMarks}+""").replace(nfd, "")
    }

    companion object {
        const val TOOL_AGENDA_PERIODO = "consultarAgendaPorPeriodo"
        const val TOOL_HORARIOS_LIVRES = "consultarHorariosLivres"
        const val TOOL_RESUMO_FINANCEIRO = "consultarResumoFinanceiro"
        const val TOOL_TAREFAS_FILTRO = "consultarTarefasPorFiltro"
        const val TOOL_CRM_LEADS = "consultarCrmLeads"
        const val TOOL_TREINO_HABITOS = "consultarTreinoEHabitos"

        private const val MAX_AGENDA_ITEMS = 45
        private const val MAX_TASK_ITEMS = 30
        private val HH_MM: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

        fun computeFreeSlots(
            busyBlocks: List<Pair<LocalTime, LocalTime>>,
            dayStart: LocalTime = LocalTime.of(8, 0),
            dayEnd: LocalTime = LocalTime.of(22, 0),
            allDayBlocked: Boolean = false
        ): List<Pair<LocalTime, LocalTime>> {
            if (allDayBlocked || !dayEnd.isAfter(dayStart)) return emptyList()
            val clamped = busyBlocks
                .mapNotNull { (start, end) ->
                    val s = if (start.isBefore(dayStart)) dayStart else start
                    val e = if (end.isAfter(dayEnd)) dayEnd else end
                    if (e.isAfter(s)) s to e else null
                }
                .sortedBy { it.first }

            if (clamped.isEmpty()) return listOf(dayStart to dayEnd)

            val merged = mutableListOf<Pair<LocalTime, LocalTime>>()
            for (block in clamped) {
                if (merged.isEmpty() || block.first.isAfter(merged.last().second)) {
                    merged.add(block)
                } else if (block.second.isAfter(merged.last().second)) {
                    merged[merged.lastIndex] = merged.last().first to block.second
                }
            }

            val free = mutableListOf<Pair<LocalTime, LocalTime>>()
            var cursor = dayStart
            for ((busyStart, busyEnd) in merged) {
                if (busyStart.isAfter(cursor)) {
                    free.add(cursor to busyStart)
                }
                if (busyEnd.isAfter(cursor)) {
                    cursor = busyEnd
                }
            }
            if (dayEnd.isAfter(cursor)) {
                free.add(cursor to dayEnd)
            }
            return free
        }
    }
}
