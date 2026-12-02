# NEXUS — Pacote de Auditoria UX, Estado Real e Plano Integrado (Fase 1)

> **Data da Auditoria:** `2026-12-01`
> **Commit Base Auditado:** `c043f5b` (código) / `362f2a7` (documentação de passagem de bastão)
> **Status:** Fase 1 (Preparação, Recuperação de Estado, Auditoria e Planejamento Integrado) **CONCLUÍDA — SEM ALTERAÇÕES NO CÓDIGO DO APP**.
> **Objetivo deste pacote:** Deixar o NEXUS 100% diagnosticado e planejado para que qualquer modelo (especialmente **Gemini**) consiga executar as etapas de implementação uma por vez, sem precisar reinvestigar o repositório do zero.

---

## 1. Mapa de Documentos (Contrato de Leitura para Modelos Implementadores)

Para evitar saturação de contexto, leia apenas os arquivos necessários para a etapa em execução:

| Documento | Finalidade | Quando ler |
|---|---|---|
| [`01_ESTADO_REAL_LOTES_E_LOTE4_MODULAR.md`](./01_ESTADO_REAL_LOTES_E_LOTE4_MODULAR.md) | Desambiguação das 5 frentes de lotes, tabela de continuidade real, funcionalidades parciais/código morto e escopo original completo do **Lote 4 Modular** (19 arquivos > 1.000 linhas). | Antes de iniciar refatoração modular ou reconciliar documentação/lotes. |
| [`02_DIAGNOSTICO_AUDITORIA_UX_PRODUTO.md`](./02_DIAGNOSTICO_AUDITORIA_UX_PRODUTO.md) | Diagnóstico completo de **UX Audit, Product Design, Design System e Arquitetura de Informação** (26 achados rastreados `AUD-01`..`AUD-26`, calibrados com código + MEmu + 221 capturas retrato), mais a seção **"O que está funcionando bem e deve ser preservado"**. | Antes de corrigir qualquer tela, fluxo, formulário, filtro ou modal. |
| [`../NEXUS_ANALISE_VISUAL/ANALISE.md`](../NEXUS_ANALISE_VISUAL/ANALISE.md) | Evidência visual em retrato (`720×1280`, 221 capturas cronológicas em `capturas/` + galeria `index.html`) da navegação completa do app (`09:53`). | Para conferir visualmente qualquer tela ou defeito antes/depois de editar. |
| [`03_PLANO_UNICO_IMPLEMENTACAO.md`](./03_PLANO_UNICO_IMPLEMENTACAO.md) | **Plano Único Integrado** em 9 etapas sequenciais (`E0` a `E8`), com arquivos afetados, tarefas exatas, dependências, riscos, critérios objetivos de conclusão e testes. | **Documento principal de execução** — seguir estritamente uma etapa por vez após aprovação do usuário. |
| [`04_GOVERNANCA_DESIGN_SYSTEM_E_DOCS.md`](./04_GOVERNANCA_DESIGN_SYSTEM_E_DOCS.md) | Regras oficiais do Design System **Monochrome Tactile Glass + Halftone Orbit** (cards, formulários, modais, ícones da Agenda, Dark/Light, acessibilidade) + proposta de atualização da documentação existente. | Sempre que criar/alterar qualquer componente de UI ou atualizar docs ao fim de uma etapa. |

> **Nota sobre `docs/`:** Em respeito ao contrato de [`docs/README.md`](../docs/README.md) (que proíbe criar novos arquivos em `docs/`) e à restrição de não modificar documentos existentes nesta fase, este pacote foi criado em `auditoria-ux/` na raiz do repositório.

---

## 2. Ferramentas Locais Instaladas (Fora do Git via `.git/info/exclude`)

Todas as skills e regras abaixo estão em `.agents/` (ver registro detalhado em [`.agents/INSTALLATION_MANIFEST.md`](../.agents/INSTALLATION_MANIFEST.md)):

- **12 skills do `jidemure/Antigravity-UX-Skills`** (commit `03c8013901b20d3ba23b8e27224c23237d439518`): `ux-audit`, `ux-review`, `restyle`, `ux-design`, `design-system`, `form-ux`, `information-hierarchy`, `state-completeness`, `feedback-affordance`, `visual-character`, `responsive-ux`, `intent-discovery` (`ux-auditor` descartada por redundância).
- **1 skill isolada do `nextlevelbuilder/ui-ux-pro-max-skill`** (commit `8dcc92c1970fa40d204dcdcce42bda9862371501`): `.agents/skills/ui-ux-pro-max/` (somente Python stdlib offline + `jetpack-compose.csv`, `ux-guidelines.csv`, `charts.csv`, `references/pro-rules.md`; descartadas as 6 skills web/slides e `preview.py`).
- **Regra local sempre ativa:** `.agents/rules/nexus-ux-guardrails.md` (baseada no código real: Room v9, Backup v9, Compose BOM `2024.12.01`, Wordmark protegida, identidade Monochrome Tactile Glass, 10 regras de qualidade).

### Comandos Úteis para o Modelo Implementador

```powershell
# 1. Consultar regras técnicas de Jetpack Compose / UX offline
python .agents/skills/ui-ux-pro-max/scripts/search.py "<consulta>" --stack jetpack-compose -n 5
python .agents/skills/ui-ux-pro-max/scripts/search.py "<consulta>" --domain ux -n 5

# 2. Verificar CI (GitHub Actions) após push
gh run list -L 3
gh run watch <run-id>

# 3. Validar no emulador MEmu (127.0.0.1:21503)
& "C:\Program Files\Microvirt\MEmu\adb.exe" devices
& "C:\Program Files\Microvirt\MEmu\adb.exe" -s 127.0.0.1:21503 logcat -d -t 30 AndroidRuntime:E *:S
```

---

## 3. Próximo Passo Exato Após Aprovação deste Pacote

1. O usuário revisa e aprova (ou ajusta) as **decisões de produto** destacadas na Seção 4 de [`02_DIAGNOSTICO_AUDITORIA_UX_PRODUTO.md`](./02_DIAGNOSTICO_AUDITORIA_UX_PRODUTO.md) e o plano de [`03_PLANO_UNICO_IMPLEMENTACAO.md`](./03_PLANO_UNICO_IMPLEMENTACAO.md).
2. Com o plano aprovado, o modelo implementador inicia **exclusivamente pela Etapa `E0` — Fundação Compartilhada de Formulários, Modais, Segurança Destrutiva e Limpeza de Código Morto** (conforme [`03_PLANO_UNICO_IMPLEMENTACAO.md`](./03_PLANO_UNICO_IMPLEMENTACAO.md#etapa-e0)), rodando testes unitários + validação visual no MEmu + `/ux-review` antes de avançar para a `E1`.
