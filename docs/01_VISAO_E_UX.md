# 01 — Visão de Produto e Arquitetura de UX (NEXUS 2.0)

## 1. A Visão Central
O NEXUS é um **centro de comando pessoal para recuperação de contexto da vida** em pt-BR, 100% offline-first, sem login obrigatório e sem rastreamento.

Um mesmo fato da vida real se manifesta em múltiplas dimensões:
* Uma viagem ou evento aparece na **Agenda**, organiza preparativos e compromissos em **Eventos** / **Tarefas**, e consolida seus custos em **Finanças**.

---

## 2. Arquitetura Oficial de Navegação (NEXUS 2.0)
A barra flutuante inferior (`NexusFloatingGlassDock`, somente ícones + botão orbital `+` à direita) conecta os **5 destinos principais**:

| Destino (`MainTab`) | Foco | Conteúdo Principal |
|---|---|---|
| **1. TAREFAS (`TASKS`)** | *O que executar?* | Abas `Tarefas | Projetos`, pílula de `Objetivos` no topo (`PlanningScreen`), alternância de visualização (`Hoje`, `Próximas`, `Atrasadas`, `Todas`, `Concluídas`, `Kanban`), subtarefas e barra de filtros dedicada. |
| **2. AGENDA (`AGENDA`)** | *Quando?* | Visões `Mês`, `Semana`, `Dia` e `Lista`. Projeção unificada pelo `AgendaEngine` de Compromissos, Tarefas com data, Eventos, Prazos de Projetos e Faturas de Cartão (regra anti-duplicação: fatura aparece, compra isolada no cartão não). |
| **3. INÍCIO (`HOME`)** | *E agora?* | Saudação editorial + Frase Diária discreta, `MarketPulseStrip` em 1 linha, esfera Halftone no topo direito, "Agora e a Seguir", Alertas/Conflitos, Briefing Matinal / Revisão Noturna e blocos configuráveis. |
| **4. FINANÇAS (`FINANCE`)** | *Quanto e onde investir?* | Divisão clara em dois mundos: **`Pessoal`** (`Resumo | Lançamentos | Controle` com Saldo Declarado, Cartões e Faturas, Parcelamentos, Recorrências, Empréstimos, Orçamentos editáveis/copiáveis e Metas) e **`Mercado`** (`Resumo`, `Acompanhamento`, `Alertas`, `Moedas`, `Criptomoedas`, `Índices`, `Ações` com Sparklines e gráficos históricos). |
| **5. EVENTOS (`EVENTS`)** | *Que ocasiões e planos?* | `EventPosterCard` (com capa opcional + `EventAmbientGlowContainer` e difusão `NexusAmbientBackgroundLayer` no OLED), checklist de preparativos, ingressos e gastos vinculados. |

---

## 3. Gestos Globais, Páginas Imersivas e Design System
1. **Botão Orbital Flutuante (`+`):**
   * **Toque:** abre `QuickAddChooserSheet` (grid adaptativa em telas largas) para criar diretamente Tarefa, Compromisso, Lançamento, Evento, Projeto ou Objetivo.
2. **Barra Superior (`NexusTopBar`):**
   * **Wordmark `N-1`** preservada à esquerda + atalhos Glass circulares à direita: **✦ Smart Input (Gemini / Offline)**, **Sino do Assistente de Rotina**, **Busca Global** (pesquisa nas 28 tabelas Room) e **Menu (`•••` / `MoreScreen`)** com acesso a Configurações, Backup/Mesclagem, NEXUS-INBOX, Diagnósticos, Biblioteca de Frases, Widgets e Planejamento/Objetivos.
3. **Páginas Inteiras Imersivas & Fichas de Leitura:**
   * Detalhes de **Tarefa** (`TaskFullDetailScreen`), **Evento** (`EventFullDetailScreen`), **Objetivo** (`GoalFullDetailScreen`), **Lançamento** (`TransactionFullDetailScreen`) e **Ativo de Mercado** (`MarketAssetDetailScreen`) abrem em tela dedicada separando consulta de edição.
4. **Identidade & Governança ("Monochrome Tactile Glass + Halftone Orbit"):**
   * Preto OLED (`#050505` / `#050506`) com paridade integral em `LightPalette` (`NexusTheme.kt`), superfícies translúcidas (`NexusGlassSurface`, `NexusCard`, `NexusFormSheet`, `NexusDialog`, `NexusSwitch`, `NexusSnackbar`), `tnum` para valores numéricos, alvos táteis `>= 48dp` e respeito estrito a `isReducedMotionEnabled()`.
   * Regras permanentes de governança visual estão documentadas em `auditoria-ux/04_GOVERNANCA_DESIGN_SYSTEM_E_DOCS.md`.
