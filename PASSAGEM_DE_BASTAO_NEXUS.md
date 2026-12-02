# Passagem de Bastão — Projeto NEXUS (Ponto Único de Entrada)

> **Data de Atualização:** `2026-12-01` · **Branch:** `main` · **Último Commit no `origin/main`:** `f8e4b8c` *(modificações locais: `E2` final + `E3` + `E4` + `E5` + Update In-Place + Barra de Cotações aguardando commit/CI/MEmu)*
> **Progresso Acumulado:** **Etapas `E0`..`E5` + Update In-Place + `MarketPulseStrip`** · Próxima etapa: **subir esta build ao CI/MEmu e seguir para `E6` — Home, Eventos, `MoreScreen`, Tema Claro e UI Final**.

---

## 1. Estado Atual do Projeto

- **Stack:** Android nativo · Kotlin `2.1.0` · Jetpack Compose BOM `2024.12.01` · Material 3 · Room `2.6.1` (`DATABASE_VERSION = 9`, 28 entidades, `MIGRATION_1_2..8_9`) · Backup JSON v9 (retrocompatível v1..v9) · Coil `2.7.0` · 4 widgets Glance `1.1.1` (intocados).
- **CI & Testes:** Último push (`f8e4b8c`, Run `#46779104368`) ✅ verde; **25+ arquivos de teste unitário** passando. *(Ambiente local atual sem SDK/Gradle instalado: compilação e testes rodam no GitHub Actions após push.)*
- **Emulador MEmu:** `C:\Program Files\Microvirt\MEmu\adb.exe` (`127.0.0.1:21503`), com os 3 backups oficiais (`GABRIEL`, `HELENA`, `RICARDO`) em `/sdcard/Download/` e capas em `/data/user/0/com.nexus.app/files/event_covers/`.
- **Desambiguação de Frentes (não misturar):**
  - **Frente C — NEXUS 2.0 Visual + Plano Único UX (`E0`..`E8`):** `E0`..`E5` implementadas (`E2` final..`E5` locais); etapas **`E6` a `E8`** na fila sequencial.
  - **Frente D — Lote 4 Modular (`NEXUS_2_MASTERPLAN.md` §5):** Integrada em `E1`..`E7` (fatiamento progressivo dos arquivos > 1.000 linhas, `INT-01` e `INT-03`).
  - **Frente E — Otimização em Hardware Real:** Prevista na etapa `E8`.
- **Ferramentas locais em `.agents/` (fora do Git via `.git/info/exclude`):** 12 skills `Antigravity-UX-Skills`, skill `ui-ux-pro-max` (somente `--stack jetpack-compose`, `--domain ux`, `--domain chart` e `references/pro-rules.md`; **proibido** `--design-system`) e regra `.agents/rules/nexus-ux-guardrails.md`.

---

## 2. O Que Já Foi Executado Nesta Frente (`E0` → `E4`)

### 2.1 Etapas Concluídas e Validadas no CI (`E0`, `E1`, `E2` core)
- **`E0` (`76cb90a`):** Criado `NexusFormComponents.kt` (`NexusFormSheet`, `NexusFilterBottomSheet`, `NexusDialog`, `NexusPrimaryButton`, `NexusSecondaryButton`, `NexusTextField`, `NexusSelectField`, `NexusSelectionDialog`, `NexusSnackbar` [`AUD-24`], `NexusSwitch` [`AUD-26`]); corrigidos `AUD-01`, `AUD-02` (Blocker), `AUD-03`, `AUD-19` e `AUD-21` (`1.025` linhas mortas removidas).
- **Ambient Glow + Controles (`6982058`):** `EventAmbientGlowExtractor` + `NexusAmbientBackgroundLayer` difusos em `#050505` (saturação `<= 0.72f`, zero borda neon) + presets/sliders globais e `CoverFraming.glowBoost` por capa. *(Micro-ajuste opcional de fade superior na `LazyColumn` de `EventsScreen` previsto para `E6`.)*
- **`E1` (`2d8bf43`):** Agenda fatiada em `ui/screens/agenda/` (`AgendaScreen`, `AgendaOccurrenceCards`, `AgendaWeekAndMonthViews`, `AgendaFilterSheet`); `AgendaKindBadge` unificado em `32dp` (`AUD-06`), estados vazios com `padding(bottom = 116.dp)` (`AUD-07`) e hitboxes `48dp` (`AUD-19`).
- **`E2` core (`f8e4b8c`):** Separação de visões/filtros em `TasksAndProjectsScreen` (`AUD-09`), Kanban operacional com janela 14d em `Concluída` e `Cancelada` oculta por padrão (`AUD-08`), `NexusGlassPill` em `KanbanTaskCard` e limpeza de `TaskFullDetailScreen` (`AUD-11`).

### 2.2 Alterações Locais Aplicadas Agora (`E2` final + `E3` + `E4` + `E5` + Update In-Place + Barra de Cotações — Aguardando Commit/CI/MEmu)
1. **`E5` — Finanças (`ui/screens/finance/` [11 arquivos `105L..467L`], `ui/screens/finance/editors/` [6 arquivos `236L..536L`], `FinanceRules.kt`, `NexusRepository.kt`, `NexusViewModel.kt`, `NexusStage3FinanceUnitTests.kt`, `MoreSettingsBackupDiagnosticsScreens.kt`, `MainActivity.kt`):**
   - Consolidação para 3 sub-abas (`Resumo | Lançamentos | Controle`): `Fixos & Parcelas` integrado em `Lançamentos` (`NexusGlassSegmentedControl`), `Cartões e Faturas` expansível (3 itens preview + toggles, edição explícita `48dp` e estado vazio compacto) + `Orçamentos` + `Metas` + `Empréstimos` em `Controle`, e `auditHistory` movido para `DiagnosticsScreen`.
   - Orçamentos editáveis ao tocar no card (`BudgetEditorDialog` pré-preenchido), legenda explícita de critério (`pagas + previstas`) e botão `"Copiar orçamentos do mês anterior"` (`FinanceRules.buildCopiedBudgetsForMonth` + teste unitário em `NexusStage3FinanceUnitTests`).
   - Editores financeiros migrados para `NexusFormSheet`/`NexusTextField`/`NexusSelectField`/`NexusSelectionDialog` com guarda `confirmValueChange` de rascunho; zero `SegmentedButton` (`AUD-23`), zero `DropdownMenu`/`OutlinedButton` em Finanças; monolitos antigos `FinanceScreen.kt` e `FinanceEditors.kt` removidos (`todos < 600L`).
2. **`E4` — Mercado (`ui/screens/market/{MarketScreen.kt, MarketAssetRows.kt, MarketAssetDetailScreen.kt}`, `MarketPresentation*.kt`, `MarketAlertSheetsAndCards.kt`, `MarketHistoryChart.kt`):**
   - Acesso em 1 toque (`Resumo | Acompanhamento | Alertas | Moedas | Criptomoedas | Índices | Ações`), `Destaques` com `Sparkline` (`SPX_CODE`) sem duplicar `Acompanhamento`, catálogo limpo de 2 linhas, hitbox `48dp` na estrela, zero `FilterChip`, e `MarketAlertEditorSheet` em `NexusFormSheet`.
3. **Cabeçalho Home (Dot Matrix + Citação) + Barra de Cotações + Update In-Place + `E2` final + `E3`:**
   - `NexusHalftoneSphere` com `isReducedMotionEnabled()` (`AUD-20`), gradiente radial focal no canto superior direito (`#FFFFFF` ~70% → cinza suave 15%→0%) e `InlineHeaderQuoteText` fluido com máscara radial de dissipação em `#000000`, `text-shadow` difuso e cor `#C5CAD0` light itálico (`HomeScreen.kt`, `NexusGlassDesignSystem.kt`).
   - `MarketPulseStrip` fino (`1` linha, `basicMarquee` ou centralizado, favoritos, toque longo → config), keystore debug compartilhado + `versionCode = 100 + GITHUB_RUN_NUMBER`, `ProjectEditorSheet`, `PlanningGoalsScreen` em `ui/screens/planning/` e `GeminiSmartInputSheet` limpa.

---

## 3. Próximas Etapas do Plano Único (`E6` → `E8`)

Executar **uma etapa por vez**, sempre com CI verde + validação no MEmu + `/ux-review`:

1. ~~**`E0`..`E2` — Fundação, Agenda, Tarefas/Kanban e `ProjectEditorSheet`**~~ ✅ *Concluídas (`E2` final local aguardando CI)*
2. **`E3`, `E4` & `E5` — Objetivos/IA, Mercado Fatiado e Finanças Fatiado (`< 600L`):** ✅ *Implementadas localmente; validar build/testes no CI + MEmu.*
3. **`E6` — Home, Eventos, `MoreScreen`, Tema Claro e UI Final *(PRÓXIMA ETAPA)*:** deduplicar `Próximo compromisso` × `Compromissos de hoje` (`AUD-25`), corrigir dock de `EventFullDetailScreen` em Tema Claro (`AUD-18`), fade superior da `LazyColumn` em `EventsScreen`, agrupar `MoreScreen` (`AUD-16`), modernizar `EntityEditors` e concluir fatiamento de UI *(item `AUD-20` na `NexusHalftoneSphere` já aplicado)*.
4. **`E7` — Lote 4 Modular (Camada de Dados) + `INT-01`/`INT-03`:** fatiar sem mudar comportamento `NexusDaos`, `MarketQuote/HistoryRemoteDataSource`, `BackupManager`, `BackupMergeEngine`, `StructuredInputProcessor`, `NexusRepository` e `NexusViewModel`, 1 arquivo por sub-lote com CI verde.
5. **`E8` — Frente E (Hardware Real) e Sincronização Documental Final:** profiling em aparelho físico + atualização autorizada de `docs/01..05`.

---

## 4. Decisões de Identidade Visual e Engenharia (Obrigatório Respeitar)

- **Identidade protegida:** **Monochrome Tactile Glass + Halftone Orbit** sobre preto OLED (`#050505`), com paridade em `LightPalette` (`NexusTheme.kt`) e **Wordmark `N-1` intocada** (`NexusComponents.kt`).
- **Ambient Glow atmosférico (nunca contorno neon):** difusão ampla no background (`NexusAmbientBackgroundLayer` + campos radiais largos), saturação `<= 0.72f`, sem anéis/bordas brilhantes ao redor dos cards.
- **Zero vazamento Material 3 default:** proibido `FilterChip` ou `SegmentedButton` roxo-lavanda, `AlertDialog` estreito para formulários, `Slider`/`Switch` roxo padrão (usar `NexusSwitch` e `SliderDefaults.colors` com `palette.highlight`) ou Snackbar branco sólido sobre OLED.
- **Ordem de modifiers em containers responsivos:** sempre declarar `.widthIn(max = ...)` **antes** de `.fillMaxWidth()` em diálogos, sheets e snackbars para não esticar em paisagem (`1280×720`).
- **Integridade intocável:** não alterar os 4 widgets Glance, não quebrar Room v9 / migrações explícitas / Backup JSON v1..v9, não criar novos arquivos dentro de `docs/` (`docs/README.md`).

---

## 5. Decisões de Produto Confirmadas (`E4` & `E5`)

1. ~~**Finanças (`E5` — confirmada e implementada):**~~ ✅ Sub-abas de `Pessoal` consolidadas em `3` (`Resumo | Lançamentos | Controle`), Cartões integrados, `auditHistory` movido para Diagnósticos. *(100% das tabelas Room e backups preservados.)*
2. ~~**Orçamentos (`E5` — confirmada e implementada):**~~ ✅ Card editável ao tocar (`BudgetEditorDialog`) + critério explícito + botão `"Copiar orçamentos do mês anterior"`.
3. ~~**Mercado (`E4`):**~~ ✅ *Aplicado localmente (eliminação da repetição `Destaques` × `Acompanhamento`, filtros `Acompanhamento`/`Alertas` em 1 toque e fatiamento em `ui/screens/market/`).*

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
  1. Fazer staging seletivo das alterações locais (`E2`..`E5` + Update In-Place + `MarketPulseStrip`) e push para validar o CI (`versionCode >= 100` + `NexusStage3FinanceUnitTests`) e testar Mercado, Barra de Cotações e Finanças no MEmu/aparelho.
  2. Executar **`E6` — Home, Eventos, `MoreScreen`, Tema Claro e UI Final** (`HomeScreen`, `EventsScreen`, `EventFullDetailScreen`, `NexusHalftoneSphere`, `MoreScreen`, `EntityEditors`).
