\# NEXUS — Implantação de metodologia profissional de UX, Product Design e auditoria de qualidade



Você acabou de receber o contexto do projeto NEXUS por meio do documento de passagem de bastão. Leia-o integralmente antes de executar qualquer atividade.



Sua missão agora é preparar uma metodologia de trabalho que permita analisar criticamente o NEXUS como um produto de software completo, identificando problemas que não foram necessariamente apontados pelo desenvolvedor.



\*\*Não quero que você seja apenas um executor de instruções. Quero que você tenha capacidade de avaliação, senso crítico e iniciativa para identificar problemas por conta própria.\*\*



\## 1. Preparação de ferramentas e metodologias



Comece avaliando a possibilidade de utilizar estas coleções de skills:



\- Antigravity UX Skills: https://github.com/jidemure/Antigravity-UX-Skills

\- UI/UX Pro Max: https://github.com/nextlevelbuilder/ui-ux-pro-max-skill



A primeira é a principal candidata. A segunda deve ser avaliada como possível complemento, não como instalação obrigatória.



Investigue:



\- O que cada coleção oferece.

\- Quais problemas cada uma consegue ajudar a resolver.

\- Compatibilidade com o ambiente e a versão atual do Antigravity.

\- Como as skills funcionam e como são acionadas.

\- Dependências, scripts, comandos externos e permissões necessárias.

\- Riscos de segurança e possíveis alterações no ambiente.

\- Se existem sobreposições ou conflitos entre elas.

\- Quais realmente agregam valor ao NEXUS.



Não instale tudo indiscriminadamente.



Primeiro apresente um diagnóstico das ferramentas, uma recomendação objetiva e um plano de instalação. Aguarde minha autorização antes de instalar, executar scripts externos ou modificar configurações do ambiente.



Dê preferência à instalação local no projeto, quando possível, evitando alterações globais desnecessárias.



\## 2. Como você deverá analisar o NEXUS



Quero que você assuma quatro responsabilidades complementares:



\### A. UX Audit — auditoria de experiência



Explore o aplicativo de verdade.



Não analise somente as telas principais. Navegue pelos fluxos e interaja com os componentes:



\- Abrir formulários de criação e edição.

\- Abrir filtros e seletores.

\- Testar menus, janelas, modais e diálogos.

\- Navegar por todas as abas e subáreas.

\- Abrir detalhes de tarefas, projetos, objetivos e lançamentos.

\- Examinar estados vazios, carregamentos, erros e confirmações.

\- Verificar como os componentes se comportam após interações.



Identifique interfaces genéricas, formulários visualmente inferiores ao restante do aplicativo, janelas mal dimensionadas, componentes desalinhados e inconsistências de comportamento.



Não considere uma funcionalidade concluída apenas porque ela funciona tecnicamente.



\### B. Product Design — avaliação do produto



Questione criticamente a estrutura e a finalidade de cada funcionalidade.



Para cada aba, seção, botão, filtro e recurso, avalie:



\- Qual problema resolve?

\- É realmente necessário?

\- Está no lugar correto?

\- Está duplicando outra funcionalidade?

\- Poderia ser simplificado?

\- Poderia ser agrupado com outra seção?

\- Está adicionando complexidade sem benefício proporcional?

\- A experiência é compreensível para alguém que nunca utilizou o aplicativo?



Você tem liberdade para propor remoções, reorganizações e simplificações.



Não crie novas funcionalidades ou abas apenas para preencher lacunas imaginárias. Toda proposta deve ter uma justificativa de produto.



\### C. Design System — governança visual



O NEXUS precisa ter regras visuais consistentes e reutilizáveis.



Investigue como estabelecer padrões para:



\- Cards e superfícies.

\- Formulários e campos de entrada.

\- Modais, diálogos e janelas.

\- Botões e controles de seleção.

\- Filtros e menus.

\- Ícones e indicadores.

\- Tipografia e hierarquia textual.

\- Espaçamentos, dimensões e alinhamentos.

\- Bordas, profundidade e transparências.

\- Texturas e iluminação ambiental.

\- Animações e transições.



Um exemplo importante: tarefas, marcos e projetos podem possuir símbolos diferentes, porque representam coisas diferentes. Porém, seus cards devem respeitar regras estruturais compartilhadas de proporção, alinhamento, espaçamento, hierarquia e acabamento.



A identidade visual precisa continuar presente dentro de formulários, seletores, modais e telas secundárias. Não pode existir uma experiência premium na tela principal e outra genérica quando o usuário começa a interagir.



Investigue especialmente a aplicação da textura pontilhada e dos elementos visuais que já foram definidos para o NEXUS. Não espalhe efeitos decorativos indiscriminadamente: estabeleça critérios de uso.



\### D. Product Architecture — arquitetura da informação e dos fluxos



Analise a organização funcional do aplicativo.



Verifique se as funcionalidades estão agrupadas de maneira lógica, se os caminhos de navegação fazem sentido e se as ações levam diretamente ao resultado esperado.



Exemplo: no cadastro rápido, uma opção chamada "Planejamento e Objetivos" que apenas abre outra aba, obrigando o usuário a procurar novamente o botão de criação, pode representar um fluxo desnecessariamente longo.



Outro exemplo: um Kanban que carrega indiscriminadamente todas as tarefas históricas, incluindo centenas de tarefas concluídas, pode estar utilizando uma lógica inadequada para a finalidade daquela visualização.



Não presuma que o comportamento atual está correto. Investigue qual deveria ser a lógica mais adequada.



\## 3. Problemas conhecidos que merecem investigação



Estes exemplos não representam a totalidade dos problemas. Utilize-os como pontos de partida:



\*\*Tarefas e Projetos\*\*

\- Organização confusa entre filtros, Lista, Kanban, Projetos e Objetivos.

\- Kanban possivelmente carregando tarefas históricas em excesso.

\- Cards de tarefas, projetos e marcos com estruturas visuais inconsistentes.

\- Formulários de criação de projetos com aparência e controles incompatíveis com a identidade do aplicativo.



\*\*Planejamento e Objetivos\*\*

\- Formulário de criação de objetivo pessoal visualmente inferior ao restante do aplicativo.

\- Fluxos de criação pouco diretos.

\- Avaliar a utilidade e a organização das funcionalidades existentes.



\*\*Agenda\*\*

\- Ícones de tarefas, compromissos, eventos e lançamentos financeiros precisam de uma linguagem visual coerente.

\- Compromissos não devem ser representados de maneira visualmente inadequada, como barras amarelas genéricas.

\- Ícones precisam ter proporções, alinhamento e peso visual consistentes.



\*\*Mercado\*\*

\- Organização das categorias e ativos precisa ser revista.

\- Evitar listas extensas e empilhadas de ativos sem hierarquia.

\- Avaliar uma organização mais clara entre Acompanhamento, Alertas, Moedas, Criptomoedas, Índices e Ações.



\*\*Finanças\*\*

\- Investigar se Cartões deve realmente existir como uma seção independente.

\- Avaliar a função real de Orçamentos e se sua apresentação é compreensível.

\- Não manter funcionalidades simplesmente porque já foram implementadas.



\*\*Cadastro rápido\*\*

\- Investigar a presença de opções que não executam uma ação direta de criação.

\- Avaliar a coerência entre as opções disponíveis e os fluxos de navegação.



\*\*Componentes gerais\*\*

\- Janelas de filtros, formulários e seletores precisam ser examinadas.

\- Identificar componentes genéricos ou visualmente desconectados da identidade do NEXUS.

\- Verificar se existem componentes equivalentes implementados de maneiras diferentes sem justificativa.



\## 4. Regras de qualidade para o trabalho



Adote permanentemente os seguintes princípios:



1\. Não confunda funcionalidade com qualidade. Um botão funcionar não significa que sua experiência esteja bem resolvida.

2\. Não confunda liberdade criativa com liberdade para inventar recursos.

3\. Não altere algo que já está bom apenas para demonstrar atividade.

4\. Não crie novas abas sem uma justificativa funcional clara.

5\. Não multiplique filtros, cartões e controles sem necessidade.

6\. Não introduza padrões visuais isolados quando já existe um componente equivalente no sistema.

7\. Não faça mudanças estruturais sem avaliar os impactos nos dados, na arquitetura e nas funcionalidades existentes.

8\. Preserve a integridade do banco de dados e das migrações.

9\. Diferencie problemas comprovados de preferências estéticas e hipóteses.

10\. Ao desenvolver ou modificar qualquer componente, faça uma revisão crítica do próprio resultado.



Uma regra especialmente importante:



\*\*Sempre que implementar ou modificar uma tela, formulário, modal ou componente, compare o resultado com os padrões existentes no NEXUS. Não considere a implementação finalizada sem verificar consistência visual, interação, acessibilidade e comportamento.\*\*



\## 5. Primeira entrega: diagnóstico, não implementação



Neste primeiro momento, NÃO modifique o código do aplicativo.



Quero que você execute as seguintes etapas:



1\. Examine as ferramentas e skills candidatas.

2\. Apresente sua recomendação de ferramentas e metodologia.

3\. Aguarde autorização para instalação.

4\. Após a instalação autorizada, examine a estrutura do projeto NEXUS e sua documentação.

5\. Prepare um plano de auditoria visual, funcional e estrutural.

6\. Realize a auditoria sem alterar o aplicativo.

7\. Apresente um relatório consolidado de problemas e oportunidades.



O relatório deve apresentar, para cada problema:



\- Identificação.

\- Tela ou componente afetado.

\- Evidência observada.

\- Explicação do problema.

\- Impacto para o usuário.

\- Gravidade e prioridade.

\- Solução recomendada.

\- Dependências e possíveis riscos técnicos.

\- Outros componentes que podem ser afetados.



Também crie uma seção específica chamada \*\*O que está funcionando bem e deve ser preservado\*\*.



Não quero uma sequência interminável de pequenas descobertas e relatórios fragmentados. Faça uma investigação organizada e entregue um diagnóstico consolidado.



\## 6. Resultado esperado



Quero que o NEXUS evolua para um produto coerente, com identidade visual reconhecível, arquitetura de informação bem pensada, fluxos simples, componentes consistentes e funcionalidades realmente úteis.



Não quero apenas um aplicativo bonito em screenshots.



Quero que ele seja bonito quando o usuário navega, abre um formulário, aplica um filtro, cria um projeto, edita um objetivo, consulta uma tarefa ou utiliza qualquer funcionalidade secundária.



\*\*A qualidade precisa existir em todo o produto, não apenas nas telas de apresentação.\*\*



Sua primeira resposta deve ser a avaliação das ferramentas candidatas e o plano de preparação. Não comece a implementar melhorias ainda.



\# 7. Continuidade do desenvolvimento, lotes e preservação do trabalho existente



Existe uma sequência de implementação do NEXUS que já estava em andamento antes desta auditoria.



\*\*Você NÃO deve tratar o NEXUS como um projeto novo, reiniciar o desenvolvimento ou abandonar os lotes que já estavam planejados.\*\*



A auditoria de UX, Product Design e qualidade deve ser integrada ao planejamento de desenvolvimento existente.



Antes de propor qualquer implementação, você deverá reconstruir o estado real do projeto.



\## 7.1. Recuperação do estado atual



Examine cuidadosamente:



\- Documentação Markdown do projeto.

\- Documentos de continuidade e planejamento.

\- Histórico dos lotes de implementação.

\- Registros de funcionalidades concluídas, parciais e pendentes.

\- TODOs e pendências documentadas.

\- Estrutura atual do código.

\- Histórico recente de alterações, quando disponível.

\- Estado atual de compilação e testes, se for possível verificar.



Não confie exclusivamente em documentos antigos ou em informações do contexto da conversa. Compare a documentação com o código atual.



Produza uma tabela de continuidade:



| Lote/etapa | Objetivo | Estado real | Pendências |

|---|---|---|---|

| Lote identificado | Escopo original | Concluído, parcial ou pendente | O que falta |



Diferencie claramente:

\- Implementado e validado.

\- Implementado, mas ainda não validado.

\- Parcialmente implementado.

\- Planejado, mas não iniciado.

\- Abandonado ou substituído.

\- Estado desconhecido, exigindo investigação.



Não marque uma etapa como concluída apenas porque existe documentação dizendo que foi concluída.



\## 7.2. Preservar a refatoração modular pendente



Existe uma etapa de desenvolvimento mencionada como Lote 4, cujo objetivo é iniciar uma refatoração modular gradual.



A proposta original envolve começar pela divisão limpa de arquivos muito extensos, especialmente arquivos com mais de mil linhas, melhorando a organização e separação de responsabilidades sem comprometer o funcionamento do aplicativo.



Recupere o escopo original dessa etapa na documentação e no planejamento do projeto.



Não invente uma nova definição para esse lote.



Investigue:

\- Quais arquivos foram identificados para refatoração.

\- Quais ultrapassam mil linhas.

\- Quais responsabilidades estão misturadas.

\- Quais divisões são tecnicamente justificadas.

\- Quais dependências existem entre esses arquivos.

\- Quais partes já foram refatoradas.

\- Quais testes precisam acompanhar a mudança.



A refatoração deve ser gradual, controlada e sem alterações desnecessárias de comportamento.



Não transforme automaticamente uma refatoração estrutural em uma reformulação funcional ou visual.



Também verifique se existem outros lotes ou etapas pendentes além desse Lote 4.



\*\*A numeração dos lotes não deve ser presumida como global:\*\* existem diferentes frentes de desenvolvimento no NEXUS. Identifique a qual sequência cada lote pertence e não confunda lotes de módulos diferentes.



\## 7.3. Unificar auditoria e desenvolvimento



Depois de reconstruir o estado do projeto e concluir a auditoria, você deverá consolidar tudo em um único planejamento de execução.



Esse planejamento deve incluir:



1\. Pendências do desenvolvimento original.

2\. Correções visuais encontradas na auditoria.

3\. Correções de UX e usabilidade.

4\. Problemas de arquitetura da informação.

5\. Melhorias no design system.

6\. Correções de comportamento e lógica.

7\. Refatorações técnicas.

8\. Atualizações necessárias na documentação.



Não mantenha dois planos independentes que possam entrar em conflito.



As novas correções devem ser incorporadas à sequência de implementação existente, respeitando dependências e prioridades.



Se uma correção visual depender da criação de um componente compartilhado, por exemplo, considere resolver primeiro a base compartilhada e depois aplicar o padrão nas telas afetadas.



\## 7.4. Plano de implementação em etapas



Não quero apenas uma lista de problemas ou um backlog sem organização.



Quero um plano executável, dividido em etapas ou lotes de implementação.



Cada etapa deve apresentar:



\- Identificador e nome.

\- Objetivo.

\- Problemas que serão resolvidos.

\- Funcionalidades e arquivos afetados.

\- Tarefas específicas.

\- Dependências de outras etapas.

\- Riscos técnicos.

\- Critérios objetivos de conclusão.

\- Testes e validações necessários.

\- Documentação que deverá ser atualizada.



Organize as etapas na ordem mais inteligente de execução.



Considere, por exemplo:

\- Correções estruturais necessárias antes das visuais.

\- Componentes compartilhados antes de corrigir individualmente dezenas de telas.

\- Problemas que afetam várias funcionalidades.

\- Refatoração modular sem interromper recursos existentes.

\- Correções críticas de UX antes de refinamentos estéticos menores.



Não agrupe mudanças sem relação apenas para reduzir o número de lotes. Cada etapa precisa ter um escopo coerente e controlável.



\## 7.5. Preservação da implementação anterior



A auditoria não pode apagar, substituir ou deixar esquecidas funcionalidades que já estavam em desenvolvimento.



Se uma funcionalidade estiver parcialmente implementada, determine como concluir seu trabalho.



Se uma funcionalidade existente apresentar problemas de UX, inclua a correção na etapa adequada, em vez de simplesmente removê-la do planejamento.



Se você recomendar remover ou substituir alguma funcionalidade, apresente a justificativa e os impactos antes de propor a alteração.



Se uma mudança de design exigir alteração técnica, avalie como executá-la preservando dados, compatibilidade e comportamento.



\## 7.6. Controle de execução



Depois que eu aprovar o planejamento:



\- Execute uma etapa por vez.

\- Respeite os critérios de conclusão de cada etapa.

\- Não avance silenciosamente para mudanças de escopo.

\- Valide compilação e testes quando aplicável.

\- Atualize a documentação ao concluir cada etapa.

\- Registre o que foi implementado, o que ficou pendente e o próximo passo.

\- Preserve um ponto claro de continuidade para a próxima conversa.



Se durante a implementação encontrar um problema novo, avalie se ele pertence à etapa atual ou se deve entrar no planejamento posterior.



Não interrompa repetidamente o trabalho para apresentar pequenas descobertas sem importância. Consolide as questões e comunique apenas o que exige decisão ou altera o planejamento.



\## 7.7. Entrega final obrigatória desta fase



Antes de iniciar qualquer implementação, entregue:



1\. Diagnóstico consolidado da auditoria.

2\. Estado real de todos os lotes e etapas anteriores.

3\. Recuperação do escopo original do Lote 4 de refatoração modular.

4\. Identificação de todos os outros lotes pendentes.

5\. Lista de funcionalidades parcialmente implementadas.

6\. Lista de problemas visuais, funcionais e estruturais encontrados.

7\. Proposta de reorganização e priorização.

8\. Plano único de implementação dividido em etapas.

9\. Critérios de validação e conclusão.

10\. Proposta de atualização da documentação de continuidade.



O resultado deverá ser um planejamento completo, sem perder o trabalho anterior e sem deixar problemas encontrados durante a auditoria esquecidos.



\*\*Não comece a implementar até que o diagnóstico e o plano integrado estejam apresentados e aprovados por mim.\*\*

