package com.nexus.app.data.ingestion

import com.nexus.app.data.db.entity.AppointmentEntity
import com.nexus.app.data.db.entity.EventEntity
import com.nexus.app.data.db.entity.PersonalGoalEntity
import com.nexus.app.data.db.entity.ProjectEntity
import com.nexus.app.data.db.entity.ScheduleChecklistItemEntity
import com.nexus.app.data.db.entity.SubtaskEntity
import com.nexus.app.data.db.entity.TaskEntity
import com.nexus.app.data.db.entity.TaskRecurrenceEntity
import com.nexus.app.data.db.entity.TransactionEntity
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.decodeFromJsonElement

internal val structuredStrictJson = Json {
    ignoreUnknownKeys = false
    isLenient = false
    coerceInputValues = false
}

internal sealed interface OperationPlan {
    val targetEntityId: String
    suspend fun apply(activeGateway: StructuredInputGateway)

    data class UpsertTaskWithSubtasks(
        val entity: TaskEntity,
        val subtasks: List<SubtaskEntity>
    ) : OperationPlan {
        override val targetEntityId: String get() = entity.id
        override suspend fun apply(activeGateway: StructuredInputGateway) {
            activeGateway.insertTask(entity)
            if (subtasks.isNotEmpty()) {
                activeGateway.insertSubtasks(subtasks)
            }
        }
    }

    data class UpsertChecklist(
        val taskId: String,
        val subtasks: List<SubtaskEntity>
    ) : OperationPlan {
        override val targetEntityId: String get() = subtasks.firstOrNull()?.id ?: taskId
        override suspend fun apply(activeGateway: StructuredInputGateway) {
            activeGateway.insertSubtasks(subtasks)
        }
    }

    data class UpsertAppointment(
        val entity: AppointmentEntity,
        val checklist: List<ScheduleChecklistItemEntity> = emptyList()
    ) : OperationPlan {
        override val targetEntityId: String get() = entity.id
        override suspend fun apply(activeGateway: StructuredInputGateway) {
            activeGateway.insertAppointment(entity)
            if (checklist.isNotEmpty()) {
                activeGateway.insertScheduleChecklistItems(checklist)
            }
        }
    }

    data class UpsertEvent(
        val entity: EventEntity,
        val checklist: List<ScheduleChecklistItemEntity> = emptyList()
    ) : OperationPlan {
        override val targetEntityId: String get() = entity.id
        override suspend fun apply(activeGateway: StructuredInputGateway) {
            activeGateway.insertEvent(entity)
            if (checklist.isNotEmpty()) {
                activeGateway.insertScheduleChecklistItems(checklist)
            }
        }
    }

    data class UpsertTaskRecurrence(val entity: TaskRecurrenceEntity) : OperationPlan {
        override val targetEntityId: String get() = entity.id
        override suspend fun apply(activeGateway: StructuredInputGateway) =
            activeGateway.insertTaskRecurrence(entity)
    }

    data class UpsertProject(val entity: ProjectEntity) : OperationPlan {
        override val targetEntityId: String get() = entity.id
        override suspend fun apply(activeGateway: StructuredInputGateway) =
            activeGateway.insertProject(entity)
    }

    data class UpsertPersonalGoal(val entity: PersonalGoalEntity) : OperationPlan {
        override val targetEntityId: String get() = entity.id
        override suspend fun apply(activeGateway: StructuredInputGateway) =
            activeGateway.insertPersonalGoal(entity)
    }

    data class UpsertTransaction(val entity: TransactionEntity) : OperationPlan {
        override val targetEntityId: String get() = entity.id
        override suspend fun apply(activeGateway: StructuredInputGateway) =
            activeGateway.insertTransaction(entity)
    }
}

internal class BatchAbortException(
    val causeReceipt: StructuredOperationReceipt,
    val partialReceipts: List<StructuredOperationReceipt>
) : RuntimeException(causeReceipt.rejectionReason)

internal fun validateEnvelopeHeader(envelope: StructuredInputEnvelope): String? {
    if (envelope.contractVersion != StructuredInputEnvelope.CURRENT_CONTRACT_VERSION) {
        return "Versão de contrato incompatível (v${envelope.contractVersion}). " +
            "Suportado: v${StructuredInputEnvelope.CURRENT_CONTRACT_VERSION}."
    }
    if (envelope.source.isBlank() && envelope.operations.any { it.source.isBlank() }) {
        return "Campo obrigatório 'source' ausente no envelope e em operação(ões)."
    }
    if (envelope.createdAt < 0L) {
        return "Campo 'createdAt' negativo no envelope."
    }
    return null
}

internal fun validateOperationHeader(
    operation: StructuredInputOperation,
    envelope: StructuredInputEnvelope,
    effectiveSource: String
): String? {
    if (operation.operationId.isBlank()) {
        return "Campo obrigatório 'operationId' ausente."
    }
    if (operation.contractVersion != StructuredInputEnvelope.CURRENT_CONTRACT_VERSION) {
        return "Versão de contrato da operação incompatível (v${operation.contractVersion}). " +
            "Suportado: v${StructuredInputEnvelope.CURRENT_CONTRACT_VERSION}."
    }
    if (operation.contractVersion != envelope.contractVersion) {
        return "Divergência entre contractVersion do envelope (v${envelope.contractVersion}) e da operação (v${operation.contractVersion})."
    }
    if (effectiveSource.isBlank()) {
        return "Campo obrigatório 'source' ausente."
    }
    if (operation.createdAt < 0L) {
        return "Campo 'createdAt' negativo na operação."
    }
    if (StructuredOperationAction.fromRawOrNull(operation.action) == null) {
        return "Ação inválida: '${operation.action}'. Use CREATE, UPDATE ou UPSERT."
    }
    return null
}

internal fun receiptToPreviewItem(receipt: StructuredOperationReceipt): StructuredPreviewItem {
    val outcome = when (receipt.processingState) {
        StructuredProcessingState.APPLIED -> StructuredPreviewOutcome.WILL_CREATE
        StructuredProcessingState.UPDATED -> StructuredPreviewOutcome.WILL_UPDATE
        StructuredProcessingState.DUPLICATE_IGNORED -> StructuredPreviewOutcome.DUPLICATE_IGNORED
        StructuredProcessingState.CONFLICT_PRESERVED_LOCAL -> StructuredPreviewOutcome.CONFLICT_PRESERVED_LOCAL
        else -> StructuredPreviewOutcome.REJECTED
    }
    val title = receipt.entityTitle?.takeIf { it.isNotBlank() }
        ?: receipt.targetEntityId
        ?: receipt.operationId
    val detail = receipt.rejectionReason ?: receipt.resultDetail.orEmpty()
    return StructuredPreviewItem(
        operationId = receipt.operationId,
        entityTypeRaw = receipt.entityTypeRaw,
        entityType = receipt.entityType,
        targetEntityId = receipt.targetEntityId,
        displayTitle = title,
        outcome = outcome,
        detail = detail,
        checklistItemsCount = receipt.checklistItemsCount,
        source = receipt.source,
        createdAt = receipt.createdAt
    )
}

internal suspend fun applyPlan(
    activeGateway: StructuredInputGateway,
    opId: String,
    operation: StructuredInputOperation,
    entityType: StructuredEntityType,
    plan: OperationPlan,
    effectiveSource: String,
    effectiveCreatedAt: Long,
    now: Long,
    detail: String,
    isUpdate: Boolean = false,
    entityTitle: String? = null,
    checklistItemsCount: Int = 0
): StructuredOperationReceipt {
    val state = if (isUpdate) StructuredProcessingState.UPDATED else StructuredProcessingState.APPLIED
    val actionTaken = if (isUpdate) "UPDATE" else "CREATE"
    plan.apply(activeGateway)
    activeGateway.recordOperationOutcome(
        operationId = opId,
        state = state,
        detail = "$detail [entityType=${entityType.name}, targetId=${plan.targetEntityId}, source=$effectiveSource]",
        occurredAt = now
    )
    return StructuredOperationReceipt(
        operationId = opId,
        entityTypeRaw = operation.entityType,
        entityType = entityType,
        targetEntityId = plan.targetEntityId,
        contractVersion = operation.contractVersion,
        source = effectiveSource,
        createdAt = effectiveCreatedAt,
        processingState = state,
        resultDetail = detail,
        entityTitle = entityTitle,
        checklistItemsCount = checklistItemsCount,
        actionTaken = actionTaken
    )
}

internal suspend fun recordLocalConflict(
    activeGateway: StructuredInputGateway,
    opId: String,
    operation: StructuredInputOperation,
    entityType: StructuredEntityType,
    targetId: String,
    effectiveSource: String,
    effectiveCreatedAt: Long,
    now: Long,
    detail: String,
    entityTitle: String? = null
): StructuredOperationReceipt {
    activeGateway.recordOperationOutcome(
        operationId = opId,
        state = StructuredProcessingState.CONFLICT_PRESERVED_LOCAL,
        detail = "$detail [entityType=${entityType.name}, targetId=$targetId, source=$effectiveSource]",
        occurredAt = now
    )
    return StructuredOperationReceipt(
        operationId = opId,
        entityTypeRaw = operation.entityType,
        entityType = entityType,
        targetEntityId = targetId,
        contractVersion = operation.contractVersion,
        source = effectiveSource,
        createdAt = effectiveCreatedAt,
        processingState = StructuredProcessingState.CONFLICT_PRESERVED_LOCAL,
        resultDetail = detail,
        entityTitle = entityTitle,
        actionTaken = "NONE"
    )
}

internal inline fun <reified T> decodeData(dataObj: JsonElement): Result<T> =
    try {
        Result.success(structuredStrictJson.decodeFromJsonElement<T>(dataObj))
    } catch (ex: Exception) {
        Result.failure(IllegalArgumentException("Payload 'data' inválido para o contrato: ${ex.message}"))
    }

internal inline fun <reified E : Enum<E>> parseEnumStrict(raw: String, fieldName: String): E? {
    val clean = raw.trim()
    if (clean.isEmpty()) return null
    return enumValues<E>().firstOrNull { it.name.equals(clean, ignoreCase = true) }
}

internal fun rejectReceipt(
    opId: String,
    operation: StructuredInputOperation,
    entityType: StructuredEntityType?,
    effectiveSource: String,
    effectiveCreatedAt: Long,
    err: Throwable,
    entityTitle: String? = null
): StructuredOperationReceipt = rejectReceipt(
    opId = opId,
    operation = operation,
    entityType = entityType,
    effectiveSource = effectiveSource,
    effectiveCreatedAt = effectiveCreatedAt,
    reason = err.message ?: "Dados inválidos.",
    entityTitle = entityTitle
)

internal fun rejectReceipt(
    opId: String,
    operation: StructuredInputOperation,
    entityType: StructuredEntityType?,
    effectiveSource: String,
    effectiveCreatedAt: Long,
    reason: String,
    entityTitle: String? = null
): StructuredOperationReceipt = StructuredOperationReceipt(
    operationId = opId,
    entityTypeRaw = operation.entityType,
    entityType = entityType,
    targetEntityId = null,
    contractVersion = operation.contractVersion,
    source = effectiveSource,
    createdAt = effectiveCreatedAt,
    processingState = StructuredProcessingState.REJECTED,
    rejectionReason = reason,
    entityTitle = entityTitle,
    actionTaken = "NONE"
)

internal fun rejectEnvelope(
    envelope: StructuredInputEnvelope,
    atomicBatch: Boolean,
    reason: String
): StructuredBatchResult {
    val receipts = envelope.operations.map { op ->
        StructuredOperationReceipt(
            operationId = op.operationId.trim().ifEmpty { "(sem operationId)" },
            entityTypeRaw = op.entityType,
            entityType = StructuredEntityType.fromRawOrNull(op.entityType),
            targetEntityId = null,
            contractVersion = op.contractVersion,
            source = op.source.trim().ifEmpty { envelope.source.trim() },
            createdAt = if (op.createdAt > 0L) op.createdAt else envelope.createdAt,
            processingState = StructuredProcessingState.REJECTED,
            rejectionReason = reason,
            actionTaken = "NONE"
        )
    }
    return buildBatchResult(
        contractVersion = envelope.contractVersion,
        source = envelope.source.trim(),
        atomicBatch = atomicBatch,
        receipts = receipts,
        envelopeError = reason
    )
}

internal fun buildBatchResult(
    contractVersion: Int,
    source: String,
    atomicBatch: Boolean,
    receipts: List<StructuredOperationReceipt>,
    envelopeError: String? = null
): StructuredBatchResult = StructuredBatchResult(
    contractVersion = contractVersion,
    source = source,
    atomicBatch = atomicBatch,
    totalOperations = receipts.size,
    appliedCount = receipts.count { it.processingState == StructuredProcessingState.APPLIED },
    updatedCount = receipts.count { it.processingState == StructuredProcessingState.UPDATED },
    duplicateIgnoredCount = receipts.count { it.processingState == StructuredProcessingState.DUPLICATE_IGNORED },
    conflictPreservedLocalCount = receipts.count { it.processingState == StructuredProcessingState.CONFLICT_PRESERVED_LOCAL },
    rejectedCount = receipts.count { it.processingState == StructuredProcessingState.REJECTED },
    failedRolledBackCount = receipts.count { it.processingState == StructuredProcessingState.FAILED_ROLLED_BACK },
    receipts = receipts,
    envelopeError = envelopeError
)
