# 04 — Governança do Design System NEXUS e Proposta de Atualização Documental

> Este documento define as **regras visuais permanentes** do NEXUS 2.0 (Seção 2.C de `METODOLOGIA DE UX.md`) para impedir regressões para UI genérica em formulários, modais e telas secundárias, e apresenta a **proposta exata de sincronização da documentação existente** (sem modificar nenhum arquivo existente antes da autorização).

---

## Parte 1 — Regras de Governança Visual ("Monochrome Tactile Glass + Halftone Orbit")

### 1.1 Superfícies, Bordas, Profundidade e Tema (Dark + Light)
- **Fundo OLED (`DarkPalette`):** `#050505` / `#050506`; **Superfícies:** usar sempre `NexusGlassSurface` ou `NexusCard` (gradiente especular translúcido + borda hairline `1.dp`), **nunca** `Surface` opaco com cor hardcoded sem `if (palette.isDark)`.
- **Escala Oficial de Raios de Borda (eliminar mistura de `8dp`/`10dp` soltos):**
  - **Sheets / Diálogos / Cards Hero:** `24.dp`–`28.dp`
  - **Cards de Lista / Formulário agrupado (`NexusCard`):** `22.dp` (ou `20.dp` em sub-cards de opção)
  - **Botões Primários / Campos de Entrada (`NexusTextField`, `NexusPrimaryButton`):** `16.dp`
  - **Badges compactos / Células-ícone `32dp`:** `10.dp`
  - **Pílulas / Controles Segmentados / Dock (`NexusGlassPill`, `NexusGlassSegmentedControl`):** `CircleShape` (`50%`)
- **Paridade Dark / Light:** Todo componente que usar hex escuro (`0xFF0C0C0E`, `0xFF141416`, `0xFF202024`) **deve** ter ramo explícito `else` usando `palette.surface` / `palette.surfaceElevated` e contraste de texto normal `>= 4.5:1`.

### 1.2 Formulários, Campos de Entrada, Modais e Seletores (Padrão `E0`)
- **Regra de Continuidade:** Nenhum formulário de criação/edição de entidade principal (Tarefa, Compromisso, Evento, Projeto, Objetivo, Transação, Cartão, Empréstimo, Alerta) deve viver em `AlertDialog` estreito — usar **`NexusFormSheet`** (`ModalBottomSheet` com `skipPartiallyExpanded = true`, `verticalScroll`, `imePadding`, `widthIn(max = 640.dp)` em tablets).
- **`AlertDialog` (`NexusDialog`)** fica restrito a: confirmações rápidas (`ConfirmDangerDialog`, `ConfirmDiscardChangesDialog`), edição de 1 campo simples (ex.: saldo declarado) e `NexusTimePickerDialog`.
- **Campos (`NexusTextField`):** rótulo persistente visível, raio `16.dp`, borda hairline sutil (`palette.border` inativo / `palette.highlight` focado / `palette.danger` erro), validação inline **no blur ou submit** com `supportingText` claro, preservando o texto digitado em caso de erro.
- **Seletores:**
  - `2 a 4` opções exclusivas curtas → **`NexusGlassSegmentedControl`** (nunca `FilterChip` ou `OutlinedButton`).
  - `5+` opções ou seleção múltipla → **`NexusGlassPill`** em `FlowRow` dentro de `NexusFilterBottomSheet` ou **`NexusSelectField`** (substituindo `OutlinedButton` + `DropdownMenu` stock).
  - **Proibido** introduzir novos `FilterChip`, `SegmentedButton` com cor Material 3 padrão (roxo-lavanda), `OutlinedButton(RoundedCornerShape(10.dp))` ou `DropdownMenu` genéricos.
- **Feedback e Toggles (`NexusSnackbar`, `NexusSwitch`):**
  - **Snackbars:** nunca usar barra retangular branca estourada sobre OLED; usar cápsula Glass escura elevada (`RoundedCornerShape(18.dp)`, borda hairline `1.dp`, padding inferior acima do Floating Dock).
  - **Switches:** usar `NexusSwitch` calibrado para OLED (sem blocos brancos pesados dominando listas densas de Configurações/Recorrências/Notificações).

### 1.3 Anatomia Unificada de Cards (Tarefa, Projeto, Objetivo e Marco)
Embora cada entidade possua **símbolo próprio** para reconhecimento imediato, todas compartilham a **mesma estrutura**:
- **Largura e Padding:** `fillMaxWidth()`, `NexusCard(elevated = true)` (`22.dp`, padding interno `16.dp`). Nenhuma ação secundária (`LinkOff`, `Editar`, `Excluir`) deve ficar **fora** do card reduzindo sua largura.
- **Slot Esquerdo Uniforme (`32×32dp`, ou área tocável `48×48dp` quando interativo):**
  - **Tarefa:** check circular tátil (`RadioButtonUnchecked` / `CheckCircle`).
  - **Marco (Objetivo):** check tátil consistente com Tarefa (círculo/losango outline → preenchido verde ao concluir — abandonar `Checkbox` quadrado Material padrão).
  - **Projeto:** célula `32dp` com `Icons.Outlined.FolderOpen`.
  - **Objetivo:** célula `32dp` com `Icons.Outlined.Flag`.
- **Hierarquia Textual Compartilhada:**
  - Linha 1: Título (`titleMedium`, `textPrimary`, `maxLines = 2`) + métrica à direita (`%` ou valor em `titleSmall`/`labelLarge` tabular `tnum`).
  - Linha 2 (opcional): Barra de progresso `6.dp` (`RoundedCornerShape(4.dp)`) para Projeto e Objetivo.
  - Linha 3: Metadados em `labelMedium` (`tnum`, `textSecondary`, separados por ` · `), com ponto semântico (`6.dp`) apenas para atraso (`danger`) ou prioridade alta/urgente (`warning`/`danger`).

### 1.4 Família Vetorial Coerente da Agenda (Substituindo Barras Amarelas)
Todos os 5 tipos na Agenda usam a mesma **célula-ícone `32×32dp`** (`RoundedCornerShape(10.dp)`, fundo translúcido `8%`, borda hairline `1.dp`) com ícones `Icons.Outlined.*` de `18.dp`:

| Tipo | Símbolo Padrão | Cor Semântica | Regra Especial |
|---|---|---|---|
| **Tarefa** | Checkbox circular interativo (`48dp` hitbox) | `textSecondary` → `positive` (concluída) / `danger` (atrasada) | Toque direto no checkbox conclui sem abrir o card |
| **Compromisso** | `Icons.Outlined.Schedule` (ou `Event`) | `textPrimary` / `highlight` | **Nunca usar barra vertical amarela.** Conflito aparece como badge/linha discreta com `WarningAmber` (`14.dp`) |
| **Evento** | `Icons.Outlined.ConfirmationNumber` | `textPrimary` / `highlight` | Mantém consistência com ícone da aba Eventos |
| **Financeiro** | `Icons.Outlined.AccountBalanceWallet` (ou seta `SouthWest`/`NorthEast`) | `positive` (receita), `textPrimary` (despesa prevista), `danger` (atrasada) | **Eliminar caixinha textual `"R$"` amarela para receitas** |
| **Projeto** | `Icons.Outlined.FolderOpen` | `textSecondary` / `highlight` | Mesmo container `32dp` (nunca ícone solto sem caixa) |

### 1.5 Tipografia, Espaçamento, Textura Halftone, Ambient Glow e Movimento
- **Tipografia (`NexusTypography`):** Nunca hardcodear tamanhos arbitrários em `sp` fora da escala; usar `fontFeatureSettings = "tnum"` em todos os números, preços, percentuais, datas e horários.
- **Ritmo de Espaçamento (`4/8dp`):** gaps internos `6–8.dp`, padding de tela `16.dp`, espaçamento entre seções `12–16.dp`, respiro inferior em telas com Floating Dock `>= 116.dp` (inclusive em estados vazios!).
- **Critério de Uso da Textura `NexusHalftoneSphere`:**
  - **Permitido:** assinatura ambiental única no topo/canto da **Home**, em **páginas imersivas de detalhe** (`TaskFullDetailScreen`, `TransactionFullDetailScreen`, `GoalFullDetailScreen`), em **Planejamento e Objetivos** e no **Cadastro Rápido** — com `maxAlpha` calibrado para **nunca reduzir contraste de texto sobreposto** (como na `HomeMarketPulseStrip`).
  - **Proibido:** colocar Halftone dentro de cards repetidos de lista, linhas densas ou sobre campos de digitação.
  - **Obrigatório:** respeitar `isReducedMotionEnabled()` congelando a animação quando redução de movimento estiver ativa.
- **Critério do `EventAmbientGlowContainer`:** exclusivo de `EventPosterCard` (respeitando toggles de Configurações, intensidade, modo monocromático e `isReducedMotionEnabled()`).
- **Acessibilidade e Toque:**
  - Alvo mínimo de toque em Android: **`>= 48×48dp`** em todos os botões, checkboxes e ícones clicáveis; espaçamento mínimo **`>= 8.dp`** entre ações adjacentes (especialmente Editar vs Excluir).
  - Todo ícone interativo sem texto visível **deve** ter `contentDescription` descritivo em pt-BR; ícones puramente decorativos mantêm `contentDescription = null`.
  - Ações destrutivas irreversíveis **exigem** `ConfirmDangerDialog`.

---

## Parte 2 — Proposta de Atualização da Documentação Existente (Executar Somente Após Autorização)

Nenhum documento existente foi alterado nesta fase. Abaixo está o mapa exato do que precisa ser sincronizado quando autorizado (durante `E0` e no fechamento em `E8`), respeitando a regra de [`docs/README.md`](../docs/README.md) de manter exclusivamente os 6 arquivos dentro de `docs/`:

| Documento Existente | Divergência Atual Encontrada | Atualização Proposta | Momento Ideal |
|---|---|---|---|
| `docs/01_VISAO_E_UX.md` | Ainda descreve a navegação antiga das "5 Perguntas" (`Hoje / Agenda / Tarefas / Planos / Dinheiro`) e `PlansScreen.kt` (substituída pelo NEXUS 2.0). | Atualizar para refletir a navegação oficial NEXUS 2.0 (`Tarefas`, `Agenda`, `Início`, `Finanças [Pessoal \| Mercado]`, `Eventos`), Dock somente ícones, `✦ IA`, sino do Assistente de Rotina, páginas imersivas e governança Monochrome Tactile Glass. | Ao concluir `E5`/`E6` ou `E8` |
| `docs/02_MODELO_DE_DADOS.md` | Ainda diz **Room v8** (`DATABASE_VERSION = 8`) e lista incorretamente `market_quotes`, `market_history`, `market_watchlists`, `market_alerts`, `inbox_configs` e `update_logs` como se fossem tabelas Room. | Corrigir para **Room v9** (`MIGRATION_1_2..8_9`, campos `coverUri` e `coverTintMonochrome` em `EventEntity`), listar exatamente as **28 entidades reais** de `NexusDatabase.kt` e documentar separadamente os armazenamentos locais de Mercado, Inbox, `GeminiApiKeyStore` e `NexusVisualPreferencesStore`. | Ao concluir `E0` ou `E7` |
| `docs/03_REGRAS_DE_NEGOCIO.md` | Ainda não documenta as regras da janela do Kanban (14d), o fluxo do `GeminiSmartInputEngine` (preview obrigatório + fallback offline) nem a cópia mensal de Orçamentos. | Adicionar parágrafos concisos cobrindo a regra de janela do Kanban, invariantes do Smart Input com preview obrigatório e regra de cálculo/cópia de Orçamentos. | Ao concluir `E2`/`E5` |
| `docs/04_ESTADO_ATUAL_E_BUGS.md` | Desatualizado em `28/11/2026`: cita Room v8, 21 suítes / 170 `@Test`, `INT-01` e `INT-03`, e Roadmap antigo de 5 Perguntas/Smart Input não iniciado. | Atualizar para o save game real: Room v9, **24 suítes / 180+ `@Test`**, status real das frentes (`Lotes 1–4 Visual` vs `Etapas E0–E8` / `Lote 4 Modular`), e fechar `INT-01`/`INT-03` quando concluídos na `E7`. | Ao concluir cada etapa (`E0`..`E8`) |
| `docs/05_IDEIAS_E_BACKLOG.md` | Ainda lista Smart Input como "aguardando tela" e `PlansScreen` como "Em planejamento". | Marcar Smart Input como "Implementado (Lote 3 NEXUS 2.0)", marcar `PlansScreen` como "Substituído pelo NEXUS 2.0" e manter apenas ideias futuras genuínas (Search Grounding, Termômetro de cartão, Sync P2P). | Ao concluir `E8` |
| `PASSAGEM_DE_BASTAO_NEXUS.md` | Chama o refinamento visual de "Lote 4" e joga a refatoração modular para "Lote 5 em diante", sem ainda apontar para o plano unificado `auditoria-ux/`. | Esclarecer explicitamente as frentes (**Frente C — Visual Lotes 1–4** vs **Plano Integrado `E0`–`E8` incluindo Frente D — Lote 4 Modular**) e manter a tabela viva de etapa atual / próximo passo exato a cada entrega. | Ao concluir cada etapa (`E0`..`E8`) |
| `NEXUS_2_MASTERPLAN.md` | Tabela dos 19 arquivos > 1.000 linhas tem contagens pré-Lote 4; seção de roadmap ainda anterior à auditoria UX. | Preservar como documento histórico de visão, adicionando apenas nota de status apontando para `auditoria-ux/03_PLANO_UNICO_IMPLEMENTACAO.md` ao encerrar a `E7`/`E8`. | Ao concluir `E7`/`E8` |
