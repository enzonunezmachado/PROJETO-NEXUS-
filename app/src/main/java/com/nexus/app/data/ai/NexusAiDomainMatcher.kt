package com.nexus.app.data.ai

import com.nexus.app.data.db.entity.CategoryEntity
import com.nexus.app.data.db.entity.CreditCardEntity
import com.nexus.app.domain.model.CategoryScope
import com.nexus.app.domain.model.FinancialStatus
import com.nexus.app.domain.model.PaymentMethod
import java.text.Normalizer
import java.time.LocalTime

internal object NexusAiDomainMatcher {
    fun buildSafePromptContext(
        categories: List<CategoryEntity>,
        cards: List<CreditCardEntity>
    ): AiPromptContext = AiPromptContext(
        categoryHints = categories
            .map { AiCategoryHint(name = it.name.trim(), scope = it.scope.name) }
            .filter { it.name.isNotEmpty() }
            .distinctBy { "${normalize(it.name)}|${it.scope}" },
        creditCardNames = cards
            .map { it.name.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { normalize(it) }
    )

    fun resolveCategoryId(
        categoryName: String,
        preferredScope: CategoryScope,
        categories: List<CategoryEntity>
    ): String? {
        val target = normalize(categoryName)
        if (target.isEmpty() || categories.isEmpty()) return null

        val prioritized = categories.sortedBy { cat ->
            when (cat.scope) {
                preferredScope -> 0
                CategoryScope.GENERAL -> 1
                else -> 2
            }
        }
        prioritized.firstOrNull { normalize(it.name) == target }?.let { return it.id }
        prioritized.firstOrNull {
            val n = normalize(it.name)
            n.isNotEmpty() && (n.contains(target) || target.contains(n))
        }?.let { return it.id }
        return null
    }

    fun resolveCreditCardId(
        cardName: String,
        cards: List<CreditCardEntity>
    ): String? {
        val target = normalize(cardName)
        if (target.isEmpty() || cards.isEmpty()) return null

        cards.firstOrNull { normalize(it.name) == target }?.let { return it.id }
        cards.firstOrNull {
            val n = normalize(it.name)
            val inst = normalize(it.institution)
            (n.isNotEmpty() && (n.contains(target) || target.contains(n))) ||
                (inst.isNotEmpty() && (inst.contains(target) || target.contains(inst)))
        }?.let { return it.id }
        return null
    }

    fun resolvePaymentMethod(raw: String, hasResolvedCreditCard: Boolean): PaymentMethod {
        val norm = normalize(raw)
        if (norm.isEmpty()) {
            return if (hasResolvedCreditCard) PaymentMethod.CREDIT_CARD else PaymentMethod.PIX
        }
        PaymentMethod.entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) }?.let {
            return if (it == PaymentMethod.PIX && hasResolvedCreditCard && norm != "pix") {
                PaymentMethod.CREDIT_CARD
            } else {
                it
            }
        }
        return when {
            norm.contains("credito") || norm.contains("cartao") || norm.contains("card") -> PaymentMethod.CREDIT_CARD
            norm.contains("debito") -> PaymentMethod.DEBIT
            norm.contains("pix") -> PaymentMethod.PIX
            norm.contains("dinheiro") || norm.contains("especie") || norm.contains("cash") -> PaymentMethod.CASH
            norm.contains("transfer") || norm.contains("ted") || norm.contains("doc") -> PaymentMethod.BANK_TRANSFER
            norm.contains("boleto") -> PaymentMethod.BOLETO
            hasResolvedCreditCard -> PaymentMethod.CREDIT_CARD
            else -> PaymentMethod.OTHER
        }
    }

    fun resolveFinancialStatus(raw: String): FinancialStatus {
        val norm = normalize(raw)
        return when {
            norm == "pending" || norm.contains("pendente") || norm.contains("a pagar") -> FinancialStatus.PENDING
            norm == "planned" || norm.contains("previsto") -> FinancialStatus.PLANNED
            norm == "settled" || norm.contains("pago") || norm.contains("realizado") -> FinancialStatus.SETTLED
            else -> FinancialStatus.SETTLED
        }
    }

    fun parseHhMm(raw: String): LocalTime? {
        val parts = raw.trim().split(":")
        val h = parts.getOrNull(0)?.toIntOrNull() ?: return null
        val m = parts.getOrNull(1)?.toIntOrNull() ?: return null
        return runCatching { LocalTime.of(h.coerceIn(0, 23), m.coerceIn(0, 59)) }.getOrNull()
    }

    private fun normalize(input: String): String {
        val nfd = Normalizer.normalize(input.trim().lowercase(), Normalizer.Form.NFD)
        return Regex("""\p{InCombiningDiacriticalMarks}+""").replace(nfd, "")
    }
}
