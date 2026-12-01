# Pontos de Atenção & Segurança — Evolução NEXUS 2.0

> **Contexto deste documento:** Estes são apontamentos levantados após uma revisão crítica do `NEXUS_2_MASTERPLAN.md`. O objetivo **não** é engessar, desistir da visão ou ditar como construir, mas adicionar uma camada extra de segurança para que a evolução do app aconteça sem quebrar o que já funciona e mantendo o projeto saudável.

---

## 1. Blindagem de Dados, Backups e Migration (Room v8 → v9)
- **Compatibilidade do `BackupMergeEngine.kt`:** Ao adicionar `coverUri` / `coverTintMonochrome` na migration v8 → v9 e reintroduzir/conectar telas de Finanças e Mercado, vale atenção redobrada para garantir que backups JSON antigos continuem restaurando sem erros silenciosos ou perda de dados.
- **Testes como rede de proteção:** Manter a suíte atual (170+ testes unitários) rodando e verde a cada etapa é o principal seguro contra regressões, especialmente se houver fatiamento de arquivos grandes como `NexusRepository.kt` e `BackupMergeEngine.kt`.

## 2. Segurança e Confiabilidade na Camada de IA (Gemini Flash)
- **Preview e confirmação antes de gravar:** Como o Gemini vai gerar JSON estruturado para Tarefas, Eventos e Finanças, é importante prever uma etapa clara de conferência/preview (ou desfazer rápido) antes de persistir no Room, evitando valores errados ou registros duplicados.
- **Comportamento offline e limites de API:** O NEXUS é *local-first*. Vale considerar como o fluxo de entrada inteligente se comporta quando o aparelho estiver sem internet, se a cota da API falhar, e como proteger a API key no projeto.

## 3. Estética, Fluidez em Hardware Real e Otimização Futura
- **Foco em design limpo estilo iOS (sem precisar forçar 120fps):** A prioridade é o visual elegante (OLED `#050506`, Glass, cantos arredondados, sensação tátil), não animações pesadas a 120fps.
- **Atenção com `RenderEffect` e emulador vs. aparelho físico:** Efeitos de blur em tempo real e Canvas animado podem se comportar de forma bem diferente no emulador MEmu e em um celular Android real (bateria, aquecimento e eventuais engasgos).
- **Etapa futura de otimização:** Já deixar no radar que, após implementar e testar o visual novo na prática, pode ser necessário fazer uma rodada dedicada de otimização de performance/renderização caso algum efeito pese no uso real.

## 4. Ritmo de Construção e Refatoração Segura
- **Cuidado ao misturar refatoração massiva com features novas:** Quebrar os 19 arquivos >1.000 linhas ao mesmo tempo em que se redesenha a UI inteira e se integra IA + capas aumenta bastante o risco de conflitos ou branches quebrados por vários dias.
- **Entregas incrementais e testáveis:** Mesmo mantendo toda a ambição do Masterplan 2.0, vale fatiar a execução em passos menores e independentes onde o app continua compilando e utilizável a cada entrega.

## 5. Dependências Externas e Ergonomia de Uso
- **APIs gratuitas de capas/mercado:** Serviços externos gratuitos (Wikimedia, Openverse, Pexels, cotações) podem mudar limites ou falhar; ter fallbacks locais (como seleção da galeria + filtro P&B) garante que a experiência nunca trave.
- **Atrito na consulta rápida:** Ao evoluir de *Bottom Sheets* para páginas inteiras imersivas (`EventDetailScreen` / `TaskDetailScreen`), vale observar na prática se o fluxo de consultas rápidas do dia a dia continua ágil e confortável.
