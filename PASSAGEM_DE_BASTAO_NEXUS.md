# 🚀 Passagem de Bastão — Projeto NEXUS & Projeto PENA

Este documento contém todo o contexto estratégico, técnico e o status atual da reformulação do **NEXUS** e da criação do **PENA**, para retomada contínua em uma nova sessão sem perda de histórico.

---

## 1. Visão Geral e Decisão Estratégica
Após reflexão estratégica e consulta ao Conselho de LLMs (metodologia de 5 conselheiros de Karpathy), o criador optou pela **bifurcação estratégica**:

1. **PENA App (Novo & Minimalista):**
   - **Proposta:** App focado no usuário da correria/estagiário. Captura ultrarrápida (menos de 3 segundos), briefing matinal com gestos estilo Tinder/feed (concluir, adiar, reagendar) e histórico.
   - **Repositório:** `https://github.com/enzonunezmachado/pena-app.git`
   - **Localização:** `C:\Users\SSD240GB\.gemini\antigravity\scratch\pena-app`
   - **Status:** Entregue, com CI no GitHub Actions configurado, compilado e instalado no MEmu (`com.pena.app`).

2. **NEXUS (Centro de Comando Pessoal sob Medida):**
   - **Proposta:** Mantido e redefinido como **ferramenta de vida pessoal própria**, sem pressão de se tornar produto de massa ou SaaS comercial. Será moldado para as necessidades do criador, com futura integração de IA (Gemini Flash para criação automatizada de tarefas/eventos e smart dashboards).
   - **Repositório:** `https://github.com/enzonunezmachado/PROJETO-NEXUS-.git`
   - **Localização:** `C:\Users\SSD240GB\.gemini\antigravity\scratch\PROJETO-NEXUS-`
   - **Branch:** `main` (último commit: `b488b82`)

---

## 2. Diagnóstico no Emulador Real (MEmu)
Com o MEmu conectado (`127.0.0.1:21503`) e o backup de teste universitário (193 registros de Gabriel Ferreira) carregado via ADB:
- **Efeito Frankenstein identificado:**
  - Títulos em posições verticais diferentes entre as abas (`y=145..187` em Eventos vs `y=160..202` em Tarefas).
  - Tocar em qualquer card de tarefa ou evento abria diretamente o formulário gigante de edição (`EntityEditors.kt`, ~2.909 linhas).
  - O fluxo para marcar uma tarefa concluída exigia rolar o formulário até o rodapé ou usar controles minúsculos.
  - Mercado poluindo o topo e o menu Mais.
  - Finanças pesadas (gráficos bancários, extratos complexos) competindo na barra inferior e no Início.

---

## 3. O que já foi Implementado e Verificado (Lotes 1, 2 e 3)

### Lote 1: Poda de UI e Nova Abordagem Financeira (Commit `df216ab`)
- **Remoção de Mercado:** Retirado da barra de navegação superior e do menu de opções.
- **Barra de Navegação Inferior:** Reduzida para 4 abas limpas e focadas:
  1. `Tarefas`
  2. `Agenda`
  3. `Início`
  4. `Eventos`
- **Ontologia Financeira Simplificada:** Dinheiro não é mais um "banco/extrato", mas um **custo vinculado a eventos, projetos e tarefas**.
- **Resumo Financeiro em Eventos:** Adicionado card compacto no topo da aba de Eventos mostrando:
  - Gasto no Mês Atual
  - Gasto Acumulado no Ano
- **Banco Preservado:** Nenhuma tabela foi excluída do Room v8 para garantir compatibilidade com backups JSON existentes.

### Lote 2: Design System e Alinhamento Preciso (Commit `05b6b68`)
- **`NexusPageHeader` Unificado:** Componente padrão em `NexusComponents.kt` com `heightIn(min = 48.dp)`, cravando os títulos de Tarefas, Agenda e Eventos exatamente nas mesmas coordenadas `[24,160][...,202]`.
- **Transição de Telas:** Adicionado `AnimatedContent` em `MainActivity.kt` para transições suaves de fade entre as 4 abas.

### Lote 3: Separação de Leitura vs. Edição (Commit `b488b82`)
- **Novo Componente `EntityDetailSheet.kt` (`ModalBottomSheet` de visualização rápida):**
  - **Ao tocar em uma Tarefa:**
    - Exibe título, descrição, badges de status, prioridade e projeto.
    - Metadados de prazo e custo vinculado.
    - **Checklist interativo direto:** é possível marcar/desmarcar subtarefas diretamente no card sem abrir o editor (verificado ao vivo no MEmu alterando o progresso de 2/4 para 3/4).
    - Barra de ações fixas no rodapé: `Concluir / Reabrir`, `Editar` e `Excluir`.
  - **Ao tocar em um Evento:**
    - Exibe título, tipo, categoria, data/horário e local.
    - Custo do evento com valor total e valor já pago.
    - Ações rápidas de um toque: `Site oficial` e `Ingresso` (se URLs presentes).
    - Checklist preparatório do evento interativo.
    - Barra de ações: `Editar evento` e `Excluir`.
  - **Formulário Pesado:** `EntityEditors.kt` agora só abre sob comando explícito no botão "Editar".

---

## 4. Ambiente e Ferramentas Locais
- **MEmu ADB:** `C:\Program Files\Microvirt\MEmu\adb.exe` (porta padrão: `127.0.0.1:21503`).
- **GitHub CLI:** `C:\Program Files\GitHub CLI\gh.exe` (usuário: `enzonunezmachado`).
- **Repositório Local:** `C:\Users\SSD240GB\.gemini\antigravity\scratch\PROJETO-NEXUS-`
- **Último APK de Teste:** `C:\Users\SSD240GB\Downloads\NEXUS-APK\app-debug.apk`
- **Build Status:** GitHub Actions ✅ Passando com 170 testes unitários verdes.

---

## 5. Roteiro para os Próximos Passos (Próxima Sessão)

### Prioridade 1: Polimentos de UI Restantes
1. **Filtros e Chips de Tarefas:** Melhorar o scroll horizontal e espaçamento dos chips de status (*Hoje, Próximas, Atrasadas, Todas, Concluídas, Kanban, Projetos*).
2. **Visualização Kanban:** Dar suporte a filtros diretos por tag/projeto dentro do próprio Kanban.
3. **Card do Início:** Ajustar widgets da tela inicial para destacar tarefas prioritárias do dia e próximos eventos com contagem regressiva.

### Prioridade 2: Inteligência Artificial (Smart Input)
1. **Entrada Livre com Gemini Flash:** Permitir ao criador ditar ou digitar em texto livre (ex: *"Terça-feira às 19h prova de compiladores sala 302 levar calculadora e revisar slides 4 e 5"*).
2. A IA extrai o JSON estruturado e cria o Evento com as tarefas e checklist vinculados sem preenchimento manual.

### Prioridade 3: Limpeza de Banco de Dados (Room Migration)
1. Quando a nova UI estiver 100% consolidada no dia a dia, planejar a migration Room v8 → v9 para descartar com segurança as tabelas mortas do Mercado e Finanças bancárias.
