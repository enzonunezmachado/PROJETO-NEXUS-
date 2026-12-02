# NEXUS — Análise Visual da Gravação de Tela

- **Vídeo analisado (intocado):** `C:\Program Files\Microvirt\MEmu\videos\20261201131325.mp4`
- **Especificações:** `720×1280` (retrato) · `30 fps` · `09:53,2` (`593,2s`, `17.796` quadros) · `301,6 MB`
- **Pipeline FFmpeg:** detecção de mudança de cena (`scene > 0.055`) + amostragem periódica (`4,0s`) → **`532` capturas extraídas** → deduplicação visual por MAD global/regional (ignorando barra de status) → **`221` capturas selecionadas** em `capturas/` (`311` duplicatas/pausas descartadas).
- **Controle de qualidade:** gravação inteira coberta (`00:00` a `09:50`, último quadro estático até `09:53`), **maior intervalo sem captura: `12,0s`** (`04:17` → `04:29`, abertura de editor sobre Resumo), resolução original `720×1280` preservada em PNG legível, tamanho total da pasta **`~59,3 MB`**.

---

## 1. Sequência Cronológica de Navegação

| Tempo | Capturas | Módulo | Fluxo Observado |
|---|---|---|---|
| `00:00–00:05` | `001_00m00s`..`003_00m05s` | **Início** | Scroll completo do Dashboard: Saudação, Frase, Market Pulse, Próximo compromisso, Compromissos de hoje, Tarefas do mês, Conflito, Prioridades, Objetivos, Metas e Custos de eventos. |
| `00:08–00:10` | `004_00m08s`..`005_00m10s` | **Mercado** | Destaques horizontais com sparkline + Acompanhamento (5 favoritos). |
| `00:12–00:41` | `006_00m12s`..`021_00m41s` | **Finanças** | Sub-abas `Orçamentos/Metas`, `Resumo`, `Lançamentos` (101 itens), `Cartões` (Inter Student e Nubank), `Parcelas/Recorrentes` e retorno a `Orçamentos/Metas`. |
| `00:43–00:45` | `022_00m43s`..`023_00m45s` | **Mercado** | Scroll em `Todos`: Destaques, Acompanhamento, Moedas e Criptomoedas. |
| `00:50–01:00` | `024_00m50s`..`029_01m00s` | **Eventos** | `Próximos`, detalhe imersivo (`Almoço de Aniversário da Mãe`), `Ingresso pendente` (estado vazio), `Todos` e transição para Tarefas. |
| `01:03–01:20` | `030_01m03s`..`037_01m20s` | **Tarefas & Projetos** | `Hoje` (com banner de 1 atrasada), `Todas`, `Kanban` (4+ colunas incluindo `Concluída`) e `Projetos` (5 projetos). |
| `01:22–01:39` | `038_01m22s`..`042_01m39s` | **Objetivos** | Lista de objetivos (`Planejamento e Objetivos`), abertura do `AlertDialog` `Novo objetivo pessoal` (`040–041`) e filtro por categoria (`042`). |
| `01:44–01:51` | `043_01m44s`..`046_01m51s` | **IA (`✦ IA`)** | `Gemini Smart Input` abrindo com texto exemplo pré-preenchido (`043`), teste de `"Almoço na Casa da Vó"`, preview offline (`045`) e confirmação salva (`046`). |
| `01:53–02:07` | `047_01m53s`..`055_02m07s` | **Assistente de Rotina** | `Briefing Diário`, `Revisão Noturna` e `Notificações` (toggles, antecedência padrão e fila de 45 lembretes agendados). |
| `02:09–02:28` | `056_02m09s`..`064_02m28s` | **Pesquisa Global** | Estado vazio, digitação de `"e"`, scroll por 21 tarefas e 62 lançamentos financeiros. |
| `02:33–02:46` | `065_02m33s`..`067_02m46s` | **Cadastro Rápido** | Abertura de `QuickAddChooserSheet` (`066`) sobre `Tarefas e Projetos`. |
| `02:48–02:54` | `068_02m48s`..`069_02m54s` | **Mercado** | Filtro `Ações` (Petrobras, Vale, Itaú, Mercado Livre) e retorno a `Todos`. |
| `02:55–05:15` | `070_02m55s`..`120_05m15s` | **Finanças** | Exploração profunda de todos os formulários e fluxos: `Definir orçamento mensal` (`071`), `Nova meta financeira` (`073–074`), `Novo empréstimo` (`079–080`), `Nova compra parcelada` (`083`), `Nova conta/receita recorrente` (`084–085`), `Novo/Editar cartão` (`087–096`), quitação de fatura (`090–094`), `Filtrar lançamentos` (`097–098`), exportação CSV via SAF (`099–100`), `Novo lançamento` (`106–110`), `Saldo atual informado` (`111`), gráficos Donut/6 meses/Previsão 30d (`112–120`). |
| `05:21–07:28` | `121_05m21s`..`168_07m28s` | **Mais & Config** | `Mais` (`121`), `Personalizar Dashboard` alternando `Monocromático` → `Toques sutis` (`122–128`), `Biblioteca de Frases` + diálogos Nova/Editar (`129–132`), `Widgets` (`133–135`), `Configurações` completas incluindo `Ambient Glow` e `Nova categoria` (`142–153`), `Backup e Restauração` + SAF (`154–160`), `NEXUS-INBOX` (`161–165`) e `Diagnóstico` (`166–168`, Room v9, 28 tabelas, 0 erros). |
| `07:30–07:36` | `169_07m30s`..`171_07m36s` | **Início** | Verificação do Dashboard com `Toques sutis` ativo. |
| `07:37–08:54` | `172_07m37s`..`203_08m54s` | **Agenda** | `Lista`, `Filtrar Agenda` (`176`, `201–203`), `Mês`, `Semana`, `Dia`, abertura de `TransactionFullDetailScreen` (`185`), `Detalhes do compromisso` (`187–189`) e `EventFullDetailScreen` (`194`). |
| `08:56–09:06` | `204_08m56s`..`208_09m06s` | **Tarefas & Projetos** | `Editar projeto` (`205–206`), `Kanban` (`207`) e `Concluídas` (`208`). |
| `09:11–09:44` | `209_09m11s`..`219_09m44s` | **Objetivos** | Detalhe imersivo (`Consolidar Assistência NEX-Fix`), `Registrar evolução` (`210`), troca de status para `Pausado` (`211`), `Novo marco` (`212`), `Vincular projeto` (`213`), `Editar objetivo` (`215–217`) e exclusão de objetivo (`219`). |
| `09:48–09:50` | `220_09m48s`..`221_09m50s` | **Início** | Retorno por `Tarefas → Concluídas` e encerramento no `Início`. |

---

## 2. Telas e Funcionalidades Identificadas

- **Abas principais (Dock flutuante somente ícones):** `Tarefas`, `Agenda`, `Início`, `Finanças` (`Pessoal | Mercado`), `Eventos` + botão orbital `+` (`Cadastro rápido`).
- **Top Bar:** Wordmark `NEXUS`, `✦ IA` (`Gemini Smart Input`), sino do `Assistente de Rotina`, `Pesquisa global` e menu `•••` (`Mais`).
- **Sub-telas imersivas de leitura:** `EventFullDetailScreen` (`025`, `194`), `TransactionFullDetailScreen` (`185`), `GoalFullDetailScreen` (`211`).
- **Formulários e diálogos capturados:** `Novo/Editar objetivo` (`040–041`, `215–217`), `Novo marco` (`212`), `Registrar evolução` (`210`), `Vincular projeto` (`213`), `Editar projeto` (`205–206`), `Detalhes do compromisso` (`187–189`), `Novo lançamento` (`106–110`), `Definir orçamento` (`071`), `Nova meta financeira` (`073`), `Novo empréstimo` (`079`), `Nova compra parcelada` (`083`), `Nova conta/receita recorrente` (`084–085`), `Novo/Editar cartão` (`087`, `091`, `096`), `Saldo atual informado` (`111`), `Nova/Editar frase` (`130`, `132`), `Nova categoria` (`152`).
- **Filtros e utilitários:** `Filtrar lançamentos` (`097–098`), `Filtrar Agenda` (`176`, `201–203`), `Personalizar Dashboard` (`122–128`), `Configurações` (`142–153`), `Backup JSON v9` (`154–156`), `NEXUS-INBOX` (`162–164`), `Diagnóstico` (`166–167`), `Widgets` (`134–135`).

---

## 3. Observações de Identidade Visual, Consistência, Hierarquia e UX

### Fatos Observados (Comprovados nas Capturas)
- **Pontos fortes consistentes:** A direção **Monochrome Tactile Glass + Halftone Orbit** sobre OLED escuro está muito coesa nas telas principais (`001`, `009`, `024`, `025`, `185`, `211`), no Dock flutuante somente ícones, nos filtros `FinanceFilterBottomSheet` (`097–098`), nos gráficos financeiros (`112–115`) e no `TransactionEditorSheet` (`106–110`).
- **Quebra de linguagem visual em formulários e diálogos:** Existe forte contraste entre telas principais refinadas e formulários/diálogos em Material 3 genérico (bordas retangulares `8–10dp`, `OutlinedTextField` stock, `OutlinedButton`, `AlertDialog` estreitos).
- **Cores Material 3 padrão vazando na paleta monocromática:**
  - `Nova conta ou receita recorrente` (`084_03m30s.png`, `085_03m33s.png`) exibe `SegmentedButton` selecionado em **roxo-lavanda** (`✓ Despesa`).
  - `Novo objetivo pessoal` (`040_01m36s.png`, `041_01m38s.png`) e `Editar objetivo` (`216_09m34s.png`) exibem `FilterChip` selecionados em **roxo-lavanda** e cortam `"Concl..."` horizontalmente.
- **Snackbars brancos estourados sobre OLED:** Mensagens de feedback (`090`, `093`, `118`, `122`, `135`, `168`, `211`, `219`) usam barra retangular branca sólida de alto brilho que destoa do acabamento Glass escuro e, em telas com Dock (`090`, `093`, `118`), fica muito colada/sobreposta ao topo da barra flutuante.
- **Contraste prejudicado por Halftone no `Início`:** Em `001_00m00s.png`, `171_07m36s.png` e `221_09m50s.png`, os pontos mais brilhantes da `NexusHalftoneSphere` ficam diretamente atrás de `BTC R$ 339.543,00 +3,69%` na `HomeMarketPulseStrip`.
- **Repetição imediata no `Início`:** Em `001_00m00s.png` e `221_09m50s.png`, o card `Próximo compromisso` repete exatamente o 1º item da lista `Compromissos de hoje` logo abaixo.
- **Agenda com símbolos incompatíveis e barras amarelas genéricas:** Em `186_08m05s.png` e `190_08m21s.png`, compromissos em conflito aparecem como **barras verticais amarelas finas**, compromisso normal como barra cinza, receita `+R$ 720,00` com badge textual `"R$"` amarelo e tarefa como quadrado vazio.
- **Duplicação no `Mercado`:** Em `004–005` e `022`, `Destaques` e `Acompanhamento` exibem os mesmos ativos (USD, EUR, BTC, Mercado Livre) em sequência imediata; em `068_02m48s.png`, cada ação repete ticker/bolsa na mesma entrada.
- **Densidade e mistura de escopo em `Finanças`:** 5 sub-abas sob `Pessoal` (totalizando 2 camadas de abas), com `Orçamentos/Metas` empilhando Orçamentos, Metas Financeiras, Empréstimos e um longo `Histórico recente de alterações` técnico (`006–008`, `076–078`).
- **Kanban com histórico e controle genérico:** `032–035` e `207` exibem coluna `Concluída` com itens antigos e botão retangular `Mover status` em cada card.
- **Cadastro Rápido e `✦ IA`:** `066_02m36s.png` traz o texto técnico `"registrar no banco local"` e a opção `"Planejamento e Objetivos"` (navegação em vez de criação direta); `043_01m44s.png` abre o `Gemini Smart Input` já preenchido com texto de demonstração.
- **Controles de `Lembrete local` e `Antecedência padrão`:** Em `051–052`, `107–110` e `187–189`, usam grade de 6 `OutlinedButton` retangulares destoados das pílulas Glass.

### Hipóteses (Exigem Validação Complementar ou Decisão de Produto)
- **Tema Claro (`LightPalette`):** O vídeo foi gravado integralmente em Tema Escuro; eventuais quebras de contraste em Tema Claro não foram observadas na gravação e devem ser testadas separadamente.
- **Paisagem / Tablet:** A gravação ocorreu em retrato `720×1280`; cortes em `AgendaFilterBottomSheet` e `QuickAddChooserSheet` observados em paisagem não aparecem neste vídeo vertical.
- **Consolidação de `Cartões` e `Orçamentos`:** A redução das 5 sub-abas financeiras e o reposicionamento do `Histórico recente de alterações` dependem da preferência de uso pessoal do proprietário do app.

---

## 4. Resumo dos Problemas Prioritários (com Referências às Capturas)

1. **Vazamento de cores roxo-lavanda Material 3 + `AlertDialog` apertado em formulários** → `040_01m36s.png`, `041_01m38s.png`, `084_03m30s.png`, `085_03m33s.png`, `216_09m34s.png`.
2. **Agenda com barras verticais amarelas/cinzas em compromissos e 5 estilos de badge desalinhados** → `174_07m41s.png`, `186_08m05s.png`, `190_08m21s.png`.
3. **Contraste de `BTC` na `HomeMarketPulseStrip` sobre Halftone + repetição de `Próximo compromisso`** → `001_00m00s.png`, `171_07m36s.png`, `221_09m50s.png`.
4. **Duplicação visual entre `Destaques` e `Acompanhamento` + linhas densas no `Mercado`** → `004_00m08s.png`, `005_00m10s.png`, `022_00m43s.png`, `068_02m48s.png`.
5. **Formulários secundários genéricos (`Projeto`, `Compromisso`, `Empréstimo`, `Parcela`, `Cartão`, `Orçamento`, `Meta`, `Frase`, `Categoria`)** → `071`, `073`, `079`, `083`, `087`, `111`, `130`, `152`, `187`, `205`.
6. **Snackbars brancos de alto contraste colados ao Dock sobre OLED** → `090_03m47s.png`, `093_03m53s.png`, `118_05m06s.png`, `211_09m17s.png`, `219_09m44s.png`.
7. **Fluxo indireto + jargão no `Cadastro rápido` e texto demo hardcoded no `✦ IA`** → `043_01m44s.png`, `066_02m36s.png`.
8. **Sobrecarga de `Orçamentos/Metas` com log técnico de auditoria + switches Material brancos grandes em listas densas** → `007_00m14s.png`, `017_00m32s.png`, `051_02m01s.png`, `078_03m13s.png`.
