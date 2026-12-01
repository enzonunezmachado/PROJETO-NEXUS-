# 🚀 Passagem de Bastão — Projeto NEXUS 2.0

Este documento contém todo o contexto estratégico, técnico e o status atual da reformulação **NEXUS 2.0**, para retomada contínua em uma nova sessão sem perda de histórico.

---

## 1. Visão & Direção de Design (NEXUS 2.0)
- **Identidade Visual:** **Monochrome Tactile Glass + Halftone Orbit** sobre preto OLED (`#050506`), preservando **100% intocada** a Wordmark vetorial original **N-1 Monolito Chanfrado + Kinetik Cut** (`NexusWordmark` em `NexusComponents.kt`).
- **Sensação Tátil (Vibe iPhone sem degradê colorido genérico):** Cantos arredondados (`22–28.dp`), bordas especulares de `1.dp`, compressão elástica (`spring`) e resposta háptica (`LocalHapticFeedback`) via `.nexusTactileClickable()`.
- **Documentos-Guia no Repositório:**
  - `NEXUS_2_MASTERPLAN.md`: Arquitetura completa, diagramas Mermaid, fluxos, pipeline Gemini + capas gratuitas e plano modular para quebrar os 19 arquivos > 1.000 linhas.
  - `PONTOS_DE_ATENCAO_NEXUS_2.md`: Guardrails de segurança (retrocompatibilidade de backup JSON, preview obrigatório na IA, performance em hardware real e ritmo incremental).

---

## 2. O que já foi Implementado e Verificado no MEmu

### Lote 1 (`a68eeea`) — Design System 2.0, Floating Dock, Nova Home & Finanças/Mercado
- **`NexusGlassDesignSystem.kt`:** `NexusHalftoneSphere` (malha radial de pontos brancos com respiração), `NexusGlassSurface`, `NexusGlassPill`, `NexusFloatingGlassDock` (5 abas: `Tarefas`, `Agenda`, `Início`, `Finanças`, `Eventos` + botão orbital `+`), `NexusGeminiSparkleIcon` e `.nexusTactileClickable()`.
- **`NexusComponents.kt`:** `NexusCard` atualizado para usar `NexusGlassSurface`.
- **`MainActivity.kt`:** Top Bar limpa com `NexusWordmark` + pílulas Glass (`✦ IA`, Busca, Mais) e `NexusFloatingGlassDock`.
- **`HomeScreen.kt`:** Esfera `NexusHalftoneSphere` atrás da Home, **Frase Diária sutil** com filete vertical `2.dp` e **`HomeMarketPulseStrip`** ao vivo (`USD`, `IBOV`, `BTC`).
- **`FinanceHubScreen.kt`:** Separação limpa `[ Pessoal | Mercado ]` sem misturar saldos pessoais com cotações.
- **`GeminiSmartInputSheet.kt`:** Folha Glass acionada pelo botão `✦ IA` (pronta para conectar a API do Gemini Flash).

### Lote 2 (`5a2d327` → `c8a886d`) — Room v8 → v9, Capas P&B, Poster Cards & Página Imersiva
- **Banco Room v9 (`MIGRATION_8_9`):** Adicionados `coverUri` e `coverTintMonochrome` em `EventEntity`, com compatibilidade total em `EventBackupDto`, `BackupManager`, `BackupMergeEngine` e testes unitários em `EventCoverBackupUnitTests.kt`.
- **`EventPosterCard.kt`:** Cards estilo Poster com imagem via **Coil** (`2.7.0`), filtro editorial P&B, gradiente vertical e pílulas Glass; e card tipográfico Glass com micro-halftone quando o evento não tem capa.
- **`EventFullDetailScreen.kt`:** Substituiu o `EventDetailSheet` modal por **página inteira imersiva** (*edge-to-edge*), grade de métricas Glass, checklist interativo e `EventCoverPickerSheet` (Galeria do celular copiada para `filesDir/event_covers/` + busca gratuita no Wikimedia Commons sem chave API).
- **`FinanceScreen.kt`:** Removidos os blocos antigos de `Moedas` e `Criptomoedas` de `Pessoal` (verificado ao vivo no MEmu).

### Lote 3 (`241b04c` → `0b716b8`) — Tarefas Imersiva, Checklists Inline na Agenda & Gemini 2.5 Flash (`✦ IA`)
- **`TaskFullDetailScreen.kt`:** Substituiu o `TaskDetailSheet` modal por **página inteira imersiva** (*edge-to-edge*) com `NexusHalftoneSphere`, troca rápida de status em 1 toque via `NexusGlassPill`, grade de métricas Glass e checklist tátil de subtarefas.
- **`TasksAndProjectsScreen.kt`:** Abas horizontais, botão `Filtros`/`+ Projeto` e chips do `TasksFilterBottomSheet` migrados para `NexusGlassPill`.
- **`AgendaScreen.kt`:** Seletor `Dia | Semana | Mês | Lista` em cápsula Glass segmentada, filtros em `NexusGlassPill`, conclusão rápida de tarefas e **checklists inline expansíveis no dia** (com barra de progresso, marcação tátil e materialização automática para ocorrências recorrentes).
- **`GeminiSmartInputEngine.kt` & `GeminiSmartInputSheet.kt`:** Integração real com **Gemini 2.5 Flash** (`responseMimeType = "application/json"`), armazenamento local privado da chave (`GeminiApiKeyStore`), **Parser Local Offline** (treinos com checklists, recorrências semanais, eventos com `imageKeywords` e lançamentos `R$`), busca gratuita de capas no **Wikimedia Commons** e **preview editável obrigatório** antes de gravar no Room via `NexusViewModel.applySmartInputPlan`.
- **`GeminiSmartInputEngineTest.kt`:** Novos testes unitários cobrindo JSON do Gemini e o fallback offline.

### Lote 4 (`aac019a` → `c043f5b`) — Refinamento Visual e Funcional Completo + Backups 2026-12
- **Navegação Inferior Somente Ícones (`NexusGlassDesignSystem.kt` & `MainActivity.kt`):** Removidos textos e pontinhos da barra flutuante; ícones minimalistas com estado selecionado em cápsula Glass, acessibilidade via `contentDescription` e largura responsiva (`max = 520.dp`).
- **Top Bar + Sino Animado (`MainActivity.kt` & `HomeScreen.kt`):** Removido o cartão grande do Assistente de Rotina da Home; adicionado botão sino animado (balanço discreto apenas quando há atenção pendente) na Top Bar ao lado de `✦ IA` e Busca; deduplicação de tarefas atrasadas em Prioridades de hoje; suporte a `DashboardToneMode` (`Monocromático` | `Toques sutis`) e layout responsivo em 2 colunas (`>= 680.dp`).
- **Eventos + Ambient Glow + Enquadramento (`NexusVisualPreferences.kt`, `EventAmbientGlow.kt`, `EventPosterCard.kt`, `EventFullDetailScreen.kt`, `EventsScreen.kt`, `SettingsScreen`):** Iluminação difusa orgânica extraída da capa (com fallback temático), respeito a `reducedMotion`, toggle + intensidade (`Sutil | Médio | Forte`) + opção monocromática em Configurações, estilo explícito `Colorida | Editorial P&B`, sliders de posição vertical/zoom no `EventCoverPickerSheet`, e grade responsiva de 1/2/3 colunas.
- **Mercado (`MarketScreen.kt` & `FinanceHubScreen.kt`):** Removido botão duplicado `"Atualizar tudo"` e botões de refresh individuais; metadados discretos no topo, filtros em `NexusGlassPill` e nova seção **Destaques** com mini gráficos `Sparkline`.
- **Finanças (`FinanceScreen.kt`, `TransactionFullDetailScreen.kt`, `FinanceEditors.kt`):** Sub-abas em `NexusGlassPill`, seletores de `Despesas por categoria` (`Pagos | Pagos + Previstos`) e `Comparativo 6 meses` (`Realizado | Previsto`) unificados via `NexusGlassSegmentedControl`, ações `+ Receita`/`+ Despesa` reposicionadas logo abaixo do saldo, nova página imersiva `TransactionFullDetailScreen` (visualização antes da edição em todos os 7+ fluxos do app) e `TransactionEditorSheet` refinado.
- **Cadastro Rápido & Planejamento e Objetivos (`EntityEditors.kt`, `TasksAndProjectsScreen.kt`, `PlanningGoalsScreen.kt`):** `QuickAddChooserSheet` com superfície escura + Halftone e atalho direto para Objetivos; botão Glass `Objetivos` no header de `Tarefas e Projetos`; filtros/busca em `NexusGlassPill` e substituição do modal por `GoalFullDetailScreen` imersiva.
- **Backups de Teste (`test-backups/*.json`):** Os 3 perfis (`GABRIEL`, `HELENA`, `RICARDO`) atualizados para `2026-12-01` com mix realista de tarefas/subtarefas/transações e copiados para `/sdcard/Download/` no MEmu.

---

## 3. Ambiente, Build & Estado do Emulador
- **Repositório:** `C:\Users\SSD240GB\.gemini\antigravity\scratch\PROJETO-NEXUS-` (branch `main`, último commit `c043f5b`).
- **Build & Testes:** GitHub Actions `NEXUS Android Build` (`Run #46573114278`) ✅ **Verde com todos os testes unitários passando (incluindo `NexusVisualAndBackupTest`)**.
- **MEmu ADB:** `C:\Program Files\Microvirt\MEmu\adb.exe` (`127.0.0.1:21503`), APK do Lote 4 instalado e validado visualmente (Home, Finanças, Mercado, Objetivos e zero crashes no `logcat`).
- **Backups de Teste no MEmu (`/sdcard/Download/`):** `NEXUS_TESTE_GABRIEL_UNIVERSITARIO.json`, `NEXUS_TESTE_HELENA_COMUNIDADE.json` e `NEXUS_TESTE_RICARDO_EMPRESARIO.json` atualizados para `2026-12-01`.

---

## 4. Próximos Passos (Lote 5 em diante)
1. **Refatoração Modular Gradual:** Quebrar os arquivos > 1.000 linhas conforme tabela do `NEXUS_2_MASTERPLAN.md` (começando por `NexusRepository.kt`, `EntityEditors.kt` e `FinanceScreen.kt`) mantendo os testes verdes.
2. **Rodada de Otimização & Polimento em Hardware Real:** Revisar performance de renderização/Glass e ergonomia de uso em aparelho Android físico (conforme `PONTOS_DE_ATENCAO_NEXUS_2.md`).
