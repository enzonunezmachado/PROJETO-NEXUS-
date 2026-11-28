# 03 — Regras de Negócio e Invariantes do Sistema

## 1. Princípios Inegociáveis
1. **Offline-first Verdadeiro:** O aplicativo funciona 100% sem internet. Conexão externa é usada exclusivamente para cotações de mercado e sincronização voluntária da Inbox.
2. **Zero Dados Fictícios:** Não existem mocks ou placeholders em produção. Estados vazios devem ser informativos e acolhedores.
3. **Registrar Uma Vez, Ver em Vários Lugares:** A Agenda não duplica dados; ela projeta compromissos, tarefas com prazo e vencimentos de fatura em tempo real.

---

## 2. Motor de Recorrência (`RecurrenceEngine.kt`)
* **Domínios Suportados:** `TASK`, `APPOINTMENT` e `EVENT`.
* **Frequências:** `DAILY`, `WEEKLY` (com máscara de dias da semana), `MONTHLY` e `ANNUAL` (com ajuste seguro para anos bissextos em 29/02).
* **Fuso Horário:** Todo cálculo temporal de recorrência utiliza estritamente o timezone `America/Sao_Paulo`.
* **IDs Virtuais Determinísticos:** Ocorrências virtuais futuras recebem o identificador `"rec::<recurrenceId>::<occurrenceDateIso>"`. Elas são projetadas em memória na janela consultada pela Agenda/Eventos sem poluir o banco com centenas de linhas.
* **Materialização Sob Demanda:** Ao editar ou concluir uma ocorrência `"rec::..."`, o `NexusRepository` materializa a linha no SQLite de forma idempotente, perguntando ao usuário: *"Só esta ocorrência"* vs *"Toda a série"*.
* **Independência de Checklists:** Concluir uma ocorrência de tarefa ou compromisso recorrente gera a próxima ocorrência com as subtarefas zeradas a partir do template da série, preservando o histórico da ocorrência anterior intacto.

---

## 3. Proteção Financeira e Integridade de Cartões
1. **Regra Anti-Dupla Contagem na Agenda:**
   * Compras individuais no cartão de crédito **NUNCA** aparecem na Agenda como contas avulsas.
   * Apenas a **Fatura Fechada do Cartão** (`CardStatementEntity`) aparece na Agenda na sua data de vencimento real.
2. **Proteção em Eventos Virtuais:**
   * Ocorrências virtuais projetadas de eventos recorrentes nunca criam despesas ou obrigações financeiras fantasmas no banco.
   * Lançamentos financeiros só nascem quando há compra efetiva de ingresso ou despesa confirmada pelo usuário.

---

## 4. Ponte de Entrada Estruturada (`NEXUS-INBOX`)
* **Contrato Estrito (`contractVersion = 1`):** O parser de JSON opera com `ignoreUnknownKeys = false`. Qualquer campo fora da especificação é rejeitado para garantir integridade.
* **Criptografia:** O Personal Access Token (PAT) do GitHub é armazenado com criptografia AES/GCM respaldada pelo Android Keystore do dispositivo.
* **Dry-Run e Validação:** Todo lote importado passa por verificação preliminar sem escrita no banco antes da efetivação.
