package com.nexus.app.data.ai.appfunctions

import com.nexus.app.data.ai.NexusAiQueryTools
import com.nexus.app.data.ai.NexusAiService
import com.nexus.app.data.ai.SmartAppointmentDraft
import com.nexus.app.data.ai.SmartEventDraft
import com.nexus.app.data.ai.SmartTaskDraft
import com.nexus.app.data.ai.SmartTransactionDraft
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.time.LocalDate
import kotlin.math.roundToLong

/**
 * Fachada Hands-Free unificada do NEXUS pronta para Jetpack AppFunctions (`androidx.appfunctions:1.0.0`).
 *
 * Todas as ações reutilizam diretamente a camada de serviço/domínio [NexusAiService],
 * preservando validação, categorias, cartões e o Escudo de Discrição (privacidade por design).
 *
 * Nota de compatibilidade: `androidx.appfunctions:1.0.0` exige `compileSdk = 37` e AGP `9.1.0+`.
 * Esta classe já encapsula o contrato completo e documentado (KDoc) para delegação direta de um
 * `@AppFunctionServiceEntryPoint` assim que a migração de toolchain for ativada.
 */
class NexusAppFunctionsHandler(
    private val aiService: NexusAiService
) {

    /**
     * Cria uma nova tarefa no aplicativo NEXUS com título, prioridade, prazo opcional e subtarefas.
     *
     * @param titulo Título claro e objetivo da tarefa a ser executada.
     * @param prioridade Prioridade da tarefa: LOW, NORMAL, HIGH ou URGENT (padrão NORMAL).
     * @param dataVencimentoIso Data de vencimento opcional no formato YYYY-MM-DD.
     * @param horaVencimento Hora opcional no formato HH:mm (24h).
     * @param subtarefas Lista opcional de etapas/subtarefas.
     * @param categoriaNome Nome opcional da categoria existente no NEXUS.
     * @param notas Observações adicionais opcionais.
     */
    suspend fun criarTarefa(
        titulo: String,
        prioridade: String = "NORMAL",
        dataVencimentoIso: String? = null,
        horaVencimento: String? = null,
        subtarefas: List<String> = emptyList(),
        categoriaNome: String = "",
        notas: String = ""
    ): AppFunctionExecutionResult {
        val cleanTitle = titulo.trim()
        if (cleanTitle.isEmpty()) {
            return AppFunctionExecutionResult(
                success = false,
                summary = "Informe um título para criar a tarefa no NEXUS."
            )
        }
        val draft = SmartTaskDraft(
            title = cleanTitle,
            dueDateIso = dataVencimentoIso?.trim()?.takeIf { isValidIsoDate(it) },
            dueTime = horaVencimento?.trim()?.takeIf { isValidHhMm(it) },
            priority = prioridade.trim().uppercase().ifEmpty { "NORMAL" },
            categoryName = categoriaNome.trim(),
            notes = notas.trim(),
            subtasks = subtarefas.map { it.trim() }.filter { it.isNotEmpty() }
        )
        return aiService.createTask(draft).fold(
            onSuccess = { id ->
                AppFunctionExecutionResult(
                    success = true,
                    recordId = id,
                    summary = "Tarefa \"$cleanTitle\" criada no NEXUS."
                )
            },
            onFailure = { err ->
                AppFunctionExecutionResult(
                    success = false,
                    summary = err.message ?: "Não foi possível criar a tarefa no NEXUS."
                )
            }
        )
    }

    /**
     * Agenda um compromisso com data e horário marcados no NEXUS (ex.: reunião, consulta, treino, aula).
     *
     * @param titulo Título do compromisso.
     * @param dataIso Data no formato YYYY-MM-DD (se omitida, usa hoje).
     * @param horaInicio Hora de início no formato HH:mm (padrão 09:00).
     * @param horaFim Hora de término no formato HH:mm (opcional; padrão +1h).
     * @param local Endereço ou local textual do compromisso.
     * @param link Link da reunião ou Google Maps.
     * @param categoriaNome Nome opcional de categoria existente.
     * @param notas Anotações adicionais.
     * @param checklist Itens de checklist do compromisso.
     */
    suspend fun criarCompromisso(
        titulo: String,
        dataIso: String? = null,
        horaInicio: String = "09:00",
        horaFim: String? = null,
        local: String = "",
        link: String = "",
        categoriaNome: String = "",
        notas: String = "",
        checklist: List<String> = emptyList()
    ): AppFunctionExecutionResult {
        val cleanTitle = titulo.trim()
        if (cleanTitle.isEmpty()) {
            return AppFunctionExecutionResult(
                success = false,
                summary = "Informe um título para agendar o compromisso no NEXUS."
            )
        }
        val resolvedDate = dataIso?.trim()?.takeIf { isValidIsoDate(it) } ?: LocalDate.now().toString()
        val resolvedStart = horaInicio.trim().takeIf { isValidHhMm(it) } ?: "09:00"
        val resolvedEnd = horaFim?.trim()?.takeIf { isValidHhMm(it) } ?: addOneHour(resolvedStart)

        val draft = SmartAppointmentDraft(
            title = cleanTitle,
            dateIso = resolvedDate,
            startTime = resolvedStart,
            endTime = resolvedEnd,
            location = local.trim(),
            link = link.trim(),
            categoryName = categoriaNome.trim(),
            notes = notas.trim(),
            checklist = checklist.map { it.trim() }.filter { it.isNotEmpty() }
        )
        return aiService.createAppointment(draft).fold(
            onSuccess = { id ->
                AppFunctionExecutionResult(
                    success = true,
                    recordId = id,
                    summary = "Compromisso \"$cleanTitle\" agendado para $resolvedDate às $resolvedStart."
                )
            },
            onFailure = { err ->
                AppFunctionExecutionResult(
                    success = false,
                    summary = err.message ?: "Não foi possível agendar o compromisso no NEXUS."
                )
            }
        )
    }

    /**
     * Cria um evento especial/social no NEXUS (ex.: show, festa, viagem, aniversário, congresso).
     *
     * @param nome Nome do evento.
     * @param dataIso Data no formato YYYY-MM-DD.
     * @param horaInicio Hora de início HH:mm (padrão 12:00).
     * @param horaFim Hora de término HH:mm (opcional; padrão +2h).
     * @param localNome Nome do local do evento.
     * @param endereco Endereço textual.
     * @param cidade Cidade do evento.
     * @param mapsUrl Link do Google Maps.
     * @param linkOficial Link oficial ou ingressos.
     * @param notas Anotações do evento.
     */
    suspend fun criarEvento(
        nome: String,
        dataIso: String? = null,
        horaInicio: String = "12:00",
        horaFim: String? = null,
        localNome: String = "",
        endereco: String = "",
        cidade: String = "",
        mapsUrl: String = "",
        linkOficial: String = "",
        notas: String = ""
    ): AppFunctionExecutionResult {
        val cleanName = nome.trim()
        if (cleanName.isEmpty()) {
            return AppFunctionExecutionResult(
                success = false,
                summary = "Informe o nome do evento para salvar no NEXUS."
            )
        }
        val resolvedDate = dataIso?.trim()?.takeIf { isValidIsoDate(it) } ?: LocalDate.now().toString()
        val resolvedStart = horaInicio.trim().takeIf { isValidHhMm(it) } ?: "12:00"
        val resolvedEnd = horaFim?.trim()?.takeIf { isValidHhMm(it) } ?: addOneHour(addOneHour(resolvedStart))

        val draft = SmartEventDraft(
            name = cleanName,
            dateIso = resolvedDate,
            startTime = resolvedStart,
            endTime = resolvedEnd,
            locationName = localNome.trim(),
            address = endereco.trim(),
            city = cidade.trim(),
            mapsUrl = mapsUrl.trim(),
            officialLink = linkOficial.trim(),
            notes = notas.trim()
        )
        return aiService.createEvent(draft).fold(
            onSuccess = { id ->
                AppFunctionExecutionResult(
                    success = true,
                    recordId = id,
                    summary = "Evento \"$cleanName\" salvo para $resolvedDate às $resolvedStart."
                )
            },
            onFailure = { err ->
                AppFunctionExecutionResult(
                    success = false,
                    summary = err.message ?: "Não foi possível salvar o evento no NEXUS."
                )
            }
        )
    }

    /**
     * Registra uma receita ou despesa financeira no NEXUS.
     *
     * @param descricao Descrição curta do lançamento (ex.: "Supermercado", "Freela").
     * @param valorReais Valor positivo em reais (ex.: 45.90).
     * @param tipo EXPENSE (despesa, padrão) ou INCOME (receita).
     * @param dataIso Data no formato YYYY-MM-DD (se omitida, usa hoje).
     * @param categoriaNome Nome opcional da categoria financeira.
     * @param metodoPagamento PIX, CREDIT_CARD, DEBIT, CASH, BANK_TRANSFER, BOLETO ou OTHER.
     * @param cartaoNome Nome opcional do cartão de crédito cadastrado no NEXUS.
     * @param status SETTLED (pago/recebido) ou PENDING (pendente).
     * @param notas Observações adicionais.
     */
    suspend fun registrarTransacao(
        descricao: String,
        valorReais: Double,
        tipo: String = "EXPENSE",
        dataIso: String? = null,
        categoriaNome: String = "",
        metodoPagamento: String = "PIX",
        cartaoNome: String = "",
        status: String = "SETTLED",
        notas: String = ""
    ): AppFunctionExecutionResult {
        val cleanDesc = descricao.trim()
        val amountCents = (valorReais * 100.0).roundToLong()
        if (cleanDesc.isEmpty() || amountCents <= 0L) {
            return AppFunctionExecutionResult(
                success = false,
                summary = "Informe descrição e valor positivo para registrar no financeiro do NEXUS."
            )
        }
        val resolvedDate = dataIso?.trim()?.takeIf { isValidIsoDate(it) } ?: LocalDate.now().toString()
        val draft = SmartTransactionDraft(
            description = cleanDesc,
            type = if (tipo.equals("INCOME", ignoreCase = true)) "INCOME" else "EXPENSE",
            amountCents = amountCents,
            dateIso = resolvedDate,
            categoryName = categoriaNome.trim(),
            paymentMethod = metodoPagamento.trim().uppercase().ifEmpty { "PIX" },
            creditCardName = cartaoNome.trim(),
            status = status.trim().uppercase().ifEmpty { "SETTLED" },
            notes = notas.trim()
        )
        return aiService.createTransaction(draft).fold(
            onSuccess = { id ->
                val formatted = "R$ %.2f".format(valorReais).replace('.', ',')
                AppFunctionExecutionResult(
                    success = true,
                    recordId = id,
                    summary = "Lançamento \"$cleanDesc\" ($formatted) registrado no NEXUS."
                )
            },
            onFailure = { err ->
                AppFunctionExecutionResult(
                    success = false,
                    summary = err.message ?: "Não foi possível registrar o lançamento financeiro."
                )
            }
        )
    }

    /**
     * Consulta um recorte curto da agenda do usuário aplicando obrigatoriamente o Escudo de Discrição.
     * Nunca retorna o banco inteiro; respeita o Modo Discreto e palavras-chave/categorias sensíveis.
     */
    suspend fun consultarResumoAgenda(
        dataInicioIso: String,
        dataFimIso: String,
        today: LocalDate = LocalDate.now()
    ): AppFunctionExecutionResult {
        val args = buildJsonObject {
            put("dataInicioIso", dataInicioIso)
            put("dataFimIso", dataFimIso)
            put("tipoFiltro", "ALL")
        }
        val res = aiService.executeLocalQueryTool(
            toolName = NexusAiQueryTools.TOOL_AGENDA_PERIODO,
            args = args,
            today = today
        )
        return AppFunctionExecutionResult(
            success = true,
            summary = res.badge.summaryLabel,
            payloadJson = res.responsePayload.toString()
        )
    }

    /**
     * Retorna a memória pessoal de preferências configurada no NEXUS para personalizar o assistente externo,
     * SOMENTE quando o usuário tiver autorizado explicitamente o compartilhamento com assistentes externos.
     */
    fun obterMemoriaPessoalUsuario(): AppFunctionExecutionResult {
        val memory = aiService.getPersonalMemory()
        if (!memory.enabled || !memory.allowExternalAssistant) {
            return AppFunctionExecutionResult(
                success = false,
                summary = "Leitura da memória pessoal por assistentes externos está desativada nas configurações do NEXUS IA."
            )
        }
        val content = memory.effectiveContentForPrompt()
        if (content.isBlank()) {
            return AppFunctionExecutionResult(
                success = true,
                summary = "O usuário ainda não preencheu preferências na memória pessoal do NEXUS.",
                payloadJson = ""
            )
        }
        return AppFunctionExecutionResult(
            success = true,
            summary = "Memória pessoal do NEXUS carregada (${memory.lineCount} linhas).",
            payloadJson = content
        )
    }

    private fun isValidIsoDate(raw: String): Boolean =
        runCatching { LocalDate.parse(raw) }.isSuccess

    private fun isValidHhMm(raw: String): Boolean =
        Regex("""^\d{2}:\d{2}$""").matches(raw)

    private fun addOneHour(hhmm: String): String {
        val parts = hhmm.split(":")
        val h = ((parts.getOrNull(0)?.toIntOrNull() ?: 9) + 1).coerceAtMost(23)
        val m = (parts.getOrNull(1)?.toIntOrNull() ?: 0).coerceIn(0, 59)
        return "%02d:%02d".format(h, m)
    }
}
