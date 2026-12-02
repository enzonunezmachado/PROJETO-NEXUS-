package com.nexus.app.data.ingestion

import com.nexus.app.core.DateTimeUtils

class StructuredInputProcessor(
    private val gateway: StructuredInputGateway,
    private val clockMillis: () -> Long = { DateTimeUtils.nowEpochMillis() }
) {

    suspend fun previewJson(rawJson: String): StructuredBatchPreview {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty()) {
            return StructuredBatchPreview(
                contractVersion = 0,
                source = "",
                totalOperations = 0,
                willCreateCount = 0,
                willUpdateCount = 0,
                duplicateIgnoredCount = 0,
                conflictPreservedLocalCount = 0,
                rejectedCount = 0,
                items = emptyList(),
                envelopeError = "Conteúdo JSON vazio."
            )
        }
        val envelope = try {
            structuredStrictJson.decodeFromString(StructuredInputEnvelope.serializer(), trimmed)
        } catch (ex: Exception) {
            return StructuredBatchPreview(
                contractVersion = 0,
                source = "",
                totalOperations = 0,
                willCreateCount = 0,
                willUpdateCount = 0,
                duplicateIgnoredCount = 0,
                conflictPreservedLocalCount = 0,
                rejectedCount = 0,
                items = emptyList(),
                envelopeError = "JSON estruturado inválido ou incompatível com o contrato: ${ex.message}"
            )
        }
        return previewEnvelope(envelope)
    }

    suspend fun previewEnvelope(envelope: StructuredInputEnvelope): StructuredBatchPreview {
        val envelopeError = validateEnvelopeHeader(envelope)
        if (envelopeError != null) {
            val rejectedItems = envelope.operations.map { op ->
                StructuredPreviewItem(
                    operationId = op.operationId.trim().ifEmpty { "(sem operationId)" },
                    entityTypeRaw = op.entityType,
                    entityType = StructuredEntityType.fromRawOrNull(op.entityType),
                    targetEntityId = null,
                    displayTitle = op.operationId.trim().ifEmpty { op.entityType },
                    outcome = StructuredPreviewOutcome.REJECTED,
                    detail = envelopeError,
                    source = op.source.trim().ifEmpty { envelope.source.trim() },
                    createdAt = if (op.createdAt > 0L) op.createdAt else envelope.createdAt
                )
            }
            return StructuredBatchPreview(
                contractVersion = envelope.contractVersion,
                source = envelope.source.trim(),
                totalOperations = rejectedItems.size,
                willCreateCount = 0,
                willUpdateCount = 0,
                duplicateIgnoredCount = 0,
                conflictPreservedLocalCount = 0,
                rejectedCount = rejectedItems.size,
                items = rejectedItems,
                envelopeError = envelopeError
            )
        }

        if (envelope.operations.isEmpty()) {
            return StructuredBatchPreview(
                contractVersion = envelope.contractVersion,
                source = envelope.source.trim(),
                totalOperations = 0,
                willCreateCount = 0,
                willUpdateCount = 0,
                duplicateIgnoredCount = 0,
                conflictPreservedLocalCount = 0,
                rejectedCount = 0,
                items = emptyList()
            )
        }

        val overlay = PreviewOverlayGateway(gateway)
        val previewItems = envelope.operations.map { op ->
            val opId = op.operationId.trim()
            val effectiveSource = op.source.trim().ifEmpty { envelope.source.trim() }
            val effectiveCreatedAt = when {
                op.createdAt > 0L -> op.createdAt
                envelope.createdAt > 0L -> envelope.createdAt
                else -> clockMillis()
            }
            val headerError = validateOperationHeader(op, envelope, effectiveSource)
            val receipt = if (headerError != null) {
                rejectReceipt(
                    opId = opId.ifEmpty { "(sem operationId)" },
                    operation = op,
                    entityType = StructuredEntityType.fromRawOrNull(op.entityType),
                    effectiveSource = effectiveSource,
                    effectiveCreatedAt = effectiveCreatedAt,
                    reason = headerError
                )
            } else {
                executeSingleInsideTransaction(
                    activeGateway = overlay,
                    operation = op,
                    opId = opId,
                    effectiveSource = effectiveSource,
                    effectiveCreatedAt = effectiveCreatedAt
                )
            }
            receiptToPreviewItem(receipt)
        }

        return StructuredBatchPreview(
            contractVersion = envelope.contractVersion,
            source = envelope.source.trim(),
            totalOperations = previewItems.size,
            willCreateCount = previewItems.count { it.outcome == StructuredPreviewOutcome.WILL_CREATE },
            willUpdateCount = previewItems.count { it.outcome == StructuredPreviewOutcome.WILL_UPDATE },
            duplicateIgnoredCount = previewItems.count { it.outcome == StructuredPreviewOutcome.DUPLICATE_IGNORED },
            conflictPreservedLocalCount = previewItems.count { it.outcome == StructuredPreviewOutcome.CONFLICT_PRESERVED_LOCAL },
            rejectedCount = previewItems.count { it.outcome == StructuredPreviewOutcome.REJECTED },
            items = previewItems
        )
    }

    suspend fun processJson(
        rawJson: String,
        atomicBatch: Boolean = false
    ): StructuredBatchResult {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty()) {
            return StructuredBatchResult(
                contractVersion = 0,
                source = "",
                atomicBatch = atomicBatch,
                totalOperations = 0,
                appliedCount = 0,
                duplicateIgnoredCount = 0,
                conflictPreservedLocalCount = 0,
                rejectedCount = 0,
                failedRolledBackCount = 0,
                receipts = emptyList(),
                envelopeError = "Conteúdo JSON vazio."
            )
        }

        val envelope = try {
            structuredStrictJson.decodeFromString(StructuredInputEnvelope.serializer(), trimmed)
        } catch (ex: Exception) {
            return StructuredBatchResult(
                contractVersion = 0,
                source = "",
                atomicBatch = atomicBatch,
                totalOperations = 0,
                appliedCount = 0,
                duplicateIgnoredCount = 0,
                conflictPreservedLocalCount = 0,
                rejectedCount = 0,
                failedRolledBackCount = 0,
                receipts = emptyList(),
                envelopeError = "JSON estruturado inválido ou incompatível com o contrato: ${ex.message}"
            )
        }

        return processEnvelope(envelope, atomicBatch = atomicBatch)
    }

    suspend fun processEnvelope(
        envelope: StructuredInputEnvelope,
        atomicBatch: Boolean = false
    ): StructuredBatchResult {
        val envelopeError = validateEnvelopeHeader(envelope)
        if (envelopeError != null) {
            return rejectEnvelope(
                envelope = envelope,
                atomicBatch = atomicBatch,
                reason = envelopeError
            )
        }
        if (envelope.operations.isEmpty()) {
            return StructuredBatchResult(
                contractVersion = envelope.contractVersion,
                source = envelope.source.trim(),
                atomicBatch = atomicBatch,
                totalOperations = 0,
                appliedCount = 0,
                duplicateIgnoredCount = 0,
                conflictPreservedLocalCount = 0,
                rejectedCount = 0,
                failedRolledBackCount = 0,
                receipts = emptyList()
            )
        }

        return if (atomicBatch) {
            processAtomicallyAsBatch(envelope)
        } else {
            val receipts = envelope.operations.map { op ->
                processSingleOperationSafely(op, envelope)
            }
            buildBatchResult(
                contractVersion = envelope.contractVersion,
                source = envelope.source.trim(),
                atomicBatch = false,
                receipts = receipts
            )
        }
    }

    private suspend fun processSingleOperationSafely(
        operation: StructuredInputOperation,
        envelope: StructuredInputEnvelope
    ): StructuredOperationReceipt {
        val opId = operation.operationId.trim()
        val effectiveSource = operation.source.trim().ifEmpty { envelope.source.trim() }
        val effectiveCreatedAt = when {
            operation.createdAt > 0L -> operation.createdAt
            envelope.createdAt > 0L -> envelope.createdAt
            else -> clockMillis()
        }

        val headerError = validateOperationHeader(operation, envelope, effectiveSource)
        if (headerError != null) {
            return StructuredOperationReceipt(
                operationId = opId.ifEmpty { "(sem operationId)" },
                entityTypeRaw = operation.entityType,
                entityType = StructuredEntityType.fromRawOrNull(operation.entityType),
                targetEntityId = null,
                contractVersion = operation.contractVersion,
                source = effectiveSource,
                createdAt = effectiveCreatedAt,
                processingState = StructuredProcessingState.REJECTED,
                rejectionReason = headerError
            )
        }

        return try {
            gateway.inTransaction {
                executeSingleInsideTransaction(
                    activeGateway = gateway,
                    operation = operation,
                    opId = opId,
                    effectiveSource = effectiveSource,
                    effectiveCreatedAt = effectiveCreatedAt
                )
            }
        } catch (ex: Exception) {
            StructuredOperationReceipt(
                operationId = opId,
                entityTypeRaw = operation.entityType,
                entityType = StructuredEntityType.fromRawOrNull(operation.entityType),
                targetEntityId = null,
                contractVersion = operation.contractVersion,
                source = effectiveSource,
                createdAt = effectiveCreatedAt,
                processingState = StructuredProcessingState.FAILED_ROLLED_BACK,
                rejectionReason = "Falha transacional revertida sem alterações parciais: ${ex.message}"
            )
        }
    }

    private suspend fun processAtomicallyAsBatch(
        envelope: StructuredInputEnvelope
    ): StructuredBatchResult {
        return try {
            val receipts = gateway.inTransaction {
                val list = mutableListOf<StructuredOperationReceipt>()
                for (op in envelope.operations) {
                    val opId = op.operationId.trim()
                    val effectiveSource = op.source.trim().ifEmpty { envelope.source.trim() }
                    val effectiveCreatedAt = when {
                        op.createdAt > 0L -> op.createdAt
                        envelope.createdAt > 0L -> envelope.createdAt
                        else -> clockMillis()
                    }
                    val headerError = validateOperationHeader(op, envelope, effectiveSource)
                    if (headerError != null) {
                        val rejected = StructuredOperationReceipt(
                            operationId = opId.ifEmpty { "(sem operationId)" },
                            entityTypeRaw = op.entityType,
                            entityType = StructuredEntityType.fromRawOrNull(op.entityType),
                            targetEntityId = null,
                            contractVersion = op.contractVersion,
                            source = effectiveSource,
                            createdAt = effectiveCreatedAt,
                            processingState = StructuredProcessingState.REJECTED,
                            rejectionReason = headerError
                        )
                        list.add(rejected)
                        throw BatchAbortException(rejected, list.toList())
                    }
                    val receipt = executeSingleInsideTransaction(
                        activeGateway = gateway,
                        operation = op,
                        opId = opId,
                        effectiveSource = effectiveSource,
                        effectiveCreatedAt = effectiveCreatedAt
                    )
                    list.add(receipt)
                    if (receipt.processingState == StructuredProcessingState.REJECTED) {
                        throw BatchAbortException(receipt, list.toList())
                    }
                }
                list
            }
            buildBatchResult(
                contractVersion = envelope.contractVersion,
                source = envelope.source.trim(),
                atomicBatch = true,
                receipts = receipts
            )
        } catch (abort: BatchAbortException) {
            val rolledBackReceipts = envelope.operations.mapIndexed { idx, op ->
                val prior = abort.partialReceipts.getOrNull(idx)
                val opId = op.operationId.trim().ifEmpty { "(sem operationId)" }
                val effectiveSource = op.source.trim().ifEmpty { envelope.source.trim() }
                val effectiveCreatedAt = if (op.createdAt > 0L) op.createdAt else envelope.createdAt
                when {
                    prior == null -> StructuredOperationReceipt(
                        operationId = opId,
                        entityTypeRaw = op.entityType,
                        entityType = StructuredEntityType.fromRawOrNull(op.entityType),
                        targetEntityId = null,
                        contractVersion = op.contractVersion,
                        source = effectiveSource,
                        createdAt = effectiveCreatedAt,
                        processingState = StructuredProcessingState.FAILED_ROLLED_BACK,
                        rejectionReason = "Lote atômico revertido devido a rejeição em '${abort.causeReceipt.operationId}'."
                    )
                    prior.processingState == StructuredProcessingState.REJECTED -> prior
                    else -> prior.copy(
                        processingState = StructuredProcessingState.FAILED_ROLLED_BACK,
                        resultDetail = null,
                        rejectionReason = "Alteração revertida no rollback atômico do lote devido a '${abort.causeReceipt.operationId}'."
                    )
                }
            }
            buildBatchResult(
                contractVersion = envelope.contractVersion,
                source = envelope.source.trim(),
                atomicBatch = true,
                receipts = rolledBackReceipts,
                envelopeError = "Lote atômico revertido integralmente após rejeição na operação '${abort.causeReceipt.operationId}'."
            )
        } catch (ex: Exception) {
            val rolledBackReceipts = envelope.operations.map { op ->
                StructuredOperationReceipt(
                    operationId = op.operationId.trim().ifEmpty { "(sem operationId)" },
                    entityTypeRaw = op.entityType,
                    entityType = StructuredEntityType.fromRawOrNull(op.entityType),
                    targetEntityId = null,
                    contractVersion = op.contractVersion,
                    source = op.source.trim().ifEmpty { envelope.source.trim() },
                    createdAt = if (op.createdAt > 0L) op.createdAt else envelope.createdAt,
                    processingState = StructuredProcessingState.FAILED_ROLLED_BACK,
                    rejectionReason = "Falha de persistência revertida em todo o lote: ${ex.message}"
                )
            }
            buildBatchResult(
                contractVersion = envelope.contractVersion,
                source = envelope.source.trim(),
                atomicBatch = true,
                receipts = rolledBackReceipts,
                envelopeError = "Falha de persistência no lote atômico (nenhuma operação aplicada): ${ex.message}"
            )
        }
    }

    private suspend fun executeSingleInsideTransaction(
        activeGateway: StructuredInputGateway,
        operation: StructuredInputOperation,
        opId: String,
        effectiveSource: String,
        effectiveCreatedAt: Long
    ): StructuredOperationReceipt {
        val entityType = StructuredEntityType.fromRawOrNull(operation.entityType)
            ?: return rejectReceipt(
                opId = opId,
                operation = operation,
                entityType = null,
                effectiveSource = effectiveSource,
                effectiveCreatedAt = effectiveCreatedAt,
                reason = "Tipo de entidade não suportado: '${operation.entityType}'."
            )

        val opAction = StructuredOperationAction.fromRawOrNull(operation.action)
            ?: return rejectReceipt(
                opId = opId,
                operation = operation,
                entityType = entityType,
                effectiveSource = effectiveSource,
                effectiveCreatedAt = effectiveCreatedAt,
                reason = "Ação inválida: '${operation.action}'. Use CREATE, UPDATE ou UPSERT."
            )

        val priorState = activeGateway.findRecordedOperationState(opId)
        if (priorState != null) {
            return StructuredOperationReceipt(
                operationId = opId,
                entityTypeRaw = operation.entityType,
                entityType = entityType,
                targetEntityId = null,
                contractVersion = operation.contractVersion,
                source = effectiveSource,
                createdAt = effectiveCreatedAt,
                processingState = StructuredProcessingState.DUPLICATE_IGNORED,
                resultDetail = "Operação '$opId' já processada anteriormente ($priorState); ignorada com idempotência.",
                actionTaken = "NONE"
            )
        }

        val dataObj = operation.data
            ?: return rejectReceipt(
                opId = opId,
                operation = operation,
                entityType = entityType,
                effectiveSource = effectiveSource,
                effectiveCreatedAt = effectiveCreatedAt,
                reason = "Objeto 'data' ausente na operação '$opId'."
            )

        val now = effectiveCreatedAt

        return when (entityType) {
            StructuredEntityType.TASK -> prepareAndApplyTask(
                activeGateway, opId, operation, opAction, dataObj, effectiveSource, effectiveCreatedAt, now
            )
            StructuredEntityType.CHECKLIST -> prepareAndApplyChecklist(
                activeGateway, opId, operation, opAction, dataObj, effectiveSource, effectiveCreatedAt, now
            )
            StructuredEntityType.APPOINTMENT -> prepareAndApplyAppointment(
                activeGateway, opId, operation, opAction, dataObj, effectiveSource, effectiveCreatedAt, now
            )
            StructuredEntityType.EVENT -> prepareAndApplyEvent(
                activeGateway, opId, operation, opAction, dataObj, effectiveSource, effectiveCreatedAt, now
            )
            StructuredEntityType.RECURRENCE -> prepareAndApplyRecurrence(
                activeGateway, opId, operation, opAction, dataObj, effectiveSource, effectiveCreatedAt, now
            )
            StructuredEntityType.PROJECT -> prepareAndApplyProject(
                activeGateway, opId, operation, opAction, dataObj, effectiveSource, effectiveCreatedAt, now
            )
            StructuredEntityType.PERSONAL_GOAL -> prepareAndApplyPersonalGoal(
                activeGateway, opId, operation, opAction, dataObj, effectiveSource, effectiveCreatedAt, now
            )
            StructuredEntityType.TRANSACTION -> prepareAndApplyTransaction(
                activeGateway, opId, operation, opAction, dataObj, effectiveSource, effectiveCreatedAt, now
            )
        }
    }
}
