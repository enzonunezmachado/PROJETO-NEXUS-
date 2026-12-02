# 03 — Regras de Negócio e Invariantes do Sistema

## 1. Princípios Inegociáveis
1. **Offline-first Verdadeiro:** O aplicativo funciona 100% sem internet. Conexão externa é usada apenas sob demanda para cotações/gráficos de mercado, busca opcional de capas gratuitas, `✦ IA` online (com fallback local) e sincronização voluntária da `NEXUS-INBOX`.
2. **Zero Dados Fictícios:** Não existem mocks ou placeholders em produção. Estados vazios exibem orientação clara e ação contextual.
3. **Registrar Uma Vez, Ver em Vários Lugares:** A Agenda não duplica dados; o `AgendaEngine` projeta compromissos, tarefas com prazo, eventos, prazos de projetos e vencimentos de fatura em tempo real.
4. **Destinos Destrutivos Protegidos:** Exclusões irreversíveis exigem confirmação explícita via `ConfirmDangerDialog`, e entradas financeiras malformadas exibem validação inline preservando o valor digitado.

---

## 2. Motor de Recorrência (`RecurrenceEngine.kt`)
* **Domínios Suportados:** `TASK`, `APPOINTMENT` e `EVENT`.
* **Frequências:** `DAILY`, `WEEKLY` (com máscara de dias da semana), `MONTHLY` e `ANNUAL` (com ajuste seguro para anos bissextos em 29/02).
* **Fuso Horário:** Todo cálculo temporal utiliza estritamente o timezone `America/Sao_Paulo`.
* **IDs Virtuais Determinísticos:** Ocorrências virtuais futuras recebem `"rec::<recurrenceId>::<occurrenceDateIso>"` e são projetadas em memória na janela consultada pela Agenda/Eventos sem poluir o banco.
* **Materialização Sob Demanda:** Ao editar ou concluir uma ocorrência `"rec::..."`, o `NexusRepository` materializa a linha no SQLite de forma idempotente, respeitando o escopo *"Só esta ocorrência"* vs *"Toda a série"*.
* **Independência de Checklists:** Concluir uma ocorrência recorrente gera a próxima ocorrência com subtarefas/checklists reiniciados a partir do template, preservando intacto o histórico da ocorrência concluída.

---

## 3. Kanban Operacional, Deduplicação na Home e Finanças
* **Janela do Kanban (`TaskRules.kt`):** Exibe as colunas ativas (`Não iniciada`, `Em andamento`, `Aguardando`, `Bloqueada`) e limita `Concluída` à janela padrão de **14 dias** (`completedAt` / `updatedAt`), ocultando `Cancelada` por padrão salvo quando `"Incluir histórico"` estiver ativo no filtro.
* **Deduplicação na Home (`AUD-25`):** Itens já destacados no cartão `"Próximo compromisso"` não são repetidos na lista `"Compromissos de hoje"`.
* **Regra Anti-Dupla Contagem na Agenda:** Compras individuais no cartão de crédito **nunca** aparecem na Agenda como contas avulsas; apenas a **Fatura do Cartão** (`CreditCardStatementEntity`) aparece na data de vencimento.
* **Orçamentos Mensais:** Valores limites são editáveis por categoria/mês (`BudgetEntity`), e meses ainda sem orçamentos podem importar a base do mês anterior em um toque (`copyBudgetsFromPreviousMonth`).
* **Proteção em Eventos Virtuais:** Ocorrências virtuais de eventos recorrentes nunca criam despesas ou obrigações financeiras fantasmas no banco.

---

## 4. Entrada Inteligente (`GeminiSmartInputEngine.kt`) e `NEXUS-INBOX`
* **Preview Obrigatório no Smart Input (`✦ IA`):** Seja usando **Gemini 2.5 Flash** (quando há rede e chave em `GeminiApiKeyStore`) ou o **Parser Local Offline**, todo rascunho extraído passa por pré-visualização e seleção explícita antes de gravar no Room.
* **Contrato Estrito na Inbox (`contractVersion = 1`):** O parser `StructuredInputProcessor` opera com validação estrita (`ignoreUnknownKeys = false`), pré-visualização `dry-run` e token PAT protegido por AES/GCM no Android Keystore.
