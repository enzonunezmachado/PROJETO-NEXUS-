# 05 — Caderno Vivo de Ideias e Backlog (NEXUS)

> **Finalidade:** Este é o único lugar oficial para guardar brainstorms, propostas de melhoria e ideias discutidas em linguagem natural com ChatGPT, Claude, Gemini ou Antigravity.
> **Regra:** Não crie novos arquivos de proposta. Toda ideia nova deve ser adicionada aqui com resumo conciso e status.

---

## 💡 1. Módulo de Lançamento Inteligente por IA (Smart Input)
* **Conceito:** Uma aba ou botão flutuante com campo de texto e captura de áudio onde o usuário digita livremente ou fala (ex: *"Almoço no shopping R$ 45 no débito e lembrar de ligar pro mecânico amanhã às 14h"*).
* **Mecanismo:** Chama a API do Gemini Flash com prompt de Structured Output gerando JSON compatível com `StructuredInputProcessor.kt`.
* **Segurança:** Apresenta card de confirmação com os lançamentos detectados antes de salvar no banco.
* **Status:** Prioridade Alta — aguardando implementação de tela.

---

## 💡 2. Pesquisa e Planejamento com Google Search Grounding
* **Conceito:** O assistente de IA pesquisa custos reais na internet (ex: *"Vou passar o fim de semana em Ubatuba, estime custos de pousada, gasolina e alimentação"*).
* **Mecanismo:** Usa a capacidade nativa de Grounding da Gemini API para consultar dados públicos e sugerir orçamentos automáticos para a tela de Planos/Eventos.
* **Status:** Em concepção.

---

## 💡 3. Termômetro de Comprometimento de Cartão de Crédito
* **Conceito:** Na aba Dinheiro, uma barra visual mostra a porcentagem do salário ou teto mensal já comprometida com as faturas abertas dos cartões de crédito.
* **Mecanismo:** Soma de parcelas do mês atual + compras já registradas na fatura aberta dividida pelo orçamento total configurado.
* **Status:** Proposta de UX.

---

## 💡 4. Refatoração da Barra de Navegação (As 5 Perguntas)
* **Conceito:** Unificar Objetivos, Projetos e Eventos sob a aba **Planos**, transformando a barra inferior em `Hoje` · `Agenda` · `Tarefas` · `Planos` · `Dinheiro`.
* **Mecanismo:** Criação do composable `PlansScreen.kt` com seletor de segmento superior (*Objetivos | Projetos | Eventos*).
* **Status:** Em planejamento.

---

## 📦 5. Ideias Arquivadas / Avaliações Futuras
* **Tema Escuro OLED Puro:** Modo com preto `#000000` absoluto para economia de bateria em telas AMOLED.
* **Sincronização P2P Local:** Sincronização via rede local Wi-Fi entre o app Android e um futuro aplicativo desktop sem passar por servidores proprietários.
