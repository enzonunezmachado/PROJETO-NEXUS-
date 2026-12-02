# 🚀 NEXUS 2.0 — Masterplan Completo de Arquitetura, Redesign & Refatoração

> **Propósito:** Documento-guia definitivo para a reformulação total do **NEXUS** como **Centro de Comando Pessoal sob Medida** (vibe *jovem empreendedor*, estética monocromática **Preto & Branco OLED + Real Glass + Halftone Orbit**, ergonomia tátil padrão iOS e arquitetura limpa modularizada).
>
> **Status Histórico (Atualizado em `2026-12-02`):** Este masterplan de visão foi executado por meio do plano unificado [`auditoria-ux/03_PLANO_UNICO_IMPLEMENTACAO.md`](./auditoria-ux/03_PLANO_UNICO_IMPLEMENTACAO.md) (`E0`..`E8`), encerrando todos os 19 monólitos `>= 1.000L` em `app/src/main`. O estado vivo atualizado fica em [`PASSAGEM_DE_BASTAO_NEXUS.md`](./PASSAGEM_DE_BASTAO_NEXUS.md) e [`docs/04_ESTADO_ATUAL_E_BUGS.md`](./docs/04_ESTADO_ATUAL_E_BUGS.md).

---

## 1. Visão de Produto & Identidade Visual

### 1.1 O Equilíbrio Estético ("Monochrome Tactile Glass + Halftone Orbit")
- **Wordmark Intocada:** A geometria vetorial original **N-1 Monolito Chanfrado + Kinetik Cut** (`buildNexusWordmarkPath()`, viewBox `318x64` em `NexusComponents.kt`) é preservada **100% intacta**.
- **Monocromia OLED Sofisticada:**
  - Fundo principal: `#050506` (OLED Deep Black).
  - Superfícies de vidro (`Glass`): `#141416` a `#202024` translúcido (`52%–72%` alpha), desfoque real (`RenderEffect` no Android 12+ / fallback translúcido especular no Android <=11) e borda hairline de `1.dp` com gradiente diagonal branco (`28% -> 4%`).
  - Tipografia: Branco puro `#FFFFFF` para primário, Prata `#A1A1AA` para secundário, Cinza `#52525B` para metadados.
  - Sinais cromáticos estritamente funcionais (ex.: apenas no delta `%` de mercado ou alerta de atraso — nunca decorativos).
- **Assinatura Geométrica ("Halftone Orbit"):**
  - Malha radial/hexagonal de círculos brancos sobre o preto OLED (`Canvas` nativo a 60/120fps) onde os pontos centrais têm raio maior e opacidade alta (`4.2dp`, `96%`) diminuindo suavemente até a borda (`0.7dp`, `6%`), formando um degradê óptico monocromático com animação sutil de "respiração".
  - Quando cards Glass flutuam ou deslizam sobre a malha, as bolinhas difundem suavemente atrás do vidro.
- **Sensação Tátil (iPhone Feel):**
  - Cantos arredondados generosos (`24.dp`–`28.dp`), cápsula de navegação flutuante + botão orbital destacado, animações físicas (`spring(dampingRatio = 0.72f)`) e resposta háptica (`LocalHapticFeedback`) em toques de checklist, conclusão e filtros.

---

## 2. Arquitetura Alvo & Fluxo de Telas (Mermaid)

```mermaid
flowchart TD
    App["MainActivity (Shell Limpo + Dock Flutuante Glass)"] --> Home["01 · Início (Home)"]
    App --> Agenda["02 · Agenda (Treinos, Rotina & Dia)"]
    App --> Tasks["03 · Tarefas & Kanban"]
    App --> Finance["04 · Finanças (Pessoal | Mercado)"]
    App --> Events["05 · Eventos (Poster Cards & Sem Foto)"]

    App --> GeminiFab["✦ Botão Gemini Smart Input"]
    GeminiFab --> SmartSheet["GeminiGlassSheet (Texto/Voz -> JSON)"]
    SmartSheet -->|Cria| Tasks
    SmartSheet -->|Cria| Events
    SmartSheet -->|Cria + Checklist| Agenda

    Home -->|Toque discreto na frase| Quotes["QuoteLibraryScreen"]
    Home -->|Mini Pulse USD/IBOV/BTC| Finance
    Home -->|Toque no evento| EventDetail["Página Inteira Imersiva (Sem Modal)"]
    Events -->|Toque no evento| EventDetail
    EventDetail -->|Alterar Capa| CoverPicker["Seletor de Capa (Galeria + Busca Gratuita)"]
```

---

## 3. Especificação Funcional por Módulo

### 3.1 Tela Inicial (`Início`) — Centro de Comando Matinal
1. **Top Bar:** Wordmark original `NEXUS` à esquerda + 3 pílulas circulares Glass à direita: **✦ Gemini AI**, **Busca**, **Menu (`•••`)**.
2. **Saudação + Frase Diária Sutil:**
   - Saudação editorial (`Boa noite, Enzo`) + data compacta.
   - **Frase Diária integrada sem box pesado:** linha itálica discreta em prata (`#A1A1AA`) com filete vertical fino de `2.dp` à esquerda. Um toque cicla ou abre a `QuoteLibraryScreen`.
3. **Market Pulse Strip (Mínimo Inteligente):**
   - Pílula Glass horizontal ultrafina abaixo ou integrada ao topo: `USD/BRL R$ 5,82 (+0,4%) · IBOV 129.4k (-0,2%) · BTC $96.2k (+1,8%)`.
   - Tocar nela abre diretamente `Finanças -> Mercado`.
4. **Hero Glass Card sobre a Esfera Halftone:**
   - Resumo do dia (tarefas concluídas, compromissos, próximo evento), barra de progresso monocromática e acesso ao `Assistente de Rotina`.
5. **Próximo Destaque + Foco de Hoje:**
   - Próximo evento em formato Poster + lista rápida de tarefas com checkbox tátil.

### 3.2 Finanças + Mercado (`Finanças`) — Separação Limpa
```mermaid
flowchart LR
    FinTab["Aba Finanças"] --> Toggle["Segmented Glass Toggle"]
    Toggle -->|Modo 1| Personal["Pessoal (Contas, Fluxo, Faturas, Orçamento)"]
    Toggle -->|Modo 2| Market["Mercado (USD, IBOV, Crypto, Ações, Alertas)"]
    Personal -.->|Mini Strip Discreto no Topo| MarketPulse["Pulso de Mercado: Dólar & Selic/CDI"]
```
- **Regra de Ouro:** Saldos pessoais, faturas de cartão e transações **nunca** se misturam com cotações de bolsa/cripto.
- **Em Pessoal:**
  - Card Hero Glass com saldo/fluxo do mês e barra de orçamento.
  - Mini strip discreto de contexto macro (`USD/BRL` e variação do dia) para o perfil jovem empreendedor.
  - Faturas de cartão + gastos vinculados a Eventos + transações recentes.
- **Em Mercado:**
  - Watchlist limpa (`USD/BRL`, `IBOV`, `BTC`, ações favoritas) com **Sparklines monocromáticas** em `Canvas` e variação percentual tabular.
  - Reaproveita integralmente os engines já existentes no projeto (`MarketQuoteRemoteDataSource`, `MarketHistoryRemoteDataSource`, `MarketPresentationMapper`).

### 3.3 Agenda & Treinos / Recorrências (`Agenda`)
- Calendário semanal em cápsula Glass.
- Suporte completo a **compromissos com checklist inline** (ex.: ficha de treino por dia da semana):
  - **Segunda — Treino A (Peito, Ombro, Tríceps):** Supino Inclinado, Crucifixo, Elevação Lateral, Tríceps Corda, Tríceps Francês.
  - **Terça — Treino B (Costas, Ombro post., Bíceps):** Remada Curvada, Puxada Alta, Face Pull, Rosca Direta.
  - **Quarta — Treino C (Perna):** Agachamento Livre (Quadríceps), Leg Press 45°, Mesa Flexora (Posterior), Stiff.
  - **Quinta (Recorrente):** `Corridinha de Quinta ↻` usando `TaskRecurrenceEntity`.

### 3.4 Eventos (Com Foto, Sem Foto & Página Inteira Imersiva)
1. **Dois formatos harmônicos de card:**
   - **Poster Card (com `coverUri`):** Imagem no topo tratada com filtro monocromático de alto contraste (`ColorMatrix.setToSaturation(0f)`) + scrim vertical suave para o preto `#0A0A0C` + badges Glass flutuantes + checklist rápido no rodapé.
   - **Typographic Card (sem `coverUri`):** Para eventos recorrentes ou práticos sem foto (ex.: *Corridinha de Quinta*), card Glass limpo com micro-textura Halftone no canto, tipografia forte e badge de recorrência `↻`.
2. **Substituição de Modais por Página Inteira Imersiva (`EventDetailScreen` / `TaskDetailScreen`):**
   - Ao tocar em um card, transição expansiva para tela cheia (*edge-to-edge*) sem bordas apertadas de `ModalBottomSheet`.
   - Botões flutuantes Glass (`← Voltar`, `Editar`), grade de métricas em vidro (`Data`, `Horário`, `Custo`), checklist interativo e barra de ações fixa no rodapé.

---

## 4. Pipeline de Inteligência Artificial (Gemini Flash) & Capas Gratuitas

```mermaid
sequenceDiagram
    participant U as Usuário (Texto/Voz)
    participant G as Gemini 2.5 Flash API
    participant P as NexusSmartParser
    participant I as FreeCoverEngine (Wikimedia / Openverse / Pexels)
    participant DB as Room Database

    U->>G: "Segunda treino peito... quinta corridinha recorrente... domingo casa da vó"
    G-->>P: JSON Estruturado (Events, Appointments, Tasks, Checklists, Recurrence, imageKeywords)
    P->>I: Busca gratuita por imageKeywords (ex: "cozy coffee vintage table", "gym weights")
    I-->>P: URLs de imagens gratuitas + fallback curado
    P->>U: Preview Glass para confirmar em 1 toque
    U->>DB: Salva tudo vinculado + coverUri local/cached via Coil
```

### 4.1 Estratégia 100% Gratuita para Sugestão de Imagens
- **Nível 1 (Zero Custo, Sem Chave):** API pública da **Wikimedia Commons** (`action=query&generator=search`) e **Openverse API** (`api.openverse.org/v1/images/`) — gratuitas, sem billing e com busca por palavras-chave em inglês/português (ex.: *"grandmother cozy kitchen coffee"*, *"running park morning"*, *"beach waves"*).
- **Nível 2 (Opcional Gratuito com Free Tier):** **Unsplash API** / **Pexels API** (gratuitas para uso pessoal com rate limit generoso).
- **Nível 3 (Local Fallback Instantâneo):** Galeria do dispositivo via `ActivityResultContracts.PickVisualMedia` + pacote leve de texturas monocromáticas embutidas no app.
- **Segredo Visual:** Todas as imagens escolhidas passam opcionalmente por um filtro P&B editorial (`Saturation = 0f`, leve contraste) para manter 100% da coerência visual do NEXUS!

---

## 5. Plano de Refatoração Modular (Quebrando os 19 Arquivos > 1.000 Linhas)

O código atual possui **19 arquivos acima de 1.000 linhas** (chegando a `7.168` linhas em `NexusRepository.kt`). Antes/durante a implantação completa do NEXUS 2.0, aplicaremos a seguinte separação limpa por domínio:

| Arquivo Atual (Monólito) | Linhas | Novo Pacote / Arquivos Divididos |
| :--- | :---: | :--- |
| `data/repository/NexusRepository.kt` | 7.168 | `data/repository/TaskRepository.kt`, `EventRepository.kt`, `AgendaRepository.kt`, `FinanceRepository.kt`, `MarketRepository.kt`, `RoutineRepository.kt`, `SettingsRepository.kt` |
| `ui/screens/EntityEditors.kt` | 3.034 | `ui/screens/editors/TaskEditorSheet.kt`, `EventEditorSheet.kt`, `ProjectEditorSheet.kt`, `AppointmentEditorSheet.kt`, `RecurrenceEditorSection.kt` |
| `data/backup/BackupMergeEngine.kt` | 2.923 | `data/backup/merge/TasksBackupMerger.kt`, `EventsBackupMerger.kt`, `FinanceBackupMerger.kt`, `SettingsBackupMerger.kt` |
| `ui/screens/FinanceScreen.kt` | 2.677 | `ui/screens/finance/FinanceRootScreen.kt`, `PersonalFinanceTab.kt`, `FinanceCardsSection.kt`, `FinanceLoansBudgetsSection.kt` |
| `ui/screens/MoreSettingsBackupDiagnosticsScreens.kt` | 2.266 | `ui/screens/settings/MoreScreen.kt`, `SettingsScreen.kt`, `BackupScreen.kt`, `DiagnosticsScreen.kt` |
| `data/ingestion/StructuredInputProcessor.kt` | 2.083 | `data/ingestion/SmartInputCoordinator.kt`, `GeminiPromptClient.kt`, `LegacyMarkdownParser.kt` |
| `ui/NexusViewModel.kt` | 2.070 | `ui/viewmodels/HomeViewModel.kt`, `TasksViewModel.kt`, `AgendaViewModel.kt`, `FinanceMarketViewModel.kt`, `EventsViewModel.kt` |
| `data/backup/BackupManager.kt` | 1.772 | `data/backup/BackupExporter.kt`, `BackupImporter.kt`, `BackupValidator.kt` |
| `ui/screens/FinanceEditors.kt` | 1.622 | `ui/screens/finance/editors/TransactionEditorSheet.kt`, `CreditCardEditorSheet.kt`, `LoanEditorSheet.kt`, `GoalBudgetDialogs.kt` |
| `data/market/MarketQuoteRemoteDataSource.kt` | 1.606 | `data/market/providers/BrapiQuoteProvider.kt`, `YahooQuoteProvider.kt`, `AwesomeApiCurrencyProvider.kt` |
| `ui/screens/AgendaScreen.kt` | 1.589 | `ui/screens/agenda/AgendaScreen.kt`, `AgendaWeekStrip.kt`, `AgendaMonthCalendar.kt`, `AgendaOccurrenceCard.kt` |
| `MainActivity.kt` | 1.557 | `MainActivity.kt` (apenas Entry + Theme), `ui/navigation/NexusNavHost.kt`, `ui/navigation/NexusFloatingDock.kt` |
| `ui/screens/EventsScreen.kt` | 1.430 | `ui/screens/events/EventsScreen.kt`, `EventPosterCard.kt`, `EventCoverPickerSheet.kt`, `EventSpendSummaryBar.kt` |
| `ui/screens/PlanningGoalsScreen.kt` | 1.396 | `ui/screens/planning/PlanningGoalsScreen.kt`, `GoalDetailSection.kt` |
| `ui/screens/MarketScreen.kt` | 1.393 | `ui/screens/market/MarketTabContent.kt`, `MarketWatchlistRow.kt`, `MarketAssetDetailScreen.kt` |
| `data/db/dao/NexusDaos.kt` | 1.079 | `data/db/dao/TaskDao.kt`, `EventDao.kt`, `FinanceDao.kt`, `MarketDao.kt`, `SettingsRoutineDao.kt` |
| `data/market/MarketHistoryRemoteDataSource.kt` | 1.074 | `data/market/history/MarketHistoryFetcher.kt`, `MarketHistoryParser.kt` |
| `ui/screens/RoutineAssistantScreen.kt` | 1.026 | `ui/screens/routine/RoutineAssistantScreen.kt`, `DailyBriefingTab.kt`, `NightReviewTab.kt` |
| `ui/screens/HomeScreen.kt` | 1.023 | `ui/screens/home/HomeScreen.kt`, `HomeHeroGlassWidget.kt`, `HomeMarketPulseStrip.kt`, `HomeFocusSection.kt` |

---

## 6. Roadmap de Implementação em Fases (Sem Quebrar Dados do Usuário)

```mermaid
gantt
    title Roadmap de Execução NEXUS 2.0
    dateFormat  YYYY-MM-DD
    section Fase 1 - Fundação & Refatoração
    Design System P&B Glass + Halftone Canvas :a1, 2026-12-01, 2d
    Adicionar Coil + Room Migration v8->v9 (coverUri) :a2, after a1, 1d
    Quebrar MainActivity & HomeScreen :a3, after a2, 2d
    section Fase 2 - Núcleo Visual & Fluxos
    Floating Glass Dock + Botão Gemini :b1, after a3, 1d
    Nova Home (Frase Sutil + Market Pulse + Halftone) :b2, after b1, 2d
    Eventos Poster + Capas Gratuitas + Página Imersiva :b3, after b2, 2d
    section Fase 3 - Finanças, Mercado & IA
    Aba Finanças (Pessoal | Mercado separados) :c1, after b3, 3d
    Agenda com Checklists de Treino & Recorrências :c2, after c1, 2d
    Gemini Flash Smart Input + Teste no MEmu :c3, after c2, 2d
```

1. **Banco de Dados Seguro (Migration Room v8 → v9):**
   - Adicionar `coverUri: String? = null` e `coverTintMonochrome: Boolean = true` em `EventEntity` (e opcionalmente `AppointmentEntity` para compromissos com checklist inline como treinos).
   - Preservar 100% das tabelas existentes (`Market`, `Finance`, `Quotes`, `Tasks`, `Events`) garantindo retrocompatibilidade com todos os backups JSON já existentes.
2. **Testes Contínuos:**
   - Manter a suíte atual (170+ testes unitários) verde a cada etapa e validar visualmente no **MEmu (`127.0.0.1:21503`)** com `screencap` após cada lote de entrega.

---

## 7. Calibração de Segurança, Performance & Ritmo (`PONTOS_DE_ATENCAO_NEXUS_2.md`)

1. **Compatibilidade Absoluta de Backups JSON:** Todo campo novo no Room (`coverUri`, `coverTintMonochrome`) possui valores padrão seguros (`null`, `true`) nos DTOs de backup (`EventBackupDto`, `BackupMergeEngine`), garantindo que backups v1–v8 restaurem sem perda ou erro silencioso.
2. **IA com Preview Obrigatório & Modo Offline:** O Gemini Flash nunca persiste registros direto no banco sem conferência prévia do usuário; sem rede ou sem chave API, os formulários manuais e seletores locais continuam 100% operacionais.
3. **Estética Elegante sem Forçar GPU/120fps:** Priorizar vidro fosco via gradientes especulares + borda hairline `1.dp` (evitando abuso de `RenderEffect` pesado em tempo real) e deixar uma rodada dedicada de otimização de performance para aparelho físico após os lotes visuais.
4. **Refatoração Gradual & Segura:** Novos componentes e telas nascem já fatiados em arquivos pequenos (`NexusGlassDesignSystem.kt`, `FinanceHubScreen.kt`, `EventFullDetailScreen.kt`, `EventPosterCard.kt`) para evitar inchar os monólitos antigos; a quebra dos 19 arquivos antigos ocorre em etapas isoladas com testes unitários verdes a cada commit.
5. **Fallbacks Locais nas Capas:** Fotos escolhidas da galeria são copiadas para o armazenamento interno privado (`filesDir/event_covers/`) com filtro P&B local (`ColorFilter.colorMatrix`), funcionando 100% offline mesmo que APIs externas falhem.

