# 02 — Modelo de Dados e Persistência (Room v9)

## 1. Visão Geral do Banco SQLite
* **Tecnologia:** Room Database `2.6.1` em Kotlin KSP (`NexusDatabase.kt`).
* **Versão Atual:** `DATABASE_VERSION = 9` (`versionName = "5.3.0"`, `versionCode` calculado em build `100 + GITHUB_RUN_NUMBER`).
* **Diretriz Absoluta:** Proibido uso de `fallbackToDestructiveMigration()`. Todas as evoluções usam migrações explícitas (`MIGRATION_1_2` até `MIGRATION_8_9`), mantendo compatibilidade integral com dados existentes.

---

## 2. Mapa das 28 Tabelas e Entidades Reais (Room v9)

### 2.1 Domínio de Ação, Recorrência e Tempo
1. `tasks` (`TaskEntity`): Tarefas com prioridade, status, prazos (`dueAt`, `hasDueTime`), vínculos (`projectId`, `eventId`, `goalId`) e recorrência.
2. `subtasks` (`SubtaskEntity`): Subtarefas vinculadas a tarefas com estado `isCompleted` por ocorrência.
3. `appointments` (`AppointmentEntity`): Compromissos datados, duração, local/link e suporte a recorrência.
4. `recurrences` (`TaskRecurrenceEntity`): Séries recorrentes unificadas para `TASK`, `APPOINTMENT` e `EVENT`.
5. `recurrence_exceptions` (`RecurrenceExceptionEntity`): Exceções pontuais de série (`SKIP` ou `OVERRIDE`).
6. `schedule_checklist_items` (`ScheduleChecklistItemEntity`): Itens de checklist independentes vinculados a compromissos ou eventos.

### 2.2 Contêineres de Planejamento e Eventos
7. `projects` (`ProjectEntity`): Projetos com prazo, status, prioridade e vínculo opcional a `PersonalGoalEntity`.
8. `personal_goals` (`PersonalGoalEntity`): Objetivos pessoais com modo de progresso `AUTO` ou `MANUAL`.
9. `goal_milestones` (`GoalMilestoneEntity`): Marcos intermediários de objetivos.
10. `goal_progress_logs` (`GoalProgressLogEntity`): Histórico manual de evolução de objetivos.
11. `events` (`EventEntity`): Eventos com datas, local, ingressos/custos e campos de capa adicionados na `MIGRATION_8_9` (`coverUri`, `coverTintMonochrome`).

### 2.3 Domínio Financeiro
12. `transactions` (`TransactionEntity`): Lançamentos (`INCOME`, `EXPENSE`, `TRANSFER`) com situação (`PENDING`, `SETTLED`, `OVERDUE`, `CANCELLED`), forma de pagamento e vínculos opcionais (`projectId`, `eventId`, `taskId`, `creditCardId`, `statementId`).
13. `credit_cards` (`CreditCardEntity`): Cartões de crédito com limite total/disponível e dias de fechamento e vencimento.
14. `credit_card_statements` (`CreditCardStatementEntity`): Faturas mensais por cartão.
15. `installment_purchases` (`InstallmentPurchaseEntity`): Compras parceladas com geração das transações filhas.
16. `recurring_rules` (`RecurringRuleEntity`): Regras recorrentes de receitas/despesas fixas.
17. `loans` (`LoanEntity`): Empréstimos acompanhados com saldo devedor e parcelas pagas.
18. `budgets` (`BudgetEntity`): Tetos orçamentários mensais (`yearMonth`) por categoria.
19. `financial_goals` (`FinancialGoalEntity`): Metas financeiras de reserva/economia.

### 2.4 Sistema, Rotina, Personalização e Diagnóstico
20. `settings` (`SettingsEntity`): Preferências singleton do usuário (`userName`, `darkTheme`, `declaredBalanceCents`).
21. `categories` (`CategoryEntity`): Categorias compartilhadas por escopo (`GENERAL`, `TASK`, `APPOINTMENT`, `EVENT`, `FINANCE`).
22. `reminders` (`ReminderEntity`): Lembretes agendáveis via AlarmManager/WorkManager.
23. `routine_assistant_settings` (`RoutineAssistantSettingsEntity`): Horários e preferências de Briefing Matinal e Revisão Noturna.
24. `briefing_history` (`BriefingHistoryEntity`): Registro de conclusões/revisões diárias e noturnas.
25. `personalization_settings` (`PersonalizationSettingsEntity`): Ordem, visibilidade e formato dos blocos da Home.
26. `quotes` (`QuoteEntity`): Biblioteca local de frases/citações diárias.
27. `audit_history` (`AuditHistoryEntity`): Trilha de auditoria financeira, ações críticas e logs da `NEXUS-INBOX` (`AUDIT_ENTITY_INBOX_IMPORT_LOG`).
28. `error_logs` (`ErrorLogEntity`): Registro local de falhas capturadas para a tela de Diagnósticos.

---

## 3. Armazenamentos Locais Fora do Room (Keystore / Arquivos / SharedPreferences)
* **Mercado (`data/market/`):** `SharedPreferencesMarketQuoteStore` (últimas cotações em cache), `FileMarketHistoryStore` (séries históricas em arquivo JSON), `SharedPreferencesMarketWatchlistStore` (favoritos) e `FileMarketAlertStore` (alertas de preço).
* **Ponte `NEXUS-INBOX` (`data/inbox/`):** `SharedPrefsInboxConfigStorage` (repositório GitHub, branch, prefixo) e `AndroidKeystoreInboxTokenStore` (token PAT criptografado em AES/GCM via Android Keystore).
* **Camada IA (`data/ai/`):** `GeminiApiKeyStore` (chave opcional do usuário armazenada com segurança no dispositivo).
* **Preferências Visuais & Widgets (`ui/theme/`, `widgets/`):** `NexusVisualPreferencesStore` (intensidade do Ambient Glow, `coverFramings` e configurações do ticker de cotações) e `NexusWidgetConfigStore`.

---

## 4. Backup, Restauração, Mesclagem e Camada Modular
* **Formato de Backup:** JSON v9 retrocompatível (importação/restauração suportada para backups v1..v9, incluindo fallback seguro para `coverUri = null` e `coverTintMonochrome = true` em eventos antigos) via Android Storage Access Framework (SAF).
* **Motor de Merge:** `BackupMergeEngine.kt` + steps modulares realizam prévia (`dry-run`) e mesclagem incremental idempotente baseada em IDs UUID e `updatedAt`, com sanitização de configuração de mercado (`BackupMarketConfigSanitizer`).
* **Estrutura de Camada de Dados (`E7`):** DAOs divididos em 4 módulos em `data/db/dao/`, `NexusRepository` atuando como fachada sobre 19 delegates em `data/repository/`, e ingestão estruturada em `data/ingestion/`.
