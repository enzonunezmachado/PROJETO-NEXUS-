# 05 — Caderno Vivo de Ideias e Backlog (NEXUS)

> **Finalidade:** Este é o único lugar oficial para guardar brainstorms, propostas de melhoria e ideias discutidas em linguagem natural com ChatGPT, Claude, Gemini ou Antigravity.
> **Regra:** Não crie novos arquivos dentro de `docs/`. Toda ideia nova deve ser adicionada aqui com resumo conciso e status.

---

## ✅ 1. Entregas do Ciclo NEXUS 2.0 já Implementadas (`E0`..`E8`)
* **Módulo de Lançamento Inteligente por IA (`GeminiSmartInputEngine.kt` + `GeminiSmartInputSheet.kt`):** Implementado com Gemini 2.5 Flash + Parser Local Offline e preview obrigatório antes de persistir no Room.
* **Navegação Oficial NEXUS 2.0 (5 Destinos):** Consolidada com `Tarefas | Projetos`, `Agenda`, `Início`, `Finanças [Pessoal | Mercado]` e `Eventos` (`EventPosterCard`, capas locais/busca gratuita e `EventFullDetailScreen`), além de `PlanningScreen` acessível pela barra superior e `Tarefas`.
* **Tema Claro & OLED + Monochrome Tactile Glass:** Paridade completa Dark/Light, `NexusFormComponents`, `MarketPulseStrip` e zero arquivos acima de 1.000 linhas em `app/src/main`.

---

## 💡 2. Ciclo Futuro Aprovado para Análise (`PROPOSTA_REFORMULACAO_ANALITICA_HOME_E_LAYOUT_ADAPTATIVO.md`)
* **Home ("Cockpit do Dia"):** Seleção unificada sem duplicação entre blocos, Modo Foco (dias urgentes) vs Modo Horizonte (dias tranquilos) e substituição do anel de tarefas do mês por métricas acionáveis.
* **Finanças Pessoais Analíticas:** Novos gráficos claros conectados a decisões reais preservando a regra anti-dupla contagem.
* **Layout Adaptativo (`WindowWidthSizeClass`):** `NexusNavigationRail` em telas largas/tablets evitando barra inferior esticada e sobreposição de rodapé.
* **Status:** Proposta documentada na raiz para revisão **após** o encerramento integral do ciclo atual (CI/hardware `E8` e etapas de backup).

---

## 💡 3. Ideias e Evoluções Futuras (Backlog)
* **Pesquisa e Planejamento com Google Search Grounding:** Estimativa automática de custos reais de viagens/eventos usando Search Grounding da Gemini API para sugerir orçamentos em `Finanças`/`Eventos`. *(Em concepção)*
* **Termômetro de Comprometimento de Cartão de Crédito:** Barra visual mostrando percentual da renda/orçamento mensal comprometido pelas faturas abertas. *(Proposta de UX)*
* **Sincronização P2P Local (Wi-Fi):** Sincronização direta ponto a ponto em rede local sem servidores proprietários. *(Avaliação futura)*
