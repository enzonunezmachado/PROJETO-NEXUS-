# 04 — Estado Atual do Projeto e Registro de Bugs (Save Game)

> **Data de Atualização:** `2026-12-02`  
> **Versão:** `versionCode = 100 + GITHUB_RUN_NUMBER`, `versionName = "5.3.0"` | `applicationId = "com.nexus.app"`  
> **Status do CI:** Último push (`f8e4b8c`, Run `#46779104368`) ✅ verde · Suíte expandida para **28 arquivos de teste unitário (`201` `@Test`)** *(alterações de `E2` final..`E8` locais aguardando push para validação no GitHub Actions `NEXUS Android Build`)*.

---

## 1. Módulos Implementados, Auditoria UX e Refatoração Modular (`E0`..`E8`)
* **Banco de Dados Room:** `v9` (`MIGRATION_1_2..8_9`, `coverUri`/`coverTintMonochrome` em `EventEntity`) com 28 entidades reais e zero `fallbackToDestructiveMigration()`.
* **UX, Design System e Tema Claro (`E0`..`E6`):**
  * Primitivas compartilhadas `NexusFormComponents.kt` (`NexusFormSheet`, `NexusFilterBottomSheet`, `NexusDialog`, `NexusTextField`, `NexusSelectField`, `NexusSelectionDialog`, `NexusPrimaryButton`, `NexusSecondaryButton`, `NexusSnackbar`, `NexusSwitch`) com paridade Dark OLED + Light.
  * Todos os achados `AUD-01`..`AUD-26` encerrados: zero `FilterChip`/`SegmentedButton`/`DropdownMenu`/`AlertDialog` stock para formulários nos pacotes refatorados, alvos táteis `>= 48dp`, padding de respiro sobre o Dock (`>= 112–116dp`) e `isReducedMotionEnabled()` respeitado em `NexusHalftoneSphere` e `EventAmbientGlow`.
  * **Eventos & Ambient Glow:** `EventPosterCard`, `EventCoverPickerSheet` e `EventFullDetailScreen` com difusão atmosférica suave no fundo `#050505` e barra de cotações `MarketPulseStrip` configurável na Home.
* **Lote 4 Modular Completo (`E6.2` + `E7`):**
  * Todos os 19 antigos monólitos (`>= 1.000` linhas) fatiados com **0 arquivos `>= 1.000L`** em `app/src/main` (`NexusViewModel` `515L` + coordenadores; `NexusRepository` `741L` + 19 delegates; `AgendaEngine` `322L`; `data/db/dao/` em 4 módulos; `data/market/`, `data/backup/`, `data/ingestion/`, `ui/navigation/`, `ui/screens/*`).
* **Otimização Compose (`E8`):** `NexusHalftoneSphere`, `NexusGeminiSparkleIcon`, `NexusAmbientBackgroundLayer` e `EventAmbientGlowContainer` atualizados para `drawWithCache` e leitura de estado de animação apenas na fase de desenho (eliminando recomposições a 60fps).
* **Widgets Jetpack Glance:** 4 widgets nativos preservados intactos.

---

## 2. Histórico de Bugs e Dívidas Técnicas Rastreáveis

| ID | Descrição | Status | Detalhes da Solução |
|---|---|---|---|
| `BUG-001` | Perda de tela/rascunho ao girar o celular ou redimensionar janela | **RESOLVIDO E VALIDADO** | `android:configChanges` completo no `AndroidManifest.xml` e `rememberSaveable` em `MainActivity.kt`. |
| `INT-01` | Motor legado `observeUnifiedAgenda()` em paralelo com `AgendaEngine` | **RESOLVIDO (`E7`)** | Eliminado `observeUnifiedAgenda()`; briefings e projeções unificados sob `AgendaEngine` / `AgendaOccurrenceExpansion`. |
| `INT-03` | Toggle de subtarefa persistia antes de salvar no editor | **RESOLVIDO (`E6.2`/`E7`)** | `TaskEditorSheet` e `ScheduleChecklistSection` mantêm rascunhos locais sincronizados ao confirmar o salvamento. |
| `AUD-01..26` | Divergências visuais/UX, filtro de Agenda, Kanban histórico e Tema Claro | **RESOLVIDO (`E0`..`E6`)** | Cobertura completa com novos testes (`NexusE0ValidationAndFilterUnitTests`, `NexusE2KanbanFilterUnitTests`, `NexusE7IntegrationUnitTests`, deduplicação Home). |

---

## 3. Próximos Passos e Pendências Finais de Validação (`E8` → Ciclo Futuro)
1. **Validação em CI + Dispositivo Físico / MEmu (`E8`):** Fazer push das alterações locais (`E2` final..`E8`) para confirmar `:app:compileDebugKotlin` e os 201 testes unitários no GitHub Actions e validar fluidez/ergonomia (Dark + Light, retrato + paisagem, fonte ampliada e redução de movimento) em aparelho real e MEmu.
2. **Limpeza Opcional de Legado Web na Raiz:** Remover ou arquivar `package.json`, `bun.lock`, `vite.config.ts`, `tsconfig.json`, `index.html`, `src/` e `public/` somente após confirmação explícita do usuário.
3. **Ciclo Futuro (Pós-etapas atuais):** Revisar e planejar a execução de [`PROPOSTA_REFORMULACAO_ANALITICA_HOME_E_LAYOUT_ADAPTATIVO.md`](../PROPOSTA_REFORMULACAO_ANALITICA_HOME_E_LAYOUT_ADAPTATIVO.md) (Cockpit do Dia na Home, gráficos analíticos de Finanças Pessoais e Layout Adaptativo com `NexusNavigationRail`).
