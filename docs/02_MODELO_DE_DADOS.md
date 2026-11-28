# 02 — Modelo de Dados e Persistência (Room v8)

## 1. Visão Geral do Banco SQLite
* **Tecnologia:** Room Database `2.6.1` em Kotlin KSP (`NexusDatabase.kt`).
* **Versão Atual:** `DATABASE_VERSION = 8` (`versionCode = 8`, `versionName = "5.3.0"`).
* **Diretriz Absoluta:** Proibido uso de `fallbackToDestructiveMigration()`. Todas as migrações são explícitas (`MIGRATION_1_2` até `MIGRATION_7_8`).

---

## 2. Mapa das 28 Tabelas e Entidades

### 2.1 Domínio de Ação e Tempo
1. `tasks` (`TaskEntity`): Tarefas com prioridade, status, prazos e vínculos.
2. `subtasks` (`SubtaskEntity`): Subtarefas com estado `isCompleted` por ocorrência.
3. `task_recurrences` (`TaskRecurrenceEntity`): Séries recorrentes (`TASK`, `APPOINTMENT`, `EVENT`).
4. `recurrence_exceptions` (`RecurrenceExceptionEntity`): Exceções de série (`SKIP` ou `OVERRIDE`).
5. `appointments` (`AppointmentEntity`): Compromissos com hora marcada.
6. `schedule_checklist_items` (`ScheduleChecklistItemEntity`): Tabela 28 (adicionada na Rodada 4) para checklists independentes em compromissos e eventos.

### 2.2 Contêineres de Planejamento
7. `projects` (`ProjectEntity`): Projetos com status, prioridade e metas associadas.
8. `personal_goals` (`PersonalGoalEntity`): Objetivos de vida com cálculo de progresso manual ou automático.
9. `events` (`EventEntity`): Eventos com localização, ingressos e custos associados.

### 2.3 Domínio Financeiro
10. `transactions` (`TransactionEntity`): Lançamentos com tipo (`INCOME`, `EXPENSE`, `TRANSFER`).
11. `credit_cards` (`CreditCardEntity`): Cartões de crédito com limite, dia de fechamento e vencimento.
12. `card_statements` (`CardStatementEntity`): Faturas mensais fechadas.
13. `installment_purchases` (`InstallmentPurchaseEntity`): Compras parceladas.
14. `recurring_rules` (`RecurringRuleEntity`): Regras de despesas/receitas fixas recorrentes.
15. `budgets` (`BudgetEntity`): Tetos orçamentários por categoria.
16. `financial_goals` (`FinancialGoalEntity`): Metas de economia/reserva.
17. `loans` (`LoanEntity`): Empréstimos tomados ou concedidos.
18. `loan_payments` (`LoanPaymentEntity`): Pagamentos de amortização de empréstimos.

### 2.4 Mercado e Cotações
19. `market_quotes` (`MarketQuoteEntity`): Cotação atual dos 12 ativos.
20. `market_history` (`MarketHistoryEntity`): Histórico de preços para gráficos.
21. `market_watchlists` (`MarketWatchlistEntity`): Ativos favoritos.
22. `market_alerts` (`MarketAlertEntity`): Alertas de preço configurados.

### 2.5 Sistema, Inbox e Rituais
23. `categories` (`CategoryEntity`): Categorias compartilhadas com cores e ícones.
24. `daily_briefings` (`DailyBriefingEntity`): Histórico do briefing matinal.
25. `night_reviews` (`NightReviewEntity`): Histórico do encerramento noturno.
26. `inbox_configs` (`InboxConfigEntity`): Configuração da ponte GitHub Inbox (token cifrado AES/GCM no Keystore).
27. `update_logs` (`UpdateLogEntity`): Logs de ingestão da ponte.
28. `quotes` (`QuoteEntity`): Biblioteca de citações e frases.

---

## 3. Backup e Migrações
* **Formato de Backup:** JSON v9 retrocompatível (v1..v9) via Android Storage Access Framework (SAF).
* **Motor de Merge:** `BackupMergeEngine.kt` realiza merge incremental idempotente baseado em IDs UUID e timestamps `updatedAt`.
