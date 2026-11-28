# Dossiê de apresentação ao Conselho — Projeto NEXUS

**Data da análise:** 28/11/2026  
**Repositório principal:** [enzonunezmachado/PROJETO-NEXUS-](https://github.com/enzonunezmachado/PROJETO-NEXUS-)  
**Repositório documental relacionado:** [enzonunezmachado/NEXUS-DOCUMENTACAO](https://github.com/enzonunezmachado/NEXUS-DOCUMENTACAO)  
**Branch analisada:** main, em ambos os repositórios  
**Commit de referência do código:** 77c2aaee3b5d8c5bc30e37569b74c61925dc4f4d  
**Commit de referência documental:** 9f0fb3f9d6e056bd38a39fdcfec135a3e646f5ac  
**Finalidade:** apresentar contexto suficiente para uma avaliação independente do Conselho. Este documento não é uma defesa do projeto nem uma solicitação para auditar os repositórios.

---

## 1. Por que este documento existe

Este dossiê apresenta o NEXUS como produto, sistema em desenvolvimento e conjunto de práticas de documentação e continuidade. A análise considera o aplicativo Android, o repositório de código, o repositório documental e a forma como o trabalho é conduzido com assistência de IA.

A questão não é simplesmente se o aplicativo tem muitas funcionalidades ou se a arquitetura parece tecnicamente interessante. O ponto central é avaliar se o NEXUS resolve um problema real de maneira coerente, se a solução atual está adequada ao propósito e se o custo de construir e manter o sistema se justifica.

O Conselho deve avaliar também se a ambição do produto está bem delimitada, se a complexidade acumulada é proporcional ao benefício, se a estrutura de dois repositórios está funcionando e se a maneira de desenvolver com IA aumenta a capacidade de execução ou cria trabalho adicional.

A análise distingue:
- **Fato verificado:** informação observada no código, configuração, documentação ou registro de execução consultado.
- **Estado documentado:** informação registrada pelo projeto, mas que não foi novamente demonstrada em todos os ambientes.
- **Interpretação:** leitura crítica dos fatos e de suas consequências.
- **Lacuna:** informação que não pode ser confirmada com o material disponível.

O estado técnico muda rapidamente. Por isso, os commits de referência acima delimitam o que foi consultado.

## 2. Identidade e propósito do NEXUS

O NEXUS é um aplicativo Android nativo concebido como um **centro de comando pessoal e profissional**. Ele busca reunir, em um mesmo ambiente, informações que normalmente ficam espalhadas entre listas de tarefas, calendários, aplicativos financeiros, anotações, lembretes e conversas.

A intenção não é apenas armazenar registros. O produto pretende ajudar o usuário a recuperar contexto e entender:
- O que está acontecendo agora.
- O que vem a seguir.
- O que exige atenção ou está atrasado.
- Quais compromissos, projetos e responsabilidades estão em andamento.
- Como atividades, eventos, prazos e dinheiro se relacionam.

O problema de origem é a fragmentação da vida cotidiana. Quando cada área é acompanhada em uma ferramenta diferente, o usuário precisa lembrar onde está cada informação, reconstruir relações manualmente e conferir várias fontes para entender sua situação.

O NEXUS tenta reduzir essa carga mental por meio de uma base integrada, com registros de naturezas diferentes, mas relacionados entre si. Uma tarefa pode estar ligada a um projeto ou evento; um gasto pode estar associado a uma tarefa; um compromisso pode aparecer na Agenda sem ser duplicado como uma nova tarefa; e uma fatura pode ser apresentada pelo seu vencimento sem contar novamente cada compra.

O propósito inclui uma dimensão de segurança e tranquilidade operacional: o usuário deve confiar que os registros estão organizados, que os prazos não desapareceram em uma ferramenta separada e que o aplicativo não inventa informações para preencher espaços vazios.

### O que o NEXUS não pretende ser

- Não é apenas um gerenciador de tarefas.
- Não é somente um calendário ou aplicativo de controle financeiro.
- Não é uma corretora, plataforma de recomendação de investimentos ou sistema de negociação.
- Não depende, como princípio atual, de uma conta central, backend proprietário ou sincronização obrigatória em nuvem.
- Não é, no estágio documentado, um produto comercial com modelo de receita validado.
- Não é um agente autônomo que toma decisões ou opera continuamente sem supervisão humana.

A possibilidade de disponibilizar o código como open source foi discutida como caminho futuro, mas não deve ser confundida com uma decisão formal de licença já confirmada.

## 3. Origem, usuário pretendido e evolução da visão

O projeto começou como uma ferramenta pessoal de organização e evoluiu para uma visão mais ampla de integração entre rotina, responsabilidades e finanças. A motivação não foi criar uma aplicação para competir comercialmente com grandes plataformas desde o início, mas construir um sistema que pudesse ser utilizado no cotidiano e que respondesse a necessidades concretas do próprio usuário.

Ao longo das conversas, a visão consolidou alguns princípios:

1. **Redução da carga cognitiva:** o sistema deve assumir parte do trabalho de lembrar, organizar e acompanhar.
2. **Integração sem duplicação:** o mesmo registro pode aparecer em diferentes contextos, mas deve continuar tendo uma única fonte de verdade.
3. **Autonomia dos dados:** priorizar armazenamento local, exportação e restauração sob controle do usuário.
4. **Offline-first:** o núcleo pessoal deve continuar útil sem conexão.
5. **Gratuidade do uso essencial:** evitar que a operação básica dependa de assinatura, API paga ou infraestrutura obrigatória.
6. **Clareza e profundidade progressiva:** mostrar o que importa primeiro e permitir acessar detalhes quando necessário.
7. **Evolução incremental:** desenvolver em lotes, preservando dados, regras e funcionalidades existentes.
8. **Honestidade informacional:** não inventar dados, cotações, status, resultados ou registros.

A visão também foi ampliada para contemplar uso em telas maiores, tablets e ambientes como Samsung DeX, com reorganização real do conteúdo em vez de simplesmente esticar a interface.

É importante observar que a visão é mais ampla que a validação de uso já registrada. O fato de o projeto ter sido pensado para organizar diferentes áreas da vida não prova, por si só, que usuários consigam utilizá-lo de forma consistente ou que a integração reduza efetivamente a carga mental.

## 4. Como o sistema é implementado

### 4.1 Aplicativo Android nativo

O repositório principal contém o aplicativo Android em Kotlin, Jetpack Compose e Material 3. A persistência é feita com Room sobre SQLite local.

**Baseline observada no código consultado:**
- Application ID: com.nexus.app.
- versionCode: 8.
- versionName: 5.3.0.
- minSdk: 26.
- compileSdk e targetSdk: 35.
- Kotlin: 2.1.0.
- Room: 2.6.1.
- Banco Room: versão 8, com 28 entidades.
- Backup: formato JSON v9, com compatibilidade histórica documentada.
- Interface: Jetpack Compose + Material 3.
- Widgets: Jetpack Glance, com quatro widgets nativos.
- Agendamento e notificações: AlarmManager, WorkManager e receivers Android.
- Injeção de dependências: AppContainer manual.
- Organização geral: camadas de dados, domínio, regras, repositórios, ViewModel, telas e componentes.

O código atual possui telas para Home, Agenda, Tarefas e Projetos, Eventos, Planejamento, Finanças, Mercado, configurações, busca global, backup, diagnósticos, widgets, biblioteca de frases e assistente de rotina.

O banco tem entidades para tarefas, subtarefas, recorrências, compromissos, projetos, objetivos, eventos, transações, cartões, faturas, parcelamentos, regras financeiras recorrentes, orçamentos, metas financeiras, empréstimos, cotações, histórico de mercado, favoritos, alertas, categorias, briefings, revisões noturnas, configurações, logs e checklists.

A existência dessas entidades demonstra uma modelagem ampla. Não significa que todos os fluxos possíveis entre elas estejam completos ou igualmente maduros.

### 4.2 Persistência e proteção dos dados

Os dados pessoais são armazenados localmente. O manifesto Android desabilita o backup automático do sistema, e o projeto oferece exportação/importação explícita por meio do Storage Access Framework.

A política técnica é não utilizar migração destrutiva automática. A evolução do banco é feita por migrações explícitas, para reduzir o risco de apagar dados de instalações existentes durante atualizações.

O mecanismo de backup evoluiu para suportar restauração completa e mesclagem incremental. A mesclagem busca preservar registros locais, tratar conflitos e manter coerência entre entidades relacionadas. O formato atual documentado é JSON v9.

Essa parte é central para o propósito do produto: um aplicativo que pretende concentrar informações pessoais e financeiras precisa tratar perda, duplicação e corrupção de dados como riscos de primeira ordem.

Ainda assim, testes unitários de regras de merge não substituem todos os testes de recuperação em aparelhos reais, interrupções abruptas, permissões de armazenamento, versões antigas e diferentes fabricantes Android.

### 4.3 Regras de domínio e integração

O projeto possui regras específicas para agenda, recorrência, finanças, lembretes, navegação e tarefas. A intenção é manter cálculos e regras importantes em componentes testáveis, evitando que cada tela implemente uma interpretação diferente.

A Agenda é uma projeção de registros existentes: compromissos, tarefas com data, eventos, obrigações financeiras relevantes e prazos de projetos. O objetivo é evitar cadastrar o mesmo fato novamente apenas para exibi-lo em outro lugar.

A recorrência de tarefas está implementada com projeção de ocorrências futuras, exceções e materialização sob demanda. A documentação técnica consultada ainda classifica a recorrência de compromissos e eventos como não implementada.

No domínio financeiro, há regras para cartões, faturas, parcelamentos, transações e prevenção de dupla contagem. O projeto procura distinguir compras individuais de cartão e pagamento de fatura, evitando que a mesma obrigação seja contabilizada duas vezes.

### 4.4 Mercado financeiro

O aplicativo inclui um módulo de Mercado informativo, com cotações, histórico, lista de acompanhamento e alertas de preço para um catálogo de 12 ativos.

O módulo não pretende executar ordens nem recomendar compra ou venda. Ele oferece contexto financeiro e depende de fontes externas para atualizar dados. O cache local permite consultar o último estado disponível quando a rede não está acessível.

Essa exceção é importante para interpretar corretamente o termo offline-first: o núcleo pessoal funciona localmente, mas o aplicativo possui integrações externas opcionais, especialmente para cotações.

### 4.5 NEXUS-INBOX e entrada estruturada

Existe uma ponte de entrada chamada NEXUS-INBOX. Ela permite que informações estruturadas sejam preparadas externamente e importadas para o aplicativo.

O fluxo documentado envolve:
1. Preparação de registros em formato estruturado.
2. Publicação desses registros em um repositório GitHub destinado à Inbox.
3. Consulta/sincronização voluntária pelo aplicativo Android.
4. Validação do contrato JSON e prévia antes da gravação.
5. Importação para a base local.

O token de acesso do GitHub é armazenado com criptografia AES/GCM apoiada pelo Android Keystore. A documentação registra que o usuário confirmou uma importação real pelo aplicativo em 26/11/2026.

Essa ponte é uma integração deliberadamente controlada. Ela não equivale a sincronização bidirecional completa, não significa que o ChatGPT tenha acesso direto e irrestrito ao banco local e não deve ser descrita como automação sem supervisão.

A integração bidirecional mais ampla foi posicionada como etapa futura, depois da conclusão do domínio funcional e da estabilização da experiência.

### 4.6 Inteligência artificial

A IA participa principalmente do processo de desenvolvimento, análise, organização de contexto e preparação de entradas estruturadas. O fluxo de trabalho utiliza Google AI Studio e ChatGPT, com o usuário mantendo o controle de decisões, commits, publicação e validação.

O projeto também registra uma ideia de entrada inteligente por texto ou áudio, capaz de transformar linguagem natural em registros estruturados. Essa funcionalidade aparece como backlog/proposta e não deve ser apresentada como recurso já disponível no aplicativo.

Não foi identificada uma dependência obrigatória de API de IA para o funcionamento central do NEXUS. A visão estratégica prefere evitar custos e dependências externas obrigatórias.

## 5. Como o NEXUS é desenvolvido e utilizado na prática

O processo de desenvolvimento é assistido por IA, mas permanece humano no controle.

O usuário atua como coordenador entre as ferramentas: define o problema, recebe análises e prompts, envia instruções ao Google AI Studio, acompanha alterações, realiza operações manuais de GitHub e testa o aplicativo no telefone ou emulador. ChatGPT participa como apoio de arquitetura, análise, planejamento, revisão e continuidade.

O Google AI Studio não deve ser tratado como responsável automático por todas as operações de Git, branches, commits, testes e publicação. O usuário executa ou autoriza essas etapas conforme o fluxo adotado.

O processo evoluiu para lotes delimitados, prompts específicos, critérios de aceite, atualização de documentação e preservação de funcionalidades anteriores. A documentação busca separar:
- O que existe no código.
- O que foi implementado, mas ainda não foi validado.
- O que foi validado por CI.
- O que foi observado em aparelho.
- O que é apenas ideia, proposta ou planejamento.
- O que foi preservado como histórico.

Esse método reduz a chance de uma IA interpretar uma ideia antiga como instrução vigente. Porém, também cria um custo de coordenação: o usuário precisa acompanhar documentos, versões, sincronizações, prompts e divergências entre ferramentas.

O valor desse processo depende de ele permitir construir e manter o aplicativo com menos esforço total do que seria necessário sem essa estrutura. A documentação, isoladamente, não demonstra esse ganho.

## 6. Os dois repositórios e a relação entre eles

O NEXUS utiliza dois repositórios com funções diferentes e complementares.

### 6.1 PROJETO-NEXUS- — repositório ativo

Este é o repositório principal do aplicativo. Contém:
- Código Kotlin e recursos Android.
- Configuração Gradle e dependências.
- Banco Room, entidades, DAOs e migrações.
- Telas, componentes, regras de domínio, repositórios e ViewModel.
- Testes unitários.
- Workflow de GitHub Actions para build e testes Android.
- Protótipos e artefatos web auxiliares.
- Documentação técnica atual em docs/.

Para fatos sobre a implementação, este repositório é a fonte de verdade. O código atual prevalece sobre descrições antigas, snapshots, propostas ou documentos que não foram atualizados.

O commit de referência analisado, 77c2aaee3b5d8c5bc30e37569b74c61925dc4f4d, foi publicado em 28/11/2026 e registra uma reorganização documental em cinco pilares/modularização da documentação. A alteração consultada reorganizou README e arquivos de documentação; não foi identificada como uma alteração de código Android.

### 6.2 NEXUS-DOCUMENTACAO — memória estratégica, espelho e histórico

O segundo repositório preserva o contexto que não deve ser confundido com a especificação técnica executável.

Sua estrutura tem três áreas principais:

**CHATGPT/**
- Visão e princípios estratégicos.
- História e evolução do projeto.
- Decisões estratégicas.
- Ideias e brainstorms.
- Pendências e direção futura.
- Decisões de UX e produto.
- Metodologia de pesquisa e desenvolvimento.
- Propostas, prompts, experimentos e registros de testes.

Essa área ajuda a entender por que o projeto existe, como a visão evoluiu, quais decisões foram consolidadas e quais propostas continuam em análise.

**GOOGLE_IA/**
- Espelho da documentação técnica.
- Orientações de autoridade documental.
- Especificações, arquitetura, modelo de dados, fluxos e design system.
- Estado técnico, roadmap, ADRs e rastreabilidade.
- Contratos de entrada, lacunas e guia operacional.

Essa área foi criada para facilitar a continuidade do trabalho no ambiente Google AI Studio e preservar uma cópia consultável da documentação técnica.

**ARQUIVO/ e docs/**
- Artefatos de transferência.
- Documentos antigos e snapshots.
- Propostas e relatórios históricos.
- Materiais preservados para recuperar decisões e entender a evolução.

Esses arquivos não devem ser tratados automaticamente como especificação atual.

### 6.3 Hierarquia correta entre as fontes

A hierarquia registrada pelo próprio projeto é:

1. Código e configuração atuais do PROJETO-NEXUS-: verdade da implementação.
2. Documentação técnica vigente em docs/ no repositório ativo.
3. GOOGLE_IA/ no NEXUS-DOCUMENTACAO: espelho técnico, subordinado à origem.
4. CHATGPT/ no NEXUS-DOCUMENTACAO: visão, intenção, decisões estratégicas e memória.
5. Propostas, protótipos, relatórios e arquivos históricos: contexto, não autoridade automática.

A visão estratégica não altera sozinha o comportamento do aplicativo. Da mesma forma, o código atual não transforma uma decisão técnica antiga em princípio imutável.

### 6.4 Divergência documental relevante identificada nesta análise

Há uma questão importante na sincronização dos dois repositórios.

O PROJETO-NEXUS- recebeu em 28/11/2026 uma reorganização documental: a branch main passou a apresentar uma estrutura compacta com README e cinco documentos temáticos em docs/. O documento de estado atual registra Room v8, 28 entidades, versionCode 8, versionName 5.3.0 e Backup JSON v9.

Já o espelho GOOGLE_IA/ do NEXUS-DOCUMENTACAO ainda contém documentos técnicos de uma estrutura anterior, com referências a baseline versionCode 7, Room v6, 27 entidades e Backup v7 em alguns arquivos. O registro de sincronização mais recente disponível no repositório documental é de 27/11/2026, anterior à reorganização do repositório ativo em 28/11.

Portanto, **o espelho técnico não deve ser presumido como sincronizado com a estrutura mais recente da main**. A memória estratégica CHATGPT/ continua sendo útil, mas os documentos técnicos espelhados precisam ser comparados com a nova origem antes de qualquer uso operacional.

Essa divergência não significa que o repositório documental perdeu sua função. Significa que a sincronização precisa acompanhar a nova organização e que o Conselho deve avaliar se a separação atual continua clara, sustentável e sem duplicação desnecessária.

## 7. Estado funcional observado e limites conhecidos

O aplicativo possui uma base funcional substancial. Entretanto, há diferenças entre a visão estratégica, a documentação de produto, o código e a experiência validada.

### 7.1 Recursos presentes no código

A documentação atual e a inspeção estrutural do repositório indicam a presença de:
- Home/Dashboard com blocos configuráveis, indicadores e próximos itens.
- Agenda com visões de mês, semana, dia e lista.
- Tarefas, subtarefas, status e quadro Kanban.
- Projetos, objetivos e planejamento.
- Eventos e compromissos.
- Finanças com transações, cartões, faturas, parcelamentos, recorrências financeiras, orçamentos, metas e empréstimos.
- Mercado com cotações, histórico, favoritos e alertas.
- Notificações e lembretes.
- Quatro widgets Android.
- Backup, restauração e mesclagem incremental.
- Busca global, configurações, diagnósticos e personalização.
- Entrada estruturada por meio da Inbox.

### 7.2 Divergência entre a navegação desejada e a navegação atual

A visão estratégica e o documento de UX descrevem uma organização-alvo em cinco destinos: Hoje, Agenda, Tarefas, Planos e Dinheiro.

Entretanto, o código de MainActivity.kt consultado ainda define os destinos principais como Início, Agenda, Tarefas, Finanças e Eventos. Planejamento/objetivos é acessado por uma sub-rota, e Mercado também aparece como subárea.

O documento de estado atual registra a migração visual para os cinco destinos desejados como próximo passo de engenharia. Assim, a navegação descrita na visão não deve ser confundida com a navegação atualmente implementada.

### 7.3 Pendências e inconsistências funcionais

Entre as pendências documentadas:
- Recorrência de compromissos e eventos ainda não implementada, embora a recorrência de tarefas esteja disponível.
- Método legado de observação da Agenda ainda convive com o AgendaEngine e está registrado como integração a unificar.
- Há um comportamento de checklist/subtarefa cuja persistência ocorre antes da confirmação de salvar, registrado como parcialmente pendente.
- A reformulação da navegação para Hoje, Agenda, Tarefas, Planos e Dinheiro ainda aparece como etapa de engenharia.
- A entrada inteligente por IA está no backlog, não implementada como experiência completa.
- A integração bidirecional ChatGPT ↔ NEXUS está planejada para etapa futura.
- Alguns fluxos de entidades relacionadas ainda aparecem como parciais na matriz de rastreabilidade.

O registro de lacunas do espelho técnico também identifica trabalho relevante para recorrência de compromissos/eventos, incluindo modelo, exceções, lembretes, backup, migração, contrato da Inbox e validação em aparelho.

### 7.4 Redesign e evolução da experiência

O repositório documental contém uma iniciativa ampla de reformulação da experiência: arquitetura da informação, linguagem visual, componentes, fichas, relações, navegação, adaptação a telas maiores e microinterações.

A iniciativa busca uma experiência mais expressiva e bem composta, mas preserva a identidade sóbria do NEXUS. Uma referência externa foi discutida como inspiração parcial, não como cópia.

O estado documentado dessa reformulação é EM ANÁLISE. Propostas, protótipos e documentos conceituais não autorizam automaticamente a implementação. A intenção é primeiro entender e consolidar o domínio funcional, depois decidir a arquitetura da informação e, por fim, evoluir visualmente em lotes.

Isso é uma escolha de governança relevante: evita transformar uma proposta visual atraente em uma reescrita prematura do núcleo técnico.

## 8. Testes, validação e evidências de uso

Há testes unitários no repositório para regras, recorrência, backup, mesclagem, entrada estruturada, mercado, navegação e outros domínios.

O documento de estado atual, atualizado em 28/11/2026, registra:
- GitHub Actions verde.
- 21 suítes de teste.
- 170 testes unitários anotados com @Test passando.
- BUG-001, relacionado à perda de estado ao girar/redimensionar, marcado como resolvido e validado em emulador MEmu em 28/11/2026.

Também foi consultada a execução GitHub Actions #130, associada ao commit de referência 77c2aaee3b5d8c5bc30e37569b74c61925dc4f4d. A execução terminou com conclusão success em 28/11/2026. O workflow executa testes unitários e build Debug; a geração de Release depende da configuração de secrets de assinatura.

Há ainda evidência de uso prático limitada:
- O usuário relatou ter utilizado a ponte NEXUS-INBOX para importar registros reais no aplicativo.
- Um perfil de teste simulado, Gabriel, foi restaurado e explorado pelo usuário. O relatório registra uma avaliação inicial positiva da Agenda e dos alertas.
- Os perfis Helena e Ricardo aparecem como pendentes de exploração no relatório consultado.
- O repositório contém backups de teste com dados simulados para diferentes perfis.

Essas evidências são relevantes, mas não equivalem a um estudo de usabilidade, teste com amostra de usuários, acompanhamento longitudinal ou validação de que o NEXUS reduz a carga mental no cotidiano.

**Limite importante:** CI verde e testes unitários passando demonstram que determinadas verificações automatizadas foram aprovadas. Não provam ausência de bugs, validação de todos os fluxos, segurança absoluta, boa experiência em todos os aparelhos ou utilidade para outras pessoas.

## 9. Recursos, dependências e custos

O projeto é desenvolvido com ferramentas e serviços que permitem uma operação de baixo custo, mas não é livre de dependências.

Dependências técnicas e operacionais:
- Android, Kotlin, Gradle, Jetpack Compose e Room.
- GitHub para versionamento, armazenamento do código e workflow de CI.
- Google AI Studio e ChatGPT como ferramentas de assistência ao desenvolvimento.
- Provedores externos para cotações do Mercado.
- GitHub para a ponte de entrada estruturada.
- Dispositivo Android ou emulador para validações práticas.
- Tempo humano para coordenar prompts, revisar alterações, atualizar documentação e testar.

A arquitetura atual evita servidor próprio obrigatório, login central e armazenamento remoto obrigatório de dados pessoais. Isso reduz custos de infraestrutura e dependência operacional, mas transfere para o usuário a responsabilidade de backups, transferência entre aparelhos e controle de acesso aos arquivos exportados.

Não foi identificado um modelo de receita ou uma estratégia comercial validada. A finalidade inicial é uso pessoal; uma possível disponibilização pública/open source permanece uma possibilidade, não um produto de mercado validado.

O custo mais visível pode não ser financeiro, mas de complexidade e manutenção: quanto maior o número de módulos, regras, documentos e integrações, maior o esforço para manter tudo coerente.

## 10. Pontos fortes e riscos estruturais

### Pontos fortes observáveis

1. **Problema compreensível:** fragmentação de informações e carga mental são problemas reais e fáceis de reconhecer.
2. **Proposta integrada:** o NEXUS tenta resolver relações entre tempo, tarefas, eventos e dinheiro, em vez de apenas juntar listas.
3. **Autonomia:** o armazenamento local e a exportação explícita são coerentes com privacidade e controle do usuário.
4. **Cuidado com integridade:** migrações explícitas, backup versionado e testes de mesclagem são preocupações adequadas para dados pessoais.
5. **Regras de domínio testáveis:** a separação de motores e regras reduz a dependência de lógica espalhada nas telas.
6. **Desenvolvimento incremental:** os lotes, critérios de aceite e distinção entre proposta e implementação ajudam a controlar mudanças.
7. **Evidência de execução:** há aplicativo compilado por CI, testes automatizados e algumas validações práticas relatadas.

### Riscos e tensões que merecem avaliação independente

**1. Amplitude excessiva do produto**

O NEXUS tenta reunir muitos domínios: agenda, tarefas, eventos, projetos, objetivos, finanças, mercado, rotinas, widgets, busca, backup e integrações. Essa amplitude pode ser uma vantagem se as conexões forem realmente úteis, mas também pode gerar um aplicativo pesado de compreender, construir e manter.

O Conselho deve avaliar se todos esses domínios são necessários para resolver o problema central ou se o produto precisa de um núcleo menor.

**2. Complexidade de integração**

A proposta de valor depende de os módulos funcionarem juntos sem duplicação, inconsistência ou surpresa. Isso é mais difícil do que construir cada módulo isoladamente. A presença de métodos legados, pendências de recorrência e fluxos parciais mostra que a integração continua sendo um desafio real.

**3. Risco de documentação superar a realidade**

O projeto possui grande volume de documentação estratégica, técnica, histórica e de propostas. Isso ajuda a continuidade, mas pode gerar esforço de manutenção e divergências entre fontes. A diferença de estado entre o repositório ativo e o espelho técnico é um exemplo concreto.

**4. Dois repositórios podem gerar ambiguidade**

A separação de código e memória tem justificativa clara. Porém, se os documentos espelhados não forem sincronizados após mudanças na origem, o sistema de continuidade pode induzir agentes a usar versões antigas. O valor da separação depende de uma rotina simples, confiável e verificável de sincronização.

**5. Dependência do coordenador humano**

O fluxo de desenvolvimento com IA depende bastante de uma pessoa que transporta contexto, prompts, resultados, arquivos, commits e testes entre ferramentas. Isso pode ser adequado para um projeto pessoal, mas pode se tornar um gargalo se o objetivo for colaboração, escala ou continuidade por terceiros.

**6. Arquivos centrais extensos**

A inspeção da árvore revela arquivos muito grandes, como NexusRepository.kt, MainActivity.kt e diversos editores/telas. Mesmo com separação por domínios, arquivos extensos podem aumentar custo de compreensão, revisão, manutenção e risco de regressões.

**7. Validação de produto ainda limitada**

Há testes automatizados e exploração inicial, mas não há evidência suficiente de uso prolongado por um grupo variado de pessoas. A hipótese de que o NEXUS reduz carga mental precisa ser observada no uso real, não apenas inferida a partir da arquitetura.

**8. Offline-first não elimina todas as questões de privacidade**

O núcleo local reduz exposição de dados, mas o Mercado e a Inbox utilizam rede. É necessário avaliar provedores, permissões, metadados transmitidos, armazenamento de tokens, backups e o comportamento real das integrações. Não se deve prometer privacidade absoluta.

**9. Risco de polimento antes de validação**

A identidade visual, a adaptação a tablets e a reformulação ampla podem melhorar muito a experiência. Mas é preciso evitar que refinamento visual e documentação consumam o tempo destinado a corrigir os fluxos que ainda não estão completos ou a observar o uso cotidiano.

**10. Escopo pessoal versus produto para terceiros**

A solução pode ser muito adequada às necessidades do criador sem necessariamente ser simples ou útil para outras pessoas. O Conselho deve separar valor como ferramenta pessoal, qualidade como software e potencial como produto público/comercial.

## 11. O que está demonstrado e o que ainda não está

| Dimensão | Situação observada |
|---|---|
| Aplicativo Android nativo | Existe no repositório ativo |
| Persistência Room local | Implementada, versão 8 e 28 entidades |
| Backup JSON v9 | Implementação e testes registrados |
| Migrações não destrutivas | Regra presente no código e documentação |
| Agenda integrada | Implementada, com pendências de integração registradas |
| Recorrência de tarefas | Implementada |
| Recorrência de compromissos e eventos | Não implementada no estado documentado |
| Mercado informativo | Implementado com dependências externas e cache |
| Widgets Android | Quatro widgets presentes no código |
| Inbox estruturada | Implementada; importação real relatada pelo usuário |
| IA para entrada natural por texto/voz | Ideia/backlog, não recurso completo implementado |
| Integração bidirecional com ChatGPT | Planejada para etapa futura |
| Redesign amplo | Em análise; não é autorização de implementação |
| Build e testes automatizados | Última execução consultada concluída com sucesso |
| Validação ampla com usuários | Não demonstrada |
| Redução comprovada de carga mental | Não demonstrada por estudo ou medição |
| Modelo comercial/receita | Não definido nem validado |
| Sincronização documental atual entre os dois repositórios | Divergência identificada após a reorganização de 28/11 |

## 12. Questão central para o Conselho

O NEXUS combina uma hipótese de produto plausível com uma implementação técnica substancial. A questão é se essa combinação está resolvendo o problema de forma proporcional à complexidade criada.

O Conselho deve considerar pelo menos quatro perspectivas:

1. **Ferramenta pessoal:** o aplicativo atende de fato à rotina e às necessidades que motivaram sua criação?
2. **Produto de software:** a integração entre domínios é uma vantagem real ou uma fonte de complexidade maior que o benefício?
3. **Arquitetura e manutenção:** a estrutura técnica e documental é sustentável para o ritmo e os recursos disponíveis?
4. **Evolução futura:** o projeto deve continuar amplo, reduzir escopo, reorganizar a arquitetura, simplificar os repositórios ou concentrar-se em validar um núcleo menor?

Não existe obrigação de recomendar continuidade integral. É legítimo concluir que o projeto deve ser reduzido, reformulado, pausado, dividido ou até encerrado em sua forma atual, caso os benefícios não justifiquem o custo.

## 13. Limitações desta apresentação

Este dossiê foi construído a partir da inspeção dos arquivos e estruturas disponíveis nos dois repositórios na branch main, de documentos de estado, especificações, registros estratégicos, testes documentados e metadados de execução do GitHub Actions.

Não representa:
- Uma auditoria linha a linha de todos os arquivos Kotlin.
- Uma execução independente de todos os testes.
- Uma auditoria de segurança ou privacidade.
- Um teste de usabilidade conduzido com usuários externos.
- Uma validação de todos os fluxos em diferentes aparelhos.
- Uma confirmação de que todas as propostas documentadas foram aprovadas.
- Uma comparação completa com todos os aplicativos concorrentes.

Há arquivos históricos extensos e relatórios de propostas que não foram integralmente reproduzidos neste documento. Quando os materiais divergiam, foi priorizado o código atual para fatos de implementação e a memória estratégica para intenção e decisões, registrando as divergências relevantes.

A conclusão do Conselho deve levar em conta essas limitações e não preencher lacunas com suposições.

## 14. Instrução ao Conselho do Antigravity

Você está recebendo este dossiê como contexto consolidado do projeto NEXUS.

**Não faça uma auditoria dos repositórios GitHub nem solicite acesso para inspecionar seus arquivos.** A investigação documental e técnica preparatória já foi realizada para produzir esta apresentação. Use o dossiê como base da avaliação e questione também suas próprias afirmações quando houver lacunas, contradições ou inferências não demonstradas.

Sua função é avaliar o projeto de maneira independente, não validar o criador nem defender o trabalho já realizado.

Diretrizes para a avaliação:

1. Não presuma que um projeto tecnicamente complexo é automaticamente um bom produto.
2. Não presuma que a amplitude de funcionalidades é uma vantagem. Avalie se cada domínio contribui para o problema central.
3. Diferencie claramente fatos, inferências, hipóteses e informações ausentes.
4. Apresente o argumento mais forte a favor do NEXUS e o argumento mais forte contra sua forma atual.
5. Avalie separadamente o valor como ferramenta pessoal, a qualidade técnica, a sustentabilidade da manutenção e o potencial de uso por terceiros.
6. Examine se a separação entre PROJETO-NEXUS- e NEXUS-DOCUMENTACAO é necessária e sustentável ou se está criando duplicação e risco de divergência.
7. Considere se a documentação e o fluxo de trabalho com IA estão ajudando a construir o produto ou se passaram a consumir uma parcela desproporcional do esforço.
8. Não recomende construir mais módulos, documentos ou automações como resposta padrão. Considere simplificação, redução de escopo, consolidação, pausa ou encerramento.
9. Não trate CI verde como prova de qualidade de produto, nem ausência de reclamações como prova de usabilidade.
10. Se a conclusão for desfavorável, diga diretamente. Não suavize o diagnóstico apenas porque já existe muito trabalho investido.
11. Se faltar informação para decidir, identifique exatamente o que falta e proponha o experimento mais barato e decisivo para obtê-la.
12. Não confunda a navegação desejada, propostas de redesign ou ideias de IA com funcionalidades já implementadas.

### Entregáveis esperados do Conselho

- Diagnóstico objetivo do problema que o NEXUS pretende resolver.
- Avaliação da adequação da solução atual ao problema.
- Principais forças e fragilidades, priorizadas por impacto.
- Avaliação da complexidade e da sustentabilidade técnica/documental.
- Identificação do que deveria ser mantido, simplificado, removido, adiado ou validado.
- Um plano curto de validação baseado em uso real, com critérios observáveis.
- Uma decisão final clara, escolhendo entre: **continuar como está, continuar com redução de escopo, reformular, dividir, pausar ou encerrar**.
- Justificativa da decisão, riscos e condições para reconsiderá-la.

**Pergunta central:** O NEXUS, na forma atual e com a arquitetura de produto, código e documentação que possui, é uma ferramenta adequada para resolver o problema que motivou sua criação — e o benefício que oferece justifica sua complexidade e seu custo de manutenção?

A avaliação deve ser independente, crítica e prática. O objetivo não é preservar o projeto a qualquer custo; é descobrir qual caminho faz mais sentido diante das evidências.


---

## 15. Investigação adicional: como antecipar lacunas de produto e implementação

Além de avaliar o estado atual do NEXUS, o Conselho deve analisar uma questão de engenharia de produto que é central para sua evolução:

**Como desenvolver o NEXUS de modo sistemático para descobrir necessidades, capacidades ausentes e inconsistências antes que elas só sejam percebidas quando um usuário encontra um caso específico?**

O problema pode ser ilustrado pela recorrência. O aplicativo passou a oferecer tarefas recorrentes. Porém, compromissos e eventos também podem se repetir na vida real: uma consulta semanal, uma reunião mensal, uma aula em dias fixos, um evento periódico. Se ninguém levantar esses cenários durante o planejamento, a ausência só aparece quando alguém tenta cadastrar um compromisso recorrente. Nesse momento, a equipe precisa voltar ao domínio, rever arquitetura, persistência, agenda, lembretes, backup, importação e testes para acrescentar uma capacidade que poderia ter sido identificada antes.

Esse exemplo não deve ser tratado como uma solicitação isolada para implementar recorrência em tudo. Ele representa uma classe de lacunas: funcionalidades que existem em um módulo, mas não foram avaliadas em outros contextos onde a mesma necessidade conceitual também pode ocorrer.

### 15.1 O que queremos descobrir

O Conselho deve investigar métodos concretos para reduzir a dependência de ideias espontâneas do criador e de problemas descobertos tardiamente. Considere, entre outros:

- **Análise de domínio:** como decompor cada área do NEXUS em conceitos, capacidades, regras, estados, relações e operações necessárias?
- **Matriz de capacidades transversais:** como identificar recursos que podem ser necessários em várias entidades ou módulos, como recorrência, lembretes, anexos, histórico, arquivamento, busca, filtros, notificações, sincronização, importação/exportação e permissões?
- **Simetria e assimetria entre módulos:** como detectar que tarefas suportam uma capacidade, enquanto compromissos ou eventos não, e decidir se isso é uma lacuna real ou uma diferença intencional?
- **Cenários e jornadas:** como derivar casos de uso a partir da rotina real do usuário, incluindo exceções, mudanças, cancelamentos, atrasos, conflitos e situações pouco frequentes?
- **Análise de ciclo de vida:** como avaliar o que acontece com um registro desde sua criação até edição, repetição, conclusão, cancelamento, arquivamento, exclusão, restauração e exportação?
- **Consistência entre camadas:** como garantir que uma capacidade planejada considere interface, modelo de dados, regras de domínio, persistência, agenda, notificações, widgets, backup, Inbox, migrações e testes, quando aplicável?
- **Análise de impacto e dependências:** como descobrir antecipadamente quais partes do sistema precisam mudar quando uma nova capacidade é adicionada?
- **Critérios de completude:** como definir o que significa uma funcionalidade estar realmente concluída, além de compilar e passar nos testes já existentes?
- **Validação por contraexemplos:** como tentar quebrar uma proposta antes de implementá-la, procurando cenários que contradigam suas premissas?
- **Referências externas e padrões de mercado:** como aprender com padrões consolidados de calendários, gerenciadores de tarefas e sistemas financeiros sem copiar funcionalidades indiscriminadamente?

### 15.2 A expectativa não é prever tudo

Não se espera que o Conselho proponha um método capaz de antecipar qualquer necessidade futura. Isso seria impossível e poderia levar a excesso de engenharia, abstrações prematuras e funcionalidades que ninguém usa.

A meta é construir uma forma de raciocínio e revisão que aumente a chance de descobrir lacunas previsíveis a partir do domínio já conhecido. Por exemplo: se o NEXUS já possui tarefas, compromissos e eventos, é razoável perguntar quais capacidades compartilhadas ou distintas cada tipo de registro precisa ter. Isso não significa que todos devam receber exatamente os mesmos campos ou comportamentos.

O método deve ajudar a distinguir:
1. Capacidade essencial para coerência do domínio.
2. Capacidade útil, mas opcional.
3. Diferença intencional entre tipos de registro.
4. Caso raro que pode esperar por evidência de uso.
5. Complexidade que não vale a pena introduzir.

### 15.3 Que tipo de resposta esperamos

Não basta recomendar genericamente “fazer mais testes”, “usar boas práticas” ou “documentar melhor”. O Conselho deve propor um método aplicável ao NEXUS, com etapas, artefatos e critérios claros. Explique, por exemplo:

- Em que momento do desenvolvimento esse exame deve acontecer.
- Quais perguntas devem ser feitas antes de aprovar uma funcionalidade.
- Como mapear capacidades por entidade e por módulo.
- Como verificar dependências e efeitos colaterais entre módulos.
- Como derivar cenários de teste a partir dos requisitos e dos casos de uso.
- Como identificar lacunas sem transformar o planejamento em uma pesquisa interminável.
- Como estabelecer uma definição verificável de pronto para cada funcionalidade.
- Como manter o método leve o suficiente para uma pessoa coordenando o desenvolvimento com ferramentas de IA.

Se possível, demonstre o método usando o próprio exemplo de recorrência: parta da existência de tarefas, compromissos e eventos e mostre como uma análise sistemática teria revelado a necessidade de avaliar recorrência para cada tipo de registro, sem presumir que a solução técnica deva ser idêntica.

O resultado desejado é um **processo de desenvolvimento orientado por domínio, cenários, dependências e critérios de completude**, capaz de encontrar lacunas conhecidas ou deriváveis antes que virem surpresas durante o uso.

### 15.4 Limite de escopo desta investigação

Esta solicitação é conceitual e estratégica. O Conselho não deve criar agora um sistema automático de documentação, triagem de recomendações, sincronização entre agentes, recebimento de avaliações ou incorporação automática de decisões.

A avaliação será lida e considerada manualmente pelo responsável pelo projeto. Nenhuma recomendação do Conselho será implementada automaticamente ou considerada aprovada apenas por ter sido apresentada.

O objetivo desta rodada é entender se esse método é necessário, qual seria sua forma adequada e quais princípios deveriam orientar seu desenho. A decisão de construir qualquer mecanismo posterior fica fora do escopo desta apresentação.

### Pergunta adicional ao Conselho

**Como podemos desenvolver o NEXUS de forma que suas necessidades previsíveis sejam descobertas sistematicamente antes da implementação, reduzindo lacunas funcionais e retrabalho, sem cair em planejamento infinito, abstrações prematuras ou funcionalidades desnecessárias?**
