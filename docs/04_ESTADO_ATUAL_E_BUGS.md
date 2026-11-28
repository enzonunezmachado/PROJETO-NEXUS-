# 04 — Estado Atual do Projeto e Registro de Bugs (Save Game)

> **Data de Atualização:** 28/11/2026  
> **Versão:** `versionCode = 8`, `versionName = "5.3.0"` | `applicationId = "com.nexus.app"`  
> **Status do CI:** ✅ Verde no GitHub Actions (21 suítes de teste, 170 `@Test` unitários passando)

---

## 1. Módulos Implementados e Verificados
* **Banco de Dados Room:** `v8` com 28 entidades e 7 migrações explícitas testadas.
* **Recorrência (Rodada 4):** Recorrência nativa de tarefas, compromissos e eventos implementada e coberta por testes unitários.
* **Backup & Restauração:** JSON v9 implementado e testado com merge incremental.
* **Ponte NEXUS-INBOX:** Criptografia Keystore e parse estruturado validados.
* **Widgets Jetpack Glance:** 4 widgets nativos funcionais na Home do Android.

---

## 2. Histórico de Bugs e Falhas Rastreáveis

| ID | Descrição | Status | Detalhes da Solução |
|---|---|---|---|
| `BUG-001` | Perda de tela/rascunho ao girar o celular ou redimensionar janela | **RESOLVIDO E VALIDADO EM DISPOSITIVO** (28/11/2026, commit `772e0d1`) | Adicionado `android:configChanges="orientation|screenSize|smallestScreenSize|screenLayout|keyboardHidden"` no `AndroidManifest.xml` e `rememberSaveable` em `currentTab` no `MainActivity.kt`. Validado no MEmu: tarefas abertas permanecem intactas ao girar. |
| `INT-01` | Motor legado `observeUnifiedAgenda()` em paralelo com `AgendaEngine` | **EM ABERTO** | O repositório ainda mantém método legado alimentando briefings. Deve ser unificado sob o `AgendaEngine`. |
| `INT-03` | Toggle de subtarefa persiste antes de clicar em "Salvar" | **PARCIALMENTE EM ABERTO** | Interação direta em subtarefa persiste no Room de imediato; "Registrar gasto" pede confirmação explícita. |

---

## 3. Próximos Passos de Engenharia (Roadmap Imediato)
1. **Refatoração Visual das 5 Abas:** Migrar a navegação inferior atual para os 5 destinos do documento `01_VISAO_E_UX.md` (`Hoje`, `Agenda`, `Tarefas`, `Planos`, `Dinheiro`).
2. **Módulo de Entrada por IA (Smart Input):** Integrar a API do Gemini Flash diretamente no app para transformar texto livre ou áudio em lançamentos automáticos estruturados.
3. **Limpeza da Raiz do Repositório:** Remover arquivos remanescentes do template web antigo (`package.json`, `bun.lock`, `vite.config.ts`).
