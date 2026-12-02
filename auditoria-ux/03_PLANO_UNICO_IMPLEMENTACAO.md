# 03 — Plano Único Integrado de Implementação (Auditoria UX + Desenvolvimento + Lote 4 Modular)

> **Princípio da Seção 7.3 (`METODOLOGIA DE UX.md`):** Não existem dois planos concorrentes. Este é o **plano único de execução** do NEXUS, unificando:
> 1. Correções críticas de segurança, UX, formulários e Design System (`AUD-01`..`AUD-26`, calibradas com as 221 capturas retrato de `NEXUS_ANALISE_VISUAL/`).
> 2. Dívidas técnicas abertas da engenharia base (`INT-01`, `INT-03`, código morto).
> 3. **Frente D — Lote 4 Modular** (fatiamento controlado dos 19 arquivos > 1.000 linhas sem misturar com reformulação visual/funcional).
> 4. **Frente E — Otimização e Polimento em Hardware Real**.
>
> **Regra de Execução:** **NÃO iniciar implementação antes da aprovação explícita do usuário.** Após aprovação, executar **uma etapa por vez** (`E0` → `E8`), respeitando todos os critérios objetivos de conclusão, testes e atualização de documentação.

---

## Visão Geral da Sequência de Etapas

| Etapa | Nome | Foco Principal | Dependências |
|---|---|---|---|
| **`E0`** | Fundação de Formulários, Filtros, Segurança Destrutiva e Código Morto | Base compartilhada de UI (`NexusFormComponents.kt`), `ConfirmDangerDialog` nas exclusões abertas, validação financeira, correção `Blocker` do filtro da Agenda, limpeza de `1.024` linhas mortas | Aprovação do plano |
| **`E1`** | Agenda — Linguagem Visual Coerente, Alvos Táteis e Estados Vazios | Substituir barras amarelas e 5 badges desconexos por família vetorial unificada `32dp`; corrigir corte do botão vazio sob o Dock; corrigir alvo `48dp` do checkbox; fatiamento limpo de `AgendaScreen.kt` | `E0` |
| **`E2`** | Tarefas, Kanban Inteligente, Projetos e Cards Unificados | Separar visões vs filtros; corrigir Kanban (WIP ativo + janela 14d em Concluídas + filtro rápido); unificar anatomia de cards (Tarefa/Projeto/Objetivo/Marco); modernizar `ProjectEditorSheet` e `TaskFullDetailScreen` | `E0` |
| **`E3`** | Planejamento, Objetivos, Cadastro Rápido Direto e `✦ IA` Limpa | Substituir `PersonalGoalEditorDialog` (`AlertDialog`) por `PersonalGoalEditorSheet` Glass; corrigir `QuickAddChooserSheet` para criar Objetivo direto + grid 2 colunas; remover texto demo de `GeminiSmartInputSheet`; fatiar `PlanningGoalsScreen.kt` | `E0`, `E2` |
| **`E4`** | Mercado — Reorganização de Categorias, Acompanhamento e Alertas | Eliminar duplicação `Destaques` × `Acompanhamento`, promover `Acompanhamento`/`Alertas` nos filtros, eliminar duplicação ticker/bolsa, compactar linhas e modernizar `MarketAlertEditorSheet` + fatiar `MarketScreen.kt` | `E0` |
| **`E5`** | Finanças — Consolidação de Sub-abas, Cartões, Orçamentos e Editores | Aplicar decisão aprovada de Cartões/Sub-abas; tornar Orçamentos editáveis com cópia do mês anterior; remover log técnico `auditHistory` da aba financeira; modernizar editores de `FinanceEditors.kt` + fatiar `FinanceScreen.kt` / `FinanceEditors.kt` | `E0` + aprovação das decisões §4 de `02_DIAGNOSTICO` |
| **`E6`** | Home, Eventos, `MoreScreen`, Tema Claro e Acessibilidade/Performance | Corrigir contraste `HomeMarketPulseStrip` sob Halftone; corrigir `EventFullDetailScreen` em Tema Claro; aplicar `isReducedMotionEnabled()` + pré-cálculo na `NexusHalftoneSphere`; agrupar `MoreScreen` em 2 colunas; modernizar `TaskEditorSheet`/`AppointmentEditorSheet`/`EventEditorSheet` + fatiar UI restante (`EntityEditors`, `EventsScreen`, `HomeScreen`, `MoreSettings...`, `RoutineAssistantScreen`, `MainActivity`) | `E0`, `E1`, `E2`, `E3`, `E5` |
| **`E7`** | Lote 4 Modular — Camada de Dados, Repositórios, Backup, Mercado e `INT-01`/`INT-03` | Unificar `observeUnifiedAgenda()` (`INT-01`), resolver `INT-03`, e fatiar **sem alterar comportamento** os monólitos de backend/dados: `NexusRepository.kt` (7.187L), `BackupMergeEngine.kt` (2.925L), `NexusViewModel.kt` (2.229L), `StructuredInputProcessor.kt` (2.083L), `BackupManager.kt` (1.778L), `MarketQuoteRemoteDataSource.kt` (1.606L), `NexusDaos.kt` (1.082L), `MarketHistoryRemoteDataSource.kt` (1.074L) | `E6` |
| **`E8`** | Frente E — Otimização em Hardware Real e Sincronização Documental Final | Profiling em aparelho Android físico (Glass/Halftone/Ambient Glow/Scroll), validação Dark + Light + retrato/paisagem, limpeza opcional de resíduos web na raiz e sincronização definitiva de `docs/01..04` e `PASSAGEM_DE_BASTAO_NEXUS.md` | `E7` |

---

## Detalhamento Executável das Etapas

### Etapa `E0` — Fundação de Formulários, Filtros, Segurança Destrutiva e Código Morto {#etapa-e0}

- **Identificador e Nome:** `E0` — Fundação Compartilhada de UI, Segurança Destrutiva e Higiene de Código
- **Objetivo:** Criar as primitivas Glass de entrada/seleção/filtro/diálogo que faltam no Design System, eliminar o bug `Blocker` do filtro da Agenda, fechar todas as brechas de exclusão sem confirmação e validação silenciosa, e remover `1.024` linhas de código morto.
- **Problemas Resolvidos:** `AUD-01`, `AUD-02`, `AUD-03`, `AUD-05` (fundação), `AUD-19` (botões em alertas/lançamentos), `AUD-21`, **`AUD-24`** (Snackbar Glass global), **`AUD-26`** (`NexusSwitch` base).
- **Funcionalidades e Arquivos Afetados:**
  - *Novo:* `app/src/main/java/com/nexus/app/ui/components/NexusFormComponents.kt`
  - *Editados:* `NexusComponents.kt`, `AgendaScreen.kt` (`AgendaFilterBottomSheet`), `TasksAndProjectsScreen.kt` (`TasksFilterBottomSheet` + imports), `FinanceScreen.kt` (`FinanceFilterBottomSheet`, `TransactionRowCard`, exclusões sem confirmação + remoção das 433L mortas `L2174-2607`), `FinanceEditors.kt` (validações + confirmação ao excluir cartão), `MarketAlertSheetsAndCards.kt` (confirmação + alvo `48dp` + espaço `8dp`), `PlanningGoalsScreen.kt` (confirmação ao excluir marco), `MainActivity.kt` (remover import morto `L120`).
  - *Removido:* `app/src/main/java/com/nexus/app/ui/screens/EntityDetailSheet.kt` (591 linhas com 0 callers).
- **Tarefas Específicas:**
  1. Criar `NexusFormComponents.kt` com: `NexusFormSheet` (`ModalBottomSheet` com `skipPartiallyExpanded = true`, `verticalScroll`, `imePadding`, suporte Dark/Light e largura `widthIn(max = 640.dp)`), `NexusFilterBottomSheet`, `NexusDialog` (superfície Glass `RoundedCornerShape(24.dp)` + hairline `1.dp`), `NexusTextField` (estilo unificado com `isError` + `supportingText`), `NexusSelectField` (campo clicável + seletor limpo), `NexusPrimaryButton` (`heightIn(min = 48.dp)`, `RoundedCornerShape(16.dp)`), **`NexusSnackbar`** (substituindo o Snackbar branco estourado no `MainActivity.kt` com espaçamento seguro acima do Dock) e **`NexusSwitch`** (calibrado para OLED).
  2. Atualizar `ConfirmDangerDialog`, `ConfirmDiscardChangesDialog`, `ReminderLeadTimeSelector` (para `NexusGlassPill`), `NexusDatePickerDialog` e `NexusTimePickerDialog` em `NexusComponents.kt` para adotarem o acabamento Glass.
  3. Migrar `AgendaFilterBottomSheet`, `TasksFilterBottomSheet` e `FinanceFilterBottomSheet` para `NexusFilterBottomSheet`, liberando filtro por categoria na Agenda mesmo quando `Tipo = Tudo`.
  4. Adicionar `ConfirmDangerDialog` antes de excluir: orçamento, meta financeira, empréstimo, parcelamento, regra recorrente, cartão de crédito, alerta de mercado e marco de objetivo.
  5. Corrigir validação inline em `BudgetEditorDialog`, `FinancialGoalEditorDialog`, `DeclaredBalanceDialog` e `goalAmountDialogTarget` (proibido `parseBrlToCents(input) ?: 0L` em entrada malformada!).
  6. Garantir alvo de toque `>= 48×48dp` em `TransactionRowCard` (`L1468`) e `MarketAlertRowItem` (`L471, L482`, com `spacedBy(8.dp)`).
  7. Remover `EntityDetailSheet.kt`, o import morto `MainActivity.kt:120` e as 3 funções mortas (`UsdBrlQuoteCard`, `CompactCurrencyQuoteCard`, `CryptoQuotesCard`) de `FinanceScreen.kt`.
- **Dependências:** Aprovação do usuário para iniciar a Fase 2.
- **Riscos Técnicos:** Remoção de código morto pode falhar se algum teste referenciar `EntityDetailSheet` (verificado: 0 referências); ajuste de filtro de categoria com `kind == null` na Agenda requer checar `AgendaEngine.contextualCategoriesForKind` e seus testes.
- **Critérios Objetivos de Conclusão:**
  - `AgendaFilterBottomSheet` rola e exibe `Mostrar já pagos` + `Aplicar` alcançáveis em `1280×720` paisagem.
  - Nenhuma ação de exclusão de entidade dispara sem confirmação.
  - Nenhum diálogo financeiro aceita entrada inválida zerando saldo ou falhando silenciosamente.
  - `EntityDetailSheet.kt` e 433L mortas de `FinanceScreen.kt` removidos; 0 imports mortos nos arquivos tocados.
- **Testes e Validações:** `gradle :app:testDebugUnitTest :app:assembleDebug` verde (180+ `@Test`, incluindo teste unitário novo para validação de parse BRL não-destrutivo e filtro Agenda); verificação ao vivo no MEmu (paisagem e retrato) + `/ux-review`.
- **Documentação a Atualizar:** Registrar conclusão da `E0` no save game (`docs/04_ESTADO_ATUAL_E_BUGS.md` e `PASSAGEM_DE_BASTAO_NEXUS.md`, conforme autorização).

---

### Etapa `E1` — Agenda: Linguagem Visual Coerente, Alvos Táteis e Estados Vazios

- **Identificador e Nome:** `E1` — Agenda Unificada + Fatiamento Limpo de `AgendaScreen.kt`
- **Objetivo:** Eliminar as "barras amarelas genéricas" e os 5 símbolos desconexos na Agenda, corrigir alvos táteis e o estado vazio cortado sob o Dock, e fatiar `AgendaScreen.kt` (1.814L) em arquivos menores por responsabilidade.
- **Problemas Resolvidos:** `AUD-06`, `AUD-07`, `AUD-19` (checkbox Agenda) + **Lote 4 Modular item #9** (`AgendaScreen.kt`).
- **Funcionalidades e Arquivos Afetados:**
  - `AgendaScreen.kt` → fatiado em `ui/screens/agenda/`: `AgendaScreen.kt`, `AgendaOccurrenceCards.kt`, `AgendaWeekAndMonthViews.kt`, `AgendaFilterSheet.kt` (mantendo assinatura pública de `AgendaScreen` para compatibilidade com `MainActivity.kt`).
  - `HomeScreen.kt` (`AppointmentCompactCard` alinhado à mesma linguagem visual).
- **Tarefas Específicas:**
  1. Redesenhar `AgendaKindBadge` com célula uniforme `32×32dp` (`RoundedCornerShape(10.dp)`) e ícones `Icons.Outlined.*` (`18.dp`): Compromisso (`Schedule`/`Event`), Evento (`ConfirmationNumber`), Financeiro (`AccountBalanceWallet` / seta direcional com cor `positive` para receita e `textPrimary`/`danger` para despesa/atraso — nunca amarelo para receita!), Projeto (`FolderOpen`), Tarefa (checkbox circular tátil com hitbox `48×48dp`).
  2. Substituir a barra vertical amarela de conflito por badge discreto de conflito (`WarningAmber` `14.dp`) + borda hairline sutil de aviso, mantendo o ícone de Compromisso sempre visível.
  3. Atualizar `WeekCardOccurrenceItem` e `AllDayEventBandCard` para refletirem a mesma família semântica.
  4. Envolver estados vazios da Agenda em container rolável com `padding(bottom = 116.dp)` para que `"Novo compromisso"` nunca fique sob o `NexusFloatingGlassDock`.
  5. Aproveitar a mudança localizada para dividir `AgendaScreen.kt` em 4 arquivos coesos (< 500L cada).
- **Dependências:** `E0`.
- **Riscos Técnicos:** Regressão visual nos modos Semana e Mês; preservar integralmente o checklist inline expansível e a materialização de recorrências (`onMaterializeForChecklist`).
- **Critérios Objetivos de Conclusão:**
  - Os 5 tipos da Agenda compartilham mesma célula `32dp`, alinhamento e peso óptico; zero barras amarelas genéricas.
  - Checkbox de tarefa na Agenda tem área clicável `>= 48×48dp`.
  - Estado vazio em paisagem `1280×720` exibe `"Novo compromisso"` 100% acima do Dock.
  - `AgendaScreen.kt` reduzido para < 600 linhas.
- **Testes e Validações:** CI verde; validação visual no MEmu (Dia populado, Dia vazio, Semana, Mês, Lista, com conflito e com receita/despesa) + `/ux-review`.
- **Documentação a Atualizar:** `PASSAGEM_DE_BASTAO_NEXUS.md`, `docs/04_ESTADO_ATUAL_E_BUGS.md`.

---

### Etapa `E2` — Tarefas, Kanban Inteligente, Projetos e Anatomia Unificada de Cards

- **Identificador e Nome:** `E2` — Reorganização de Tarefas/Kanban/Projetos + Padronização de Cards e `ProjectEditorSheet`
- **Objetivo:** Separar claramente filtros de visão/entidade em Tarefas, corrigir a lógica do Kanban (evitando carga infinita de histórico), unificar a estrutura de cards de Tarefa/Projeto/Marco/Objetivo, modernizar `ProjectEditorSheet` e refinar `TaskFullDetailScreen`.
- **Problemas Resolvidos:** `AUD-08`, `AUD-09`, `AUD-10`, `AUD-11`, `AUD-05` (`ProjectEditorSheet`).
- **Funcionalidades e Arquivos Afetados:**
  - `TasksAndProjectsScreen.kt`, `TaskFullDetailScreen.kt`, `NexusComponents.kt` (`TaskRowCard`, `formatContextualDueDate`), `NexusViewModel.kt` (`TasksTabMode` / filtro Kanban), `EntityEditors.kt` (extração e restyle de `ProjectEditorSheet` para `ui/screens/editors/ProjectEditorSheet.kt`), `MainActivity.kt`.
- **Tarefas Específicas:**
  1. Separar a navegação de `TasksAndProjectsScreen` em 2 níveis claros: segmento principal (`Tarefas | Projetos`) + pílula `Objetivos` clara (ou 3 segmentos se aprovado) e, dentro de `Tarefas`, alternador `Lista | Kanban` separado dos recortes temporais (`Hoje`, `Próximas`, `Atrasadas`, `Todas`, `Concluídas`).
  2. Corrigir lógica do Kanban em `NexusViewModel.kt`: exibir 4 colunas ativas (`Não iniciada`, `Em andamento`, `Aguardando`, `Bloqueada`) + `Concluída` filtrada por janela padrão de **14 dias** (`completedAt` / `updatedAt`), ocultando `Cancelada` por padrão (com toggle explícito `"Incluir histórico"` no filtro) e adicionando pílulas rápidas de Projeto no topo do Kanban.
  3. Substituir `"Mover status"` (`OutlinedButton(8.dp)`) do `KanbanTaskCard` por `NexusGlassPill` tátil; corrigir exibição de `"às 00:00"` quando `hasDueTime` não representa hora real ou revisar tratamento.
  4. Extrair e modernizar `ProjectEditorSheet` para `ui/screens/editors/ProjectEditorSheet.kt` usando `NexusFormSheet`, `NexusTextField`, `NexusGlassSegmentedControl` (Status/Prioridade) e `NexusSelectField` (Objetivo), garantindo scroll limpo em paisagem.
  5. Unificar anatomia de `TaskRowCard` e cards de Projeto (largura, padding `16.dp`, célula-ícone à esquerda, hierarquia tipográfica e barra `6.dp`).
  6. Em `TaskFullDetailScreen`: remover card redundante `STATUS` (substituir por Projeto/Categoria ou Custo) e aplicar `widthIn(max = 520.dp)` no botão inferior. Adicionar visualização rápida de Projeto antes de editar (opcional conforme aprovação).
- **Dependências:** `E0`.
- **Riscos Técnicos:** Mudança em `TasksTabMode` exige atualizar referências em `MainActivity.kt` e eventuais testes unitários.
- **Critérios Objetivos de Conclusão:**
  - Kanban não carrega tarefas concluídas antigas (> 14d) nem coluna `Cancelada` por padrão; teste unitário novo comprova filtragem Kanban.
  - `ProjectEditorSheet` 100% no padrão Glass, sem `OutlinedButton(10.dp)` nem corte em paisagem.
  - Zero redundância de `STATUS` em `TaskFullDetailScreen`.
- **Testes e Validações:** CI verde + novos testes unitários para janela do Kanban; validação visual no MEmu (Lista, Kanban, Projetos, Novo Projeto, Detalhe de Tarefa) + `/ux-review`.
- **Documentação a Atualizar:** `PASSAGEM_DE_BASTAO_NEXUS.md`, `docs/04_ESTADO_ATUAL_E_BUGS.md`.

---

### Etapa `E3` — Planejamento e Objetivos, Cadastro Rápido Direto e `✦ IA` Limpa

- **Identificador e Nome:** `E3` — Editores Glass de Objetivos/Marcos + Cadastro Rápido Direto + Fatiamento de `PlanningGoalsScreen.kt`
- **Objetivo:** Eliminar os `AlertDialog` genéricos de Objetivos/Marcos/Evolução, corrigir o fluxo indireto do Cadastro Rápido para criar objetivos diretamente, remover o texto demo fixo de `GeminiSmartInputSheet` e fatiar `PlanningGoalsScreen.kt` (1.565L).
- **Problemas Resolvidos:** `AUD-04`, `AUD-10` (Marcos & Objetivos), `AUD-12`, `AUD-13`, **`AUD-23`** (`FilterChip` roxo em Objetivos) + **Lote 4 Modular item #13** (`PlanningGoalsScreen.kt`).
- **Funcionalidades e Arquivos Afetados:**
  - `PlanningGoalsScreen.kt` → fatiado em `ui/screens/planning/`: `PlanningGoalsScreen.kt`, `GoalFullDetailScreen.kt`, `GoalAndMilestoneEditors.kt`.
  - `EntityEditors.kt` (extrair `QuickAddChooserSheet.kt` para `ui/screens/editors/`), `MainActivity.kt` (`ActiveEditor.PersonalGoalEditor`), `GeminiSmartInputSheet.kt`.
- **Tarefas Específicas:**
  1. Migrar `PersonalGoalEditorDialog`, `MilestoneEditorDialog` e `ProgressLogDialog` de `AlertDialog` stock (e remover últimos 2 `FilterChip`) para `NexusFormSheet` Glass com `NexusTextField`, `NexusGlassSegmentedControl` (Status e Modo de Progresso) e `NexusSelectField` (Categoria).
  2. Alinhar visualmente `PersonalGoalCard`, cards de **Marcos** (substituir `Checkbox` quadrado stock por check tátil Glass consistente) e cards de **Tarefas vinculadas** (mover botão `LinkOff` para **dentro** do card, preservando alinhamento vertical).
  3. Em `QuickAddChooserSheet` (extraído para `ui/screens/editors/QuickAddChooserSheet.kt`): renomear item 6 para **`"Novo objetivo"`** abrindo diretamente `ActiveEditor.PersonalGoalEditor(null)` no `MainActivity.kt`; remover jargão `"no banco local"`; usar grid de **2 colunas** quando `maxWidth >= 600.dp`.
  4. Em `GeminiSmartInputSheet.kt`: iniciar `promptText = ""`, mover exemplo para `placeholder` e oferecer 3 pílulas opcionais de exemplo clicáveis.
- **Dependências:** `E0`, `E2`.
- **Riscos Técnicos:** Adicionar `ActiveEditor.PersonalGoalEditor` em `MainActivity.kt` exige integrar `hasUnsavedChanges` no handler de `BackNavigationState`.
- **Critérios Objetivos de Conclusão:**
  - Tocar em `+` → `"Novo objetivo"` abre diretamente o formulário Glass de objetivo sem passar pela aba de listagem.
  - Zero `AlertDialog` de formulário e zero `FilterChip` restantes em `PlanningGoalsScreen`.
  - `QuickAddChooserSheet` exibe todas as 6 opções sem corte em `1280×720`.
  - `GeminiSmartInputSheet` abre com campo limpo.
- **Testes e Validações:** CI verde; validação no MEmu (Cadastro Rápido → Novo objetivo → Salvar → GoalFullDetailScreen → Novo Marco; abrir `✦ IA`) + `/ux-review`.
- **Documentação a Atualizar:** `PASSAGEM_DE_BASTAO_NEXUS.md`, `docs/04_ESTADO_ATUAL_E_BUGS.md`.

---

### Etapa `E4` — Mercado: Reorganização de Categorias, Acompanhamento, Alertas e Fatiamento

- **Identificador e Nome:** `E4` — Arquitetura Limpa de Mercado + Fatiamento de `MarketScreen.kt`
- **Objetivo:** Eliminar duplicações de ativos e texto no Mercado, organizar claramente `Destaques`, `Acompanhamento`, `Alertas` e categorias (`Moedas`, `Criptomoedas`, `Índices`, `Ações`), enxugar densidade das linhas, modernizar `MarketAlertEditorSheet` e fatiar `MarketScreen.kt` (1.512L).
- **Problemas Resolvidos:** `AUD-14`, `AUD-05` (`MarketAlertEditorSheet`, `FilterChip` em `MarketHistoryChart`) + **Lote 4 Modular item #14** (`MarketScreen.kt`).
- **Funcionalidades e Arquivos Afetados:**
  - `MarketScreen.kt` → fatiado em `ui/screens/market/`: `MarketScreen.kt`, `MarketAssetRows.kt`, `MarketAssetDetailScreen.kt`.
  - `MarketPresentation.kt`, `MarketAlertSheetsAndCards.kt`, `MarketHistoryChart.kt`, `MarketPresentationUnitTests.kt`.
- **Tarefas Específicas:**
  1. Atualizar `MarketFilterCategory` / navegação superior do Mercado para oferecer acesso claro e sem sobreposição a: `Resumo`, `Acompanhamento`, `Alertas`, `Moedas`, `Criptomoedas`, `Índices`, `Ações`.
  2. Em `Resumo`: exibir **Destaques** (com `Sparkline`, usando favoritos se houver ou top 4) sem repetir `Acompanhamento` logo abaixo; exibir faixa compacta de **Alertas** (sem card vazio gigante quando 0 alertas) e resumo compacto clicável por categoria.
  3. Corrigir duplicação literal de `ticker · exchange` em `MarketAssetCompactRow` (`L891-919`) e compactar cada linha do catálogo para 2 linhas limpas (Fonte/atraso detalhados ficam em `MarketAssetDetailScreen`, mantendo apenas indicador discreto se houver erro/atraso).
  4. Substituir índices hardcoded `animateScrollToItem(3/4)` por mudança de filtro real.
  5. Modernizar `MarketAlertEditorSheet` (substituir `FilterChip`, `OutlinedButton(10.dp)` e `DropdownMenu` por `NexusFormSheet`, `NexusGlassSegmentedControl`, `NexusTextField`, `NexusSelectField`) e substituir o último `FilterChip` de `MarketHistoryChart.kt` por `NexusGlassPill`.
- **Dependências:** `E0`.
- **Riscos Técnicos:** Atualizar `MarketPresentationUnitTests.kt` se `MarketFilterCategory` ganhar novos itens; preservar 100% dos providers, cache e `MarketBackupConfigDto`.
- **Critérios Objetivos de Conclusão:**
  - Zero ativos duplicados entre seções adjacentes em `Resumo`; zero texto `ticker · exchange` duplicado.
  - `Acompanhamento` e `Alertas` acessíveis em 1 toque.
  - Zero `FilterChip` no módulo Mercado.
  - `MarketScreen.kt` dividido em 3 arquivos (< 600L cada).
- **Testes e Validações:** CI verde (incluindo `MarketPresentationUnitTests`, `MarketWatchlistUnitTests`, `MarketAlertUnitTests`, `MarketHistoryUnitTests`); validação no MEmu + `/ux-review`.
- **Documentação a Atualizar:** `PASSAGEM_DE_BASTAO_NEXUS.md`, `docs/04_ESTADO_ATUAL_E_BUGS.md`.

---

### Etapa `E5` — Finanças: Consolidação de Sub-abas, Cartões, Orçamentos e Editores Glass

- **Identificador e Nome:** `E5` — Reorganização Funcional de Finanças + Fatiamento de `FinanceScreen.kt` e `FinanceEditors.kt`
- **Objetivo:** Aplicar a reorganização aprovada das sub-abas financeiras (Cartões e Orçamentos mais claros e úteis), retirar o log técnico `auditHistory` do fluxo do usuário, padronizar todos os 9 editores financeiros no padrão Glass e fatiar `FinanceScreen.kt` (2.174L após `E0`) e `FinanceEditors.kt` (1.723L).
- **Problemas Resolvidos:** `AUD-15`, `AUD-05` (`FinanceEditors.kt`), **`AUD-23`** (`SegmentedButton` roxo em `RecurringRuleEditorSheet`), **`AUD-26`** (`Switch` em `Parcelas/Recorrentes`) + **Lote 4 Modular itens #4 e #11** (`FinanceScreen.kt`, `FinanceEditors.kt`).
- **Funcionalidades e Arquivos Afetados:**
  - `FinanceScreen.kt` → fatiado em `ui/screens/finance/`: `FinanceScreen.kt`, `FinanceOverviewTab.kt`, `FinanceTransactionsTab.kt`, `FinanceCardsAndRecurringSection.kt`, `FinancePlanningTab.kt`, `FinanceFilterSheet.kt`.
  - `FinanceEditors.kt` → fatiado em `ui/screens/finance/editors/`: `TransactionEditorSheet.kt`, `CreditCardEditorSheet.kt`, `InstallmentAndRecurringEditors.kt`, `LoanAndBalanceEditors.kt`, `BudgetAndGoalEditors.kt`.
  - `NexusViewModel.kt` (`FinanceTabMode` + ação `"Copiar orçamentos do mês anterior"`), `NexusRepository.kt` (helper de cópia de orçamentos do mês anterior), `MoreSettingsBackupDiagnosticsScreens.kt` (receber `auditHistory` em Diagnósticos).
- **Tarefas Específicas:**
  1. Consolidar `FinanceTabMode` conforme decisão aprovada (recomendado: `Resumo | Lançamentos | Controle`, integrando Cartões e Fixos/Parcelas sem aba vazia permanente).
  2. Em **Cartões**: substituir toque direto para edição por visualização expansível de todos os itens da fatura (`"Ver todos os X itens"`, não apenas `take(3)`) + botão explícito `Editar cartão`; migrar botões para `NexusGlassPill`.
  3. Em **Orçamentos**: permitir **editar** limite tocando no card; exibir legenda clara do critério de cálculo; adicionar ação `"Copiar orçamentos do mês anterior"` quando o mês atual não possuir limites; migrar `BudgetEditorDialog`, `FinancialGoalEditorDialog`, `DeclaredBalanceDialog`, `LoanPaymentDialog`, `CreditCardEditorSheet`, `InstallmentPurchaseEditorSheet`, `RecurringRuleEditorSheet` e `LoanEditorSheet` para `NexusFormSheet` / `NexusDialog` Glass.
  4. Mover `auditHistory` de Finanças para `DiagnosticsScreen`.
- **Dependências:** `E0` + aprovação das decisões de produto da Seção 4 de `02_DIAGNOSTICO`.
- **Riscos Técnicos:** Preservar 100% da regra anti-dupla contagem na Agenda (`CardStatementEntity`), cálculos de limite de cartão (`FinanceRules.resolveCreditCardLimitBreakdown`) e compatibilidade de backup JSON v9.
- **Critérios Objetivos de Conclusão:**
  - Fluxo financeiro claro com <= 3 sub-abas (ou estrutura aprovada), zero log técnico na aba do usuário.
  - Orçamento editável e copiável do mês anterior com teste unitário.
  - Todos os editores financeiros no padrão Glass com validação inline.
  - `FinanceScreen.kt` e `FinanceEditors.kt` fatiados (< 600L por arquivo).
- **Testes e Validações:** CI verde (`NexusStage3FinanceUnitTests`, `BackupIncrementalMergeUnitTests`, novo teste de cópia de orçamento); validação no MEmu (Resumo, Lançamentos, Cartões, Orçamentos, Editores) + `/ux-review`.
- **Documentação a Atualizar:** `PASSAGEM_DE_BASTAO_NEXUS.md`, `docs/04_ESTADO_ATUAL_E_BUGS.md`.

---

### Etapa `E6` — Home, Eventos, `MoreScreen`, Tema Claro, Acessibilidade e Fatiamento Final da Camada UI

- **Identificador e Nome:** `E6` — Polimento Transversal de UI + Fatiamento dos Monólitos de UI Restantes
- **Objetivo:** Corrigir os problemas de contraste/Tema Claro/performance visual (`AUD-16`..`AUD-20`, `AUD-22`), modernizar os 3 grandes editores restantes (`TaskEditorSheet`, `AppointmentEditorSheet`, `EventEditorSheet`) e concluir o fatiamento de todos os arquivos > 1.000 linhas da **camada de UI**.
- **Problemas Resolvidos:** `AUD-05` (editores restantes + últimos 2 `FilterChip` em `EntityEditors`), `AUD-16`, `AUD-17`, `AUD-18`, `AUD-20`, `AUD-22`, **`AUD-25`** (deduplicar `Próximo compromisso` × `Compromissos de hoje` no `Início`), **`AUD-26`** (`NexusSwitch` em Rotina/Dashboard/Configurações) + **Lote 4 Modular itens #2, #5, #8, #15, #16, #19** (`EntityEditors.kt`, `MoreSettingsBackupDiagnosticsScreens.kt`, `MainActivity.kt`, `EventsScreen.kt`, `HomeScreen.kt`, `RoutineAssistantScreen.kt`).
- **Funcionalidades e Arquivos Afetados:**
  - `NexusGlassDesignSystem.kt` (`NexusHalftoneSphere` com `isReducedMotionEnabled()` + cache de pontos + `maxAlpha`).
  - `HomeScreen.kt` → `ui/screens/home/`: `HomeScreen.kt`, `HomeHeaderAndPulse.kt`, `HomeFinanceCharts.kt`, `HomeCompactCards.kt` (corrigir contraste `HomeMarketPulseStrip` + pill de personalização).
  - `EventFullDetailScreen.kt` (corrigir dock inferior em Tema Claro + `widthIn(max = 520.dp)`).
  - `EventsScreen.kt` → `ui/screens/events/`: `EventsScreen.kt`, `EventSummaryCard.kt`, `EventEditorSheet.kt` (modernizado com `NexusFormSheet` / `NexusTextField`).
  - `EntityEditors.kt` → `ui/screens/editors/`: `TaskEditorSheet.kt`, `AppointmentEditorSheet.kt`, `RecurrenceEditorComponents.kt`, `ScheduleChecklistSection.kt` (substituir 2 `FilterChip` + `OutlinedButton(10.dp)` + `DropdownMenu`).
  - `MoreSettingsBackupDiagnosticsScreens.kt` → `ui/screens/more/`: `MoreScreen.kt` (agrupada em 3 seções, 2 colunas em tablet, sem jargão técnico), `GlobalSearchScreen.kt`, `SettingsScreen.kt`, `BackupScreen.kt`, `DiagnosticsAndWidgetsScreens.kt`.
  - `RoutineAssistantScreen.kt` → `ui/screens/routine/`: `RoutineAssistantScreen.kt`, `DailyBriefingTab.kt`, `NightReviewTab.kt`, `RoutineNotificationsTab.kt`.
  - `MainActivity.kt` → extrair `ui/navigation/`: `NexusRoutes.kt`, `NexusTopBar.kt`, `NexusEditorOverlayHost.kt`, `NexusDetailOverlayHost.kt`.
- **Dependências:** `E0`, `E1`, `E2`, `E3`, `E5`.
- **Riscos Técnicos:** Fatiamento de `MainActivity.kt` e `EntityEditors.kt` envolve dezenas de callbacks; fazer em sub-commits atômicos (1 tela/módulo por commit) rodando testes após cada extração.
- **Critérios Objetivos de Conclusão:**
  - **Zero arquivos de UI acima de 1.000 linhas.**
  - **Zero `FilterChip` stock** remanescentes em todo o projeto.
  - Tema Escuro **e** Tema Claro validados no MEmu sem regressão de contraste (incluindo `EventFullDetailScreen` e `HomeMarketPulseStrip`).
  - `NexusHalftoneSphere` respeita `isReducedMotionEnabled()`.
- **Testes e Validações:** CI verde; validação visual no MEmu em **Dark Mode + Light Mode** e **Retrato + Paisagem** + `/ux-review`.
- **Documentação a Atualizar:** `PASSAGEM_DE_BASTAO_NEXUS.md`, `docs/04_ESTADO_ATUAL_E_BUGS.md`.

---

### Etapa `E7` — Lote 4 Modular: Camada de Dados, Repositório, Backup, Mercado e `INT-01`/`INT-03`

- **Identificador e Nome:** `E7` — Refatoração Modular Pura da Camada de Dados e Dívidas `INT-01` / `INT-03`
- **Objetivo:** Concluir o escopo original completo do **Lote 4 Modular** (`NEXUS_2_MASTERPLAN.md` §5) fatiando os 8 monólitos de dados/domínio sem alterar comportamento visível, além de fechar definitivamente `INT-01` (`observeUnifiedAgenda`) e `INT-03` (persistência de subtarefas no editor).
- **Problemas Resolvidos:** `INT-01`, `INT-03` + **Lote 4 Modular itens #1, #3, #6, #7, #10, #12, #17, #18**.
- **Funcionalidades e Arquivos Afetados (sub-etapas isoladas, 1 commit por arquivo):**
  1. `INT-01` & `INT-03`: unificar chamadas de `observeUnifiedAgenda()` em `NexusRepository.kt`/`NexusViewModel.kt` sob `AgendaEngine`; padronizar draft vs persistência imediata de subtarefas em `TaskEditorSheet`.
  2. `data/db/dao/NexusDaos.kt` (1.082L) → 4 arquivos DAO no mesmo pacote `com.nexus.app.data.db.dao` (zero quebra de import; validar KSP!).
  3. `data/market/MarketQuoteRemoteDataSource.kt` (1.606L) e `MarketHistoryRemoteDataSource.kt` (1.074L) → sub-arquivos no pacote `data/market/`.
  4. `data/backup/BackupManager.kt` (1.778L) e `BackupMergeEngine.kt` (2.925L) → sub-arquivos coordenados por fachada preservando 100% da API pública e compatibilidade v1..v9.
  5. `data/ingestion/StructuredInputProcessor.kt` (2.083L) → `StructuredInputValidators.kt`, `StructuredEntityAppliers.kt`, `StructuredInputProcessor.kt`.
  6. `data/repository/NexusRepository.kt` (7.187L) → extrair delegates por domínio (`TaskRepositoryDelegate`, `AgendaEventRepositoryDelegate`, `FinanceRepositoryDelegate`, `PlanningRoutineRepositoryDelegate`) mantendo `NexusRepository` como fachada fina para zero quebra em callers e testes.
  7. `ui/NexusViewModel.kt` (2.229L) → extrair state holders por domínio mantendo `NexusViewModel` enxuto e compatível com `MainActivity`.
- **Dependências:** `E6` (camada de UI já estável e fatiada).
- **Riscos Técnicos:** Alto potencial de regressão silenciosa se feito tudo de uma vez — **obrigatório executar 1 arquivo por sub-lote com CI verde entre eles**. Especial cuidado com KSP em `NexusDaos.kt` e transações `@Transaction` no Room ao delegar `NexusRepository`.
- **Critérios Objetivos de Conclusão:**
  - **0 arquivos > 1.000 linhas em todo o repositório** (dos 19 originais, 19 concluídos).
  - `observeUnifiedAgenda()` eliminado (`INT-01` fechado); `INT-03` fechado com teste.
  - 100% dos 180+ testes unitários (incluindo `BackupIncrementalMergeUnitTests`, `StructuredInputUnitTests`, `MarketQuoteUnitTests`, `OccurrenceChecklistIsolationUnitTests`) passando sem regressão.
- **Testes e Validações:** CI verde a cada sub-lote; restauração real dos 3 backups de teste no MEmu (`GABRIEL`, `HELENA`, `RICARDO`) confirmando contagem idêntica de registros e zero crashes.
- **Documentação a Atualizar:** `PASSAGEM_DE_BASTAO_NEXUS.md`, `docs/04_ESTADO_ATUAL_E_BUGS.md`, `NEXUS_2_MASTERPLAN.md`.

---

### Etapa `E8` — Frente E: Otimização em Hardware Real, Limpeza Opcional e Sincronização Documental Final

- **Identificador e Nome:** `E8` — Polimento de Performance Real + Fechamento Documental
- **Objetivo:** Validar desempenho, bateria e ergonomia em aparelho Android físico (`PONTOS_DE_ATENCAO_NEXUS_2.md` §3), opcionalmente limpar arquivos web legados na raiz (se autorizado) e sincronizar definitivamente os 6 arquivos oficiais de `docs/` + `PASSAGEM_DE_BASTAO_NEXUS.md`.
- **Problemas Resolvidos:** Frente E (hardware real), limpeza de raiz (`docs/04` §3.3), divergências documentais (`docs/01`, `docs/02`, `docs/04`).
- **Funcionalidades e Arquivos Afetados:** Ajustes finos de recomposição/Canvas em `NexusGlassDesignSystem.kt` / `EventAmbientGlow.kt` (se profiling indicar), atualização autorizada de `docs/01_VISAO_E_UX.md`, `docs/02_MODELO_DE_DADOS.md`, `docs/04_ESTADO_ATUAL_E_BUGS.md` e `PASSAGEM_DE_BASTAO_NEXUS.md`.
- **Tarefas Específicas:**
  1. Rodar teste de fluidez em aparelho físico (scroll de Eventos com Ambient Glow, Home com Halftone, Kanban, Finanças gráficos, listas longas) e corrigir eventuais janks com `remember`/estabilidade Compose (`jetpack-compose.csv`).
  2. Validar matriz completa: Celular retrato + Tablet paisagem × Dark Mode + Light Mode × Fonte ampliada + Redução de movimento.
  3. Confirmar com o usuário a remoção (ou arquivamento) dos arquivos web legados da raiz (`package.json`, `bun.lock`, `vite.config.ts`, `tsconfig.json`, `index.html`, `src/`, `public/`).
  4. Executar a atualização documental proposta em [`04_GOVERNANCA_DESIGN_SYSTEM_E_DOCS.md`](./04_GOVERNANCA_DESIGN_SYSTEM_E_DOCS.md) §2.
- **Dependências:** `E7`.
- **Riscos Técnicos:** Baixo (apenas otimizações pontuais e documentação).
- **Critérios Objetivos de Conclusão:**
  - Zero jank perceptível em hardware físico; zero regressão em widgets Glance (4 widgets preservados intactos).
  - Documentação `docs/` 100% coerente com o código real (`Room v9`, 28 entidades reais, 5 abas NEXUS 2.0, contagem real de testes, 0 arquivos > 1.000 linhas).
- **Testes e Validações:** CI verde + checklist final de `pro-rules.md` 100% marcado + relatório de encerramento.
- **Documentação a Atualizar:** `docs/01_VISAO_E_UX.md`, `docs/02_MODELO_DE_DADOS.md`, `docs/04_ESTADO_ATUAL_E_BUGS.md`, `PASSAGEM_DE_BASTAO_NEXUS.md`.

---

## Protocolo de Execução para Modelos Futuros (Especialmente Gemini)

Ao receber autorização para iniciar uma etapa `EX`:
1. **Leia apenas o necessário:** este arquivo (apenas a seção `EX`), [`04_GOVERNANCA_DESIGN_SYSTEM_E_DOCS.md`](./04_GOVERNANCA_DESIGN_SYSTEM_E_DOCS.md) e os arquivos `.kt` listados na `EX`.
2. **Não invente escopo nem pule etapas:** se descobrir um bug novo fora da etapa atual, registre-o sem misturar com o commit em andamento.
3. **Consulte offline antes de escrever UI:** rode `python .agents/skills/ui-ux-pro-max/scripts/search.py "<tema>" --stack jetpack-compose` e consulte `.agents/skills/ui-ux-pro-max/references/pro-rules.md`. **Nunca** use `--design-system` para alterar a identidade visual do NEXUS.
4. **Auto-revisão obrigatória antes de concluir (`METODOLOGIA DE UX.md` §4 Regra 10):** aplique o fluxo `/ux-review` sobre seu próprio diff conferindo Dark + Light, `>= 48dp`, `reducedMotion`, responsividade, preservação de dados e zero widgets modificados.
5. **Valide de verdade:** aguarde o CI verde (`gradle :app:testDebugUnitTest :app:assembleDebug`), instale o APK no MEmu (`127.0.0.1:21503`), confira `logcat` sem crashes e capture evidência real antes de marcar a etapa como concluída.
6. **Atualize o ponto de continuidade** ao fechar cada etapa indicando: etapa concluída, commit SHA, testes verificados e próxima etapa exata (`EX+1`).
