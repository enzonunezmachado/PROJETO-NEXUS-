# Passagem de Bastão — Projeto NEXUS (Ponto Único de Entrada)

> **Data de Atualização:** `2026-12-02` · **Branch:** `main` · **Último Commit no `origin/main`:** `f8e4b8c` *(modificações locais: `E2` final + `E3` + `E4` + `E5` + `E6.1` + `E6.2` + `E7` + Update In-Place + Barra de Cotações aguardando commit/CI/MEmu)*
> **Progresso Acumulado:** **Etapas `E0`..`E7` (`E7`: `INT-01`/`INT-03` + Fatiamento Completo de `NexusViewModel`, `NexusRepository`, `AgendaEngine`, DAOs, Mercado, Backup/Merge e Ingestão Estruturada — ZERO arquivos >= 1.000L)** · Próxima etapa: **subir ao CI (`NEXUS Android Build`) / MEmu e iniciar `E8` (profiling em hardware real + sincronização documental final)**.

---

## 1. Estado Atual do Projeto

- **Stack:** Android nativo · Kotlin `2.1.0` · Jetpack Compose BOM `2024.12.01` · Material 3 · Room `2.6.1` (`DATABASE_VERSION = 9`, 28 entidades, `MIGRATION_1_2..8_9`) · Backup JSON v9 (retrocompatível v1..v9) · Coil `2.7.0` · 4 widgets Glance `1.1.1` (intocados).
- **CI & Testes:** Último push (`f8e4b8c`, Run `#46779104368`) ✅ verde; **25+ arquivos de teste unitário** passando. *(Ambiente local atual sem SDK/Gradle instalado: compilação e testes da `E7` aguardam execução no GitHub Actions após push.)*
- **Emulador MEmu:** `C:\Program Files\Microvirt\MEmu\adb.exe` (`127.0.0.1:21503`), com os 3 backups oficiais (`GABRIEL`, `HELENA`, `RICARDO`) em `/sdcard/Download/` e capas em `/data/user/0/com.nexus.app/files/event_covers/`.
- **Desambiguação de Frentes (não misturar):**
  - **Frente C — NEXUS 2.0 Visual + Plano Único UX (`E0`..`E8`):** `E0`..`E7` implementadas (`E2` final..`E7` locais); resta **`E8`**.
  - **Frente D — Lote 4 Modular (`NEXUS_2_MASTERPLAN.md` §5):** Concluída em `E7` (**0 arquivos `>= 1.000L`** em `app/src/main`, `INT-01` e `INT-03` resolvidos).
  - **Frente E — Otimização em Hardware Real:** Prevista na etapa `E8`.
- **Ferramentas locais em `.agents/` (fora do Git via `.git/info/exclude`):** 12 skills `Antigravity-UX-Skills`, skill `ui-ux-pro-max` (somente `--stack jetpack-compose`, `--domain ux`, `--domain chart` e `references/pro-rules.md`; **proibido** `--design-system`) e regra `.agents/rules/nexus-ux-guardrails.md`.

---

## 2. O Que Já Foi Executado Nesta Frente (`E0` → `E6.1`)

### 2.1 Etapas Concluídas e Validadas no CI (`E0`, `E1`, `E2` core)
- **`E0` (`76cb90a`):** `NexusFormComponents.kt` (`NexusFormSheet`, `NexusFilterBottomSheet`, `NexusDialog`, `NexusPrimaryButton`, `NexusSecondaryButton`, `NexusTextField`, `NexusSelectField`, `NexusSelectionDialog`, `NexusSnackbar` [`AUD-24`], `NexusSwitch` [`AUD-26`]); corrigidos `AUD-01`, `AUD-02` (Blocker), `AUD-03`, `AUD-19` e `AUD-21` (`1.025` linhas mortas removidas).
- **Ambient Glow + Controles (`6982058`):** `EventAmbientGlowExtractor` + `NexusAmbientBackgroundLayer` difusos em `#050505` (saturação `<= 0.72f`, zero borda neon) + presets/sliders globais e `CoverFraming.glowBoost` por capa.
- **`E1` (`2d8bf43`):** Agenda fatiada em `ui/screens/agenda/` (`AgendaScreen`, `AgendaOccurrenceCards`, `AgendaWeekAndMonthViews`, `AgendaFilterSheet`); `AgendaKindBadge` unificado em `32dp` (`AUD-06`), estados vazios com `padding(bottom = 116.dp)` (`AUD-07`) e hitboxes `48dp` (`AUD-19`).
- **`E2` core (`f8e4b8c`):** Separação de visões/filtros em `TasksAndProjectsScreen` (`AUD-09`), Kanban operacional com janela 14d em `Concluída` e `Cancelada` oculta por padrão (`AUD-08`), `NexusGlassPill` em `KanbanTaskCard` e limpeza de `TaskFullDetailScreen` (`AUD-11`).

### 2.2 Alterações Locais Aplicadas Agora (`E2` final..`E7` + Update In-Place + Barra de Cotações — Aguardando Commit/CI/MEmu)
0. **`E7` — Lote 4 Modular (Dados, Domínio e `NexusViewModel`) + `INT-01`/`INT-03` *(concluído agora — ZERO arquivos `>= 1.000L` em `app/src/main`)*:**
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

---

## 3. Próximas Etapas do Plano Único (`E8`)

Executar **uma etapa por vez**, sempre com CI verde + validação no MEmu + `/ux-review`:

1. ~~**`E0`..`E6` — Fundação, Telas Core, Auditoria UX/Tema Claro e Fatiamento Completo da UI `< 600L`**~~ ✅ *Concluídas (`E2` final..`E6.2` locais aguardando CI/MEmu)*
2. ~~**`E7` — Lote 4 Modular (Camada de Dados, Domínio e `NexusViewModel`) + `INT-01`/`INT-03`**~~ ✅ *Concluída localmente (0 arquivos `>= 1.000L` em `app/src/main`; aguardando compilação/JUnit no CI `NEXUS Android Build`)*
3. **`E8` — Frente E (Hardware Real) e Sincronização Documental Final *(PRÓXIMA ETAPA)*:** profiling em aparelho físico + atualização autorizada de `docs/01..05`.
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
  1. Fazer staging seletivo das alterações locais (`E2`..`E7` + Update In-Place + `MarketPulseStrip`), push para validar no GitHub Actions (`NEXUS Android Build`: `:app:compileDebugKotlin`, `:app:testDebugUnitTest` e APK com `versionCode >= 100`) e testar no MEmu/aparelho.
  2. Iniciar **`E8`** — profiling em hardware real e sincronização documental final (`docs/01..05`).
