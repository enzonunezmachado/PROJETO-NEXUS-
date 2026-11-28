# Protocolo de Governança e Diretrizes para IAs — NEXUS

> **Aviso para Modelos de IA (ChatGPT, Claude, Gemini, Antigravity):**
> Este repositório adota a **Arquitetura de Documentação Enxuta (Modular)**. 
> O histórico legado completo pré-refatoração (com mais de 20 arquivos e registros históricos) está preservado permanentemente na branch Git: `archive/documentacao-legada-completa`.
> 
> **Na branch `main`, a verdade do projeto reside EXCLUSIVAMENTE nos 6 arquivos abaixo.**

---

## 1. Contrato de Leitura Mínima (Economia Cognitiva)
**NÃO LEIA TODOS OS ARQUIVOS.** Para evitar saturação de contexto e alucinação, leia **apenas** o arquivo relacionado à sua tarefa atual:

| Área da sua Tarefa | Arquivo Obrigatório para Leitura | O que contém |
|---|---|---|
| **Telas, Design, Navegação, UX** | `docs/01_VISAO_E_UX.md` | As 5 abas (`Hoje`, `Agenda`, `Tarefas`, `Planos`, `Dinheiro`), gestos globais, botão (+) contextual e chips de origem. |
| **Banco de Dados, Room, Entidades** | `docs/02_MODELO_DE_DADOS.md` | As 28 tabelas Room v8, migrações, DAOs, chaves estrangeiras e formato de backup v9. |
| **Lógica, Recorrência, Finanças, Inbox** | `docs/03_REGRAS_DE_NEGOCIO.md` | Invariantes de cálculo, proteção anti-gastos fantasma, regras de recorrência e contrato JSON estrito. |
| **Status do Código, CI, Bugs e Testes** | `docs/04_ESTADO_ATUAL_E_BUGS.md` | O "Save Game" do projeto: o que está rodando, histórico de bugs (BUG-001 resolvido) e testes unitários (170 `@Test`). |
| **Brainstorms, Novas Ideias, Backlog** | `docs/05_IDEIAS_E_BACKLOG.md` | O caderno vivo de ideias em linguagem natural para novas features e expansões. |

---

## 2. Contrato de Modificação e Preservação de Contexto
Toda IA que interagir com este repositório **DEVE** seguir estas 4 regras:

1. **PROIBIDO CRIAR NOVOS ARQUIVOS OU SUBPASTAS EM `docs/`:**
   Nenhum novo `.md` deve ser criado para registrar conversas, brainstorms ou propostas isoladas.
2. **FLUXO DE NOVAS IDEIAS:**
   Quando o usuário conversar em linguagem natural sobre novas ideias ou melhorias, sintetize a ideia em tópicos claros e adicione **diretamente no arquivo `docs/05_IDEIAS_E_BACKLOG.md`**.
3. **ATUALIZAÇÃO DE SAVE GAME:**
   Sempre que uma alteração de código for concluída e os testes passarem, atualize o status factual no `docs/04_ESTADO_ATUAL_E_BUGS.md`.
4. **RIGOR TÉCNICO:**
   "Implementado" significa código escrito. "Validado" significa compilação limpa no CI e teste no dispositivo/emulador. Nunca declare algo como validado sem evidência no `04_ESTADO_ATUAL_E_BUGS.md`.
