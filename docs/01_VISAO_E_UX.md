# 01 — Visão de Produto e Arquitetura de UX (NEXUS)

## 1. A Visão Central
O NEXUS não é apenas um gerenciador de tarefas nem um aplicativo financeiro isolado. É um **centro de comando pessoal para recuperação de contexto da vida** em pt-BR, 100% offline-first, sem login obrigatório e sem rastreamento.

Um mesmo fato da vida real se manifesta em múltiplas dimensões:
* Uma viagem é um período na **Agenda**, um conjunto de preparativos em **Planos**, uma série de gastos em **Dinheiro** e ações diárias em **Tarefas**.

---

## 2. A Arquitetura das 5 Perguntas (Destinos Principais)
A navegação principal do NEXUS é estruturada nas 5 perguntas que o usuário faz ao longo do dia:

| Destino | Pergunta Chave | Natureza | Conteúdo Principal |
|---|---|---|---|
| **1. HOJE** | *E agora?* | Orientação e Rituais | Saudação, Frase do Dia, "Agora e a Seguir", Lembretes Críticos ("Atenção"), Linha do tempo do dia, Briefing Matinal e Encerramento Noturno ("Revisão"). |
| **2. AGENDA** | *Quando?* | Lente Temporal | Visões: Mês, Semana, Dia e Lista. Projeção unificada de Compromissos, Tarefas com data, Prazos de Projetos e Faturas de Cartão (com regra anti-duplicação: fatura aparece, compra isolada não). |
| **3. TAREFAS** | *O que fazer?* | Ação e Execução | Visão Lista e Visão Quadro (Kanban). Filtros inteligentes: Hoje, Próximas, Atrasadas, Sem Prazo, Concluídas. Subtarefas com progresso independente por ocorrência. |
| **4. PLANOS** | *Para quê e que ocasiões?* | Contêineres de Vida | **Unificação de 3 contêineres:**<br>• **Objetivos:** Intenções de longo prazo com progresso (Manual/Automático).<br>• **Projetos:** Entregas com começo, meio e fim.<br>• **Eventos:** Ocasiões datadas com checklists, local e custos vinculados. |
| **5. DINHEIRO** | *Quanto?* | Domínio Financeiro | Visão consolidada: Saldo Declarado, Lançamentos (Receitas/Despesas), Cartões e Faturas, Parcelamentos, Empréstimos, Orçamentos e Metas Financeiras. Alternador de mundo: *[Meu Dinheiro | Mercado]* (12 ativos em cache). |

---

## 3. Gestos Globais e Padrões de Interação
1. **Botão (+) Flutuante Contextual:**
   * **Toque rápido:** Cria o registro natural da tela atual (na Agenda cria Compromisso; em Tarefas cria Tarefa; em Dinheiro cria Lançamento; em Planos abre o seletor de contêiner).
   * **Toque longo:** Menu rápido completo: Tarefa, Compromisso, Gasto, Evento, Projeto ou Objetivo.
2. **Barra Superior Unificada:**
   * Símbolo **N** (abre a Central: Configurações, Backup, Diagnósticos, Biblioteca de Frases e Widgets).
   * Título da tela atual.
   * Ícone da **Busca Global** (pesquisa unificada em todas as 28 tabelas).
3. **Linguagem das Conexões:**
   * **Chip de Origem:** Quando um item aparece fora do seu domínio (ex: uma tarefa de projeto na Agenda), um chip indica a origem (*"Projeto: Reforma"*).
   * **Faixa de Conexões:** Na ficha de cada registro, mostra os vínculos com verbos claros: *parte de*, *custa*, *prepara*, *vence em*.
   * **Forma antes da cor:** Identidade visual sóbria, elegante e monocromática no Dark/Light Theme. Cor reservada para atrasos, alertas e confirmações.
