# Passagem de Bastão — Projeto NEXUS (Ponto Único de Entrada)

> **Data de Atualização:** `2026-12-01` · **Branch:** `main` · **Último Commit no `origin/main`:** `f8e4b8c`
> **Progresso Acumulado:** **Etapas `E0`, `E1` e `E2` (core) concluídas** (`d19a884`..`f8e4b8c`, Run `#46779104368` ✅ verde em 4m14s). Pendência menor da `E2`: extrair e modernizar `ProjectEditorSheet` para `ui/screens/editors/ProjectEditorSheet.kt`.

---

## 1. Estado Atual do Projeto (Verificado no Código, CI e Emulador)

- **Stack:** Android nativo · Kotlin `2.1.0` · Jetpack Compose BOM `2024.12.01` · Material 3 · Room `2.6.1` (`DATABASE_VERSION = 9`, 28 entidades, `MIGRATION_1_2..8_9`) · Backup JSON v9 (retrocompatível v1..v9) · Coil `2.7.0` · 4 widgets Glance `1.1.1` (intocados).
- **CI & Testes:** GitHub Actions `NEXUS Android Build` (`Run #46768678462`, commit `6982058`) ✅ verde (`BUILD SUCCESSFUL in 2m 48s`), **25 arquivos de teste unitário** passando (`NexusE0ValidationAndFilterUnitTests.kt` + novos testes de extração atmosférica em `NexusVisualAndBackupTest.kt`).
- **Emulador MEmu:** `C:\Program Files\Microvirt\MEmu\adb.exe` (`127.0.0.1:21503`), APK de `6982058` instalado e rodando sem crashes, com os 3 backups oficiais (`GABRIEL`, `HELENA`, `RICARDO`) em `/sdcard/Download/` e capas de validação em `/data/user/0/com.nexus.app/files/event_covers/`.
- **Desambiguação de Frentes (não misturar):**
  - **Frente C — NEXUS 2.0 Visual + Plano Único UX (`E0`..`E8`):** `E0` concluída + ajuste de Ambient Glow/Intensidade concluído em `6982058`; etapas **`E1` a `E8`** prontas para execução sequencial.
  - **Frente D — Lote 4 Modular (`NEXUS_2_MASTERPLAN.md` §5):** Integrada nas etapas `E1`..`E7` (fatiamento progressivo dos arquivos > 1.000 linhas, `INT-01` e `INT-03`). Nota: `EntityDetailSheet.kt` (591L) e 3 cards mortos de `FinanceScreen.kt` (434L) já foram removidos na `E0`.
  - **Frente E — Otimização em Hardware Real:** Prevista na etapa `E8`.
- **Ferramentas locais em `.agents/` (fora do Git via `.git/info/exclude`):** 12 skills `Antigravity-UX-Skills`, skill `ui-ux-pro-max` (somente `--stack jetpack-compose`, `--domain ux`, `--domain chart` e `references/pro-rules.md`; **proibido** `--design-system`) e regra `.agents/rules/nexus-ux-guardrails.md`.

---

## 2. O Que Já Foi Executado Nesta Frente (e Contexto da Interrupção por Limite)

### 2.1 Etapa `E0` — Fundação Compartilhada, Segurança Destrutiva e Código Morto ✅ CONCLUÍDA (`76cb90a`)
- Criado `app/src/main/java/com/nexus/app/ui/components/NexusFormComponents.kt` com `NexusFormSheet`, `NexusFilterBottomSheet`, `NexusDialog`, `NexusPrimaryButton`, `NexusSecondaryButton`, `NexusTextField`, `NexusSelectField`, `NexusSelectionDialog`, `NexusSnackbar` (`AUD-24`) e `NexusSwitch` (`AUD-26`), todos com `.widthIn(max = ...)` antes de `.fillMaxWidth()` e paridade Dark/Light.
- Corrigidos **`AUD-02` (Blocker)** (`AgendaFilterBottomSheet` rolável em paisagem + categorias habilitadas quando `Tipo = Tudo`), **`AUD-01`** (`ConfirmDangerDialog` em todas as exclusões de 1 toque em Finanças, Cartões, Alertas de Mercado, Marcos e Categorias), **`AUD-03`** (`validateBrlAmountInput` inline sem zeramento silencioso em `DeclaredBalanceDialog`, `BudgetEditorDialog`, `FinancialGoalEditorDialog`, `LoanPaymentDialog`), **`AUD-19`** (hitboxes `>= 48dp`) e **`AUD-21`** (`1.025` linhas de código morto removidas).

### 2.2 Ambient Glow Difuso + Controles em Eventos, Capa e Configurações ✅ IMPLEMENTADO (`6982058`)
- **Histórico da interrupção:** Quando o usuário pediu para valorizar imagens escuras com pontos brilhantes (ex.: árvore de Natal dourada em fundo escuro) e permitir aumentar a intensidade, a etapa *"Integrar controles em Eventos, Capa e Configurações"* foi interrompida por limite de uso do modelo e reinício de tarefas em background. Uma versão intermediária (`1f9b6c4`) chegou a subir os controles, porém alterou indevidamente o efeito para faixas elípticas curtas (`22.dp`) presas às bordas dos cards com aspecto de contorno neon.
- **Correção consolidada em `6982058`:**
  1. **Image Glow (`EventAmbientGlowExtractor` em `EventAmbientGlow.kt`):** regiões espaciais amplas e sobrepostas ponderadas por energia luminosa (evitando que paredes/fundos escuros apaguem elementos centrais brilhantes como uma árvore dourada) + `calibrateAtmosphericTone` com saturação limitada (`<= 0.72f`) e brilho contido (`<= 0.84f`), eliminando qualquer aparência neon.
  2. **Ambient Glow (`NexusAmbientBackgroundLayer` + `EventAmbientGlowContainer` em `EventAmbientGlow.kt`):** camada atmosférica difusa integrada diretamente ao background `#050505` de `EventsScreen` combinada aos 3 campos radiais largos originais (`radius ~ 0.68w * reachScale`, `padding = 4.dp`), sem contorno de borda nos cards e sem emitir brilho em telas/cards sem imagem de capa ou no Tema Claro.
  3. **Intensity Control (`NexusVisualPreferences.kt`, `EventsScreen.kt`, `EventFullDetailScreen.kt`, `MoreSettingsBackupDiagnosticsScreens.kt`):**
     - Presets globais `Sutil (65%) | Médio (100%) | Forte (140%) | Intenso (185%)` sincronizados com slider contínuo (`40%–220%`) tanto no botão de iluminação (`Icons.Outlined.LightMode`) do cabeçalho de **Eventos** quanto em **Configurações → Experiência visual e Eventos**.
     - Controle individual por imagem (`Influência luminosa no ambiente: 0%–220%`, persistido em `CoverFraming.glowBoost`) com prévia ao vivo dentro do sheet **Capa do Evento** (`EventFullDetailScreen.kt`).
- **Refinamento visual opcional identificado na validação em emulador (`6982058`):**
  - Ao rolar a `LazyColumn` de `EventsScreen` para baixo, o limite superior do container rolável sob `NexusPageHeader` pode exibir uma transição horizontal sutil entre o campo radial do card rolado e o topo fixo. Se o usuário desejar lapidar esse detalhe antes ou junto da `E6`, basta aplicar uma máscara gradual de `alpha` nos primeiros `16.dp` superiores da `LazyColumn` (`graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)` + `drawWithContent` com `BlendMode.DstIn`) ou integrar o cabeçalho ao mesmo container rolável.
  - Caso queira completar capturas adicionais do `6982058` (topo da lista mostrando `Workshop Solda BGA`, `EventCoverPickerSheet` aberto e `Tema Claro`), o emulador já está pronto com os dados carregados.

---

## 3. Próximas Etapas do Plano Único (`E1` → `E8`)

Executar **uma etapa por vez**, sempre com CI verde + validação no MEmu + `/ux-review`:

1. ~~**`E0` — Fundação Compartilhada, Segurança Destrutiva e Código Morto**~~ ✅ *Concluída (`76cb90a`)*
2. ~~**`E1` — Agenda (Ícones `32dp`, Hitbox `48dp`, Padding `116.dp` e Fatiamento Modular)**~~ ✅ *Concluída (`2d8bf43`, Run `#46774393639`)*
3. **`E2` — Tarefas, Kanban e Projetos:** ✅ *Core concluído (`f8e4b8c`, Run `#46779104368`)* · **Pendência da `E2`:** extrair e modernizar `ProjectEditorSheet` direto de `EntityEditors.kt` para `ui/screens/editors/ProjectEditorSheet.kt`.
4. **`E3` — Objetivos, Cadastro Rápido e `✦ IA` *(PRÓXIMA ETAPA DA FILA PRINCIPAL)*:** migrar `PersonalGoalEditorDialog` (`AUD-04`, `AUD-23` roxo Material 3 [`040–041`, `216`]), `Novo marco` (`212`) e `Registrar evolução` (`210`) para `NexusFormSheet`; corrigir `QuickAddChooserSheet` (`AUD-12` [`066`]) para criar Objetivo diretamente + 2 colunas em telas largas; remover texto demo fixo de `GeminiSmartInputSheet` (`AUD-13` [`043`]); fatiar `PlanningGoalsScreen.kt`.
5. **`E4` — Mercado:** eliminar duplicação `Destaques` × `Acompanhamento` (`AUD-14` *(confirmar decisão #4 da Seção 5)*) e ticker/bolsa duplicado em `Ações` (`068`), promover `Acompanhamento`/`Alertas` nos filtros, modernizar `MarketAlertEditorSheet` e fatiar `MarketScreen.kt`.
6. **`E5` — Finanças:** aplicar decisão aprovada de sub-abas/Cartões/Orçamentos (`AUD-15` *(confirmar decisões #1 e #2 da Seção 5)*), remover `SegmentedButton` roxo-lavanda em `RecurringRuleEditorSheet` (`AUD-23` [`084–085`]), modernizar editores de `FinanceEditors.kt` e fatiar `FinanceScreen.kt` + `FinanceEditors.kt`.
7. **`E6` — Home, Eventos, `MoreScreen`, Tema Claro e UI Final:** corrigir contraste `HomeMarketPulseStrip` sob Halftone (`AUD-17`), deduplicar `Próximo compromisso` × `Compromissos de hoje` (`AUD-25`), corrigir dock de `EventFullDetailScreen` em Tema Claro (`AUD-18`), respeitar `isReducedMotionEnabled()` na `NexusHalftoneSphere` (`AUD-20`), suavizar eventual recorte de topo da `LazyColumn` em `EventsScreen`, agrupar `MoreScreen` (`AUD-16`), modernizar `Task`/`Appointment`/`EventEditorSheet` e concluir fatiamento de UI (`EntityEditors`, `EventsScreen`, `HomeScreen`, `MoreSettings...`, `RoutineAssistantScreen`, `MainActivity`).
8. **`E7` — Lote 4 Modular (Camada de Dados) + `INT-01`/`INT-03`:** fatiar sem mudar comportamento `NexusDaos`, `MarketQuote/HistoryRemoteDataSource`, `BackupManager`, `BackupMergeEngine`, `StructuredInputProcessor`, `NexusRepository` e `NexusViewModel`, 1 arquivo por sub-lote com CI verde.
9. **`E8` — Frente E (Hardware Real) e Sincronização Documental Final:** profiling em aparelho físico + atualização autorizada de `docs/01..05`.

---

## 4. Decisões de Identidade Visual e Engenharia (Obrigatório Respeitar)

- **Identidade protegida:** **Monochrome Tactile Glass + Halftone Orbit** sobre preto OLED (`#050505`), com paridade em `LightPalette` (`NexusTheme.kt`) e **Wordmark `N-1` intocada** (`NexusComponents.kt`).
- **Ambient Glow atmosférico (nunca contorno neon):** toda evolução no Glow deve preservar difusão ampla no background (`NexusAmbientBackgroundLayer` + campos radiais largos), saturação contida (`<= 0.72f`) e ausência de anéis/bordas brilhantes ao redor dos cards.
- **Zero vazamento Material 3 default:** proibido `FilterChip` ou `SegmentedButton` com preenchimento roxo-lavanda, `AlertDialog` estreito para formulários complexos, `Slider` ou `Switch` roxo padrão (usar `NexusSwitch` e `SliderDefaults.colors` com `palette.highlight`) ou Snackbar branco sólido sobre OLED.
- **Ordem de modifiers em containers responsivos:** sempre declarar `.widthIn(max = ...)` **antes** de `.fillMaxWidth()` em diálogos, sheets e snackbars para não esticar em modo paisagem (`1280×720`).
- **Integridade intocável:** não alterar os 4 widgets Glance, não quebrar Room v9 / migrações explícitas / Backup JSON v1..v9, não criar novos arquivos dentro de `docs/` (`docs/README.md`).

---

## 5. Pendências e Decisões que Aguardam Aprovação do Usuário

Antes de executar as etapas correspondentes (`E2`, `E4`, `E5`), confirmar com o usuário estas **4 propostas de Product Design** (detalhadas em `auditoria-ux/02_DIAGNOSTICO_AUDITORIA_UX_PRODUTO.md` §4):

1. **Finanças (`E5` — proposta):** consolidar as 5 sub-abas de `Pessoal` em **3** (`Resumo | Lançamentos | Controle`), integrando Cartões como seção dedicada e movendo o log técnico `auditHistory` para Diagnósticos? *(Preserva 100% das tabelas Room e backups.)*
2. **Orçamentos (`E5` — proposta):** manter Orçamentos tornando o limite **editável** ao tocar no card + botão `"Copiar do mês anterior"`?
3. **Kanban (`E2` — proposta):** limitar a coluna `Concluída` aos **últimos 14 dias** e ocultar `Cancelada` por padrão (com filtro para histórico)?
4. **Mercado (`E4` — proposta):** eliminar a repetição entre `Destaques` e `Acompanhamento` e promover `Acompanhamento` e `Alertas` a filtros de primeira classe?

---

## 6. Guia Operacional Rápido (Build, Git e Emulador MEmu — Evita Travamentos)

1. **Build e Testes (Sem SDK/Gradle local nesta máquina):**
   - Toda compilação e bateria JUnit roda no GitHub Actions (`NEXUS Android Build`, ~2m45s) ao fazer `git push origin main`.
   - No Windows PowerShell 5.1, usar `;` (nunca `&&`) e `Get-ChildItem -Path "app\src" -Recurse -Filter "*.kt" | Select-String ...` (nunca glob `**` em `Select-String -Path`).
   - **Git staging seletivo obrigatório:** nunca usar `git add .` ou `git add -A` sem conferir `git status` (`auditoria-ux/*.md`, `NEXUS_ANALISE_VISUAL/` e este `PASSAGEM_DE_BASTAO_NEXUS.md` possuem alterações locais não comitadas no código do app).
2. **Instalação Rápida de APK no MEmu (`127.0.0.1:21503`):**
   - Evitar `adb install` direto quando estiver lento; usar push + package manager (~2s):
     ```powershell
     $adb = "C:\Program Files\Microvirt\MEmu\adb.exe"; $s = "127.0.0.1:21503"
     & $adb connect $s
     # Se trocar de runner no CI (keystore debug efêmero), desinstalar antes: & $adb -s $s uninstall com.nexus.app
     & $adb -s $s push app-debug.apk /data/local/tmp/nexus_new.apk
     & $adb -s $s shell pm install -r /data/local/tmp/nexus_new.apk
     ```
3. **Captura Visual Confiável no MEmu (Sem PNG Branco de 5KB):**
   - Em cenas OpenGL/Compose com diálogos ou animações, `screencap -p` no MEmu frequentemente retorna um PNG branco de ~5–6KB. Para captura 100% fiel em qualquer tela/modal, usar `screenrecord` de 1s + `ffmpeg` (já instalado no sistema):
     ```powershell
     & $adb -s $s shell screenrecord --time-limit 1 /sdcard/cap.mp4
     & $adb -s $s pull /sdcard/cap.mp4 "$env:TEMP\cap.mp4"
     ffmpeg -y -loglevel error -i "$env:TEMP\cap.mp4" -frames:v 1 captura.png
     ```
   - Rotações válidas: `user_rotation 0` (`1280×720` paisagem) e `user_rotation 3` (`720×1280` retrato). Evitar `user_rotation 1`.
4. **Automação de UI (`uiautomator dump`) e Navegação Segura:**
   - Na `HomeScreen`, a animação contínua da `NexusHalftoneSphere` pode fazer `uiautomator dump` retornar `null root node`. Navegar para outra aba ou definir temporariamente `settings put global animator_duration_scale 0` durante o dump resolve imediatamente (lembrar de voltar para `1` ao testar animações/glow).
   - **Nunca** disparar `input keyevent 4` (Back) repetidamente na tela raiz: isso fecha a `MainActivity` e cai na tela branca do launcher do MEmu. Preferir tocar no botão `"Voltar"` da própria interface e verificar `dumpsys window | Select-String mCurrentFocus`.
   - Ao automatizar `"Restaurar backup completo?"`, rolar o conteúdo interno do `AlertDialog` até o fim e marcar o `CheckBox` de confirmação destrutiva antes de tocar em `"Substituir tudo"`.

---

## 7. Arquivos Essenciais para o Próximo Agente (Leitura Mínima)

1. **`PASSAGEM_DE_BASTAO_NEXUS.md`** *(este arquivo)* — estado real atualizado, histórico da interrupção e guia operacional.
2. **`auditoria-ux/03_PLANO_UNICO_IMPLEMENTACAO.md`** — escopo exato e critérios de aceite das etapas **`E1`..`E8`**.
3. **`auditoria-ux/04_GOVERNANCA_DESIGN_SYSTEM_E_DOCS.md`** — tokens, anatomia de componentes, ícones da Agenda e regras Dark/Light.
4. **`auditoria-ux/02_DIAGNOSTICO_AUDITORIA_UX_PRODUTO.md`** — detalhamento dos achados `AUD-01`..`AUD-26`.

---

## 8. Como Continuar no Próximo Chat (Passo a Passo)

1. **Validação rápida com o usuário sobre o Ambient Glow (`6982058`):**
   - Confirmar se a restauração da iluminação difusa no background (com controles mantidos em `Eventos`, `Capa do Evento` e `Configurações`) está aprovada ou se deseja aplicar já o micro-ajuste de fade superior na `LazyColumn` de `EventsScreen.kt`.
2. **Executar a Etapa `E1` (Agenda):**
   - Substituir barras laterais amarelas/cinzas e badges desalinhados (`AUD-06`) pela célula-ícone vetorial unificada de `32dp`.
   - Ajustar `contentPadding` inferior (`116.dp`) acima do Dock (`AUD-07`) e alvos de toque `48dp` (`AUD-19`).
   - Realizar o fatiamento modular controlado de `AgendaScreen.kt`.
   - Validar no CI (`gradle :app:testDebugUnitTest :app:assembleDebug`) + MEmu (paisagem e retrato) + `/ux-review`.
3. **Antes de iniciar `E2`, `E4` e `E5`:** colher a resposta do usuário às **4 perguntas de Product Design** da Seção 5.
