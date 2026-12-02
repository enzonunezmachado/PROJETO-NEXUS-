package com.nexus.app.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.nexus.app.data.db.entity.BudgetEntity
import com.nexus.app.data.db.entity.CreditCardEntity
import com.nexus.app.data.db.entity.CreditCardStatementEntity
import com.nexus.app.data.db.entity.FinancialGoalEntity
import com.nexus.app.data.db.entity.InstallmentPurchaseEntity
import com.nexus.app.data.db.entity.LoanEntity
import com.nexus.app.data.db.entity.RecurringRuleEntity
import com.nexus.app.data.db.entity.TransactionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CreditCardDao {
    @Query("SELECT * FROM credit_cards ORDER BY name COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<CreditCardEntity>>

    @Query("SELECT * FROM credit_cards ORDER BY name COLLATE NOCASE ASC")
    suspend fun getAllOnce(): List<CreditCardEntity>

    @Query("SELECT * FROM credit_cards WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): CreditCardEntity?

    @Query(
        """
        SELECT * FROM credit_cards
        WHERE name LIKE '%' || :query || '%'
           OR institution LIKE '%' || :query || '%'
        ORDER BY name COLLATE NOCASE ASC
        """
    )
    fun search(query: String): Flow<List<CreditCardEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(card: CreditCardEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<CreditCardEntity>)

    @Query("DELETE FROM credit_cards WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM credit_cards")
    suspend fun deleteAll()

    @Query("SELECT COUNT(*) FROM credit_cards")
    fun observeCount(): Flow<Int>
}

@Dao
interface CreditCardStatementDao {
    @Query("SELECT * FROM credit_card_statements ORDER BY dueAt DESC")
    fun observeAll(): Flow<List<CreditCardStatementEntity>>

    @Query("SELECT * FROM credit_card_statements ORDER BY dueAt DESC")
    suspend fun getAllOnce(): List<CreditCardStatementEntity>

    @Query("SELECT * FROM credit_card_statements WHERE creditCardId = :cardId AND yearMonth = :yearMonth LIMIT 1")
    suspend fun getByCardAndMonth(cardId: String, yearMonth: String): CreditCardStatementEntity?

    @Query("SELECT * FROM credit_card_statements WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): CreditCardStatementEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(statement: CreditCardStatementEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<CreditCardStatementEntity>)

    @Query("DELETE FROM credit_card_statements")
    suspend fun deleteAll()

    @Query("SELECT COUNT(*) FROM credit_card_statements")
    fun observeCount(): Flow<Int>
}

@Dao
interface InstallmentPurchaseDao {
    @Query("SELECT * FROM installment_purchases ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<InstallmentPurchaseEntity>>

    @Query("SELECT * FROM installment_purchases ORDER BY createdAt DESC")
    suspend fun getAllOnce(): List<InstallmentPurchaseEntity>

    @Query("SELECT * FROM installment_purchases WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): InstallmentPurchaseEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(purchase: InstallmentPurchaseEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<InstallmentPurchaseEntity>)

    @Query("DELETE FROM installment_purchases WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM installment_purchases")
    suspend fun deleteAll()

    @Query("SELECT COUNT(*) FROM installment_purchases")
    fun observeCount(): Flow<Int>
}

@Dao
interface RecurringRuleDao {
    @Query("SELECT * FROM recurring_rules ORDER BY startAt ASC")
    fun observeAll(): Flow<List<RecurringRuleEntity>>

    @Query("SELECT * FROM recurring_rules ORDER BY startAt ASC")
    suspend fun getAllOnce(): List<RecurringRuleEntity>

    @Query("SELECT * FROM recurring_rules WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): RecurringRuleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(rule: RecurringRuleEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<RecurringRuleEntity>)

    @Query("DELETE FROM recurring_rules WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM recurring_rules")
    suspend fun deleteAll()

    @Query("SELECT COUNT(*) FROM recurring_rules")
    fun observeCount(): Flow<Int>
}

@Dao
interface TransactionDao {
    @Query("SELECT * FROM transactions ORDER BY COALESCE(dueAt, occurredAt) DESC, createdAt DESC")
    fun observeAll(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions ORDER BY occurredAt ASC")
    suspend fun getAllOnce(): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): TransactionEntity?

    @Query("SELECT * FROM transactions WHERE eventId = :eventId AND isTicketObligation = 1 LIMIT 1")
    suspend fun getTicketObligationByEvent(eventId: String): TransactionEntity?

    @Query("SELECT * FROM transactions WHERE eventId = :eventId AND isTicketObligation = 1 ORDER BY installmentNumber ASC, dueAt ASC")
    suspend fun getTicketObligationsByEvent(eventId: String): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE recurringRuleId = :ruleId AND occurrenceIndex = :index LIMIT 1")
    suspend fun getRecurringOccurrence(ruleId: String, index: Int): TransactionEntity?

    @Query("SELECT * FROM transactions WHERE statementId = :statementId")
    suspend fun getByStatementId(statementId: String): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE installmentPurchaseId = :purchaseId ORDER BY installmentNumber ASC")
    suspend fun getByInstallmentPurchaseId(purchaseId: String): List<TransactionEntity>

    @Query("UPDATE transactions SET projectId = NULL, updatedAt = :updatedAt WHERE projectId = :projectId")
    suspend fun unlinkProject(projectId: String, updatedAt: Long)

    @Query("UPDATE transactions SET eventId = NULL, updatedAt = :updatedAt WHERE eventId = :eventId")
    suspend fun unlinkEvent(eventId: String, updatedAt: Long)

    @Query("SELECT COUNT(*) FROM transactions WHERE taskId = :taskId")
    suspend fun countByTask(taskId: String): Int

    @Query("UPDATE transactions SET taskId = NULL, updatedAt = :updatedAt WHERE taskId = :taskId")
    suspend fun unlinkTask(taskId: String, updatedAt: Long)

    @Query("DELETE FROM transactions WHERE eventId = :eventId AND isTicketObligation = 1")
    suspend fun deleteTicketObligationForEvent(eventId: String)

    @Query("DELETE FROM transactions WHERE installmentPurchaseId = :purchaseId AND status != 'SETTLED'")
    suspend fun deleteNonSettledByInstallmentPurchase(purchaseId: String)

    @Query("UPDATE transactions SET installmentPurchaseId = NULL, updatedAt = :updatedAt WHERE installmentPurchaseId = :purchaseId")
    suspend fun unlinkInstallmentPurchase(purchaseId: String, updatedAt: Long)

    @Query("DELETE FROM transactions WHERE recurringRuleId = :ruleId AND status != 'SETTLED'")
    suspend fun deleteNonSettledByRecurringRule(ruleId: String)

    @Query("UPDATE transactions SET recurringRuleId = NULL, occurrenceIndex = NULL, updatedAt = :updatedAt WHERE recurringRuleId = :ruleId")
    suspend fun unlinkRecurringRule(ruleId: String, updatedAt: Long)

    @Query(
        """
        SELECT * FROM transactions
        WHERE description LIKE '%' || :query || '%'
           OR notes LIKE '%' || :query || '%'
        ORDER BY COALESCE(dueAt, occurredAt) DESC
        """
    )
    fun search(query: String): Flow<List<TransactionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(transaction: TransactionEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(transaction: TransactionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<TransactionEntity>)

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM transactions")
    suspend fun deleteAll()

    @Query("SELECT COUNT(*) FROM transactions")
    fun observeCount(): Flow<Int>
}

@Dao
interface LoanDao {
    @Query("SELECT * FROM loans ORDER BY COALESCE(nextDueAt, createdAt) ASC")
    fun observeAll(): Flow<List<LoanEntity>>

    @Query("SELECT * FROM loans ORDER BY createdAt ASC")
    suspend fun getAllOnce(): List<LoanEntity>

    @Query("SELECT * FROM loans WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): LoanEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(loan: LoanEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<LoanEntity>)

    @Query("DELETE FROM loans WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM loans")
    suspend fun deleteAll()

    @Query("SELECT COUNT(*) FROM loans")
    fun observeCount(): Flow<Int>
}

@Dao
interface BudgetDao {
    @Query("SELECT * FROM budgets ORDER BY yearMonth DESC")
    fun observeAll(): Flow<List<BudgetEntity>>

    @Query("SELECT * FROM budgets ORDER BY yearMonth DESC")
    suspend fun getAllOnce(): List<BudgetEntity>

    @Query("SELECT * FROM budgets WHERE categoryId = :categoryId AND yearMonth = :yearMonth LIMIT 1")
    suspend fun getByCategoryAndMonth(categoryId: String, yearMonth: String): BudgetEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(budget: BudgetEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<BudgetEntity>)

    @Query("DELETE FROM budgets WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM budgets")
    suspend fun deleteAll()

    @Query("SELECT COUNT(*) FROM budgets")
    fun observeCount(): Flow<Int>
}

@Dao
interface FinancialGoalDao {
    @Query("SELECT * FROM financial_goals ORDER BY COALESCE(deadlineAt, createdAt) ASC")
    fun observeAll(): Flow<List<FinancialGoalEntity>>

    @Query("SELECT * FROM financial_goals ORDER BY createdAt ASC")
    suspend fun getAllOnce(): List<FinancialGoalEntity>

    @Query("SELECT * FROM financial_goals WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): FinancialGoalEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(goal: FinancialGoalEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<FinancialGoalEntity>)

    @Query("DELETE FROM financial_goals WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM financial_goals")
    suspend fun deleteAll()

    @Query("SELECT COUNT(*) FROM financial_goals")
    fun observeCount(): Flow<Int>
}
