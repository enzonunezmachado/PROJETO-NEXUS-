# Passagem de Bastão — Projeto NEXUS (Ponto Único de Entrada)

> **Data de Atualização:** `2026-12-01` · **Branch:** `main` · **Último Commit no `origin/main`:** `f8e4b8c` *(modificações locais de `E2` final + `E3` + atualização sobre versão anterior aguardando commit/CI/MEmu)*
> **Progresso Acumulado:** **Etapas `E0`..`E3` + Suporte a Update In-Place (APK sobre APK)** · Próxima etapa na fila: **subir esta build base ao CI, instalar (1ª troca de chave), e validar update direto na etapa `E4` — Mercado**.

---

## 1. Estado Atual do Projeto

- **Stack:** Android nativo · Kotlin `2.1.0` · Jetpack Compose BOM `2024.12.01` · Material 3 · Room `2.6.1` (`DATABASE_VERSION = 9`, 28 entidades, `MIGRATION_1_2..8_9`) · Backup JSON v9 (retrocompatível v1..v9) · Coil `2.7.0` · 4 widgets Glance `1.1.1` (intocados).
- **CI & Testes:** Último push (`f8e4b8c`, Run `#46779104368`) ✅ verde; **25+ arquivos de teste unitário** passando. *(Ambiente local atual sem SDK/Gradle instalado: compilação e testes rodam no GitHub Actions após push.)*
- **Emulador MEmu:** `C:\Program Files\Microvirt\MEmu\adb.exe` (`127.0.0.1:21503`), com os 3 backups oficiais (`GABRIEL`, `HELENA`, `RICARDO`) em `/sdcard/Download/` e capas em `/data/user/0/com.nexus.app/files/event_covers/`.
- **Desambiguação de Frentes (não misturar):**
  - **Frente C — NEXUS 2.0 Visual + Plano Único UX (`E0`..`E8`):** `E0`..`E3` implementadas; etapas **`E4` a `E8`** na fila sequencial.
  - **Frente D — Lote 4 Modular (`NEXUS_2_MASTERPLAN.md` §5):** Integrada em `E1`..`E7` (fatiamento progressivo dos arquivos > 1.000 linhas, `INT-01` e `INT-03`).
  - **Frente E — Otimização em Hardware Real:** Prevista na etapa `E8`.
- **Ferramentas locais em `.agents/` (fora do Git via `.git/info/exclude`):** 12 skills `Antigravity-UX-Skills`, skill `ui-ux-pro-max` (somente `--stack jetpack-compose`, `--domain ux`, `--domain chart` e `references/pro-rules.md`; **proibido** `--design-system`) e regra `.agents/rules/nexus-ux-guardrails.md`.

---

## 2. O Que Já Foi Executado Nesta Frente (`E0` → `E3`)

### 2.1 Etapas Concluídas e Validadas no CI (`E0`, `E1`, `E2` core)
- **`E0` (`76cb90a`):** Criado `NexusFormComponents.kt` (`NexusFormSheet`, `NexusFilterBottomSheet`, `NexusDialog`, `NexusPrimaryButton`, `NexusSecondaryButton`, `NexusTextField`, `NexusSelectField`, `NexusSelectionDialog`, `NexusSnackbar` [`AUD-24`], `NexusSwitch` [`AUD-26`]); corrigidos `AUD-01`, `AUD-02` (Blocker), `AUD-03`, `AUD-19` e `AUD-21` (`1.025` linhas mortas removidas).
- **Ambient Glow + Controles (`6982058`):** `EventAmbientGlowExtractor` + `NexusAmbientBackgroundLayer` difusos em `#050505` (saturação `<= 0.72f`, zero borda neon) + presets/sliders globais e `CoverFraming.glowBoost` por capa. *(Micro-ajuste opcional de fade superior na `LazyColumn` de `EventsScreen` previsto para `E6`.)*
- **`E1` (`2d8bf43`):** Agenda fatiada em `ui/screens/agenda/` (`AgendaScreen`, `AgendaOccurrenceCards`, `AgendaWeekAndMonthViews`, `AgendaFilterSheet`); `AgendaKindBadge` unificado em `32dp` (`AUD-06`), estados vazios com `padding(bottom = 116.dp)` (`AUD-07`) e hitboxes `48dp` (`AUD-19`).
- **`E2` core (`f8e4b8c`):** Separação de visões/filtros em `TasksAndProjectsScreen` (`AUD-09`), Kanban operacional com janela 14d em `Concluída` e `Cancelada` oculta por padrão (`AUD-08`), `NexusGlassPill` em `KanbanTaskCard` e limpeza de `TaskFullDetailScreen` (`AUD-11`).

### 2.2 Alterações Locais Aplicadas Agora (`E2` final + `E3` + Update In-Place — Aguardando Commit/CI/MEmu)
1. **Atualização In-Place Sem Desinstalar (`app/signing/nexus-shared-debug.keystore`, `app/build.gradle.kts`, `.github/workflows/android-build.yml`, `.gitignore`):**
   - Criado keystore Debug fixo compartilhado (`app/signing/nexus-shared-debug.keystore`, SHA-256 `F2:F1:...3F`, validade 30 anos) liberado no `.gitignore` (`!app/signing/nexus-shared-debug.keystore`) como fallback determinístico quando `NEXUS_DEBUG_KEYSTORE_*` não está configurado (eliminando certificados efêmeros do runner; `release` segue restrito a Secrets).
   - `resolveNexusVersionCode()` em `app/build.gradle.kts`: `versionCode` monotônico automático (`100 + GITHUB_RUN_NUMBER`, override via `NEXUS_VERSION_CODE`) superando `8` em toda build do CI; `android-build.yml` valida o fingerprint via `keytool` + `apksigner`. *Nota: a 1ª instalação desta build substitui a antiga de chave efêmera; a partir desta build base, atualizações seguintes instalam por cima preservando Room, `event_covers/` e `nexus_visual_prefs` (`MY_PACKAGE_REPLACED` já ativo no `NexusBootReceiver`).*
2. **Conclusão da `E2` (`ProjectEditorSheet`):** extraído para `ui/screens/editors/ProjectEditorSheet.kt` (`380L`), migrado para `NexusFormSheet`, `NexusTextField`, `FlowRow` de `NexusGlassPill`, `NexusGlassSegmentedControl`, `NexusSelectField`, diálogos de confirmação e hitboxes `>= 48dp`.
3. **`E3` — Objetivos, Cadastro Rápido Direto e `✦ IA` Limpa:**
   - **`QuickAddChooserSheet.kt` (`ui/screens/editors/QuickAddChooserSheet.kt`, `259L`):** subtítulo `"O que você deseja criar agora?"`, grade 2 colunas (`maxWidth >= 600.dp`) e 6º card `"Novo objetivo"` abrindo `ActiveEditor.PersonalGoalEditor(null)` no `MainActivity.kt` (`AUD-12`).
   - **Planejamento fatiado (`ui/screens/planning/`):** `PlanningGoalsScreen.kt` (`501L`), `GoalFullDetailScreen.kt` (`722L`) e `GoalAndMilestoneEditors.kt` (`745L`) substituem o legado de `1.582L`. Zero `AlertDialog` de formulário / `FilterChip` (`AUD-04`, `AUD-23`); `PersonalGoalCard` e projetos vinculados com célula-ícone `32dp` e barra `6.dp`; marcos com check circular `48dp`; `TaskRowCard` (`NexusComponents.kt`) com `trailingAction` para `LinkOff` interno. Imports atualizados em `HomeScreen.kt` e `MoreSettingsBackupDiagnosticsScreens.kt`.
   - **`GeminiSmartInputSheet.kt` (`AUD-13`):** `promptText` inicia vazio (`""`), exemplo no `placeholder`, `widthIn(max = 640.dp)`, `imePadding()`, `navigationBarsPadding()` e hitboxes `48dp` no preview.

---

## 3. Próximas Etapas do Plano Único (`E4` → `E8`)

Executar **uma etapa por vez**, sempre com CI verde + validação no MEmu + `/ux-review`:

1. ~~**`E0`..`E2` — Fundação, Agenda, Tarefas/Kanban e `ProjectEditorSheet`**~~ ✅ *Concluídas (`E2` final local aguardando CI)*
2. **`E3` — Objetivos, Cadastro Rápido e `✦ IA`:** ✅ *Código implementado localmente; validar build/testes no CI + MEmu (paisagem e retrato).*
3. **`E4` — Mercado *(PRÓXIMA ETAPA APÓS VALIDAR `E3`)*:** eliminar duplicação `Destaques` × `Acompanhamento` (`AUD-14` *(confirmar decisão #4 da Seção 5)*) e ticker/bolsa duplicado em `Ações`, promover `Acompanhamento`/`Alertas` nos filtros, modernizar `MarketAlertEditorSheet`, remover último `FilterChip` em `MarketHistoryChart` e fatiar `MarketScreen.kt`.
4. **`E5` — Finanças:** aplicar decisão aprovada de sub-abas/Cartões/Orçamentos (`AUD-15` *(confirmar decisões #1 e #2 da Seção 5)*), remover `SegmentedButton` roxo-lavanda em `RecurringRuleEditorSheet` (`AUD-23`), modernizar editores de `FinanceEditors.kt` e fatiar `FinanceScreen.kt` + `FinanceEditors.kt`.
5. **`E6` — Home, Eventos, `MoreScreen`, Tema Claro e UI Final:** corrigir contraste `HomeMarketPulseStrip` sob Halftone (`AUD-17`), deduplicar `Próximo compromisso` × `Compromissos de hoje` (`AUD-25`), corrigir dock de `EventFullDetailScreen` em Tema Claro (`AUD-18`), respeitar `isReducedMotionEnabled()` na `NexusHalftoneSphere` (`AUD-20`), suavizar recorte superior da `LazyColumn` em `EventsScreen`, agrupar `MoreScreen` (`AUD-16`), modernizar `Task`/`Appointment`/`EventEditorSheet` e concluir fatiamento de UI (`EntityEditors`, `EventsScreen`, `HomeScreen`, `MoreSettings...`, `RoutineAssistantScreen`, `MainActivity`).
6. **`E7` — Lote 4 Modular (Camada de Dados) + `INT-01`/`INT-03`:** fatiar sem mudar comportamento `NexusDaos`, `MarketQuote/HistoryRemoteDataSource`, `BackupManager`, `BackupMergeEngine`, `StructuredInputProcessor`, `NexusRepository` e `NexusViewModel`, 1 arquivo por sub-lote com CI verde.
7. **`E8` — Frente E (Hardware Real) e Sincronização Documental Final:** profiling em aparelho físico + atualização autorizada de `docs/01..05`.

---

## 4. Decisões de Identidade Visual e Engenharia (Obrigatório Respeitar)

- **Identidade protegida:** **Monochrome Tactile Glass + Halftone Orbit** sobre preto OLED (`#050505`), com paridade em `LightPalette` (`NexusTheme.kt`) e **Wordmark `N-1` intocada** (`NexusComponents.kt`).
- **Ambient Glow atmosférico (nunca contorno neon):** difusão ampla no background (`NexusAmbientBackgroundLayer` + campos radiais largos), saturação `<= 0.72f`, sem anéis/bordas brilhantes ao redor dos cards.
- **Zero vazamento Material 3 default:** proibido `FilterChip` ou `SegmentedButton` roxo-lavanda, `AlertDialog` estreito para formulários, `Slider`/`Switch` roxo padrão (usar `NexusSwitch` e `SliderDefaults.colors` com `palette.highlight`) ou Snackbar branco sólido sobre OLED.
- **Ordem de modifiers em containers responsivos:** sempre declarar `.widthIn(max = ...)` **antes** de `.fillMaxWidth()` em diálogos, sheets e snackbars para não esticar em paisagem (`1280×720`).
- **Integridade intocável:** não alterar os 4 widgets Glance, não quebrar Room v9 / migrações explícitas / Backup JSON v1..v9, não criar novos arquivos dentro de `docs/` (`docs/README.md`).

---

## 5. Pendências e Decisões que Aguardam Aprovação do Usuário

Antes de iniciar **`E4`** e **`E5`**, confirmar com o usuário estas propostas de Product Design (`auditoria-ux/02_DIAGNOSTICO_AUDITORIA_UX_PRODUTO.md` §4):

1. **Finanças (`E5` — proposta):** consolidar as 5 sub-abas de `Pessoal` em **3** (`Resumo | Lançamentos | Controle`), integrando Cartões como seção dedicada e movendo o log técnico `auditHistory` para Diagnósticos? *(Preserva 100% das tabelas Room e backups.)*
2. **Orçamentos (`E5` — proposta):** manter Orçamentos tornando o limite **editável** ao tocar no card + botão `"Copiar do mês anterior"`?
3. **Mercado (`E4` — proposta):** eliminar a repetição entre `Destaques` e `Acompanhamento` e promover `Acompanhamento` e `Alertas` a filtros de primeira classe?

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

- **Leitura mínima:** `PASSAGEM_DE_BASTAO_NEXUS.md` (este arquivo), `auditoria-ux/03_PLANO_UNICO_IMPLEMENTACAO.md` (`E4`..`E8`), `auditoria-ux/04_GOVERNANCA_DESIGN_SYSTEM_E_DOCS.md`, `auditoria-ux/02_DIAGNOSTICO_AUDITORIA_UX_PRODUTO.md`.
- **Como continuar agora:**
  1. Fazer staging seletivo (incluindo `app/signing/nexus-shared-debug.keystore`, `.gitignore`, `app/build.gradle.kts`, `.github/workflows/android-build.yml` + código de `E2`/`E3`) e push para gerar esta **build base** (`versionCode >= 100`).
  2. Instalar esta build no aparelho/MEmu (substituindo a build antiga de certificado efêmero) e validar `E3` + capas/ajustes de brilho. Na etapa **`E4`** (após confirmar proposta #3 de Mercado), testar instalar o novo APK diretamente **por cima** desta build sem desinstalar.
