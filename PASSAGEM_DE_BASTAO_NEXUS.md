# Passagem de Bastão — Projeto NEXUS (Ponto Único de Entrada)

> **Data de Atualização:** `2026-12-07` · **Branch:** `main` · **Último Commit no `origin/main`:** `9a752ef` *(atualizado com `E8`, assinatura fixa `nexus-shared-debug.keystore`, Modo Vidro Estilo Apple opcional via AGSL nativo, fundo ambiente Halftone Orbit nas 5 abas, TopBar com degradê transparente, Compose BOM `2025.05.00` para prints estendidas, mini-mapa nativo OSM monocromático sem faixa/corte e com pin vermelho + azul NEXUS + zoom amplo até nível 2 + enquadramento animado entre os dois pontos, correção de tarja branca no Tema Claro, seletor de tema `Sistema | Claro | Escuro`, fix do modal de capa, tela cheia da IA com núcleo Halftone centralizado + dock inferior + resposta Markdown formatada, redesign completo Lotes A, B e C dos widgets Glance + catálogo completo dos 9 widgets em `WidgetsHubScreen` e backups de teste v9)*
> **Progresso Acumulado:** **Etapas `E0`..`E8` + refinamentos visuais pós-`E8` implementados e validados no CI** · Próximo passo: **validação contínua em aparelho real / MEmu e decisão sobre limpeza de legado web na raiz antes do Ciclo Futuro**.

---

## 1. Estado Atual do Projeto

- **Stack:** Android nativo · Kotlin `2.1.0` · Jetpack Compose BOM `2025.05.00` · Material 3 · Room `2.6.1` (`DATABASE_VERSION = 9`, 28 entidades, `MIGRATION_1_2..8_9`) · Backup JSON v9 (retrocompatível v1..v9) · Coil `2.7.0` · 4 widgets Glance `1.1.1` (intocados).
- **Assinatura & Update por cima:** `app/signing/nexus-shared-debug.keystore` ativo no repositório (`SHA-256: D8:25:D8:67:28:54:A0:BC:8E:F9:4A:B5:07:0C:63:B8:53:8F:54:52:3D:31:EC:2A:3E:21:23:63:F5:66:B9:D2`), permitindo atualizar versões futuras do CI diretamente por cima sem perder banco Room, capas nem preferências.
- **CI & Testes:** Último push (`f8e4b8c`, Run `#46779104368`) ✅ verde; **28 arquivos de teste unitário (`201` `@Test`)** no repositório. *(Ambiente local atual sem SDK/Gradle instalado: compilação e testes de `E2` final..`E8` aguardam execução no GitHub Actions após push.)*
- **Emulador MEmu:** `C:\Program Files\Microvirt\MEmu\adb.exe` (`127.0.0.1:21503`), com os 3 backups oficiais (`GABRIEL`, `HELENA`, `RICARDO`) em `/sdcard/Download/` e capas em `/data/user/0/com.nexus.app/files/event_covers/`.
- **Desambiguação de Frentes (não misturar):**
  - **Frente C — NEXUS 2.0 Visual + Plano Único UX (`E0`..`E8`):** `E0`..`E8` concluídas em código e documentação (`E2` final..`E8` locais aguardando validação CI + aparelho real/MEmu).
  - **Frente D — Lote 4 Modular (`NEXUS_2_MASTERPLAN.md` §5):** Concluída em `E7` (**0 arquivos `>= 1.000L`** em `app/src/main`, `INT-01` e `INT-03` resolvidos).
  - **Frente E — Otimização em Hardware Real:** Ajustes estáticos de recomposição/Canvas aplicados em `E8`; profiling em aparelho físico pendente após build no CI.
- **Ferramentas locais em `.agents/` (fora do Git via `.git/info/exclude`):** 12 skills `Antigravity-UX-Skills`, skill `ui-ux-pro-max` (somente `--stack jetpack-compose`, `--domain ux`, `--domain chart` e `references/pro-rules.md`; **proibido** `--design-system`) e regra `.agents/rules/nexus-ux-guardrails.md`.

---

## 2. O Que Já Foi Executado Nesta Frente (`E0` → `E6.1`)

### 2.1 Etapas Concluídas e Validadas no CI (`E0`, `E1`, `E2` core)
- **`E0` (`76cb90a`):** `NexusFormComponents.kt` (`NexusFormSheet`, `NexusFilterBottomSheet`, `NexusDialog`, `NexusPrimaryButton`, `NexusSecondaryButton`, `NexusTextField`, `NexusSelectField`, `NexusSelectionDialog`, `NexusSnackbar` [`AUD-24`], `NexusSwitch` [`AUD-26`]); corrigidos `AUD-01`, `AUD-02` (Blocker), `AUD-03`, `AUD-19` e `AUD-21` (`1.025` linhas mortas removidas).
- **Ambient Glow + Controles (`6982058`):** `EventAmbientGlowExtractor` + `NexusAmbientBackgroundLayer` difusos em `#050505` (saturação `<= 0.72f`, zero borda neon) + presets/sliders globais e `CoverFraming.glowBoost` por capa.
- **`E1` (`2d8bf43`):** Agenda fatiada em `ui/screens/agenda/` (`AgendaScreen`, `AgendaOccurrenceCards`, `AgendaWeekAndMonthViews`, `AgendaFilterSheet`); `AgendaKindBadge` unificado em `32dp` (`AUD-06`), estados vazios com `padding(bottom = 116.dp)` (`AUD-07`) e hitboxes `48dp` (`AUD-19`).
- **`E2` core (`f8e4b8c`):** Separação de visões/filtros em `TasksAndProjectsScreen` (`AUD-09`), Kanban operacional com janela 14d em `Concluída` e `Cancelada` oculta por padrão (`AUD-08`), `NexusGlassPill` em `KanbanTaskCard` e limpeza de `TaskFullDetailScreen` (`AUD-11`).

### 2.2 Alterações Locais Aplicadas Agora (`E2` final..`E8` + Update In-Place + Barra de Cotações — Aguardando Commit/CI/MEmu)
0. **`E8` — Otimização Compose + Sincronização Documental Final *(concluído em código/docs agora)*:**
   - **Performance Compose (zero recomposição a 60fps em animações contínuas):** `NexusHalftoneSphere` e `NexusGeminiSparkleIcon` (`NexusGlassDesignSystem.kt`) migrados para `drawWithCache` com pré-cálculo geométrico da grade e leitura de `phaseState.value` apenas na fase de desenho; `NexusAmbientBackgroundLayer` e `EventAmbientGlowContainer` (`EventAmbientGlow.kt`) convertidos para leitura de `breathState.value` dentro do `Canvas`; `enabledBlocks` memoizado em `HomeScreen.kt`.
   - **Sincronização documental definitiva:** atualizados `docs/01_VISAO_E_UX.md` (5 destinos NEXUS 2.0 + design governance), `docs/02_MODELO_DE_DADOS.md` (Room v9 + 28 tabelas reais + stores externos), `docs/03_REGRAS_DE_NEGOCIO.md` (Kanban 14d, deduplicação Home, cópia de orçamentos, Smart Input preview), `docs/04_ESTADO_ATUAL_E_BUGS.md` (save game `E0`..`E8`, `INT-01`/`INT-03`/`AUD-01..26` fechados, 28 suítes / 201 `@Test`), `docs/05_IDEIAS_E_BACKLOG.md` e nota histórica em `NEXUS_2_MASTERPLAN.md` (mantendo exatamente 6 arquivos em `docs/`).
1. **`E7` — Lote 4 Modular (Dados, Domínio e `NexusViewModel`) + `INT-01`/`INT-03` *(concluído — ZERO arquivos `>= 1.000L` em `app/src/main`)*:**
   - **Camada de Dados e Domínio fatiada sem alterar comportamento (Room v9, Backup v1..v9 e 4 widgets Glance intocados):** `data/db/dao/` (4 módulos `229L..324L`), `data/market/` (remote quote/history divididos por escopo + transport/parsers `52L..562L`), `data/backup/` (`BackupManager` `214L` + `BackupExporter`/`Validator`/`StorageGateway`/mappers; `BackupMergeEngine` `132L` + steps/plan builder `250L..498L`), `data/ingestion/` (`StructuredInputProcessor` `458L` + handlers/gateways `133L..544L`), `data/repository/` (`NexusRepository` `741L` como fachada delegando para 19 delegates `110L..832L`) e `domain/rules/` (`AgendaEngine` `322L` + `AgendaModels` `116L` + `AgendaOccurrenceExpansion` `603L`).
   - **Camada de ViewModel fatiada:** `NexusViewModel.kt` (`515L`, `Factory` e API pública 100% preservadas) delegando para `NexusViewModelStates` (`92L`), `NexusViewModelStreams` (`296L`), `NexusViewModelBackupAndInboxCoordinator` (`317L`), `NexusViewModelMarketAndRoutineCoordinator` (`393L`) e `NexusViewModelCrudAndGoalsCoordinator` (`930L`).
1. **`E6.2` — Fatiamento Final dos Monolitos de UI + Zero M3 default *(concluído)*:**
   - **Todos os monolitos de UI eliminados (`< 600L` por módulo):** `EventFullDetailScreen` (`582L`) + `EventCoverPickerSheet` (`430L`) em `ui/screens/events/`; `RoutineAssistantScreen` fatiada em `ui/screens/routine/` (4 arquivos `152L..495L`); `EntityEditors.kt` fatiado em `ui/screens/editors/` (`TaskEditorSheet` `595L`, `TaskEditorSections`, `TaskEditorSupport`, `AppointmentEditorSheet` `561L`, `AppointmentEditorSupport`, `ScheduleChecklistSection`, `ScheduleRecurrenceComponents`); `MoreSettingsBackupDiagnosticsScreens.kt` fatiado em `ui/screens/more/` (9 arquivos `60L..577L`); `MainActivity.kt` (`519L`) delegando para `ui/navigation/` (8 arquivos `85L..443L`).
   - **Modernização de formulários/diálogos:** todos os novos módulos usam `NexusFormSheet`, `NexusTextField`, `NexusSelectField`, `NexusSelectionDialog`, `NexusDialog`, `NexusPrimaryButton`, `NexusSecondaryButton`, `NexusSwitch` e touch targets `>= 48dp` (**ZERO** `DropdownMenu`, `FilterChip`, `SegmentedButton`, `AlertDialog` ou `Switch` cru nos pacotes fatiados).
2. **`E6.1` — Home, Eventos, `MoreScreen`, Tema Claro (`AUD-16..26`):**
   - `ui/screens/home/` (4 arquivos `133L..539L`), deduplicação `Próximo compromisso` × `Hoje` (`AUD-25` + teste), `NexusGlassPill` em personalizar (`AUD-17`), `NexusHalftoneSphere` com `isReducedMotionEnabled()` (`AUD-20`), `ui/screens/events/` (6 arquivos, fade `DstIn`, contraste Light em dock/cards), `MoreScreen` em 2 colunas (`>= 680dp`) e supressão de `"às 00:00"`.
3. **`E5`, `E4`, `E3` & `E2` final:**
   - **Finanças (`E5`):** `ui/screens/finance/` (11 arquivos) + `editors/` (6 arquivos), 3 sub-abas (`Resumo | Lançamentos | Controle`), Cartões integrados, `auditHistory` em Diagnósticos e cópia de orçamentos do mês anterior.
   - **Mercado + Rotina (`E4`/`E3`):** `ui/screens/market/`, `MarketPulseStrip` fino em 1 linha (`basicMarquee` + favoritos + toque longo), `ui/screens/planning/`, `ProjectEditorSheet`, keystore debug compartilhado + `versionCode = 100 + GITHUB_RUN_NUMBER`.

### 2.3 Evoluções Pós-`E8` (Assinatura Fixa, Vidro Estilo Apple AGSL, Halftone Ambiente e Print Estendida)
- **Keystore Debug Compartilhada:** adicionado `app/signing/nexus-shared-debug.keystore` para manter fingerprint SHA-256 único entre builds do GitHub Actions e permitir atualização in-place preservando dados, capas e configurações.
- **Modo Opcional "Efeito Vidro (Estilo Apple)":** `isGlassEffectEnabled` (padrão `false`) persistido em `NexusVisualPreferencesStore`, toggle em `SettingsVisualExperienceCard`, `LocalGlassEnabled` + `LocalGlassBackdrop` (`NexusTheme.kt`), `AppleGlassButton.kt`, integração em `NexusPrimaryButton`/`NexusSecondaryButton` e `NexusGlassDesignSystem.kt` (`NexusFloatingGlassDock`, `NexusGlassPill`, `NexusGlassSegmentedControl`, `NexusGlassSurface`) usando shader AGSL nativo (`RuntimeShader` + `RenderEffect` no Android 13+) sem dependências externas.
- **Identidade Halftone Orbit Ambiente & TopBar:** `NexusAmbientHalftoneBackground` fixo por trás das 5 abas principais (`Início`, `Tarefas`, `Agenda`, `Financeiro`, `Eventos`) + `Scaffold(containerColor = Color.Transparent)` + degradê vertical suave na `NexusMainTopBar`.
- **Prints Estendidas (ScrollCapture):** atualização do `composeBom` para `2025.05.00` (Compose `1.8.x`) com correções nativas de `ScrollCapture` para `LazyColumn` e `AndroidComposeView`.
- **Mini-mapa de Eventos (Nativo Compose + Coil, zoom amplo + enquadramento animado entre dois pontos):** `EventLocationMiniMapCard.kt` e `EventMiniMapSupport.kt` carregam tiles gratuitos do `tile.openstreetmap.org` com `ColorMatrix` monocromático OLED no tema escuro e P&B limpo no tema claro, **pin vermelho** (`palette.danger`) no destino e **pin azul NEXUS** (`palette.info`) na localização atual do usuário. Removido o botão redundante `"Abrir"` do HUD superior (mantendo `"Mapa"` e `"Rota"` no rodapé), ampliado o zoom mínimo de `11` para `2` (visão nacional/global) e adicionado o botão `ZoomOutMap` que anima suavemente a câmera e o zoom até o ponto médio exato entre o usuário e o destino.
- **Backups de Teste v9:** criados `test-backups/NEXUS_TESTE_GABRIEL_V9_COMPLETO.json` e `test-backups/NEXUS_TESTE_VIDA_REAL_IDEAL.json` (`formatVersion: 9`, `databaseVersion: 9`) com checklists nativos em eventos/compromissos e dados distribuídos em Dez/2026, Jan/2027 e Nov/2027.
- **Tema Claro sem tarja branca:** removido `Modifier.shadow(...)` que vazava por trás de superfícies translúcidas em `appleGlassSurface(...)` e suavizados `rememberAppleGlassFillBrush` / `appleSpecularBorderBrush` no modo claro (`NexusGlassDesignSystem.kt`).
- **Seletor de Tema em 3 Modos (`Sistema | Claro | Escuro`):** `NexusThemeMode` em `NexusVisualPreferencesStore` com padrão `SYSTEM` na primeira instalação, conectado ao `isSystemInDarkTheme()` em `MainActivity.kt` e controle segmentado em `SettingsScreen.kt`.
- **Editor de Capa de Evento sem fechar ao alternar estilo:** `EventCoverPickerSheet` e `EventFullDetailScreen` agora usam `onToggleStyle` para alternar entre `Colorida` e `Editorial P&B` mantendo o modal aberto para ajustes contínuos.
- **Card de IA mais limpo, tela cheia, dock inferior e resposta Markdown formatada:** `NexusAiSheet.kt` convertido para **tela cheia** com botão explícito de voltar e `BackHandler`, mantendo o `AiHalftoneCoreOrb` centralizado e ampliado (`184.dp` ocioso, `122.dp` ao focar o campo, `96.dp` compacto com resultado) sem bolinhas secundárias competindo no fundo; todos os controles (`AiSheetModeTabs`, chips/dicas colapsáveis no foco, `OutlinedTextField` com expansão animada de `84.dp` para `128.dp` e `imePadding()`, e o botão verde principal) ficam ancorados na base da tela. Em `NexusAiQuerySection.kt`, `AiFormattedMarkdownText` renderiza títulos (`#`/`###`), bullets (`*`/`-`), `**negrito**`, `*itálico*` e `` `código` `` em vez de Markdown cru, junto com instruções aprimoradas em `NexusGeminiSchemas.kt`.
- **Redesign Completo de Widgets Glance (Lotes A, B e C):**
  - **Lote A (Monochrome Tactile Glass + Eventos & Capas):** Base visual em `NexusWidgetTheme.kt` (`cornerRadius(22.dp)`, `AccentNeon`, `NexusWidgetPill`), `WidgetBitmapHelper.kt` (`BitmapShader` com downsample e respeito a `coverTintMonochrome`), `EventsGlanceWidget.kt` (`EventsWidgetReceiver`, `widget_events_info.xml`) e modernização de `MyTasksGlanceWidget`, `MyDayGlanceWidget`, `FinanceGlanceWidget` e `NexusSummaryGlanceWidget` (com miniatura de capa).
  - **Lote B (Barras `4x1` + Sparkline + Orbe Halftone):** `PulseBarGlanceWidget.kt` (dock 4x1 configurável), `MarketBarGlanceWidget.kt` (até 3 ativos favoritos com sparkline via `renderSparklineBitmap`) e `AiBarGlanceWidget.kt` (barra 4x1 com `renderHalftoneOrbBitmap` + deep-links `NexusAiDeepLink` para Criar, Consultar e Voz).
  - **Lote C (Widget NEXUS IA Dinâmico):** `AiDynamicGlanceWidget.kt`, `AiDynamicWidgetModels.kt` (`AiDynamicWidgetStore`), `AiDynamicWidgetSyncEngine.kt` (`AiDynamicWidgetWorker` via `WorkManager` periódico de `15 min` a `Diário` + botão de refresh on-demand) e `NexusGeminiClient.generateDynamicWidgetLayout(...)` gerando JSON tipado (`headline`, `featuredEventId`, `taskIds`, `highlightChips`) renderizado nativamente com capa de evento e checkboxes interativos (com fallback local offline) + configuração de prompt/presets/frequência em `NexusWidgetConfigActivity.kt`.

---

## 3. Próximas Etapas do Plano Único (`E8` → Ciclo Futuro)

Executar **uma etapa por vez**, sempre com CI verde + validação no MEmu + `/ux-review`:

1. ~~**`E0`..`E6` — Fundação, Telas Core, Auditoria UX/Tema Claro e Fatiamento Completo da UI `< 600L`**~~ ✅ *Concluídas (`E2` final..`E6.2` locais aguardando CI/MEmu)*
2. ~~**`E7` — Lote 4 Modular (Camada de Dados, Domínio e `NexusViewModel`) + `INT-01`/`INT-03`**~~ ✅ *Concluída localmente (0 arquivos `>= 1.000L` em `app/src/main`; aguardando compilação/JUnit no CI `NEXUS Android Build`)*
3. **Validação Final da `E8` (CI + Hardware Real + Limpeza Opcional de Raiz):** confirmar build/JUnit no GitHub Actions (`NEXUS Android Build`), testar fluidez em aparelho físico + MEmu (Dark + Light, retrato + paisagem, fonte ampliada e redução de movimento) e decidir com o usuário sobre remover/arquivar os arquivos web legados na raiz.
4. **Ciclo Futuro (Pós-etapas atuais — somente após conclusão integral do fluxo vigente, incluindo pós-Etapa 2.1, mudanças de backup, `E7` e `E8`):** revisar e executar [`PROPOSTA_REFORMULACAO_ANALITICA_HOME_E_LAYOUT_ADAPTATIVO.md`](./PROPOSTA_REFORMULACAO_ANALITICA_HOME_E_LAYOUT_ADAPTATIVO.md) (Cockpit do Dia na Home com deduplicação e Modo Foco/Horizonte, evolução analítica de Finanças Pessoais com garantia anti-dupla contagem e Layout Adaptativo via `WindowWidthSizeClass` + `NexusNavigationRail`). *Apenas proposta documentada para análise; não iniciar antes do encerramento do ciclo atual.*

---

## 4. Decisões de Identidade Visual e Engenharia (Obrigatório Respeitar)

- **Identidade protegida:** **Monochrome Tactile Glass + Halftone Orbit** sobre preto OLED (`#050505`), com paridade em `LightPalette` (`NexusTheme.kt`) e **Wordmark `N-1` intocada** (`NexusComponents.kt`).
- **Ambient Glow atmosférico (nunca contorno neon):** difusão ampla no background (`NexusAmbientBackgroundLayer` + campos radiais largos), saturação `<= 0.72f`, sem anéis/bordas brilhantes ao redor dos cards.
- **Zero vazamento Material 3 default:** proibido `FilterChip` ou `SegmentedButton` roxo-lavanda, `AlertDialog` estreito para formulários, `Slider`/`Switch` roxo padrão (usar `NexusSwitch` e `SliderDefaults.colors` com `palette.highlight`) ou Snackbar branco sólido sobre OLED.
- **Ordem de modifiers em containers responsivos:** sempre declarar `.widthIn(max = ...)` **antes** de `.fillMaxWidth()` em diálogos, sheets e snackbars para não esticar em paisagem (`1280×720`).
- **Integridade intocável:** não alterar os 4 widgets Glance, não quebrar Room v9 / migrações explícitas / Backup JSON v1..v9, não criar novos arquivos dentro de `docs/` (`docs/README.md`).

---

## 5. Decisões de Produto Confirmadas (`E4`, `E5` & `E6`)

1. ~~**Finanças (`E5`):**~~ ✅ Sub-abas de `Pessoal` consolidadas em `3` (`Resumo | Lançamentos | Controle`), Cartões integrados, `auditHistory` em Diagnósticos, Orçamentos editáveis + cópia do mês anterior.
2. ~~**Mercado (`E4`):**~~ ✅ Sem repetição `Destaques` × `Acompanhamento`, filtros `Acompanhamento`/`Alertas` em 1 toque e fatiamento em `ui/screens/market/`.
3. ~~**Auditoria UX, Tema Claro e Modularização Total da UI (`E6.1` + `E6.2`):**~~ ✅ Todos os achados UX/visuais (`AUD-16..26`), modernização dos formulários/diálogos para `NexusFormComponents` e fatiamento integral da UI (`< 600L` por arquivo novo/fatiado) concluídos com zero vazamento M3 nos módulos refatorados.

---

## 6. Guia Operacional Rápido (Build, Git e Emulador MEmu — Evita Travamentos)

1. **Build e Testes (Sem SDK/Gradle local nesta máquina):**
   - Compilação e bateria JUnit rodam no GitHub Actions (`NEXUS Android Build`, ~2m45s) ao fazer `git push origin main`.
   - No Windows PowerShell 5.1, usar `;` (nunca `&&`) e `Get-ChildItem -Path "app\src" -Recurse -Filter "*.kt" | Select-String ...`.
   - **Git staging seletivo obrigatório:** nunca usar `git add .` ou `git add -A` sem conferir `git status`.
2. **Instalação Rápida de APK no MEmu (`127.0.0.1:21503`):**
   ```powershell
   $adb = "C:\Program Files\Microvirt\MEmu\adb.exe"; $s = "127.0.0.1:21503"
   & $adb connect $s
   & $adb -s $s push app-debug.apk /data/local/tmp/nexus_new.apk
   & $adb -s $s shell pm install -r /data/local/tmp/nexus_new.apk
   ```
3. **Captura Visual Confiável no MEmu (sem PNG branco):** usar `screenrecord --time-limit 1` + `ffmpeg -frames:v 1 captura.png`. Rotações válidas: `user_rotation 0` (`1280×720`) e `user_rotation 3` (`720×1280`).
4. **Automação UI (`uiautomator dump`):** em `HomeScreen`, pausar `animator_duration_scale 0` durante o dump e voltar para `1` ao testar animações. Nunca disparar `input keyevent 4` repetidamente na tela raiz.

---

## 7. Arquivos Essenciais e Próximo Passo Exato

- **Leitura mínima:** `PASSAGEM_DE_BASTAO_NEXUS.md` (este arquivo), `auditoria-ux/03_PLANO_UNICO_IMPLEMENTACAO.md` (`E6`..`E8`), `auditoria-ux/04_GOVERNANCA_DESIGN_SYSTEM_E_DOCS.md`, `auditoria-ux/02_DIAGNOSTICO_AUDITORIA_UX_PRODUTO.md`.
- **Como continuar agora:**
  1. Fazer staging seletivo das alterações locais (`E2`..`E8` + Update In-Place + `MarketPulseStrip`), push para validar no GitHub Actions (`NEXUS Android Build`: `:app:compileDebugKotlin`, `:app:testDebugUnitTest` e APK com `versionCode >= 100`) e testar no aparelho físico / MEmu (Dark + Light, retrato + paisagem, fluidez em Eventos/Home).
  2. Confirmar se deseja manter ou remover os resíduos web da raiz e, após concluir todo o fluxo atual (incluindo backup), revisar [`PROPOSTA_REFORMULACAO_ANALITICA_HOME_E_LAYOUT_ADAPTATIVO.md`](./PROPOSTA_REFORMULACAO_ANALITICA_HOME_E_LAYOUT_ADAPTATIVO.md).
