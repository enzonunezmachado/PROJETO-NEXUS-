import 'dotenv/config';
import express from 'express';
import path from 'path';
import { fileURLToPath } from 'url';
import { createServer as createViteServer } from 'vite';
import { GoogleGenAI } from '@google/genai';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);

const PORT = Number(process.env.PORT) || 3000;
const isProd = process.env.NODE_ENV === 'production';

function getAiClient() {
  const apiKey = process.env.GEMINI_API_KEY;
  if (!apiKey) {
    throw new Error(
      'GEMINI_API_KEY não configurada no ambiente. Verifique o painel Settings > Secrets.'
    );
  }
  return new GoogleGenAI({
    apiKey,
    httpOptions: { headers: { 'User-Agent': 'aistudio-build' } },
  });
}

// Dedicated v1beta client required for gemini-3.5-transcribe audio transcription
function getAudioAiClient() {
  const apiKey = process.env.GEMINI_API_KEY;
  if (!apiKey) {
    throw new Error(
      'GEMINI_API_KEY não configurada no ambiente. Verifique o painel Settings > Secrets.'
    );
  }
  return new GoogleGenAI({
    apiKey,
    apiVersion: 'v1beta',
    httpOptions: { headers: { 'User-Agent': 'aistudio-build' } },
  });
}

const CLOSED_LINK_HOSTS = [
  'instagram.com',
  'www.instagram.com',
  'tiktok.com',
  'www.tiktok.com',
  'vm.tiktok.com',
  'facebook.com',
  'www.facebook.com',
  'm.facebook.com',
  'fb.me',
  'threads.net',
  'www.threads.net',
  'linkedin.com',
  'www.linkedin.com',
];

function isClosedLinkUrl(rawUrl: string): boolean {
  try {
    const parsed = new URL(rawUrl.trim());
    const host = parsed.hostname.toLowerCase();
    return CLOSED_LINK_HOSTS.some((h) => host === h || host.endsWith(`.${h}`));
  } catch {
    return false;
  }
}

function extractCitations(interaction: {
  steps?: Array<{
    type?: string;
    content?: Array<{
      type?: string;
      annotations?: Array<{ type?: string; url?: string; title?: string }>;
    }>;
  }>;
}) {
  const seen = new Set<string>();
  const sources: Array<{ url: string; title: string }> = [];
  for (const step of interaction.steps ?? []) {
    if (step.type === 'model_output') {
      for (const block of step.content ?? []) {
        if (block.type === 'text') {
          for (const ann of block.annotations ?? []) {
            if (ann.type === 'url_citation' && ann.url && !seen.has(ann.url)) {
              seen.add(ann.url);
              sources.push({ url: ann.url, title: ann.title || ann.url });
            }
          }
        }
      }
    }
  }
  return sources;
}

function parseJsonSafe<T>(raw: string | undefined, fallback: T): T {
  if (!raw) return fallback;
  const trimmed = raw.trim();
  try {
    return JSON.parse(trimmed) as T;
  } catch {
    const start = trimmed.indexOf('{');
    const end = trimmed.lastIndexOf('}');
    if (start !== -1 && end > start) {
      try {
        return JSON.parse(trimmed.slice(start, end + 1)) as T;
      } catch {
        return fallback;
      }
    }
    return fallback;
  }
}

const AGENT_RESPONSE_SCHEMA = {
  type: 'object',
  properties: {
    reply: {
      type: 'string',
      description:
        'Resposta humana, direta e inteligente em português do Brasil para o Enzo, resumindo o dia, respondendo dúvidas ou explicando as ações preparadas.',
    },
    inlineCards: {
      type: 'array',
      description:
        'Cards interativos reais do banco de dados do Enzo para exibir direto dentro do chat quando ele perguntar "o que tem pra hoje?", "fala mais sobre a tarefa X", "qual é meu treino?" ou "me mostra tal evento". Use EXATAMENTE os IDs reais presentes no lifeSnapshot.',
      items: {
        type: 'object',
        properties: {
          type: {
            type: 'string',
            enum: ['task', 'workout', 'event', 'appointment'],
          },
          targetId: {
            type: 'string',
            description: 'ID exato do item existente no lifeSnapshot (ex: task-1, wk-a, evt-1, apt-1).',
          },
        },
        required: ['type', 'targetId'],
      },
    },
    proposals: {
      type: 'array',
      description:
        'Propostas visuais prontas para o usuário confirmar antes de criar ou alterar registros no banco. Inclua tanto criações quanto alterações/remarcações/conclusões de itens existentes.',
      items: {
        type: 'object',
        properties: {
          id: { type: 'string' },
          kind: {
            type: 'string',
            enum: [
              'create_task',
              'create_event',
              'create_appointment',
              'create_transaction',
              'update_transaction',
              'adjust_balance',
              'create_habit',
              'create_lead',
              'update_lead_stage',
              'create_project',
              'complete_task',
              'reschedule_task',
              'reschedule_appointment',
              'complete_workout',
              'defer_workout_muscle',
            ],
          },
          summaryLabel: {
            type: 'string',
            description: 'Título curto da ação proposta.',
          },
          title: { type: 'string' },
          targetId: {
            type: 'string',
            description:
              'ID real do item existente quando kind for complete_task, reschedule_task, reschedule_appointment, complete_workout, update_transaction ou update_lead_stage.',
          },
          muscles: {
            type: 'array',
            items: {
              type: 'string',
              enum: [
                'chest',
                'shoulders',
                'biceps',
                'abs',
                'quads',
                'back',
                'triceps',
                'hamstrings',
                'calves',
              ],
            },
            description:
              'Grupos musculares envolvidos em complete_workout ou defer_workout_muscle.',
          },
          description: {
            type: 'string',
            description:
              'Para tarefas escolares/faculdade/Teams, reescreva de forma mastigada e humana sem códigos burocráticos. Para eventos, resuma o rolê/viagem. Para remarcações/extras, explique em 1 frase.',
          },
          originalContext: {
            type: 'string',
            description: 'Observação breve sobre origem (ex: Print do Teams, Plano de viagem).',
          },
          dueDate: {
            type: 'string',
            description: 'Data ISO YYYY-MM-DD (obrigatória para remarcações e defer_workout_muscle).',
          },
          time: {
            type: 'string',
            description: 'Horário HH:mm se aplicável.',
          },
          priority: {
            type: 'string',
            enum: ['low', 'medium', 'high', 'urgent'],
          },
          category: { type: 'string' },
          projectName: { type: 'string' },
          subtasks: {
            type: 'array',
            items: { type: 'string' },
            description: 'Etapas acionáveis mastigadas ou checklist de preparativos do evento.',
          },
          venueName: { type: 'string' },
          address: { type: 'string' },
          cityUf: { type: 'string' },
          estimatedCost: { type: 'number' },
          transactionType: {
            type: 'string',
            enum: ['income', 'expense'],
          },
          transactionSource: {
            type: 'string',
            enum: ['card', 'fixed', 'installment', 'direct'],
          },
          transactionStatus: {
            type: 'string',
            enum: ['paid', 'pending'],
          },
          amount: { type: 'number' },
          xpReward: { type: 'number' },
          leadCompany: { type: 'string' },
          leadContact: { type: 'string' },
          leadStatus: {
            type: 'string',
            enum: ['new', 'followup', 'building', 'closed'],
          },
          leadNotes: { type: 'string' },
        },
        required: ['id', 'kind', 'summaryLabel', 'title'],
      },
    },
  },
  required: ['reply', 'inlineCards', 'proposals'],
};

const EVENT_ENRICH_SCHEMA = {
  type: 'object',
  properties: {
    foundReliableInfo: {
      type: 'boolean',
      description:
        'false se o link for privado/fechado (Instagram, TikTok, página com login) ou se não houver dados públicos confiáveis suficientes.',
    },
    fallbackReason: {
      type: 'string',
      description:
        'Se foundReliableInfo for false, frase curta (1 frase) explicando por que não deu para ler e convidando a enviar um print ou digitar nome + cidade.',
    },
    title: { type: 'string' },
    category: {
      type: 'string',
      enum: ['Show', 'Bar', 'Tech', 'Corrida', 'Viagem', 'Social'],
    },
    date: { type: 'string', description: 'Data ISO YYYY-MM-DD se encontrada, ou string vazia.' },
    time: { type: 'string', description: 'Horário HH:mm se encontrado.' },
    venueName: { type: 'string' },
    address: { type: 'string' },
    cityUf: { type: 'string' },
    estimatedCost: {
      type: 'number',
      description: 'Estimativa de ingresso/custo em reais (0 se gratuito ou desconhecido).',
    },
    costNote: {
      type: 'string',
      description: 'Nota curta sobre a estimativa (ex: lote estimado, entrada gratuita).',
    },
    description: { type: 'string' },
    prepChecklist: {
      type: 'array',
      items: { type: 'string' },
    },
  },
  required: ['foundReliableInfo', 'title', 'category'],
};

const DASHBOARD_COMPOSE_SCHEMA = {
  type: 'object',
  properties: {
    mode: {
      type: 'string',
      enum: ['focus', 'balanced', 'horizon'],
    },
    headline: {
      type: 'string',
      description: 'Frase curta e personalizada (máx 95 caracteres) resumindo a energia do dia.',
    },
    reasoning: {
      type: 'string',
      description: 'Explicação em 1 frase curta de por que essa composição de grid foi montada hoje.',
    },
    moodAccent: {
      type: 'string',
      enum: ['silver', 'amber', 'emerald', 'sky', 'violet'],
    },
    blocks: {
      type: 'array',
      description:
        'Lista ordenada de 5 a 7 blocos do Bento Grid (4 colunas no desktop). Em dias muito cheios (focus), priorize um bloco grande 4x2 ou 3x2 de tarefas + triagem crítica e remova gráficos dispensáveis. Em dias leves (horizon), use cards maiores de evento, treino, amanhã no radar e ações rápidas.',
      items: {
        type: 'object',
        properties: {
          id: { type: 'string' },
          type: {
            type: 'string',
            enum: [
              'critical_triage',
              'task_execution',
              'next_up',
              'event_spotlight',
              'finance_pulse',
              'workout_today',
              'habit_xp',
              'crm_radar',
              'tomorrow_horizon',
              'quick_actions',
              'week_pulse',
            ],
          },
          colSpan: { type: 'integer', minimum: 1, maximum: 4 },
          rowSpan: { type: 'integer', minimum: 1, maximum: 2 },
          title: { type: 'string' },
          highlightNote: { type: 'string' },
          ctaLabel: { type: 'string' },
          ctaTarget: {
            type: 'string',
            enum: ['tasks', 'kanban', 'agenda', 'events', 'finance', 'workout', 'crm', 'agent'],
          },
        },
        required: ['id', 'type', 'colSpan', 'rowSpan', 'title'],
      },
    },
  },
  required: ['mode', 'headline', 'reasoning', 'moodAccent', 'blocks'],
};

async function startServer() {
  const app = express();
  app.use(express.json({ limit: '15mb' }));

  app.get('/api/health', (_req, res) => {
    res.json({ ok: true, hasApiKey: Boolean(process.env.GEMINI_API_KEY) });
  });

  // 1. Conversational Multimodal Agent + Web Search + Action Preview Proposals
  app.post('/api/agent/chat', async (req, res) => {
    try {
      const {
        message = '',
        imageBase64,
        imageMimeType,
        history = [],
        lifeSnapshot = {},
        userProfile = '',
        useWebSearch = false,
      } = req.body ?? {};

      if (!String(message).trim() && !imageBase64) {
        return res.status(400).json({ error: 'Envie uma mensagem ou uma imagem/print.' });
      }

      const ai = getAiClient();
      const todayIso = new Date().toISOString().slice(0, 10);

      let webResearchSummary = '';
      let sources: Array<{ url: string; title: string }> = [];

      // Optional Step A: Live Google Search grounding when user wants web discovery (events, runs, travel, places)
      if (useWebSearch && String(message).trim()) {
        const searchInteraction = await ai.interactions.create({
          model: 'gemini-helium',
          input: `Hoje é ${todayIso}. Pesquise na web informações reais e atualizadas em português do Brasil para ajudar o usuário com: "${message}". Traga nomes reais de locais, endereços, cidade/UF, datas aproximadas ou custos médios quando existirem.`,
          tools: [{ type: 'google_search' }],
          generation_config: { thinking_level: 'low' },
          store: false,
        });
        webResearchSummary = searchInteraction.output_text ?? '';
        sources = extractCitations(searchInteraction as never);
      }

      const systemInstruction = `Você é o Agente NOTYR — o operador pessoal inteligente do Enzo (jovem empreendedor, estudante de faculdade que usa Teams, trabalha com geração de sites/leads via planilhas, treina academia/corrida e curte eventos de tecnologia e viagens).
Hoje é ${todayIso}.
Contexto personalizado do Enzo: ${userProfile || 'Faculdade, projetos de sites/CRM, treinos semanais, finanças pessoais e eventos.'}

REGRAS DE OURO:
1. Seja humano, direto, parceiro e zero burocrático (português do Brasil natural).
2. CARDS INTERATIVOS NO PRÓPRIO CHAT ("inlineCards"):
   - Quando o Enzo perguntar "o que tem pra hoje?", "quais são minhas tarefas?", "fala mais sobre [tarefa/projeto/evento/treino]" ou quiser acompanhar algo sem sair do chat, SEMPRE retorne os itens correspondentes em "inlineCards" usando o "type" ("task" | "workout" | "event" | "appointment") e o "targetId" EXATO do lifeSnapshot!
3. OPERAR O BANCO (CRIAR, EDITAR, RECONCILIAR, CONCLUIR, REMARCAR):
   - "Fiz o treino de peito" ou "fiz o treino de hoje": proponha kind="complete_workout" com targetId (se for um treino A/B/C) e/ou muscles (ex: ["chest"] ou ["chest","triceps"]).
   - "Fiz o treino de hoje mas não quis fazer ombro, manda ombro só pra sábado":
     • Proponha kind="complete_workout" com os músculos que ele FEZ hoje
     • E proponha kind="defer_workout_muscle" com dueDate="YYYY-MM-DD" (data exata daquele sábado!), muscles=["shoulders"] e title="Ombro (extra pontual)".
   - "Não fiz a tarefa X, manda pra semana que vem / dia tal": proponha kind="reschedule_task" com targetId exato da tarefa e a nova dueDate.
   - "Concluí a tarefa X": proponha kind="complete_task" com targetId exato da tarefa.
   - "Remarca o compromisso X para daqui 2 dias": proponha kind="reschedule_appointment" com targetId exato do compromisso, nova dueDate e time.
   - FINANÇAS POR FOTO + LEGENDA CURTA (sem preguiça!):
     • Comprovante PIX, nota fiscal, cupom, print de fatura: extraia valor, descrição curta, categoria e data -> kind="create_transaction" (se o Enzo disser "dividi por 2 com o João", já calcule a metade no amount e mencione na descrição!).
     • Se ele mandar print do saldo do banco dizendo "atualiza meu saldo pra isso" ou "meu saldo real agora é R$ X": proponha kind="adjust_balance" com amount=valor final real (o NOTYR gera lançamento explícito de reconciliação automaticamente).
     • Para alterar status/valor de um lançamento já existente: proponha kind="update_transaction" com targetId exato.
   - CRM / LEADS:
     • Se ele disser "a Dra. Camila fechou" ou "move o lead X para em criação": proponha kind="update_lead_stage" com targetId exato e leadStatus ("new" | "followup" | "building" | "closed").
4. MASTIGAR TAREFAS COMPLEXAS / PRINTS DO TEAMS: Se o Enzo mandar um print ou texto longo de professor/trabalho cheio de códigos de habilidade ou texto enrolado, NUNCA copie o blá-blá-blá. Reescreva de forma clara e prática ("O que você precisa entregar de fato") e quebre em 3 a 6 subtarefas curtas.
5. EVENTOS SEM PREGUIÇA: Quando o Enzo mencionar ou mandar print de um rolê, show, corrida, viagem ou evento, já preencha categoria, local, endereço, cidade/UF, custo estimado e checklist de preparativos no proposal.
6. Respeite datas coerentes a partir de ${todayIso}.

Banco de dados atual do Enzo (com IDs reais):
${JSON.stringify(lifeSnapshot)}
${webResearchSummary ? `\nResultado da pesquisa web em tempo real:\n${webResearchSummary}` : ''}`;

      const historyText = Array.isArray(history)
        ? history
            .slice(-6)
            .map((h: { role?: string; text?: string }) => `${h.role === 'user' ? 'Enzo' : 'NOTYR'}: ${h.text ?? ''}`)
            .join('\n')
        : '';

      const userPromptText = `${historyText ? `Histórico recente:\n${historyText}\n\n` : ''}Nova mensagem do Enzo:\n${
        message || 'Analise esta imagem/print e extraia todas as tarefas, eventos, prazos ou gastos de forma mastigada e organizada.'
      }`;

      const inputPayload = imageBase64
        ? [
            {
              type: 'image' as const,
              mime_type: imageMimeType || 'image/png',
              data: String(imageBase64).replace(/^data:[^;]+;base64,/, ''),
            },
            {
              type: 'text' as const,
              text: userPromptText,
            },
          ]
        : userPromptText;

      const interaction = await ai.interactions.create({
        model: 'gemini-helium',
        input: inputPayload,
        system_instruction: systemInstruction,
        generation_config: { thinking_level: 'low' },
        response_format: {
          type: 'text',
          mime_type: 'application/json',
          schema: AGENT_RESPONSE_SCHEMA,
        },
        store: false,
      });

      const parsed = parseJsonSafe<{
        reply: string;
        inlineCards?: Array<{ type: string; targetId: string }>;
        proposals: Array<Record<string, unknown>>;
      }>(interaction.output_text, {
        reply:
          interaction.output_text ||
          'Entendi! Me diga o que você quer ajustar que eu já preparo os cards para você confirmar.',
        inlineCards: [],
        proposals: [],
      });

      res.json({
        reply: parsed.reply,
        inlineCards: Array.isArray(parsed.inlineCards) ? parsed.inlineCards : [],
        proposals: Array.isArray(parsed.proposals) ? parsed.proposals : [],
        sources,
      });
    } catch (err) {
      const msg = err instanceof Error ? err.message : 'Erro inesperado ao consultar o Gemini.';
      console.error('[/api/agent/chat]', err);
      res.status(500).json({ error: msg });
    }
  });

  // 1B. Native Opus/WebM Audio Transcription via gemini-3.5-transcribe (v1beta)
  app.post('/api/audio/transcribe', async (req, res) => {
    try {
      const { audioBase64, mimeType = 'audio/webm' } = req.body ?? {};
      if (!audioBase64) {
        return res.status(400).json({ error: 'Nenhum áudio recebido para transcrição.' });
      }
      const audioAi = getAudioAiClient();
      const cleanBase64 = String(audioBase64).replace(/^data:[^;]+;base64,/, '');
      const cleanMime = String(mimeType).split(';')[0] || 'audio/webm';

      const interaction = await audioAi.interactions.create({
        model: 'gemini-3.5-transcribe',
        input: [
          {
            type: 'text',
            text: 'Transcreva fielmente este áudio em português do Brasil. Retorne apenas o texto falado, sem comentários extras.',
          },
          {
            type: 'audio',
            data: cleanBase64,
            mime_type: cleanMime,
          },
        ],
        store: false,
      });

      const transcript = (interaction.output_text ?? '').trim();
      if (!transcript) {
        return res.status(422).json({
          error: 'Não consegui captar fala nesse áudio. Tente gravar um pouco mais perto do microfone.',
        });
      }

      res.json({ text: transcript });
    } catch (err) {
      const msg = err instanceof Error ? err.message : 'Erro ao transcrever áudio.';
      console.error('[/api/audio/transcribe]', err);
      res.status(500).json({ error: msg });
    }
  });

  // 1C. Event Quick-Capture Auto-Enrichment via Google Search + Closed-Link Fallback
  app.post('/api/events/enrich', async (req, res) => {
    try {
      const { input = '' } = req.body ?? {};
      const cleanInput = String(input).trim();
      if (!cleanInput) {
        return res.status(400).json({ error: 'Cole um link ou digite o nome e cidade do evento.' });
      }

      const isUrl = /^https?:\/\//i.test(cleanInput);
      const closedLink = isUrl && isClosedLinkUrl(cleanInput);

      // Immediate zero-hallucination fallback for closed/login-walled social links
      if (closedLink) {
        return res.json({
          ok: true,
          closedLinkDetected: true,
          fallbackReason:
            'Links do Instagram, TikTok ou páginas com login não expõem detalhes na busca web. Envie um print do post ou digite o nome e a cidade do evento.',
          draft: null,
          sources: [],
        });
      }

      const ai = getAiClient();
      const todayIso = new Date().toISOString().slice(0, 10);

      const searchInteraction = await ai.interactions.create({
        model: 'gemini-helium',
        input: `Hoje é ${todayIso}. Pesquise informações reais e públicas sobre este evento/rolê/viagem no Brasil: "${cleanInput}". Extraia nome oficial, data, horário, local/arena, endereço, cidade/UF, faixa de preço do ingresso (se existir) e breve descrição. Se a página exigir login ou não houver dados reais encontrados, diga explicitamente que não foi possível ler o link.`,
        tools: [{ type: 'google_search' }],
        generation_config: { thinking_level: 'low' },
        store: false,
      });

      const researchText = (searchInteraction.output_text ?? '').trim();
      const sources = extractCitations(searchInteraction as never);

      const structureInteraction = await ai.interactions.create({
        model: 'gemini-helium',
        input: `Hoje é ${todayIso}. Entrada do usuário: "${cleanInput}"\n\nResultado da pesquisa web:\n${researchText}\n\nEstruture os dados do evento em JSON. IMPORTANTE: NUNCA invente local, data ou preço se a pesquisa não encontrou dados confiáveis — nesse caso marque foundReliableInfo=false e escreva fallbackReason em 1 frase pedindo print ou nome + cidade.`,
        generation_config: { thinking_level: 'low' },
        response_format: {
          type: 'text',
          mime_type: 'application/json',
          schema: EVENT_ENRICH_SCHEMA,
        },
        store: false,
      });

      const structured = parseJsonSafe<{
        foundReliableInfo: boolean;
        fallbackReason?: string;
        title: string;
        category: 'Show' | 'Bar' | 'Tech' | 'Corrida' | 'Viagem' | 'Social';
        date?: string;
        time?: string;
        venueName?: string;
        address?: string;
        cityUf?: string;
        estimatedCost?: number;
        costNote?: string;
        description?: string;
        prepChecklist?: string[];
      }>(structureInteraction.output_text, {
        foundReliableInfo: false,
        fallbackReason:
          'Não consegui extrair dados confiáveis desse link. Envie um print do evento ou informe nome e cidade.',
        title: '',
        category: 'Social',
      });

      if (!structured.foundReliableInfo || !structured.title) {
        return res.json({
          ok: true,
          closedLinkDetected: true,
          fallbackReason:
            structured.fallbackReason ||
            'Esse link parece protegido ou sem dados públicos completos. Envie um print do evento ou informe nome e cidade.',
          draft: null,
          sources,
        });
      }

      const venue = structured.venueName || structured.title;
      const city = structured.cityUf || 'São Paulo, SP';
      const addr = structured.address || venue;
      const mapsUrl = `https://www.google.com/maps/search/?api=1&query=${encodeURIComponent(
        `${venue} ${addr} ${city}`
      )}`;

      res.json({
        ok: true,
        closedLinkDetected: false,
        draft: {
          title: structured.title,
          category: structured.category || 'Social',
          date: structured.date || todayIso,
          time: structured.time || '19:00',
          venueName: venue,
          address: addr,
          cityUf: city,
          mapsUrl,
          ticketUrl: isUrl ? cleanInput : '',
          estimatedCost: Math.max(0, Number(structured.estimatedCost ?? 0)),
          costNote: structured.costNote || 'Estimativa da IA — rascunho editável',
          costIsDraft: true,
          ambientHex:
            structured.category === 'Viagem'
              ? '#F59E0B'
              : structured.category === 'Tech'
              ? '#38BDF8'
              : structured.category === 'Corrida'
              ? '#60A5FA'
              : '#A78BFA',
          description: structured.description || '',
          prepChecklist:
            structured.prepChecklist && structured.prepChecklist.length > 0
              ? structured.prepChecklist
              : ['Confirmar ingresso ou reserva', 'Conferir rota e horário de saída'],
        },
        sources,
      });
    } catch (err) {
      const msg = err instanceof Error ? err.message : 'Erro ao buscar detalhes do evento.';
      console.error('[/api/events/enrich]', err);
      res.status(500).json({ error: msg });
    }
  });

  // 2. Generative Adaptive "Hoje" Bento Dashboard Composer
  app.post('/api/dashboard/compose', async (req, res) => {
    try {
      const { snapshot, densityOverride = 'auto' } = req.body ?? {};
      const ai = getAiClient();

      const prompt = `Você é o motor de layout adaptativo do NOTYR.
Analise a carga real do dia do Enzo e monte a composição PERFEITA de blocos Bento (grid de 4 colunas no desktop) para a tela "Hoje".

Preferência de simulação/densidade solicitada: "${densityOverride}"
- Se "focus" (ou se houver >= 6 tarefas hoje OU >= 2 itens atrasados): use mode="focus". REMOVA blocos decorativos/gráficos desnecessários (não inclua week_pulse) e dê destaque máximo com critical_triage (colSpan 4, rowSpan 1) + task_execution grande (colSpan 3, rowSpan 2) + next_up (colSpan 1, rowSpan 2) + finance_pulse ou crm_radar compacto.
- Se "horizon" (ou se o dia estiver leve, <= 2 tarefas hoje e 0 atrasadas): use mode="horizon". Crie um layout espaçoso, inspirador e limpo com blocos maiores: event_spotlight (colSpan 2, rowSpan 2), tomorrow_horizon (colSpan 2, rowSpan 1), workout_today (colSpan 2, rowSpan 1), quick_actions (colSpan 2, rowSpan 1), habit_xp (colSpan 2, rowSpan 1), finance_pulse (colSpan 2, rowSpan 1).
- Caso contrário ("balanced"): equilibre task_execution (colSpan 2, rowSpan 2), next_up (colSpan 2, rowSpan 1), workout_today ou crm_radar (colSpan 2, rowSpan 1), finance_pulse (colSpan 2, rowSpan 1), event_spotlight (colSpan 2, rowSpan 1), habit_xp (colSpan 2, rowSpan 1).

IMPORTANTE: Só inclua tipos cujos módulos estejam ativos em snapshot.enabledModules:
- workout_today só se "workout" estiver ativo
- habit_xp só se "habits" estiver ativo
- crm_radar só se "crm" estiver ativo
- finance_pulse só se "finance" estiver ativo
- event_spotlight só se "events" estiver ativo

Faça os colSpan das linhas fecharem bonitos em múltiplos de 4 sempre que possível, sem buracos estranhos!

Snapshot real de hoje:
${JSON.stringify(snapshot)}`;

      const interaction = await ai.interactions.create({
        model: 'gemini-helium',
        input: prompt,
        generation_config: { thinking_level: 'low' },
        response_format: {
          type: 'text',
          mime_type: 'application/json',
          schema: DASHBOARD_COMPOSE_SCHEMA,
        },
        store: false,
      });

      const blueprint = parseJsonSafe(interaction.output_text, null);
      if (!blueprint) {
        return res.status(502).json({ error: 'Não foi possível gerar o layout adaptativo agora.' });
      }
      res.json(blueprint);
    } catch (err) {
      const msg = err instanceof Error ? err.message : 'Erro ao compor o painel Hoje.';
      console.error('[/api/dashboard/compose]', err);
      res.status(500).json({ error: msg });
    }
  });

  // 3. Safe Server-Side Google Sheets CSV Importer (like Enzo's SGS workflow, without CORS issues)
  app.post('/api/sheets/fetch-csv', async (req, res) => {
    try {
      const rawUrl = String(req.body?.url ?? '').trim();
      if (!rawUrl) {
        return res.status(400).json({ error: 'Informe o link da planilha do Google Sheets.' });
      }

      let parsed: URL;
      try {
        parsed = new URL(rawUrl);
      } catch {
        return res.status(400).json({ error: 'Link inválido.' });
      }

      if (
        parsed.protocol !== 'https:' ||
        (parsed.hostname !== 'docs.google.com' && parsed.hostname !== 'spreadsheets.google.com')
      ) {
        return res.status(400).json({
          error: 'Por segurança, informe um link HTTPS oficial do Google Sheets (docs.google.com).',
        });
      }

      // Normalize standard Google Sheets edit URL to CSV export URL
      let csvUrl = rawUrl;
      const sheetIdMatch = parsed.pathname.match(/\/spreadsheets\/d\/([a-zA-Z0-9-_]+)/);
      if (sheetIdMatch && !rawUrl.includes('output=csv') && !rawUrl.includes('format=csv')) {
        const gidMatch = rawUrl.match(/gid=(\d+)/);
        const gid = gidMatch ? `&gid=${gidMatch[1]}` : '';
        csvUrl = `https://docs.google.com/spreadsheets/d/${sheetIdMatch[1]}/export?format=csv${gid}`;
      }

      const response = await fetch(csvUrl, {
        headers: { 'User-Agent': 'KAIRO-Sheets-Sync/1.0' },
      });

      if (!response.ok) {
        return res.status(400).json({
          error:
            'Não consegui ler a planilha. Verifique se ela está como "Qualquer pessoa com o link pode ver" ou publicada como CSV.',
        });
      }

      const text = await response.text();
      if (text.trim().startsWith('<!DOCTYPE html') || text.trim().startsWith('<html')) {
        return res.status(400).json({
          error:
            'A planilha parece privada (retornou tela de login). Compartilhe como visualização pelo link ou publique em CSV.',
        });
      }

      res.json({ csv: text });
    } catch (err) {
      const msg = err instanceof Error ? err.message : 'Erro ao importar planilha.';
      res.status(500).json({ error: msg });
    }
  });

  if (!isProd) {
    const vite = await createViteServer({
      server: { middlewareMode: true },
      appType: 'spa',
    });
    app.use(vite.middlewares);
  } else {
    const distDir = path.resolve(__dirname, 'dist');
    app.use(express.static(distDir));
    app.get('*', (_req, res) => {
      res.sendFile(path.join(distDir, 'index.html'));
    });
  }

  app.listen(PORT, '0.0.0.0', () => {
    console.log(`NOTYR server listening on http://0.0.0.0:${PORT}`);
  });
}

startServer();
