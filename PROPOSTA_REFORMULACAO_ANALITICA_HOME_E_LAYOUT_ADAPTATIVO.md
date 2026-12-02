# Proposta Completa — Reformulação Analítica, Nova Tela Inicial e Layout Adaptativo (NEXUS)

> **Status:** **Proposta para análise / Próximo ciclo** *(documento de arquitetura e UX — ZERO alterações aplicadas ao código-fonte)*.
> **Pré-requisito de execução:** Esta proposta será revisada e executada **somente após a conclusão integral de todas as etapas do fluxo atual** (pós-Etapa 2.1, mudanças de backup e etapas remanescentes do roteiro registrado em [`PASSAGEM_DE_BASTAO_NEXUS.md`](./PASSAGEM_DE_BASTAO_NEXUS.md)).
> **Base técnica auditada:** Arquivos reais do repositório na etapa `E6.2` (`MainActivity.kt`, `ui/navigation/`, `ui/screens/home/`, `ui/screens/finance/`, `ui/screens/agenda/`, `ui/screens/events/`, `ui/screens/TasksAndProjectsScreen.kt`, `ui/components/charts/`, `NexusGlassDesignSystem.kt`, `DomainModels.kt`, `FinanceRules.kt`, `AgendaEngine.kt`, `NexusRepository.kt`).

---

## Zonas Blindadas (O Que Não Será Descaracterizado)

Qualquer evolução futura derivada desta proposta deve preservar integralmente:
1. **Cabeçalho da Home (`HomeHeaderComponents.kt` + `HomeScreen.kt`):** estética escura OLED (`#050505`), padrão original de pontos da `NexusHalftoneSphere` no canto superior direito, frase do dia fluida sem card/borda sólida (`InlineHeaderQuoteText`) e `MarketPulseStrip` fino em 1 linha.
2. **Aba Eventos (`EventsScreen.kt` + `EventFullDetailScreen.kt`):** estética limpa atual e efeito de iluminação ambiente difusa (`NexusAmbientBackgroundLayer` + `EventAmbientGlowExtractor`) sem adicionar ruído visual.
3. **Aba Tarefas e Projetos (`TasksAndProjectsScreen.kt`):** estrutura `Tarefas | Projetos`, Kanban operacional por projeto, filtros e acesso a `Objetivos` (`PlanningGoalsScreen`) no topo.
4. **Divisão em Finanças (`FinanceHubScreen.kt`):** segmentação estrita entre `Pessoal` e `Mercado`.
5. **Fichas de Consulta Somente Leitura:** `TaskFullDetailScreen.kt`, `EventFullDetailScreen.kt`, `TransactionFullDetailScreen.kt` e `GoalFullDetailScreen.kt` serão **reaproveitadas e integradas** ao layout adaptativo (não recriadas do zero).
6. **Modularização `< 600` linhas (`E6.2`):** novos blocos, gráficos e rails devem nascer em módulos pequenos e coesos.

---

## 1. Leitura do Estado Atual (Baseado no Código Real)

### 1.1 O Que Já Existe e Sustenta a Evolução
- **Riqueza ociosa no `DashboardSnapshot` (`DomainModels.kt` / `NexusRepository.observeDashboard`):**
  O snapshot observado pela Home **já carrega** praticamente todos os dados necessários para uma Home viva: `todayAppointments`, `nextAppointment`, `priorityTasksToday`, `overdueTasks`, `upcomingEvents`, `financeSummary`, `taskDistribution`, `activeProjects`, `personalGoals`, `financialGoals`, `upcomingPayments` e `openStatements`.
- **Prévia do amanhã já calculada no ViewModel (`DailyBriefingSnapshot`):**
  `MainActivity.kt` e `NexusMainTabHost.kt` **já passam** `dailyBriefing: DailyBriefingSnapshot` como parâmetro para `HomeScreen(...)` (`HomeScreen.kt:62`), contendo `tomorrowAppointments`, `tomorrowTasks`, `tomorrowEvents` e `tomorrowBills`. Hoje, `HomeScreen` recebe `dailyBriefing` e não lê nenhum campo dele.
- **Anti-dupla contagem já estruturada na base financeira (`NexusRepository.kt` & `AgendaEngine.kt`):**
  - `createInstallmentPurchase` (`NexusRepository.kt:3989`) já materializa todas as parcelas futuras (`1..N`) em `transactions` e, quando há cartão, vincula cada parcela à respectiva fatura via `statementId`.
  - `generateOccurrencesForRuleInternal` (`NexusRepository.kt:4230`) já materializa recorrências futuras em `transactions` até um horizonte de **6 meses** (`today.plusMonths(6)`, teto 60), também preenchendo `statementId` se no cartão.
  - `AgendaEngine.isDirectAgendaBill` (`AgendaEngine.kt:150`) e `AgendaEngine.expand` (`689–782`) já separam contas diretas (`statementId == null`) de faturas de cartão (`CreditCardStatementEntity`), evitando soma dobrada.
- **Semente de tablet já plantada na Agenda (`AgendaScreen.kt`):**
  A Agenda já implementa divisão em 2 painéis (`HorizontalWeekBoard` / `MonthCalendarGrid` à esquerda + lista do dia à direita) e os cards de Eventos/Tarefas/Finanças já usam `chunked(2)` via `adaptiveTwoColumn*Items`.

### 1.2 Limitações e Gargalos Reais Encontrados no Código
1. **Home subaproveitada e com blocos mortos (`HomeScreen.kt`):**
   - `DashboardBlockType.CHARTS_INDICATORS -> Unit` (`HomeScreen.kt:340`) e `DashboardBlockType.UPCOMING_PAYMENTS -> Unit` (`HomeScreen.kt:417`) estão sem renderização, embora `upcomingPayments`, `openStatements`, `activeProjects` e `financeSummary` já cheguem no snapshot.
   - `DashboardBlockType.FINANCE_SUMMARY` (`HomeScreen.kt:326–338`) mostra **apenas** `HomeUpcomingEventCostsCard` (se houver custo de evento futuro); `snapshot.financeSummary` (saldo declarado, receitas, despesas, categorias e fluxo de 6 meses) não aparece em lugar nenhum da Home.
   - `HomeTaskRingCard` (`TaskRingChart.kt`) consome altura nobre do topo exibindo `0% / 0/1` ou `"Sem prazo"` em meses com poucas tarefas datadas, enquanto `snapshot.activeProjects` nunca é exibido na Home.
   - **Sobreposição de listas em `observeDashboard()` (`NexusRepository.kt:787–801`):** `priorityTasksToday` filtra `!t.status.isTerminal && (dueToday || priority == HIGH/URGENT)` **sem excluir** tarefas vencidas (`overdueTasks`). Embora `HomeScreen` tente limpar via `dedupeByIdExcluding(snapshot.priorityTasksToday, shownOverdueIds)`, quando `limitedOverdue` corta em 3 itens (`take(minOf(block.maxItems, 3))`), uma 4ª tarefa atrasada de prioridade Alta/Urgente escapa do conjunto `shownOverdueIds` e reaparece sob o título **"Prioridades de hoje"**!
2. **Gráficos de Finanças Pessoais com baixa resposta a decisões (`FinanceOverviewTab.kt` / `FinanceRules.kt`):**
   - `OverviewCategoryDonutCard` (`DonutChart.kt`) exibe a pizza do mês isolada, sem relacionar quanto daquela categoria já consumiu do orçamento definido (`BudgetProgress` fica lá embaixo em outro card separado).
   - `OverviewSixMonthBarsCard` (`BarGroupChart.kt`) mostra 6 meses de `Realizado` ou `Previsto`, mas não responde ao ritmo do mês corrente (*"no ritmo até hoje, vou fechar no verde ou estourar?"*) nem projeta quanto dos próximos meses já está comprometido por faturas, parcelas e fixos.
   - `OverviewForecast30DaysCard` (`Forecast30DaysSummary`) apenas lista até 5 despesas em aberto nos próximos 30 dias sem distinguir cartão × fixo × parcelado.
3. **Layout Adaptativo incompleto e Dock flutuante invasivo:**
   - **Dock em sobreposição fixa (`MainActivity.kt:449–456` + `NexusGlassDesignSystem.kt:512–604`):** `NexusMainFloatingDock` flutua por cima do `Scaffold` sem descontar sua altura em `innerPadding`. Em `NexusFloatingGlassDock` (linha 521), a ordem `.fillMaxWidth().widthIn(max = 520.dp)` está invertida (para `widthIn` limitar em telas largas, deve vir antes de `fillMaxWidth`). Telas com `bottom = 96.dp` (`FinanceTransactionsTab.kt:126`, `FinancePlanningTab.kt:96`) ficam abaixo dos `116.dp` mínimos; na Agenda em paisagem, a última semana do `MonthCalendarGrid` colide visualmente com a área do dock.
   - **Limiar binário e dependente de orientação:** `HomeScreen`, `FinanceOverviewTab`, `FinanceTransactionsTab`, `FinancePlanningTab` e `MarketScreen` usam apenas `isWide = maxWidth >= 680.dp`. Já `AgendaScreen.kt:175` exige `maxWidth >= 840.dp && maxHeight >= 480.dp && maxWidth > maxHeight`, o que **bloqueia** o layout de 2 painéis em tablets 4:3/retrato e split-screen.
   - **Controles horizontalmente esticados:** botões `+ Receita` / `+ Despesa` com `weight(1f)` (`FinanceOverviewTab.kt:199–255`), seletor `Pessoal | Mercado` (`FinanceHubScreen.kt:205–253`), `Tarefas | Projetos` (`TasksAndProjectsScreen.kt:207–209`), `Extrato | Fixos & Parcelas` (`FinanceTransactionsTab.kt:114–116`) e `AgendaViewModeSelector` (`AgendaScreen.kt:648`) usam `.fillMaxWidth()` irrestrito, ficando desproporcionalmente longos em tablets.
   - *(Observação extra de higiene modular)*: `TasksAndProjectsScreen.kt` ainda tem `907` linhas (acima do teto `600L` das demais abas fatiadas na `E6.2`).

---

## 2. Proposta Detalhada — Nova Tela Inicial ("Cockpit do Dia")

### 2.1 Regra de Ouro: "Um Registro, Uma Aparição" (Pipeline Único)
Mover a partição de itens da UI para uma regra pura de domínio (ex.: `HomeCockpitSelector` a partir de `DashboardSnapshot` + `DailyBriefingSnapshot`) com ordem de precedência estrita por `id`:

1. **`Atenção Crítica` (Tier 1):** todas as tarefas em `overdueTasks`, contas/faturas vencidas (`overdueBills` + `openStatements` vencidas), e compromissos de hoje com `hasConflict == true`.
   - *Regra:* nenhum item presente em Tier 1 pode aparecer em Tier 3 (`Hoje`) ou Tier 4 (`Radar`), mesmo que tenha prioridade `URGENT` ou `HIGH` e mesmo que o Tier 1 seja exibido apenas como pílula agregada.
2. **`Agora / Próximo` (Tier 2):** o compromisso atual em curso ou o próximo compromisso restante de hoje (`nextAppointment` apenas se for de hoje, ou destacado com data se for o único próximo marco futuro).
   - *Regra:* seu `id` é excluído da lista de outros compromissos de hoje.
3. **`Para Hoje` (Tier 3):** tarefas com vencimento **realmente hoje** (`dueDate == today`) + tarefas `HIGH/URGENT` sem prazo **somente se explicitamente identificadas ou agrupadas separado** (sugestão: manter `Para Hoje` fiel a `dueDate == today` + `inProgress`, com teto rígido de **3 itens** na Home e badge `"Backlog prioritário (N)"` clicável para Tarefas; assim o título `"Para hoje"` nunca mente).
4. **`Panorama & Radar` (Tier 4):** prévia do amanhã (`dailyBriefing`), eventos próximos (`upcomingEvents`), contas futuras não vencidas (`upcomingPayments` + `openStatements` futuras sem duplicar faturas já críticas) e projetos/metas ativos (`activeProjects`, `personalGoals`, `financialGoals`).

### 2.2 Bloco Principal Elástico: Modo Foco vs. Modo Horizonte

A seleção automática do modo usa um critério transparente (sem estado oculto):
- **`Modo Foco` (dia ativo/cheio):** `criticalCount > 0 || todayAppointments.size + todayTasks.size >= 2`.
- **`Modo Horizonte` (dia livre/leve):** `criticalCount == 0 && todayAppointments.size + todayTasks.size <= 1`.

| Camada do Bloco Principal | Comportamento no **Modo Foco** | Comportamento no **Modo Horizonte** |
|---|---|---|
| **1. Faixa Tática Superior** | Pílula/banner compacto de 1 linha clicável (ex.: `"3 atrasadas · 1 conta hoje · 1 conflito"`). Toque abre recorte filtrado (Atrasadas / Rotina / Finanças) sem poluir a Home com N cards de atraso. | Oculta (ou substituída por um discreto indicador `"Dia em ordem · sem pendências vencidas"` apenas se o usuário tiver histórico ativo no banco). |
| **2. Destaque Temporal** | Card **`Agora / Próximo`**: compromisso em andamento ou próximo horário de hoje, com sala/local, duração e alerta sutil caso haja conflito. | Card **`Hoje livre`** (ou o único item do dia) + **`Amanhã no Radar`** alimentado por `dailyBriefing.tomorrowAppointments`, `tomorrowTasks`, `tomorrowEvents` e `tomorrowBills`. |
| **3. Ações Executáveis** | **`Para hoje`** (máximo **3** linhas acionáveis com toggle de conclusão direto + atalho `Ver todas (N)` para `TasksAndProjectsScreen`). | **`Radar dos próximos 7 dias`**: próximo evento confirmado, próximo vencimento/fatura e 1–2 tarefas próximas com prazo em `D+1..D+7`. |

### 2.3 Bento Grid de Micro-Gráficos & Indicadores (Reativando Blocos Inativos)
Substitui o anel grande estático (`HomeTaskRingCard`) e dá implementação real aos blocos `FINANCE_SUMMARY`, `CHARTS_INDICATORS` e `UPCOMING_PAYMENTS`:

1. **Card A — Pulso da Semana (Dot Matrix DNA — substitui `HomeTaskRingCard` como padrão):**
   - Visual nativo alinhado ao `NexusHalftoneSphere`: grade compacta de **7 colunas (Seg–Dom)** com pontos em gradiente de opacidade/raio representando entregas e carga de compromissos/tarefas de cada dia, + micro-número de consistência da semana e link discreto para o mês.
   - *Ganho:* mesmo quando há `0/1` tarefa no mês, o card comunica ritmo real dos últimos 7 dias em ~45% menos altura vertical que o anel atual. *(Opção de voltar ao anel mensal pode permanecer em `DashboardCustomizationScreen` caso o usuário prefira).*
2. **Card B — Ritmo Financeiro do Mês (Burn Rate — ativa `FINANCE_SUMMARY` + `CHARTS_INDICATORS`):**
   - Exibe **Saldo informado** + **Gasto do mês vs. Ritmo esperado até hoje** (`sparkline` ou barra dupla comparando `% do mês decorrido` vs `% da receita/orçamento já consumido`) + delta rápido (`Resultado realizado`).
   - Se houver custos de eventos futuros (`HomeUpcomingEventCostsCard` atual), eles entram como micro-linha secundária dentro do card ou no Radar, sem ocupar um card inteiro só para isso.
3. **Card C — Radar de Pagamentos (`UPCOMING_PAYMENTS`):**
   - Soma direta dos **próximos 7 dias** (`upcomingPayments` + `openStatements` com vencimento na janela, excluindo duplicidades e itens já contados na faixa crítica) + até 2 linhas clicáveis (abrindo `TransactionFullDetailScreen` ou Controle de Cartões).
4. **Card D — Projetos & Objetivos Ativos (`GOALS` enriquecido com `activeProjects`):**
   - Passa a exibir também os `snapshot.activeProjects` (hoje coletados e não mostrados) ao lado de `personalGoals` e `financialGoals`, com barra fina de progresso e % em fonte `tnum`.

> **Preservação da Personalização:** `DashboardBlockConfig` (`PersonalizationSettingsEntity.dashboardBlocksJson`) continua controlando visibilidade, ordem e `compactDashboardMode`; `CHARTS_INDICATORS` e `UPCOMING_PAYMENTS` passam a renderizar os novos micro-cards em vez de `Unit`.

### 2.4 Wireframes Estruturais (Celular & Tablet)

```text
[ CELULAR (Compact < 600dp) — MODO FOCO ]         [ CELULAR (Compact < 600dp) — MODO HORIZONTE ]
+---------------------------------------+         +---------------------------------------+
| NEXUS              [IA] [Sino] [Q][=] |         | NEXUS              [IA] [Sino] [Q][=] |
+---------------------------------------+         +---------------------------------------+
| Boa tarde, Enzo          ( ooo sphere)|         | Boa tarde, Enzo          ( ooo sphere)|
| Segunda-feira, 01/12/2026             |         | Segunda-feira, 01/12/2026             |
| | "Frase discreta sem card..."        |         | | "Frase discreta sem card..."        |
| [ USD 5,82 +0,4% | IBOV ... ]         |         | [ USD 5,82 +0,4% | IBOV ... ]         |
+---------------------------------------+         +---------------------------------------+
| (!) 2 atrasadas · 1 conta vencendo -> |         | (i) Dia livre · 0 pendencias criticas |
+---------------------------------------+         +---------------------------------------+
| AGORA / PROXIMO                       |         | AMANHA NO RADAR (de DailyBriefing)    |
| 14:30 - Reuniao de alinhamento        |         | Ter, 02/12: 2 compromissos · 1 conta  |
+---------------------------------------+         +---------------------------------------+
| PARA HOJE (3 de 5)         Ver todas  |         | PROXIMOS 7 DIAS                       |
| ( ) Revisar contrato                  |         | - Evento: Summit Tech (Sex, 05/12)    |
| ( ) Enviar relatorio mensal           |         | - Fatura Nubank vence em 4 dias       |
| ( ) Confirmar reserva                 |         +---------------------------------------+
+---------------------------------------+         | [ Pulso Semanal ] | [ Ritmo R$ Mes ]  |
| [ Pulso Semanal ] | [ Ritmo R$ Mes ]  |         |  o O o . O o .    |  42% usado vs 38% |
|  o O o . O o .    |  64% vs 48% dia   |         +---------------------------------------+
+---------------------------------------+         | [ Projetos & Metas ] [ Radar Pagam. ] |
| [ Radar Pagam. ]  | [ Projetos/Metas ]|         +---------------------------------------+
+---------------------------------------+         |       [  Floating Glass Dock  ] (+)   |
|       [  Floating Glass Dock  ] (+)   |         +---------------------------------------+
+---------------------------------------+
```

```text
[ TABLET (Expanded >= 840dp — qualquer proporcao 4:3, 16:10, 16:9) — BENTO ASSIMETRICO ]
+------+----------------------------------------------------------------------------------+
| (+)  | NEXUS                                                      [IA] [Sino] [Q] [=]   |
|      +------------------------------------------+---------------------------------------+
| Home | Bom dia, Enzo · Segunda, 01/12/2026      |                        ( ooo sphere ) |
| Agd  | | "Frase do dia fluida..."               |  [ USD 5,82 | BTC ... | IBOV ... ]    |
| Tar  +------------------------------------------+---------------------------------------+
| Fin  | COLUNA ESQUERDA (42% - Cockpit Tatico)   | COLUNA DIREITA (58% - Bento Analitico)|
| Evt  | +--------------------------------------+ | +-----------------+-----------------+ |
|      | | (!) 2 atrasadas · 1 conta hoje    -> | | | PULSO SEMANAL   | RITMO DO MES    | |
|      | +--------------------------------------+ | | o O o . O o .   | Saldo R$ X      | |
|      | | AGORA / PROXIMO (ou AMANHA HORIZ.)   | | | 5/7 dias ativos | Burn 52% vs 40% | |
|      | | 14:30 - Reuniao · Sala B             | | +-----------------+-----------------+ |
|      | +--------------------------------------+ | | RADAR PAGAMENT. | PROJETOS/METAS  | |
|      | | PARA HOJE (teto 3 + link backlog)    | | | Prox 7d: R$ Y   | NEXUS v5  [78%] | |
|      | | ( ) Tarefa A                         | | | - Fatura (04/12)| Meta X    [45%] | |
|      | | ( ) Tarefa B                         | | +-----------------+-----------------+ |
|      | | ( ) Tarefa C                         | | | PROXIMOS EVENTOS                    | |
|      | +--------------------------------------+ | | [Card compacto]   [Card compacto]   | |
|      |                                          | +-------------------------------------+ |
+------+------------------------------------------+---------------------------------------+
  ^ Navigation Rail (sem barra inferior roubando altura!)
```

---

## 3. Evolução Analítica de Finanças Pessoais (`FinanceOverviewTab`)

> **Zona Blindada:** mantém a separação `Pessoal | Mercado` (`FinanceHubScreen`) e as 3 sub-abas `Resumo | Lançamentos | Controle` (`FinanceScreen`).

### 3.1 O Que Entra, Sai ou Evolui no `Resumo`
| Bloco / Gráfico | Decisão | Pergunta Real Que Responde ao Usuário |
|---|---|---|
| `OverviewBalanceCard` + `OverviewMonthTotalsRow` | **Mantém + compacta ações** | *"Quanto tenho hoje e qual o resultado realizado deste mês?"* *(Botões `+ Receita` / `+ Despesa` deixam de esticar em `fillMaxWidth` no tablet).* |
| **Novo: Ritmo de Gastos do Mês (Burn Rate Diário)** | **ENTRA (no topo analítico)** | *"No ritmo atual até hoje, vou fechar o mês dentro das receitas/orçamentos ou vou estourar?"* Curva acumulada real de despesas (`dia 1..hoje`) comparada à linha guia ideal (`receita prevista` ou `soma dos orçamentos`, ou média dos últimos 3 meses se não houver orçamento). |
| **Novo: Comprometimento Futuro (3–6 meses empilhado)** | **ENTRA (substitui `OverviewForecast30DaysCard` isolado como visão temporal)** | *"Quanto da minha renda dos próximos meses já está comprometida antes do mês começar?"* Barras empilhadas por mês (`M .. M+5`) distinguindo **Faturas de Cartão**, **Parcelas diretas** e **Fixos/Recorrentes**, mais linha opcional de **Receitas previstas**. Lista dos próximos vencimentos de 30d segue acessível abaixo ou ao tocar na barra do mês. |
| `OverviewCategoryDonutCard` (`DonutChart`) | **EVOLUI → Categorias × Orçamento** | *"Onde o dinheiro está indo e qual categoria está perto de estourar o teto?"* Mantém o Donut interativo + toggle `Pagas | Total`, mas cada linha da legenda passa a exibir uma **micro-barra de orçamento** embutida quando houver `BudgetEntity` cadastrada naquela categoria (unificando leitura de donut + orçamento). |
| `OverviewSixMonthBarsCard` (`BarGroupChart`) | **EVOLUI** | *"Minha margem mensal (Receita − Despesa) está evoluindo ou encolhendo?"* Adiciona variação/saldo médio dos 6 meses no resumo e opção de alternar rapidamente para o gráfico de **Comprometimento Futuro** ou exibi-lo lado a lado no tablet. |

### 3.2 Garantia Técnica Anti-Dupla Contagem (Comprometimento Futuro)
Com base direta em `NexusRepository.kt:353, 4029–4058, 4246–4268` e `AgendaEngine.kt:689–782`:
- **Fato 1:** Toda compra parcelada já gera linhas individuais em `transactions` (`installmentPurchaseId != null`). Se for no cartão de crédito, já nasce com `statementId != null`.
- **Fato 2:** Toda regra recorrente ativa já gera linhas em `transactions` até `today + 6 meses` (`recurringRuleId != null`), também vinculadas a `statementId` quando no cartão.
- **Fato 3:** O total de uma fatura (`StatementWithDetails.totalCents`) é literalmente a soma das `TransactionEntity` vinculadas a `statementId`.

**Regra exata da função pura a adicionar em `FinanceRules.kt`:**
1. Iterar **exclusivamente** sobre `transactions` não canceladas e não liquidadas (`status != CANCELLED && status != SETTLED`) no intervalo de meses `[M .. M+5]`, agrupando pela competência da fatura (se `statementId != null`) ou pelo mês de `dueAt ?: occurredAt` (se `statementId == null`).
2. **Particionamento mutuamente exclusivo por transação (`EXPENSE`):**
   - `tx.statementId != null` → soma na fatia **Cartões / Faturas** *(nunca somar `Statement.totalCents` por fora!)*.
   - `else if tx.installmentPurchaseId != null` → soma na fatia **Parcelamentos (fora do cartão)**.
   - `else if tx.recurringRuleId != null` → soma na fatia **Fixos / Recorrentes (fora do cartão)**.
   - `else` → soma na fatia **Contas avulsas previstas**.
3. **Projeção além do que está materializado (opcional se `M+5` passar de algum corte):** apenas se alguma `RecurringRuleEntity` ativa não tiver ocorrência materializada naquele mês futuro (ex.: janela recém-virada antes do `generateAllUpcomingRecurringOccurrences`), extrapolar em memória sem duplicar `recurringRuleId + occurrenceIndex`.
4. Essa mesma partição deve ser coberta por testes JUnit dedicados (parcela no cartão + recorrência no cartão + conta direta no mesmo mês = soma exata sem duplicidade).

---

## 4. Navegação e Layout Adaptativo Real (Todas as Proporções de Tela)

### 4.1 Classes de Largura Canônicas (Sem Depender de 16:9)
Substituir os cheques ad-hoc (`maxWidth >= 680.dp`, `720.dp`, `maxWidth > maxHeight`) por um `NexusWindowSizeInfo` único calculado na raiz (`MainActivity.kt` / `BoxWithConstraints` raiz) via `CompositionLocal`:

| Classe | Largura | Cenários Reais Cobertos |
|---|---|---|
| **`Compact`** | `< 600.dp` | Celulares em retrato, janela split-screen estreita. |
| **`Medium`** | `600.dp .. 839.dp` | **Tablets em retrato (4:3, 16:10, 16:9)**, foldables abertos em quadrado, split-screen médio. |
| **`Expanded`** | `>= 840.dp` | Tablets em paisagem, desktops/Chromebooks, monitores externos. |

*(Sinalizador auxiliar `isCompactHeight = maxHeight < 480.dp` apenas para compactar paddings verticais em celular em paisagem, nunca para bloquear 2 painéis em retrato de tablet).*

### 4.2 Fim do Encobrimento Inferior: Dock (`Compact`) vs. Navigation Rail (`Medium` / `Expanded`)

| Aspecto | `Compact (< 600.dp)` | `Medium (600..839.dp)` e `Expanded (>= 840.dp)` |
|---|---|---|
| **Componente de Navegação** | Mantém **`NexusFloatingGlassDock`** em `Alignment.BottomCenter`. | **Substitui o dock inferior por `NexusNavigationRail`** fixo à esquerda (`76.dp` em `Medium`, `88.dp` com micro-rótulos discretos em `Expanded`), preservando a estética Monochrome Tactile Glass (`#141416`/`#0C0C0E` + hairline `1.dp`). |
| **Botão Orbital `+` (`onQuickAction`)** | Permanece à direita dentro do dock, corrigindo a ordem de modifiers para `.widthIn(max = 460.dp).fillMaxWidth()`. | Fica ancorado no **topo ou base do `NavigationRail`** (círculo `52.dp` destacado em `palette.highlight`), sempre acessível sem cobrir listas. |
| **Reserva de Espaço (`Scaffold` / `innerPadding`)** | `LocalNexusBottomInset` fornece a folga real do dock para todas as listas (`>= 116.dp`), eliminando os casos isolados de `96.dp` em `FinanceTransactionsTab` e `FinancePlanningTab`. | `bottom = 24.dp` limpo em todas as `LazyColumn`! **Zero** componente flutuante no rodapé -> recupera **~100dp verticais** na última semana do `MonthCalendarGrid` da Agenda, nos gráficos finais de Finanças, na Home e em Tarefas. |

### 4.3 Correção Global de Controles Esticados
Em todas as telas em `Medium` e `Expanded`:
- **Regra obrigatória de Compose:** declarar `.widthIn(max = ...)` **antes** de `.fillMaxWidth()` (conforme já documentado em `PASSAGEM_DE_BASTAO_NEXUS.md`).
- **Alvos concretos identificados no código:**
  1. `FinanceOverviewTab.kt:199–255` (`+ Receita` / `+ Despesa`): em `Medium`/`Expanded`, limitar a `widthIn(max = 176.dp)` agrupados à esquerda ou integrados ao topo da seção (nunca 2 botões de 500dp cada).
  2. `FinanceHubScreen.kt:205–253` (`Pessoal | Mercado`): limitar cápsula a `.widthIn(max = 340.dp)` alinhada junto ao `NexusPageHeader` ou centralizada com folga.
  3. `TasksAndProjectsScreen.kt:196–210` (`Tarefas | Projetos`), `FinanceTransactionsTab.kt:108–117` (`Extrato | Fixos & Parcelas`) e `AgendaScreen.kt:648` (`Dia | Semana | Mês | Lista`): limitar a `.widthIn(max = 440.dp)` antes de `.fillMaxWidth()` (ou alinhar inline ao subtítulo/barra superior em `Expanded`).

### 4.4 Adaptação Tela a Tela + Integração com Fichas de Consulta

| Tela | `Compact (< 600.dp)` | `Medium (600..839.dp)` | `Expanded (>= 840.dp)` |
|---|---|---|---|
| **Home** | 1 coluna (Bloco Elástico -> Bento empilhado em 1 col ou pares de micro-cards 2×2). | Grid **2 colunas** balanceado (Bloco Elástico no topo + Bento 2×2 logo abaixo). | **Bento Assimétrico** (42% Cockpit Tático à esquerda / 58% Bento Analítico + Projetos/Eventos à direita). |
| **Agenda** | Fluxo único atual (`Dia/Semana/Mês/Lista`), mantendo `Week` em `LazyRow`. | **Libera 2 painéis mesmo em retrato/4:3 (`>= 600dp`!)**: remove trava `maxWidth > maxHeight`; no `Mês`, grade compacta com `aspectRatio` controlado (`maxHeight`) à esquerda ou topo + lista do dia imediatamente visível. | **2 painéis completos sem corte inferior:** Rail lateral libera os `~100dp` de baixo para as 6 semanas do `MonthCalendarGrid`; `HorizontalWeekBoard` com 7 colunas confortáveis. |
| **Tarefas e Projetos** *(Zona Blindada)* | Fluxo atual (`Tarefas \| Projetos`, sub-filtros, lista 1 col, Kanban). | Grid 2 cols nas listas (`Tasks` e `Projects`); seletor `Tarefas \| Projetos` limitado a `440.dp`. | **Master-Detail opcional (Expanded):** ao tocar em uma tarefa na lista, abre **`TaskFullDetailScreen`** no painel lateral direito (42–45% da largura, com botão fechar) em vez de cobrir toda a tela; Kanban ganha mais colunas simultâneas sem corte no rodapé. |
| **Finanças — Pessoal** *(Zona Blindada)* | 1 coluna; `+ Receita`/`+ Despesa` em par compacto; gráficos empilhados. | Saldo + Totais lado a lado; `+ Receita`/`+ Despesa` em largura contida (`<= 176.dp` cada); **Burn Rate** e **Categorias×Orçamento** lado a lado. | **Bento Analítico 2×2** no `Resumo` (`Ritmo do Mês` × `Comprometimento Futuro` na linha 1; `Categorias×Orçamento` × `Comparativo 6m` na linha 2). Em `Lançamentos`, tocar em um item pode abrir **`TransactionFullDetailScreen`** no painel direito. |
| **Finanças — Mercado** *(Zona Blindada)* | Fluxo atual (`Resumo`, `Acompanhamento`, `Alertas`, 1 col). | Cards `Destaques` e atalhos em 2 cols (já suportado por `isWide`). | Grid 2–3 colunas + painel de detalhe opcional para `MarketAssetDetail`. |
| **Eventos** *(Zona Blindada)* | 1 coluna com `EventPosterCard` e glow difuso intactos. | 2 colunas de `EventPosterCard` com mais espaço útil no rodapé (sem dock cobrindo o último card). | 2–3 colunas intactas + possibilidade de abrir `EventFullDetailScreen` em painel lateral no modo tablet sem perder o glow de fundo. |

---

## 5. Mapeamento de Impacto Técnico

| Camada | Escopo de Alteração | Arquivos / Módulos Principais | Impacto em Banco / Backup / Widgets |
|---|---|---|---|
| **Camada 1 — UI, Navegação e Layout** | Média (somente composição e layout responsivo) | `MainActivity.kt`, `ui/navigation/NexusAppBars.kt`, `NexusDetailOverlayHost.kt`, `ui/components/NexusGlassDesignSystem.kt`, `ui/screens/home/*`, `ui/screens/finance/*`, `ui/screens/agenda/AgendaScreen.kt`, `ui/screens/TasksAndProjectsScreen.kt` | **Zero** |
| **Camada 2 — Domínio, Rules e Snapshot** | Baixa/Média (funções puras + projeção no `Flow`, sem estado persistido extra) | `DomainModels.kt` (`DashboardSnapshot` com série semanal + burn rate; `MonthlyFinanceDashboardData` com burn rate + comprometimento futuro), `FinanceRules.kt`, `NexusRepository.observeDashboard()` (deduplicação tierizada), novo `HomeCockpitRules.kt` | **Zero** *(compatível com `DashboardBlockType` existente; se algum enum novo for criado no futuro, `fromStringOrDefault` preserva JSON antigo)* |
| **Camada 3 — Room (`v9`), Backup (`v1..v9`) e Glance (`4 widgets`)** | **Intocada** | Nenhuma alteração em `NexusDatabase`, `NexusEntities`, `NexusDaos`, `BackupManager`, `BackupMergeEngine` ou `glance/*`. | **Zero** *(100% retrocompatível)* |

---

## 6. Plano de Execução em Fases Pequenas e Independentes

> **Gatilho de início:** executar uma fase por vez, sempre com push/CI verde e validação em retrato (`Compact`), tablet retrato (`Medium`) e tablet paisagem (`Expanded`) no MEmu/dispositivo — **somente após finalizar `E7` (fatiamento da camada de dados) e demais entregas do ciclo atual**.

1. **Fase R1 — Shell Adaptativo (`WindowSizeClass` + `NexusNavigationRail` + Desesticamento de Controles)**
   - Criar `NexusAdaptiveLayout.kt` (`Compact`/`Medium`/`Expanded` + `LocalNexusNavChromeInsets`).
   - Adicionar `NexusNavigationRail` em `NexusGlassDesignSystem.kt` / `NexusAppBars.kt` e corrigir a ordem `.widthIn(max = 460.dp).fillMaxWidth()` no `NexusFloatingGlassDock`.
   - Aplicar `widthIn(max = ...)` antes de `fillMaxWidth()` nos seletores/botões de `FinanceOverviewTab.kt`, `FinanceHubScreen.kt`, `FinanceTransactionsTab.kt`, `AgendaScreen.kt` e `TasksAndProjectsScreen.kt`, além de corrigir `bottom` de `96.dp` para o inset dinâmico.
   - Liberar 2 painéis da `AgendaScreen.kt` a partir de `Medium` (`>= 600.dp`) sem trava `maxWidth > maxHeight`.
2. **Fase R2 — Home Regra Única + Bloco Elástico (Modo Foco / Modo Horizonte)**
   - Corrigir sobreposição `overdueTasks` × `priorityTasksToday` em `NexusRepository.observeDashboard()` e criar `HomeCockpitRules.kt` (regra estrita *"um registro, uma aparição"* + seleção Foco/Horizonte).
   - Conectar `dailyBriefing` (já recebido por `HomeScreen.kt`) para alimentar o card `Amanhã no Radar` no Modo Horizonte.
   - Implementar Faixa Tática Clicável + `Agora / Próximo` + teto de 3 itens em `Para Hoje` em `ui/screens/home/`.
3. **Fase R3 — Bento de Micro-Gráficos na Home**
   - Criar `HomePulseDotMatrixCard` (Pulso 7 dias no estilo Halftone/Nothing) substituindo `HomeTaskRingCard` como visualização principal de execução.
   - Ativar `DashboardBlockType.FINANCE_SUMMARY`, `CHARTS_INDICATORS` e `UPCOMING_PAYMENTS` em `HomeScreen.kt`, exibindo Ritmo Financeiro do Mês, Radar de Pagamentos (`upcomingPayments` + `openStatements`) e `activeProjects`.
4. **Fase R4 — Evolução Analítica de Finanças Pessoais**
   - Adicionar `computeMonthlyBurnRate(...)` e `computeForwardCommitment(...)` em `FinanceRules.kt` respeitando integralmente a partição anti-dupla contagem (`statementId` vs direto/parcelado/recorrente) + bateria de testes JUnit.
   - Atualizar `FinanceOverviewTab.kt` e `FinanceOverviewCharts.kt` com Ritmo do Mês, Comprometimento Futuro (3–6m) e Categorias × Orçamentos integrados.
5. **Fase R5 — Master-Detail Contextual para Tablets (`Expanded`) + Modularização Final de Tarefas**
   - Fatiar `TasksAndProjectsScreen.kt` (`907L` → `< 600L` por arquivo) se ainda não fatiado até lá.
   - Permitir que `TaskFullDetailScreen`, `TransactionFullDetailScreen` e `EventFullDetailScreen` operem em modo embutido no painel direito em `Expanded (>= 840.dp)` via `NexusDetailOverlayHost`, mantendo tela cheia em `Compact`/`Medium`.

---

## 7. Referência no Roteiro do Projeto

Esta proposta está formalmente referenciada na seção de ciclos futuros de [`PASSAGEM_DE_BASTAO_NEXUS.md`](./PASSAGEM_DE_BASTAO_NEXUS.md) e **não altera** o andamento de `E7`, mudanças de backup ou etapas do ciclo atual.
