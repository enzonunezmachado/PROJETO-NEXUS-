# 02 — Diagnóstico Consolidado de Auditoria (UX, Product Design, Design System e Arquitetura)

> **Data:** `2026-12-01` (calibrado com gravação retrato completa) · **Modo:** Somente leitura (nenhuma linha de código alterada).
> **Fontes de Evidência:** Inspeção integral de código-fonte (`app/src/main/java/com/nexus/app/ui/**`), navegação e dumps no emulador **MEmu (`127.0.0.1:21503`, paisagem `1280×720`)**, análise visual das **221 capturas retrato (`720×1280`, `09:53`)** em [`NEXUS_ANALISE_VISUAL/ANALISE.md`](../NEXUS_ANALISE_VISUAL/ANALISE.md), critérios das 12 skills locais `Antigravity-UX-Skills` e consultas offline à base `ui-ux-pro-max` (`--stack jetpack-compose`, `--domain ux`, `--domain chart` e `references/pro-rules.md`).

---

## 1. O que Está Funcionando Bem e Deve Ser Preservado

Antes de apontar defeitos, estes pilares têm alta qualidade real e **não devem ser descaracterizados nem reconstruídos**:

1. **Identidade Visual Base ("Monochrome Tactile Glass + Halftone Orbit"):** A combinação de preto OLED (`#050505`), superfícies `NexusGlassSurface` com hairline diagonal (`1.dp`), `NexusGlassPill`, `NexusGlassSegmentedControl` e a **Wordmark vetorial N-1 intocada** (`NexusComponents.kt`) confere personalidade única, sóbria e madura ao NEXUS (confirmado ao vivo em `HomeScreen`).
2. **Navegação Inferior Somente Ícones (`NexusFloatingGlassDock`):** Cápsula flutuante centralizada (`widthIn(max = 520.dp)`), altura tátil `48.dp` por aba, destaque discreto no item ativo, acessibilidade via `contentDescription` e botão orbital `+` à direita.
3. **Início (Dashboard) — Estrutura de Comando Matinal:** Top Bar limpa (`NEXUS`, `✦ IA`, sino animado do Assistente de Rotina que só anima quando há pendência real, Busca, `•••`), saudação editorial, Frase Diária com filete `2.dp`, `HomeMarketPulseStrip`, deduplicação de tarefas atrasadas (`dedupeByIdExcluding`) e composição em 2 colunas em telas largas (`>= 680.dp`).
4. **Eventos — Experiência Visual & Ambient Glow:** `EventPosterCard` com escolha `Colorida | Editorial P&B`, enquadramento manual (posição vertical e zoom), `EventAmbientGlowContainer` com 3 gradientes difusos respeitando `isReducedMotionEnabled()`, configurações dedicadas de intensidade/monocromático e página inteira imersiva `EventFullDetailScreen`.
5. **Padrão "Ver Antes de Editar" em Páginas Imersivas:** `TaskFullDetailScreen`, `EventFullDetailScreen`, `TransactionFullDetailScreen` e `GoalFullDetailScreen` entregam leitura limpa antes da edição destrutiva/pesada.
6. **Checklists Inline na Agenda (`AgendaOccurrenceRow`):** Possibilidade de expandir e concluir itens de treino/evento direto no dia, com materialização automática para ocorrências recorrentes.
7. **Integridade de Dados e Arquitetura Offline-First:** Room v9 com migrações explícitas (`MIGRATION_1_2..8_9`), regra anti-dupla contagem de compras no cartão na Agenda, Backup JSON v1..v9 com merge incremental idempotente, `GeminiSmartInputEngine` com preview editável obrigatório + fallback offline, 4 widgets Glance e 180 testes unitários verdes.

---

## 2. Resumo Executivo dos Achados (26 Problemas Consolidados)

| Gravidade | Quantidade | IDs |
|---|---:|---|
| **Blocker** | 1 | `AUD-02` (filtro da Agenda cortado e botão `Aplicar` inacessível em paisagem/telas baixas; em retrato `201–203` aparece mas sem scroll nem padronização Glass) |
| **High** | 11 | `AUD-01`, `AUD-03`, `AUD-04`, `AUD-05`, `AUD-06`, `AUD-07`, `AUD-08`, `AUD-11`, `AUD-12`, `AUD-14`, **`AUD-23`** |
| **Medium** | 11 | `AUD-09`, `AUD-10`, `AUD-13`, `AUD-15`, `AUD-16`, `AUD-17`, `AUD-18`, `AUD-19`, `AUD-20`, **`AUD-24`**, **`AUD-25`** |
| **Polish** | 3 | `AUD-21`, `AUD-22`, **`AUD-26`** |

> **Calibração com o vídeo retrato (`NEXUS_ANALISE_VISUAL/`):** A gravação de 9m53s em retrato (`720×1280`, Tema Escuro) confirmou ao vivo `AUD-04` (`040–041`, `210`, `212–213`, `215–217`), `AUD-05` (`051–052`, `071`, `073`, `079`, `083`, `087`, `107–110`, `111`, `130`, `152`, `187–189`, `205–206`), `AUD-06` (`174`, `186`, `190`), `AUD-08` (`032–035`, `207`), `AUD-12` (`066`), `AUD-13` (`043`), `AUD-14` (`004–005`, `022`, `068`), `AUD-15` (`006–008`, `016–021`, `076–078`) e `AUD-17` (`001`, `171`, `221`), além de revelar 4 novos defeitos visuais (`AUD-23`..`AUD-26`). Confirmou também a boa qualidade em retrato de `TransactionFullDetailScreen` (`185`), `EventFullDetailScreen` (`025`, `194`), `GoalFullDetailScreen` (`211`), `FinanceFilterBottomSheet` (`097–098`) e `TransactionEditorSheet` (`106–110`). `AUD-01` e `AUD-18` permanecem comprovados em código (o vídeo foi gravado apenas em Tema Escuro).

---

## 3. Catálogo Detalhado de Problemas e Oportunidades

### Bloco I — Segurança de Interação, Filtros e Formulários (Design System Transversal)

#### `AUD-01` — Exclusões destrutivas em 1 toque sem confirmação nem Undo
- **Tela / Componente:** `FinanceScreen.kt` (`L1944` orçamento, `L2009` meta financeira, `L2091` empréstimo), `FinanceEditors.kt` (`L775` cartão de crédito), `MarketAlertSheetsAndCards.kt` (`L480` alerta de mercado), `PlanningGoalsScreen.kt` (`L1043` marco de objetivo), `MainActivity.kt` (`L1232, L1235, L1237, L1241, L1245`).
- **Evidência observada *(Comprovado no código)***: Os `IconButton` de lixeira chamam diretamente `viewModel::deleteBudget`, `viewModel::deleteFinancialGoal`, `viewModel::deleteLoan`, `onDelete(existing.id)` (cartão), `onDeleteAlert` e `onDeleteMilestone` sem abrir `ConfirmDangerDialog` (e em `MarketAlertRowItem` o botão de excluir tem `32.dp` colado no botão de editar!).
- **Explicação:** Viola `feedback-affordance` e `pro-rules.md`: ações destrutivas irreversíveis não podem disparar em toque único acidental, ainda mais em ícones pequenos adjacentes a botões de edição.
- **Impacto para o usuário:** Perda imediata e irreversível de orçamento, cartão, empréstimo, meta, marco ou alerta por esbarrão ao rolar ou tentar editar.
- **Gravidade / Prioridade:** **High** · **P0**
- **Solução recomendada:** Envolver todas essas exclusões com `ConfirmDangerDialog` estilizado no padrão Glass (explicando o impacto, ex.: desvincular lançamentos/faturas ou remover histórico) e aumentar os botões de ação para alvo mínimo `48×48dp` com espaçamento `>= 8.dp`.
- **Dependências / Riscos técnicos:** Baixo risco (apenas estado local de confirmação na UI, sem alterar banco ou regras de domínio).
- **Outros componentes afetados:** `ConfirmDangerDialog` em `NexusComponents.kt`, `RecurringAndInstallmentsTabContent` (`onDeleteInstallmentPurchase` / `onDeleteRecurringRule` — auditar e cobrir igualmente).

#### `AUD-02` — `AgendaFilterBottomSheet` abre pela metade, sem scroll e corta `Mostrar já pagos` e `Aplicar`
- **Tela / Componente:** `AgendaScreen.kt` (`L756-941`).
- **Evidência observada *(Comprovado ao vivo no MEmu + código)***: No dump real em paisagem `1280×720` (`a04.xml`), o sheet abre em `y=393`, a linha `Todas / Alimentação / ...` corta em `y=720`, e o switch `Mostrar já pagos` + botão `Aplicar` ficam **100% fora da tela e inacessíveis**. No código, faltam `skipPartiallyExpanded = true` e `.verticalScroll(rememberScrollState())`, além de usar `palette.surfaceElevated` e botão `RoundedCornerShape(10.dp)` (diferente de `TasksFilterBottomSheet` e `FinanceFilterBottomSheet`, que usam `palette.surface`, `verticalScroll`, `48.dp` e `16.dp`). Além disso (`L844`), filtrar por categoria fica bloqueado se nenhum tipo estiver selecionado.
- **Explicação:** Três sheets de filtro equivalentes foram implementados de forma divergente; o da Agenda quebrou completamente em telas baixas/paisagem.
- **Impacto para o usuário:** Impossível aplicar filtros ou ativar `Mostrar já pagos` na Agenda em paisagem ou quando há muitas categorias.
- **Gravidade / Prioridade:** **Blocker** · **P0**
- **Solução recomendada:** Criar componente compartilhado `NexusFilterBottomSheet` (usando `skipPartiallyExpanded = true`, `verticalScroll`, superfície Glass unificada, cabeçalho padrão e botão `Aplicar` `48.dp` `RoundedCornerShape(16.dp)`) e migrar Agenda, Tarefas e Finanças para ele. Permitir filtrar por categoria na Agenda mesmo com `Tipo = Tudo` (exibindo categorias aplicáveis).
- **Dependências / Riscos técnicos:** Requer criação do container compartilhado na `E0`; atenção ao comportamento de `AgendaEngine.contextualCategoriesForKind` quando `kind == null`.
- **Outros componentes afetados:** `TasksFilterBottomSheet` (`TasksAndProjectsScreen.kt:437`), `FinanceFilterBottomSheet` (`FinanceScreen.kt:1327`).

#### `AUD-03` — Validação silenciosa e zeramento acidental de valores em diálogos financeiros
- **Tela / Componente:** `FinanceEditors.kt` (`BudgetEditorDialog` `L1585-1589`, `FinancialGoalEditorDialog` `L1688-1701`, `DeclaredBalanceDialog` `L1504`), `FinanceScreen.kt` (`goalAmountDialogTarget` `L2158-2162`).
- **Evidência observada *(Comprovado no código)***: Em `BudgetEditorDialog` e `FinancialGoalEditorDialog`, clicar em `"Salvar"` com nome vazio ou valor inválido executa `return@Button` silenciosamente sem `isError` nem mensagem. Em `DeclaredBalanceDialog` e `goalAmountDialogTarget`, um texto malformado cai em `parseBrlToCents(input) ?: 0L` e **sobrescreve o saldo ou meta acumulada com `R$ 0,00`**!
- **Explicação:** Viola diretamente `form-ux` (validação clara associada ao campo e preservação de entrada) e integridade de dados do usuário.
- **Impacto para o usuário:** Botão `"Salvar"` aparenta estar "quebrado" ou, pior, zera o saldo declarado do usuário por um erro de digitação.
- **Gravidade / Prioridade:** **High** · **P0**
- **Solução recomendada:** Adicionar validação inline explícita (`isError` + `supportingText` preservando o texto digitado) em todos os formulários financeiros; nunca converter parse inválido em `0L`.
- **Dependências / Riscos técnicos:** Nenhuma alteração de banco.
- **Outros componentes afetados:** `CreditCardEditorSheet`, `LoanEditorSheet`, `InstallmentPurchaseEditorSheet`, `RecurringRuleEditorSheet` (padronizar validação via `NexusTextField`).

#### `AUD-04` — Formulários de Objetivo Pessoal, Marcos e Evolução espremidos em `AlertDialog` genérico
- **Tela / Componente:** `PlanningGoalsScreen.kt` (`PersonalGoalEditorDialog` `L497-761`, `MilestoneEditorDialog` `L1344-1477`, `ProgressLogDialog` `L1480-1565`).
- **Evidência observada *(Comprovado visualmente no MEmu `a02_goal_editor_dialog.png` + código)***: Enquanto a tela atrás (`GoalFullDetailScreen`) usa OLED + Halftone + `NexusGlassPill`, o editor de Objetivo abre num `AlertDialog` estreito (~470px em tela de 1280px) com `OutlinedTextField` stock, `OutlinedButton(10.dp)` + `DropdownMenu`, `FilterChip` Material padrão (2 usos) e corta Status, Modo de Progresso, Slider e Observações sem indicação de scroll.
- **Explicação:** Quebra frontal da continuidade visual do NEXUS: a experiência despenca de "produto autoral" para "protótipo Material padrão" no momento da criação/edição.
- **Impacto para o usuário:** Formulário desconfortável, apertado, difícil de escanear e visualmente inferior ao resto do app.
- **Gravidade / Prioridade:** **High** · **P1**
- **Solução recomendada:** Migrar `PersonalGoalEditorDialog` para um `ModalBottomSheet` amplo baseado no futuro `NexusFormSheet` (com `NexusTextField`, `NexusGlassSegmentedControl` para Status e Modo de Progresso, `NexusSelectField` para categoria, agrupamento em `NexusGlassSurface` e layout adaptativo em telas largas). Migrar `MilestoneEditorDialog` e `ProgressLogDialog` para o mesmo `NexusFormSheet` ou `NexusDialog` Glass.
- **Dependências / Riscos técnicos:** Depende da criação de `NexusFormSheet` / `NexusTextField` / `NexusSelectField` na `E0`. Preservar lógica existente de `ConfirmDiscardChangesDialog` (`hasUnsavedChanges`).
- **Outros componentes afetados:** `MainActivity.kt` (para permitir abrir diretamente `PersonalGoalEditorSheet` a partir do Cadastro Rápido — ver `AUD-12`).

#### `AUD-05` — Ausência de primitivas compartilhadas de formulário (88 `OutlinedTextField`, 35 `DropdownMenu`, 29 `AlertDialog`, 27 `DatePickerDialog`, 6 `FilterChip`)
- **Tela / Componente:** `EntityEditors.kt` (`ProjectEditorSheet`, `TaskEditorSheet`, `AppointmentEditorSheet`), `EventsScreen.kt` (`EventEditorSheet`), `FinanceEditors.kt`, `MarketAlertSheetsAndCards.kt`, `NexusComponents.kt` (`ReminderLeadTimeSelector`, `NexusDatePickerDialog`, `NexusTimePickerDialog`, `ConfirmDangerDialog`), `MoreSettingsBackupDiagnosticsScreens.kt` (`CategoryEditDialog`).
- **Evidência observada *(Comprovado no código + MEmu `b06.xml`)***:
  - `ProjectEditorSheet` (`EntityEditors.kt:2502-2832`) mistura `NexusCard(22.dp)`, `OutlinedButton(10.dp)`, `DropdownMenu` stock, `OutlinedTextField` stock e botão `"Salvar projeto"` (`10.dp`, sem altura `48.dp`), além de cortar topo/rodapé em paisagem (`b06.xml`).
  - `ReminderLeadTimeSelector` (`NexusComponents.kt:762-849`) usa 6 `OutlinedButton(10.dp)` em grade rígida em vez de `NexusGlassPill`.
  - Restam 6 `FilterChip` Material padrão (`PlanningGoalsScreen`, `EntityEditors`, `MarketHistoryChart`, `MarketAlertSheetsAndCards`).
  - `DatePickerDialog` é instanciado 27 vezes sem encapsulamento temático unificado; `AlertDialog` aparece 29 vezes com estilos e raios divergentes.
- **Explicação:** O Design System 2.0 cobriu superfícies de leitura (`NexusGlassSurface`, `NexusGlassPill`, `NexusGlassSegmentedControl`), mas **não forneceu primitivas para entrada de dados e seletores**. Cada tela improvisou com Material stock.
- **Impacto para o usuário:** Inconsistência gritante de raios (`8dp`, `10dp`, `16dp`, `22dp`, `28dp`), controles e acabamentos ao criar/editar qualquer item no aplicativo.
- **Gravidade / Prioridade:** **High** · **P0/P1**
- **Solução recomendada:** Criar na `E0` uma camada mínima e reutilizável de componentes em `NexusFormComponents.kt`: `NexusFormSheet`, `NexusDialog`, `NexusTextField`, `NexusSelectSheetField` (substituindo `DropdownMenu` genérico quando apropriado), `NexusDateTimePickerRow`, além de atualizar `ReminderLeadTimeSelector`, `ConfirmDangerDialog`, `ConfirmDiscardChangesDialog` e `NexusDatePickerDialog`/`NexusTimePickerDialog`. Depois aplicar progressivamente nos editores (`E3`, `E5`, `E6`).
- **Dependências / Riscos técnicos:** Alta alavancagem — criar a base compartilhada *antes* evita reescrever dezenas de telas de forma isolada (Regra #6 de `METODOLOGIA DE UX.md`).
- **Outros componentes afetados:** Todos os editores de Tarefa, Compromisso, Projeto, Evento, Objetivo, Finanças e Alerta de Mercado.

---

### Bloco II — Agenda (Ícones, Hierarquia Visual e Estados Vazios)

#### `AUD-06` — Linguagem visual fragmentada na Agenda e compromissos como "barra amarela genérica"
- **Tela / Componente:** `AgendaScreen.kt` (`AgendaKindBadge` `L1525-1620`, `resolveOccurrenceStatusColor` `L1514-1523`, `WeekCardOccurrenceItem` `L1167-1173`, `AllDayEventBandCard` `L1210-1278`).
- **Evidência observada *(Comprovado no código)***: Os 5 tipos da Agenda usam 5 linguagens incompatíveis de símbolo, proporção e alinhamento:
  1. `APPOINTMENT`: barra vertical seca de `5.dp × 26.dp` (`L1561`) que vira **uma barra amarela genérica** quando há conflito (e barra cinza muda sem ícone no estado normal!).
  2. `TASK`: quadrado `22.dp` com borda `4.dp`.
  3. `EVENT`: caixinha `6.dp` preenchida + borda + ícone `15.dp` (`ConfirmationNumber`).
  4. `FINANCE`: caixinha de texto literal `"R$"` em amarelo (`palette.warning`, `L1520`) **mesmo para receitas** (criando `"R$"` amarelo ao lado do valor verde em `L1352`!).
  5. `PROJECT`: ícone `Flag` `22.dp` solto, sem caixa nem borda.
- **Explicação:** Viola `visual-character` (coerência de família de ícones, peso óptico, alinhamento e cor semântica). Compromissos — o item central de uma Agenda — são os únicos sem ícone reconhecível.
- **Impacto para o usuário:** Leitura visual poluída, difícil distinguir tipos rapidamente no dia/semana/lista; barras amarelas passam impressão de erro ou elemento inacabado.
- **Gravidade / Prioridade:** **High** · **P1**
- **Solução recomendada:** Unificar os 5 tipos sob uma **mesma célula-ícone de `32×32dp` (cápsula/squircle Glass `RoundedCornerShape(10.dp)`)** com ícones vetoriais `18.dp` da mesma família `Icons.Outlined.*` (stroke consistente):
  - **Tarefa:** checkbox circular/squircle interativo (`48dp` área tocável) com `RadioButtonUnchecked` / `CheckCircle`.
  - **Compromisso:** `Icons.Outlined.Schedule` ou `Event` dentro do container Glass (conflito sinalizado por badge/borda sutil de aviso, nunca substituindo o ícone por barra amarela!).
  - **Evento:** `Icons.Outlined.ConfirmationNumber` no mesmo container `32dp`.
  - **Financeiro:** `Icons.Outlined.AccountBalanceWallet` (ou seta `ArrowDownward`/`ArrowUpward` conforme receita/despesa, respeitando `positive` para receita e `textPrimary`/`danger` para despesa/atraso — nunca amarelo para receita!).
  - **Projeto:** `Icons.Outlined.FolderOpen` no mesmo container `32dp`.
  Padronizar também `AppointmentCompactCard` na Home para reutilizar a mesma linguagem visual.
- **Dependências / Riscos técnicos:** Nenhuma mudança de dados; apenas camada de apresentação em `AgendaScreen.kt` e `HomeScreen.kt`.
- **Outros componentes afetados:** `WeekCardOccurrenceItem`, `AllDayEventBandCard`, `AppointmentCompactCard` (`HomeScreen.kt:1160`).

#### `AUD-07` — Botão de ação do estado vazio da Agenda fica sobreposto/cortado pelo Floating Glass Dock
- **Tela / Componente:** `AgendaScreen.kt` (conteúdo de estado vazio `Dia`), `NexusFloatingGlassDock`.
- **Evidência observada *(Comprovado ao vivo no MEmu `a03.xml`)***: Na visão `Dia` vazia em `1280×720`, o botão `Novo compromisso` renderiza em `[554,695][726,705]` — **por baixo do `NexusFloatingGlassDock` (`y=641..677`) e cortado na borda inferior (`y=720`)**!
- **Explicação:** Falta padding inferior consistente (`>= 112.dp`) ou scroll vertical no container de estado vazio da Agenda (enquanto listas populadas aplicam `contentPadding(bottom = 116.dp)`).
- **Impacto para o usuário:** Em telas menores ou em paisagem, o usuário não consegue tocar no CTA principal `"Novo compromisso"` do estado vazio.
- **Gravidade / Prioridade:** **High** · **P1**
- **Solução recomendada:** Garantir que todas as visões da Agenda (incluindo estados vazios de Dia/Semana/Mês/Lista) usem container rolável com `padding(bottom = 116.dp)` e verificar o mesmo em Tarefas, Finanças e Eventos.
- **Dependências / Riscos técnicos:** Baixo risco.
- **Outros componentes afetados:** `NexusEmptyState` (`NexusComponents.kt`), estados vazios de `TasksAndProjectsScreen`, `FinanceScreen`, `EventsScreen`.

---

### Bloco III — Tarefas, Kanban e Projetos

#### `AUD-08` — Kanban carrega 100% do histórico de tarefas (incluindo `Concluídas` antigas e coluna `Canceladas`)
- **Tela / Componente:** `NexusViewModel.kt` (`L389`) e `TasksAndProjectsScreen.kt` (`KanbanBoardContent` `L618-758`).
- **Evidência observada *(Comprovado no código + MEmu `b01.xml`)***:
  - `NexusViewModel.kt:389` retorna `true` sem qualquer filtro temporal para `TasksTabMode.KANBAN`.
  - `KanbanBoardContent` itera sobre todos os 6 valores de `TaskStatus.entries` (`Não iniciada`, `Em andamento`, `Aguardando`, `Bloqueada`, `Concluída`, `Cancelada`) despejando **todas as tarefas históricas** em colunas fixas de `280.dp`.
  - Além disso, `KanbanTaskCard` (`L733`) usa `OutlinedButton(RoundedCornerShape(8.dp))` + `DropdownMenu` genérico (`"Mover status"`) e não possui filtros rápidos de projeto/escopo visíveis no quadro.
- **Explicação:** Um quadro Kanban é uma **ferramenta operacional de fluxo ativo (WIP)**, não um arquivo morto. Carregar centenas de tarefas concluídas e uma coluna inteira de tarefas canceladas degrada desempenho, polui a visão e inutiliza a coluna `Concluída`.
- **Impacto para o usuário:** Conforme o app é usado por meses, o Kanban fica inutilizável com colunas infinitas de itens antigos irrelevantes.
- **Gravidade / Prioridade:** **High** · **P1**
- **Solução recomendada:**
  1. Exibir por padrão apenas as **4 colunas operacionais ativas** (`Não iniciada`, `Em andamento`, `Aguardando`, `Bloqueada`) + coluna `Concluída` limitada por janela recente (ex.: **últimos 7 ou 14 dias**, com chip opcional `"Mostrar histórico"`), **ocultando `Cancelada` por padrão** (acessível via filtro explícito).
  2. Adicionar barra compacta de filtro rápido por Projeto/Prioridade no topo do Kanban.
  3. Substituir `"Mover status"` (`OutlinedButton(8.dp)` + `DropdownMenu`) por pílula Glass compacta acionando seletor limpo (ou modal/sheet tátil).
- **Dependências / Riscos técnicos:** Atualizar regra de filtragem em `NexusViewModel.kt` (e cobrir com teste unitário sem alterar o enum `TaskStatus` no Room).
- **Outros componentes afetados:** `TasksAndProjectsScreen.kt`, `NexusViewModel.kt`.

#### `AUD-09` — Navegação confusa misturando Filtros Temporais, Modo de Visão e Entidades na mesma linha de abas
- **Tela / Componente:** `TasksAndProjectsScreen.kt` (`L137-241`), `NexusViewModel.kt` (`TasksTabMode` `L117-125`).
- **Evidência observada *(Comprovado no código + MEmu `b01.xml`)***: Uma única `LazyRow` horizontal mistura 3 categorias ortogonais em 7 pílulas: recortes temporais/status (`Hoje`, `Próximas`, `Atrasadas`, `Todas`, `Concluídas`), modo de visualização (`Kanban`) e outra entidade (`Projetos`), enquanto `Objetivos` aparece isolado no cabeçalho superior ao lado de `Filtros` (e some ou troca de lugar com `+ Projeto`).
- **Explicação:** Falta hierarquia de arquitetura da informação (`information-hierarchy`): o usuário não entende se `Kanban` é um filtro de `Hoje` ou uma visão de tudo, nem por que `Projetos` está no carrossel de filtros de tarefa enquanto `Objetivos` está no topo.
- **Impacto para o usuário:** Desorientação mental ao alternar entre lista de tarefas, quadro Kanban, projetos e objetivos; dificuldade em descobrir filtros combinados.
- **Gravidade / Prioridade:** **Medium** · **P1**
- **Solução recomendada:** Separar claramente em **2 níveis limpos**:
  - **Nível 1 (Segmento principal `NexusGlassSegmentedControl`):** `Tarefas` | `Projetos` | `Objetivos` (ou manter `Objetivos` como 3º segmento integrado ou pill clara, eliminando a sensação de botão solto).
  - **Nível 2 (dentro de `Tarefas`):** alternador compacto de visão (`Lista | Kanban`) à direita + pílulas de recorte (`Hoje`, `Próximas`, `Atrasadas`, `Todas`, `Concluídas`) aplicáveis de forma previsível.
- **Dependências / Riscos técnicos:** Reorganização de `TasksTabMode` em `NexusViewModel.kt` (baixo risco de dados; atualizar testes que referenciem `TasksTabMode` se houver).
- **Outros componentes afetados:** `TasksAndProjectsScreen.kt`, `MainActivity.kt` (callbacks de abertura direta de Tarefas/Projetos/Objetivos).

#### `AUD-10` — Inconsistência estrutural entre cards de Tarefa, Projeto, Objetivo e Marco
- **Tela / Componente:** `TaskRowCard` (`NexusComponents.kt:470-561`), `ProjectsListContent` (`TasksAndProjectsScreen.kt:792-854`), `PersonalGoalCard` (`PlanningGoalsScreen.kt:411-494`), cards de Marcos e Tarefas Vinculadas em `GoalFullDetailScreen` (`PlanningGoalsScreen.kt:1011-1152`).
- **Evidência observada *(Comprovado visualmente no MEmu `a01_goal_detail.png` + código)***:
  - Em `GoalFullDetailScreen`, **Marcos** usam `Checkbox` quadrado Material sólido + ações Editar/Excluir *dentro* do card, enquanto **Tarefas vinculadas** logo abaixo usam círculo verde `CheckCircle` + botão `LinkOff` *fora* do card (encolhendo a largura do card e quebrando o alinhamento vertical!).
  - **Projeto** mostra `%` em `labelMedium` sem ícone de entidade; **Objetivo** mostra status colorido + `%` em `titleMedium` e metadados em `labelSmall` (enquanto Projeto usa `labelMedium`).
  - No `KanbanTaskCard` (`b01.xml`), tarefas com prazo sem horário exibiram `"Amanhã, às 00:00"` quando `hasDueTime=true` veio com meia-noite no backup (vale validar formatação/guardrail).
- **Explicação:** Embora tarefas, projetos, objetivos e marcos tenham símbolos diferentes (como previsto em `METODOLOGIA DE UX.md` §2.C), hoje divergem em anatomia, alinhamento, tipografia de metadados e posição de ações.
- **Impacto para o usuário:** Aparência de telas construídas por equipes diferentes; quebra de ritmo visual ao navegar entre Tarefas, Projetos e Objetivos.
- **Gravidade / Prioridade:** **Medium** · **P2**
- **Solução recomendada:** Definir e aplicar o contrato estrutural único de cards de progresso/execução (especificado em [`04_GOVERNANCA_DESIGN_SYSTEM_E_DOCS.md`](./04_GOVERNANCA_DESIGN_SYSTEM_E_DOCS.md)): mesma largura cheia, mesmo padding (`16.dp`), mesma célula-ícone identificadora à esquerda (`Task` = check circular, `Marco` = check losango/bandeira tátil no mesmo estilo, `Projeto` = pasta, `Objetivo` = alvo/bandeira), mesma escala tipográfica (`titleMedium` título, `labelMedium` metadados tabulares, barra `6.dp`) e ações secundárias (`Desvincular`/`Editar`) sempre alinhadas **dentro** do card.
- **Dependências / Riscos técnicos:** Baixo risco (puramente UI).
- **Outros componentes afetados:** `NexusComponents.kt`, `TasksAndProjectsScreen.kt`, `PlanningGoalsScreen.kt`.

#### `AUD-11` — Redundância visual e CTA desproporcional em `TaskFullDetailScreen` (e falta de tela de detalhe de Projeto)
- **Tela / Componente:** `TaskFullDetailScreen.kt` (verificado no MEmu `a14`/`a15`), `MainActivity.kt:973` (`onOpenProject`).
- **Evidência observada *(Comprovado no MEmu `a15_events.png` + código)***:
  - Em `TaskFullDetailScreen`, a grade de métricas exibe um card inteiro `STATUS: Em andamento` imediatamente abaixo da fileira `STATUS RÁPIDO` onde a pílula `Em andamento` já está destacada — informação duplicada.
  - Em paisagem (`1280px`), o botão inferior `Concluir tarefa` estica de ponta a ponta (`~1240px`), sem `widthIn(max = 520.dp)`.
  - Tocar em um **Projeto** abre diretamente `ProjectEditorSheet` (edição direta!) — único grande contêiner que ainda não segue o padrão "Ver antes de Editar" adotado em Tarefas, Eventos, Objetivos e Lançamentos.
- **Explicação:** Inconsistência arquitetural de fluxo (Projeto edita direto) e excesso de redundância/largura desproporcional em `TaskFullDetailScreen`.
- **Impacto para o usuário:** Risco de alterar um projeto ao apenas querer consultar suas tarefas/progresso; desperdício de espaço visual em `TaskFullDetailScreen`.
- **Gravidade / Prioridade:** **High** · **P2**
- **Solução recomendada:** (1) Em `TaskFullDetailScreen`, substituir o card redundante `STATUS` por `PROJETO / CATEGORIA` (ou custo vinculado, quando existir) e limitar o CTA inferior a `widthIn(max = 520.dp)` centralizado. (2) Avaliar criação de visualização enxuta de detalhes de Projeto (mostrando progresso, tarefas vinculadas clicáveis, financeiro vinculado e botão explícito `Editar`) — ou manter no backlog da Etapa `E3`.
- **Dependências / Riscos técnicos:** Baixo risco (dados já vêm em `ProjectWithProgress` + `allTasks`).
- **Outros componentes afetados:** `TaskFullDetailScreen.kt`, `MainActivity.kt`.

---

### Bloco IV — Cadastro Rápido e Entrada Inteligente (`✦ IA`)

#### `AUD-12` — `QuickAddChooserSheet` tem item que apenas navega ("Planejamento e Objetivos"), jargão técnico e corte em paisagem
- **Tela / Componente:** `EntityEditors.kt` (`QuickAddChooserSheet` `L126-239`) e `MainActivity.kt` (callback `onSelectNewGoal`).
- **Evidência observada *(Comprovado visualmente no MEmu `a09_quick_add.png` + código)***:
  1. As 5 primeiras opções abrem editores de criação diretamente, mas a 6ª (`"Planejamento e Objetivos"`) apenas fecha o sheet e navega para `SubRoute.Planning`, obrigando o usuário a procurar e clicar em `+ Novo` (exatamente o anti-padrão citado em `METODOLOGIA DE UX.md` §2.D!).
  2. O subtítulo diz `"Escolha o que deseja registrar no banco local:"` — jargão de engenharia desnecessário.
  3. Em paisagem (`1280×720`), os 6 cards empilhados em 1 coluna empurram o 6º card para fora da tela sem indicação de scroll.
- **Explicação:** Quebra de contrato funcional do Cadastro Rápido ("cada opção deve criar diretamente") e layout não-responsivo.
- **Impacto para o usuário:** Fluxo desnecessariamente longo para criar um objetivo e opção oculta em tablets/paisagem.
- **Gravidade / Prioridade:** **High** · **P1**
- **Solução recomendada:** Renomear a 6ª opção para **`"Novo objetivo"`** e abrir diretamente o novo `PersonalGoalEditorSheet` (via `ActiveEditor.PersonalGoalEditor(null)` no `MainActivity.kt`); trocar subtítulo para `"O que você deseja criar agora?"`; usar grid de **2 colunas** quando `maxWidth >= 600.dp` para exibir todas as 6 opções sem scroll.
- **Dependências / Riscos técnicos:** Requer promover `PersonalGoalEditorSheet` para componente público acionável por `MainActivity.kt` (`E3`).
- **Outros componentes afetados:** `MainActivity.kt`, `PlanningGoalsScreen.kt`.

#### `AUD-13` — `GeminiSmartInputSheet` pré-preenche texto fictício hardcoded a cada abertura
- **Tela / Componente:** `GeminiSmartInputSheet.kt` (`L92-96`).
- **Evidência observada *(Comprovado no código)***: `promptText` inicia sempre com `"Segunda treino de peito (Supino Inclinado, Crucifixo, Elevação Lateral, Tríceps Corda), terça costas, quarta perna, corridinha recorrente toda quinta 07h."` como valor real do campo.
- **Explicação:** Viola `03_REGRAS_DE_NEGOCIO.md` ("Zero Dados Fictícios") e `form-ux` (nunca pré-preencher texto de demonstração como entrada do usuário).
- **Impacto para o usuário:** Toda vez que abre `✦ IA`, o usuário precisa apagar manualmente 156 caracteres antes de escrever o que realmente quer; se tocar em analisar por engano, gera treinos fictícios no preview.
- **Gravidade / Prioridade:** **Medium** · **P1**
- **Solução recomendada:** Iniciar `promptText` vazio (`""`), mover o exemplo para `placeholder` e oferecer 2–3 pílulas opcionais de exemplo clicáveis (ex.: `"Treino semanal"`, `"Gasto + lembrete"`, `"Evento com checklist"`) que só preenchem se o usuário tocar.
- **Dependências / Riscos técnicos:** Zero risco.
- **Outros componentes afetados:** Nenhum.

---

### Bloco V — Mercado (Arquitetura de Informação e Hierarquia)

#### `AUD-14` — Mercado empilha 7 seções em `"Todos"`, duplica favoritos entre `Destaques` e `Acompanhamento`, duplica ticker/bolsa na mesma linha e usa índices de scroll quebrados
- **Tela / Componente:** `MarketScreen.kt` (`L129-412`, `L690-1029`).
- **Evidência observada *(Comprovado no código)***:
  1. **Duplicação de ativos no topo:** `highlightRows` (`L132`) puxa primeiro `favoriteCodes`, e logo abaixo `Acompanhamento` (`L226/285`) exibe **novamente os mesmos `favoriteCodes`**!
  2. **Duplicação literal de texto na linha (`L891-919`):** Para `INDEX` e `STOCK`, `L893` exibe `"${row.ticker} · ${row.exchangeLabel}"` ao lado do nome e `L911` imprime **novamente** `"${row.ticker} · ${row.exchangeLabel} · ${row.originalCurrency}"` na linha de baixo!
  3. **Excesso de seções empilhadas:** Com filtro `"Todos"`, renderiza 7 blocos seguidos (`Metadados`, `Filtros`, `Destaques`, `Acompanhamento`, `Alertas` — mesmo vazio! — e 4 grupos de ativos), onde cada linha ainda carrega até 5–6 linhas de metadados (`Fonte`, horário, `delayNotice`, `statusNote`), recriando listas longas e cansativas.
  4. **Categorias desalinhadas com `Acompanhamento` e `Alertas`:** Os filtros são `Todos | Moedas | Criptomoedas | Índices | Ações`; `Acompanhamento` e `Alertas` não têm acesso direto pelos filtros e somem assim que você escolhe qualquer categoria.
  5. **Bug de scroll em `MarketWatchlistEmptyCard` (`L237, L296`):** `animateScrollToItem(3)` / `(4)` usa índices hardcoded que ficaram defasados após a inclusão de `Destaques`.
- **Explicação:** Falha de arquitetura de informação e densidade: informações de monitoramento (Acompanhamento/Alertas) competem com o catálogo de categorias no mesmo scroll infinito.
- **Impacto para o usuário:** Tela longa, repetitiva e difícil de escanear rapidamente para saber "como estão meus ativos hoje".
- **Gravidade / Prioridade:** **High** · **P1**
- **Solução recomendada:**
  1. Reorganizar os filtros superiores do Mercado em: **`Resumo` (ou `Destaques`) · `Acompanhamento` · `Alertas` · `Moedas` · `Criptomoedas` · `Índices` · `Ações`** — ou separar um switcher superior limpo (`Visão geral | Catálogo | Alertas`) + filtros de categoria no Catálogo.
  2. Em `Visão geral`: mostrar **Destaques** (favoritos do usuário ou 4 principais se sem favoritos — **sem repetir** uma seção `Acompanhamento` duplicada logo abaixo!), um resumo compacto de **Alertas ativos** (ocultando card grande vazio; apenas pílula discreta `"+ Criar alerta"` se 0 alertas) e acesso direto às categorias.
  3. Corrigir a duplicação de `ticker · exchange` (`L891-919`) e enxugar `MarketAssetCompactRow` para **2 linhas limpas** (Nome + Ticker/Moeda à esquerda | Preço + Badge % + Estrela à direita; deixar `Fonte`/`delayNotice` para `MarketAssetDetailScreen` ou indicador sutil quando houver atraso/erro).
  4. Substituir `animateScrollToItem(3/4)` por mudança de filtro para uma categoria real ou chave nomeada.
- **Dependências / Riscos técnicos:** Atualizar `MarketFilterCategory` em `MarketPresentation.kt` e respectivos testes em `MarketPresentationUnitTests.kt`. Preservar 100% dos providers e cache offline.
- **Outros componentes afetados:** `MarketPresentation.kt`, `MarketAlertSheetsAndCards.kt`, `FinanceHubScreen.kt`.

---

### Bloco VI — Finanças (Avaliação Crítica de Produto: Cartões, Orçamentos e Sub-abas)

#### `AUD-15` — Sobrecarga de 3 níveis de abas em Finanças e sub-aba `Orçamentos/Metas` sobrecarregada com 4 domínios (incluindo log técnico de auditoria)
- **Tela / Componente:** `FinanceHubScreen.kt`, `FinanceScreen.kt` (`FinanceTabMode` em `NexusViewModel.kt:127-133`, `CardsTabContent` `L1521-1687`, `PlanningAndLoansTabContent` `L1868-2171`).
- **Evidência observada *(Comprovado no código)***:
  - A aba `Finanças` abre `Pessoal | Mercado`, e dentro de `Pessoal` existem **5 sub-abas**: `Resumo | Lançamentos | Cartões | Parcelas/Recorrentes | Orçamentos/Metas`.
  - Dentro de **`Cartões`**: (a) se o usuário não cadastra cartões, fica uma aba inteira permanente vazia; (b) tocar no card de cartão abre **edição direta** (quebrando o padrão Ver-antes-de-Editar); (c) cada fatura exibe `sw.transactions.take(3)` sem botão para ver os demais itens da fatura (`"Ver todos os X itens"`).
  - Dentro de **`Orçamentos/Metas`**: mistura 4 coisas diferentes num scroll gigante: **Orçamentos**, **Metas Financeiras**, **Empréstimos e Dívidas** e **`Histórico recente de alterações` (`auditHistory` — log técnico como `"TRANSACTION_CREATED"`, que pertence a Diagnósticos, não ao planejamento financeiro do usuário!)**.
  - **Orçamentos** especificamente: (a) não tem edição do limite (só lixeira destrutiva sem confirmação!); (b) não explica se mede `Pagos` ou `Pagos + Previstos`; (c) expira silenciosamente na virada do mês (`MM/yyyy`) sem opção de copiar/manter limites do mês anterior, fazendo a tela parecer "zerada" todo dia 1º.
  - Botões secundários nessas sub-abas ainda usam `OutlinedButton(RoundedCornerShape(10.dp))` genérico (`Novo cartão`, `Definir orçamento`, `Nova meta`, `Novo empréstimo`, `Pagar`).
- **Explicação:** Crescimento orgânico por acúmulo de features sem consolidação de arquitetura de produto (`METODOLOGIA DE UX.md` §2.B e §3 Finanças).
- **Impacto para o usuário:** Complexidade excessiva (5 sub-abas + 2 modos), confusão entre Metas Financeiras vs Objetivos Pessoais, orçamentos pouco compreensíveis e log técnico poluindo a tela financeira.
- **Gravidade / Prioridade:** **Medium** (Produto/Arquitetura) · **P1**
- **Solução recomendada (proposta de produto para sua decisão):**
  1. **Consolidar de 5 para 3 sub-abas limpas dentro de `Pessoal`:**
     - **`Resumo`** (Saldo, `+ Receita`/`+ Despesa`, gráficos Pagos/Previstos e 6 meses, previsão 30d e resumo condicional de Cartões/Orçamentos *apenas se existirem*).
     - **`Lançamentos`** (Extrato com filtros + acesso rápido a `Fixos & Parcelas` via filtro/pill ou seção dedicada).
     - **`Compromissos & Planejamento`** (ou **`Controle`**): agrupando de forma clara **Cartões e Faturas** (seção retrátil/expansível — se não houver cartão cadastrado, vira apenas um cartão compacto opcional em vez de uma aba inteira vazia!), **Orçamentos do mês** (com edição, legenda explícita do critério de cálculo e ação `"Copiar do mês anterior"`), **Metas Financeiras** e **Empréstimos**.
  2. **Mover `Histórico recente de alterações` (`auditHistory`)** para **Diagnósticos** (ou seção recolhida avançada), retirando jargão técnico da aba financeira.
  3. **Preservar 100% das tabelas Room e backups** (`credit_cards`, `card_statements`, `budgets`, `financial_goals`, `loans`) — nenhuma exclusão de dados ou migração destrutiva!
  4. **Corrigir `Cartões`:** ao tocar no card do cartão, abrir visualização de faturas/itens completos (ou expandir todos os itens da fatura) e colocar `Editar` como ação explícita; trocar `OutlinedButton` por `NexusGlassPill`.
- **Dependências / Riscos técnicos:** Depende de decisão do usuário (ver Seção 4 abaixo). Não quebra Room v9 nem Backup v9.
- **Outros componentes afetados:** `NexusViewModel.kt` (`FinanceTabMode`), `FinanceScreen.kt`, `FinanceEditors.kt`, `MainActivity.kt`.

#### `AUD-16` — `MoreScreen` mistura 10 itens sem agrupamento, sem responsividade e com jargão técnico
- **Tela / Componente:** `MoreSettingsBackupDiagnosticsScreens.kt` (`MoreScreen` `L113-264`).
- **Evidência observada *(Comprovado no código)***: Lista vertical de 10 cards iguais (1 coluna mesmo em tablet), misturando atalhos que já existem no topo (`Pesquisa global`, `Assistente de Rotina`, `Objetivos`) com ferramentas administrativas (`Diagnóstico`, `Backup`), usando subtítulos técnicos (`"v1 a v9 em JSON via SAF"`, `"contagem das 28 tabelas"`).
- **Explicação:** Falta agrupamento semântico e linguagem voltada ao usuário final.
- **Impacto para o usuário:** Menu "Mais" parece uma gaveta de sobras longa e técnica.
- **Gravidade / Prioridade:** **Medium** · **P2**
- **Solução recomendada:** Agrupar em 3 seções claras (**Experiência e Personalização**, **Dados e Integrações**, **Sistema e Suporte**), usar grade de 2 colunas em telas largas (`>= 680.dp`) e humanizar os subtítulos.
- **Dependências / Riscos técnicos:** Nenhum; aproveitar durante a separação modular de `MoreSettingsBackupDiagnosticsScreens.kt`.
- **Outros componentes afetados:** Nenhum.

---

### Bloco VII — Contraste, Tema Claro, Acessibilidade, Responsividade e Performance

#### `AUD-17` — Contraste prejudicado na `HomeMarketPulseStrip` sobre a `NexusHalftoneSphere` e ícone de personalização solto na Home
- **Tela / Componente:** `HomeScreen.kt` (`GreetingBlock`, `HomeMarketPulseStrip`).
- **Evidência observada *(Comprovado visualmente no MEmu `a08_home.png`)***: No lado direito da tela em paisagem, os pontos brancos mais luminosos da `NexusHalftoneSphere` ficam exatamente atrás do texto `BTC R$ 336.381,00 +0,66%`, reduzindo a legibilidade do valor e do delta verde. O botão de personalizar dashboard acima está como ícone solto sem cápsula `NexusGlassPill` (enquanto a Top Bar acima e o rodapé usam pílulas Glass).
- **Explicação:** O preenchimento translúcido da `HomeMarketPulseStrip` (`alpha = 0.72f`) deixa passar excesso de brilho do Halftone atrás.
- **Impacto para o usuário:** Leitura desconfortável da cotação de BTC e inconsistência visual no botão de personalização.
- **Gravidade / Prioridade:** **Medium** · **P2**
- **Solução recomendada:** Aumentar a opacidade/scrim do fundo da `HomeMarketPulseStrip` (`0.84f–0.88f`) ou posicionar/suavizar o alpha máximo da `NexusHalftoneSphere` na Home (`<= 0.55f`), e envolver o botão de personalizar no cabeçalho em `NexusGlassPill` (ou consolidar em apenas um ponto de acesso se já existe no rodapé).
- **Dependências / Riscos técnicos:** Baixo risco.
- **Outros componentes afetados:** `NexusGlassDesignSystem.kt` (parâmetro opcional `maxAlpha` na `NexusHalftoneSphere`).

#### `AUD-18` — Regressão de contraste no Tema Claro (`LightPalette`) em superfícies com cor escura fixa
- **Tela / Componente:** `EventFullDetailScreen.kt` (`L467-476`), `EventPosterCard.kt` (`L149`).
- **Evidência observada *(Comprovado no código)***: O dock inferior de `EventFullDetailScreen` fixa `Color(0xFF202024)` / `Color(0xFF0C0C0E)` sem checar `palette.isDark`, enquanto o botão interno usa `containerColor = palette.highlight` (`#121417` no tema claro!) — produzindo botão escuro sobre barra escura.
- **Explicação:** Hardcoding de hex escuro sem bifurcação `if (palette.isDark)` quebra a paridade de tema definida em `pro-rules.md` ("Both themes are tested before delivery").
- **Impacto para o usuário:** Usuários que ativam o Tema Claro em Configurações encontram botões ilegíveis na tela de detalhes de Evento.
- **Gravidade / Prioridade:** **Medium** · **P2**
- **Solução recomendada:** Usar a mesma lógica adaptativa `if (palette.isDark) ... else ...` de `NexusFloatingGlassDock`, limitar largura máxima (`widthIn(max = 520.dp)`) e testar explicitamente Dark + Light no MEmu.
- **Dependências / Riscos técnicos:** Baixo risco.
- **Outros componentes afetados:** Auditar todos os 16 usos de `Color(0xFF0...)` listados na varredura estática.

#### `AUD-19` — Alvos de toque abaixo do mínimo Android (`48×48dp`) em ações frequentes
- **Tela / Componente:** `FinanceScreen.kt` (`TransactionRowCard` `L1468`: `32.dp`), `AgendaScreen.kt` (`AgendaOccurrenceRow` `L1310-1324`: ~`26.dp`), `MarketAlertSheetsAndCards.kt` (`MarketAlertRowItem` `L471, L482`: `32.dp` colados sem espaço), `TasksAndProjectsScreen.kt` (`KanbanTaskCard` `L733`: `OutlinedButton` compacto).
- **Evidência observada *(Comprovado no código + `pro-rules.md` / `ux-guidelines.csv`)***: Múltiplos controles tocáveis críticos estão entre `26.dp` e `32.dp` (bem abaixo do mínimo `48×48dp` do Android Material/WCAG Touch).
- **Explicação:** Violação direta da diretriz `CRITICAL` de Touch & Interaction (`pro-rules.md`: `>= 48x48dp Android`, espaçamento `>= 8dp`).
- **Impacto para o usuário:** Toques errados frequentes (abrir o card em vez de marcar concluído/pago, ou tocar em Excluir alerta ao tentar Editar).
- **Gravidade / Prioridade:** **Medium** · **P1**
- **Solução recomendada:** Garantir hitbox mínimo `48×48dp` (usando `sizeIn(minWidth = 48.dp, minHeight = 48.dp)` ou `IconButton` padrão sem forçar `.size(32.dp)`, mantendo o ícone visual interno em `18–22.dp`) e `spacedBy(8.dp)` entre ações adjacentes.
- **Dependências / Riscos técnicos:** Nenhum; atenção apenas ao alinhamento óptico interno dos cards.
- **Outros componentes afetados:** `TaskRowCard` (`NexusComponents.kt`), `MarketFavoriteStarButton`.

#### `AUD-20` — `NexusHalftoneSphere` executa animação infinita a 60fps sem respeitar `isReducedMotionEnabled()`
- **Tela / Componente:** `NexusGlassDesignSystem.kt` (`L112-183`).
- **Evidência observada *(Comprovado no código)***: Enquanto `EventAmbientGlowContainer` já respeita `isReducedMotionEnabled()`, `NexusHalftoneSphere` usa `animateBreathing = true` diretamente no `rememberInfiniteTransition` sem consultar a preferência de redução de movimento do sistema — recalculando `sin`/`pow`/`sqrt` em centenas de círculos a cada frame mesmo quando o usuário pediu redução de movimento (e consumindo GPU/bateria continuamente na Home e nas telas imersivas).
- **Explicação:** Viola acessibilidade de movimento (`reduced-motion` em `ux-audit`, `feedback-affordance`, `pro-rules.md`) e o guardrail de performance em hardware real (`PONTOS_DE_ATENCAO_NEXUS_2.md` §3).
- **Impacto para o usuário:** Desconforto para usuários sensíveis a movimento e gasto desnecessário de bateria em aparelhos modestos.
- **Gravidade / Prioridade:** **Medium** · **P2**
- **Solução recomendada:** Ler `isReducedMotionEnabled()` dentro de `NexusHalftoneSphere` para congelar automaticamente `phase = 0f` quando ativo; pré-computar a malha base de coordenadas `(x, y, norm)` em `remember(size, spacingDp)` em vez de recalcular `sqrt`/`pow` a cada frame.
- **Dependências / Riscos técnicos:** Baixo risco; melhora perceptível de FPS e bateria.
- **Outros componentes afetados:** `HomeScreen`, `TaskFullDetailScreen`, `TransactionFullDetailScreen`, `PlanningGoalsScreen`, `QuickAddChooserSheet`.

#### `AUD-21` — Código morto acumulado (`1.024` linhas) e imports obsoletos
- **Tela / Componente:** `EntityDetailSheet.kt` (591 linhas), `MainActivity.kt:120` (import não usado), `FinanceScreen.kt:2174-2607` (`UsdBrlQuoteCard`, `CompactCurrencyQuoteCard`, `CryptoQuotesCard` — 433 linhas), imports não usados em `TasksAndProjectsScreen.kt:38,39,45,47`.
- **Evidência observada *(Comprovado no código via grep global)***: Zero chamadas em todo `app/src/main/java` e `app/src/test/java`.
- **Explicação:** Código morto infla arquivos > 1.000 linhas (como `FinanceScreen.kt`), confunde modelos de IA em sessões futuras e gera risco de edição no componente errado.
- **Impacto para o usuário:** Indireto (manutenibilidade, tempo de compilação e precisão de futuras alterações).
- **Gravidade / Prioridade:** **Polish** · **P1** (quick win seguro na `E0`)
- **Solução recomendada:** Remover `EntityDetailSheet.kt`, as 3 funções mortas de `FinanceScreen.kt` e imports não utilizados na `E0`, verificando compilação e os 180 testes.
- **Dependências / Riscos técnicos:** Muito baixo (confirmar 0 referências antes de remover).
- **Outros componentes afetados:** `FinanceScreen.kt`, `MainActivity.kt`.

#### `AUD-22` — Lacunas de acessibilidade (`contentDescription`) e pequenos detalhes de formatação (`00:00`, jargões)
- **Tela / Componente:** Diversas telas (`EventFullDetailScreen`, `MoreSettingsBackupDiagnosticsScreens`, `NexusInboxScreen`, `TasksAndProjectsScreen`), `formatContextualDueDate` (`NexusComponents.kt:563`).
- **Evidência observada *(Comprovado no código + MEmu `b01.xml`)***:
  - Em `b01.xml`, uma tarefa exibiu `"Alta · Amanhã, às 00:00"` (horário meia-noite técnico exposto quando `hasDueTime` veio ativo sem hora real).
  - Vários `Icon` interativos ou semânticos precisam revisão de `contentDescription` (enquanto decorativos mantêm `null` corretamente).
  - Textos com jargão técnico voltados ao usuário final (`"no banco local"` em `QuickAddChooserSheet`, `"via SAF"` / `"28 tabelas"` em `MoreScreen`).
- **Explicação:** Polimento de microcopy e acessibilidade TalkBack (`ui-ux-pro-max` / `jetpack-compose.csv`).
- **Impacto para o usuário:** Aparência técnica demais em momentos cotidianos e navegação TalkBack incompleta em botões de ícone.
- **Gravidade / Prioridade:** **Polish** · **P2/P3**
- **Solução recomendada:** Revisar microcopy das telas principais e garantir `contentDescription` em todos os controles sem texto visível durante cada etapa correspondente.
- **Dependências / Riscos técnicos:** Zero risco.
- **Outros componentes afetados:** `EntityEditors.kt`, `MoreSettingsBackupDiagnosticsScreens.kt`, `NexusComponents.kt`.

---

### Bloco VIII — Novos Achados Confirmados na Gravação Retrato (`NEXUS_ANALISE_VISUAL/`)

#### `AUD-23` — Vazamento de cores roxo-lavanda Material 3 padrão em `SegmentedButton` e `FilterChip`
- **Tela / Componente:** `FinanceEditors.kt` (`RecurringRuleEditorSheet`), `PlanningGoalsScreen.kt` (`PersonalGoalEditorDialog`).
- **Evidência observada *(Comprovado em vídeo retrato `NEXUS_ANALISE_VISUAL/capturas/`)***: `084_03m30s.png` e `085_03m33s.png` mostram o controle `Receita | ✓ Despesa` (`SegmentedButton`) preenchido em **roxo-lavanda Material 3 padrão**; `040_01m36s.png`, `041_01m38s.png` e `216_09m34s.png` mostram `FilterChip` selecionados em **roxo-lavanda** (além de cortar `"Concl..."` no diálogo estreito).
- **Explicação:** Controles Material 3 usados sem customização de `colorScheme` ou sem substituição por `NexusGlassSegmentedControl`/`NexusGlassPill` vazam a paleta padrão lilás do Material You sobre o preto OLED monocromático.
- **Impacto para o usuário:** Quebra visual imediata da identidade autoral monocromática do NEXUS ao criar recorrências ou objetivos.
- **Gravidade / Prioridade:** **High** · **P0/P1**
- **Solução recomendada:** Substituir `SegmentedButton` de `RecurringRuleEditorSheet` e `FilterChip` de `PersonalGoalEditorDialog` por `NexusGlassSegmentedControl` / `NexusGlassPill`.
- **Dependências / Riscos técnicos:** Nenhum; já coberto na `E3` (Objetivos) e `E5` (Finanças) com suporte da base `E0`.
- **Outros componentes afetados:** Qualquer outro `FilterChip` remanescente (`EntityEditors`, `MarketHistoryChart`, `MarketAlertSheetsAndCards`).

#### `AUD-24` — Snackbars brancos sólidos de alto brilho sobre fundo OLED e colados ao Floating Dock
- **Tela / Componente:** `MainActivity.kt` (`SnackbarHost` / `Snackbar` padrão Material 3).
- **Evidência observada *(Comprovado em vídeo retrato `NEXUS_ANALISE_VISUAL/capturas/`)***: `090_03m47s.png`, `093_03m53s.png`, `118_05m06s.png`, `122_05m24s.png`, `135_06m06s.png`, `168_07m28s.png`, `211_09m17s.png` e `219_09m44s.png` mostram uma faixa retangular branca estourada que destoa do acabamento Glass escuro e, em telas com Dock (`090`, `093`, `118`), fica visualmente colada ao topo da barra flutuante.
- **Explicação:** O `SnackbarHost` usa o estilo padrão de alto contraste do Material 3 sem adaptação à superfície Glass do NEXUS nem margem vertical acima do Dock.
- **Impacto para o usuário:** Flash visual agressivo no tema escuro OLED a cada ação salva/excluída e sensação de colisão com o Dock inferior.
- **Gravidade / Prioridade:** **Medium** · **P1**
- **Solução recomendada:** Criar `NexusSnackbar` (cápsula `RoundedCornerShape(18.dp)`, superfície escura elevada `#18181C` com borda hairline branca `18%` em Dark Mode e superfície coerente em Light Mode, texto nítido `textPrimary`, padding inferior seguro acima do Dock).
- **Dependências / Riscos técnicos:** Zero risco; mudança centralizada em `NexusFormComponents.kt` / `MainActivity.kt` na `E0`.
- **Outros componentes afetados:** Todas as confirmações via `snackbarHostState` do app.

#### `AUD-25` — Repetição imediata do 1º compromisso entre `Próximo compromisso` e `Compromissos de hoje` no `Início`
- **Tela / Componente:** `HomeScreen.kt`.
- **Evidência observada *(Comprovado em vídeo retrato `NEXUS_ANALISE_VISUAL/capturas/`)***: Em `001_00m00s.png`, `171_07m36s.png` e `221_09m50s.png`, o bloco `Próximo compromisso` exibe o mesmo compromisso (`Entrega Galaxy S23 — Cliente Bruno` ou `Compra de insumos na Santa Ifigênia`) que volta a aparecer imediatamente no bloco `Compromissos de hoje` logo abaixo.
- **Explicação:** No Lote 4 Visual, a deduplicação (`dedupeByIdExcluding`) foi aplicada entre tarefas atrasadas e `Prioridades de hoje`, mas não entre `Próximo compromisso` e `Compromissos de hoje`.
- **Impacto para o usuário:** Ocupa espaço vertical precioso no topo do Dashboard com informação duplicada.
- **Gravidade / Prioridade:** **Medium** · **P1**
- **Solução recomendada:** Deduplicar o compromisso já exibido em `Próximo compromisso` da lista `Compromissos de hoje` (ou unificar os dois blocos quando o próximo compromisso já é de hoje).
- **Dependências / Riscos técnicos:** Baixo risco; adicionar teste unitário cobrindo a deduplicação em `NexusVisualAndBackupTest.kt`.
- **Outros componentes afetados:** `HomeScreen.kt` (Etapa `E6`).

#### `AUD-26` — Switches Material 3 brancos grandes e contrastados demais em listas densas
- **Tela / Componente:** `FinanceScreen.kt` (`Parcelas/Recorrentes`), `RoutineAssistantScreen.kt` (`Notificações`), `DashboardCustomizationAndQuotesScreens.kt`, `MoreSettingsBackupDiagnosticsScreens.kt` (`Configurações`).
- **Evidência observada *(Comprovado em vídeo retrato `NEXUS_ANALISE_VISUAL/capturas/`)***: Em `017_00m32s.png`, `051_02m01s.png`, `122_05m24s.png` e `142_06m29s.png`, pilhas de 5 a 9 `Switch` padrão Material 3 formam blocos brancos pesados que dominam a atenção visual sobre o texto dos itens.
- **Explicação:** O `Switch` default do Material 3 no Dark Mode usa track branco sólido quando ligado, criando ruído visual em listas com muitos toggles.
- **Impacto para o usuário:** Hierarquia visual invertida em telas de configuração e listas de recorrências (os toggles chamam mais atenção do que os títulos).
- **Gravidade / Prioridade:** **Polish** · **P2**
- **Solução recomendada:** Criar wrapper leve `NexusSwitch` (em `NexusFormComponents.kt` na `E0`) com trilha calibrada para OLED (`checkedTrackColor` sutil ou `highlight.copy(alpha = 0.24f)` com `checkedThumbColor = palette.highlight`, mantendo contraste claro ligado vs. desligado em Dark e Light).
- **Dependências / Riscos técnicos:** Baixo risco; aplicação gradual nas telas tocadas em `E5` e `E6`.
- **Outros componentes afetados:** Todas as telas com `Switch` em lista.

---

## 4. Propostas de Product Design que Exigem Sua Decisão Antes de Implementar

Seguindo a Seção 7.5 de `METODOLOGIA DE UX.md` (não remover/reorganizar funcionalidades sem apresentar justificativa e impacto), apresento 4 decisões objetivas para você confirmar ao aprovar o plano:

1. **Finanças — Cartões e Estrutura de Sub-abas (`AUD-15`):**
   - **Proposta recomendada:** Reduzir as 5 sub-abas de `Pessoal` (`Resumo | Lançamentos | Cartões | Parcelas/Recorrentes | Orçamentos/Metas`) para **3 sub-abas** (`Resumo | Lançamentos | Controle`), trazendo **Cartões e Faturas** como seção dedicada dentro de `Controle` (e card-resumo em `Resumo` apenas quando houver cartão cadastrado), preservando 100% do banco e dos cálculos de fatura. *Alternativa:* manter `Cartões` como aba própria apenas se você usa múltiplos cartões diariamente, mas ainda assim remover o log técnico `auditHistory` de `Orçamentos/Metas` e corrigir a exibição completa de itens da fatura.
2. **Finanças — Orçamentos (`AUD-15`):**
   - **Proposta recomendada:** Manter Orçamentos (tem alto valor prático), mas torná-los compreensíveis e úteis: permitir **editar** o limite ao tocar no card, exibir se o cálculo usa despesas pagas ou previstas, pedir confirmação ao excluir e adicionar botão de 1 toque **`"Copiar orçamentos do mês anterior"`** quando o mês atual estiver vazio.
3. **Tarefas — Separação de Visões, Filtros e Kanban (`AUD-08`, `AUD-09`):**
   - **Proposta recomendada:** Separar o seletor de módulo (`Tarefas | Projetos | Objetivos` ou `Tarefas | Projetos` + pílula `Objetivos`) do alternador `Lista | Kanban`, e restringir a coluna `Concluída` do Kanban aos **últimos 14 dias** (ocultando `Cancelada` por padrão, com opção de filtro para ver histórico).
4. **Mercado — Reorganização de Categorias, Acompanhamento e Alertas (`AUD-14`):**
   - **Proposta recomendada:** Eliminar a duplicação entre `Destaques` e `Acompanhamento`, promover **`Acompanhamento`** e **`Alertas`** como filtros/visões de primeira classe ao lado de `Moedas`, `Criptomoedas`, `Índices` e `Ações`, e compactar cada linha do catálogo para 2 linhas limpas.
