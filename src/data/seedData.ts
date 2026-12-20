import type { DashboardBlueprint, KairoState } from '../types/kairo';

export function getTodayIso(offsetDays = 0): string {
  const d = new Date();
  d.setDate(d.getDate() + offsetDays);
  const year = d.getFullYear();
  const month = String(d.getMonth() + 1).padStart(2, '0');
  const day = String(d.getDate()).padStart(2, '0');
  return `${year}-${month}-${day}`;
}

export function buildLocalBlueprint(
  state: Pick<
    KairoState,
    'tasks' | 'appointments' | 'events' | 'crmLeads' | 'enabledModules'
  >,
  override: 'auto' | 'focus' | 'horizon' = 'auto'
): DashboardBlueprint {
  const today = getTodayIso(0);
  const openTasks = state.tasks.filter((t) => t.status !== 'done');
  const overdue = openTasks.filter((t) => t.dueDate && t.dueDate < today);
  const dueToday = openTasks.filter((t) => t.dueDate === today);
  const activeMode: 'focus' | 'balanced' | 'horizon' =
    override === 'focus'
      ? 'focus'
      : override === 'horizon'
      ? 'horizon'
      : overdue.length >= 2 || dueToday.length >= 5
      ? 'focus'
      : overdue.length === 0 && dueToday.length <= 1
      ? 'horizon'
      : 'balanced';

  const m = state.enabledModules;

  if (activeMode === 'focus') {
    const blocks: DashboardBlueprint['blocks'] = [
      {
        id: 'blk-triage',
        type: 'critical_triage',
        colSpan: 4,
        rowSpan: 1,
        title: 'Triagem Crítica do Dia',
        highlightNote: 'Gráficos ocultos hoje para priorizar execução limpa.',
        ctaLabel: 'Abrir Kanban',
        ctaTarget: 'kanban',
      },
      {
        id: 'blk-tasks',
        type: 'task_execution',
        colSpan: 3,
        rowSpan: 2,
        title: 'Fila de Execução — Hoje',
        highlightNote: 'Conclua direto daqui sem trocar de aba.',
        ctaLabel: 'Todas as tarefas',
        ctaTarget: 'tasks',
      },
      {
        id: 'blk-next',
        type: 'next_up',
        colSpan: 1,
        rowSpan: 2,
        title: 'Próximo Bloco',
        highlightNote: 'Agenda filtrada só para o essencial.',
        ctaLabel: 'Agenda',
        ctaTarget: 'agenda',
      },
    ];
    if (m.crm) {
      blocks.push({
        id: 'blk-crm',
        type: 'crm_radar',
        colSpan: 2,
        rowSpan: 1,
        title: 'Follow-ups Prioritários',
        ctaLabel: 'Abrir CRM',
        ctaTarget: 'crm',
      });
    }
    if (m.finance) {
      blocks.push({
        id: 'blk-fin',
        type: 'finance_pulse',
        colSpan: m.crm ? 2 : 4,
        rowSpan: 1,
        title: 'Ritmo Financeiro',
        ctaLabel: 'Finanças',
        ctaTarget: 'finance',
      });
    }

    return {
      mode: 'focus',
      headline: 'Modo Foco ativo — menos ruído, máxima tração nas entregas.',
      reasoning:
        'Detectei carga alta de tarefas/pendências; escondi gráficos secundários e ampliei a fila executável.',
      moodAccent: 'amber',
      generatedAt: new Date().toISOString(),
      source: 'adaptive_local',
      blocks,
    };
  }

  if (activeMode === 'horizon') {
    const blocks: DashboardBlueprint['blocks'] = [];
    if (m.events) {
      blocks.push({
        id: 'blk-event',
        type: 'event_spotlight',
        colSpan: 2,
        rowSpan: 2,
        title: 'Próximo Evento em Destaque',
        highlightNote: 'Dia leve — ótimo momento para fechar preparativos.',
        ctaLabel: 'Ver Eventos',
        ctaTarget: 'events',
      });
    }
    blocks.push({
      id: 'blk-tomorrow',
      type: 'tomorrow_horizon',
      colSpan: m.events ? 2 : 4,
      rowSpan: 1,
      title: 'Amanhã no Radar',
      highlightNote: 'Antecipe compromissos e chegue tranquilo.',
      ctaLabel: 'Abrir Agenda',
      ctaTarget: 'agenda',
    });
    blocks.push({
      id: 'blk-quick',
      type: 'quick_actions',
      colSpan: 2,
      rowSpan: 1,
      title: 'Atalhos Inteligentes',
      highlightNote: 'Solte um print ou peça uma pesquisa ao agente.',
      ctaLabel: 'Falar com IA',
      ctaTarget: 'agent',
    });
    if (m.workout) {
      blocks.push({
        id: 'blk-workout',
        type: 'workout_today',
        colSpan: 2,
        rowSpan: 1,
        title: 'Treino & Mapa Muscular',
        ctaLabel: 'Abrir Treino',
        ctaTarget: 'workout',
      });
    }
    if (m.habits) {
      blocks.push({
        id: 'blk-habits',
        type: 'habit_xp',
        colSpan: 2,
        rowSpan: 1,
        title: 'Hábitos & XP',
        ctaLabel: 'Ver Sequência',
        ctaTarget: 'workout',
      });
    }
    if (m.finance) {
      blocks.push({
        id: 'blk-fin-h',
        type: 'finance_pulse',
        colSpan: 2,
        rowSpan: 1,
        title: 'Ritmo do Mês',
        ctaLabel: 'Finanças',
        ctaTarget: 'finance',
      });
    }
    if (m.crm) {
      blocks.push({
        id: 'blk-crm-h',
        type: 'crm_radar',
        colSpan: 2,
        rowSpan: 1,
        title: 'Leads da Planilha',
        ctaLabel: 'Abrir CRM',
        ctaTarget: 'crm',
      });
    }

    return {
      mode: 'horizon',
      headline: 'Dia respirável — espaço para treino, horizonte e próximos passos.',
      reasoning:
        'Poucas pendências críticas hoje; expandi cards de Eventos, Amanhã no Radar e atalhos amplos.',
      moodAccent: 'sky',
      generatedAt: new Date().toISOString(),
      source: 'adaptive_local',
      blocks,
    };
  }

  // Balanced default
  const blocks: DashboardBlueprint['blocks'] = [
    {
      id: 'blk-tasks-b',
      type: 'task_execution',
      colSpan: 2,
      rowSpan: 2,
      title: 'Para Hoje',
      highlightNote: 'Tarefas mastigadas e prontas para executar.',
      ctaLabel: 'Tarefas & Kanban',
      ctaTarget: 'tasks',
    },
    {
      id: 'blk-next-b',
      type: 'next_up',
      colSpan: 2,
      rowSpan: 1,
      title: 'Agora & Próximo',
      ctaLabel: 'Agenda',
      ctaTarget: 'agenda',
    },
    ...(m.crm
      ? [
          {
            id: 'blk-crm-b',
            type: 'crm_radar' as const,
            colSpan: 2 as const,
            rowSpan: 1 as const,
            title: 'Follow-ups de Hoje (SGS)',
            ctaLabel: 'Abrir CRM',
            ctaTarget: 'crm' as const,
          },
        ]
      : [
          {
            id: 'blk-tomorrow-b',
            type: 'tomorrow_horizon' as const,
            colSpan: 2 as const,
            rowSpan: 1 as const,
            title: 'Amanhã no Radar',
            ctaLabel: 'Agenda',
            ctaTarget: 'agenda' as const,
          },
        ]),
    ...(m.workout
      ? [
          {
            id: 'blk-workout-b',
            type: 'workout_today' as const,
            colSpan: 2 as const,
            rowSpan: 1 as const,
            title: 'Treino de Hoje',
            ctaLabel: 'Mapa Muscular',
            ctaTarget: 'workout' as const,
          },
        ]
      : []),
    ...(m.finance
      ? [
          {
            id: 'blk-fin-b',
            type: 'finance_pulse' as const,
            colSpan: 2 as const,
            rowSpan: 1 as const,
            title: 'Pulso Financeiro',
            ctaLabel: 'Ver Finanças',
            ctaTarget: 'finance' as const,
          },
        ]
      : []),
    {
      id: 'blk-tomorrow-b',
      type: 'tomorrow_horizon' as const,
      colSpan: 2 as const,
      rowSpan: 1 as const,
      title: 'Amanhã no Radar',
      ctaLabel: 'Agenda',
      ctaTarget: 'agenda' as const,
    },
    ...(m.habits
      ? [
          {
            id: 'blk-habits-b',
            type: 'habit_xp' as const,
            colSpan: 2 as const,
            rowSpan: 1 as const,
            title: 'Hábitos & Consistência',
            ctaLabel: 'Treino & XP',
            ctaTarget: 'workout' as const,
          },
        ]
      : []),
  ];

  return {
    mode: 'balanced',
    headline: 'Ritmo equilibrado — execução limpa pela manhã, treino e eventos no radar.',
    reasoning:
      'Combinei execução de tarefas, próximo compromisso, leads de CRM, treino e finanças sem sobrecarregar a tela.',
    moodAccent: 'silver',
    generatedAt: new Date().toISOString(),
    source: 'adaptive_local',
    blocks,
  };
}

export function createInitialKairoState(): KairoState {
  const today = getTodayIso(0);
  const tomorrow = getTodayIso(1);
  const in3Days = getTodayIso(3);
  const in6Days = getTodayIso(6);
  const in10Days = getTodayIso(10);
  const yesterday = getTodayIso(-1);

  const base: Omit<KairoState, 'dashboardBlueprint'> = {
    appName: 'NOTYR',
    wordmarkStyle: 'monolith_kinetik',
    userName: 'Enzo',
    userProfile:
      'Jovem empreendedor, cria sites para clientes via planilhas (SGS/CRM), voltando para a faculdade (usa Microsoft Teams para entregas), treina musculação A/B/C + corrida de quinta e curte eventos de tecnologia e viagens para o litoral.',
    xp: 640,
    declaredBalance: 4820.5,
    declaredBalanceAt: today,
    sheetsCsvUrl: '',
    enabledModules: {
      tasks: true,
      agenda: true,
      events: true,
      finance: true,
      workout: true,
      habits: true,
      crm: true,
    },
    customModules: [],
    projects: [
      {
        id: 'proj-facul',
        name: 'Faculdade',
        description: 'Trabalhos e entregas mastigadas vindas de prints do Teams.',
        status: 'active',
        deadline: in10Days,
        accent: 'sky',
      },
      {
        id: 'proj-sgs',
        name: 'SGS · Sites & Leads',
        description: 'Prospecção, geração de landing pages e follow-up comercial.',
        status: 'active',
        deadline: in6Days,
        accent: 'emerald',
      },
      {
        id: 'proj-notyr',
        name: 'NOTYR OS',
        description: 'Evolução pessoal do sistema de rotina, módulos e automações.',
        status: 'active',
        accent: 'violet',
      },
    ],
    goals: [
      {
        id: 'goal-1',
        title: 'Fechar 8 clientes de sites no trimestre',
        horizon: 'Q1 2027',
        progress: 62,
        milestones: [
          { id: 'm1', title: 'Organizar funil de leads no CRM', done: true },
          { id: 'm2', title: 'Padronizar entrega em 48h com SGS', done: true },
          { id: 'm3', title: 'Alcançar 8 contratos ativos', done: false },
        ],
      },
      {
        id: 'goal-2',
        title: 'Correr 10 km abaixo de 52 minutos',
        horizon: 'Junho 2027',
        progress: 48,
        milestones: [
          { id: 'm4', title: 'Manter Corridinha de Quinta por 6 semanas', done: true },
          { id: 'm5', title: 'Completar prova de 5 km em pace 5:10', done: false },
        ],
      },
    ],
    tasks: [
      {
        id: 'task-1',
        title: 'Seminário de Arquitetura de Software (Teams)',
        simplifiedSummary:
          'Sem enrolação: escolha 1 sistema real (ex: Uber ou iFood), monte 5 slides explicando como o app aguenta picos de acesso e grave um vídeo curto de 3 min apresentando a tela. Suba o link no Teams até sexta.',
        originalContext:
          'Atividade mastigada de print do Teams (removidos códigos de habilidade e rubricas longas).',
        status: 'in_progress',
        priority: 'high',
        dueDate: today,
        projectId: 'proj-facul',
        estimatedMinutes: 45,
        subtasks: [
          { id: 'st-1', title: 'Escolher o case (iFood ou Nubank)', done: true },
          { id: 'st-2', title: 'Montar 5 slides objetivos com diagrama simples', done: false },
          { id: 'st-3', title: 'Gravar vídeo de 3 min explicando o fluxo', done: false },
          { id: 'st-4', title: 'Anexar vídeo + slides na tarefa do Teams', done: false },
        ],
        createdAt: yesterday,
      },
      {
        id: 'task-2',
        title: 'Enviar proposta de landing page para Clínica Vitta',
        simplifiedSummary:
          'Mandar link da prévia gerada no SGS + orçamento fechado no WhatsApp da Dra. Camila.',
        status: 'todo',
        priority: 'urgent',
        dueDate: today,
        projectId: 'proj-sgs',
        estimatedMinutes: 20,
        subtasks: [
          { id: 'st-5', title: 'Revisar versão mobile da prévia', done: true },
          { id: 'st-6', title: 'Enviar áudio curto + link no WhatsApp', done: false },
        ],
        createdAt: yesterday,
      },
      {
        id: 'task-3',
        title: 'Confirmar hospedagem e rota para viagem em Santos',
        simplifiedSummary:
          'Validar check-in e separar despesas divididas no card do evento.',
        status: 'todo',
        priority: 'medium',
        dueDate: tomorrow,
        projectId: 'proj-notyr',
        estimatedMinutes: 15,
        subtasks: [
          { id: 'st-7', title: 'Confirmar horário de saída', done: false },
          { id: 'st-8', title: 'Checar estacionamento perto do Gonzaga', done: false },
        ],
        createdAt: today,
      },
      {
        id: 'task-4',
        title: 'Atualizar portfólio SGS com 2 novos cases',
        simplifiedSummary:
          'Tirar capturas em alta resolução dos dois últimos sites entregues e subir na página inicial.',
        status: 'todo',
        priority: 'low',
        dueDate: in3Days,
        projectId: 'proj-sgs',
        estimatedMinutes: 30,
        subtasks: [],
        createdAt: today,
      },
      {
        id: 'task-5',
        title: 'Revisar boleto da internet e assinatura cloud',
        simplifiedSummary: 'Conferir lançamento na fatura antes do fechamento.',
        status: 'done',
        priority: 'medium',
        dueDate: yesterday,
        projectId: 'proj-notyr',
        estimatedMinutes: 10,
        subtasks: [],
        createdAt: yesterday,
      },
    ],
    appointments: [
      {
        id: 'apt-1',
        title: 'Alinhamento rápido · Site Barbearia Norte',
        date: today,
        startTime: '15:00',
        endTime: '15:30',
        location: 'Google Meet',
        category: 'Trabalho',
        notes: 'Validar paleta escura e botão de agendamento.',
      },
      {
        id: 'apt-2',
        title: 'Treino A — Peito, Ombro & Tríceps',
        date: today,
        startTime: '18:30',
        endTime: '19:40',
        location: 'Academia Smart',
        category: 'Treino',
      },
      {
        id: 'apt-3',
        title: 'Mentoria / Revisão de Leads da Semana',
        date: tomorrow,
        startTime: '10:00',
        endTime: '10:45',
        location: 'Escritório',
        category: 'Trabalho',
      },
      {
        id: 'apt-4',
        title: 'Corridinha de Quinta 5 km',
        date: in3Days,
        startTime: '19:00',
        endTime: '19:45',
        location: 'Parque Municipal',
        category: 'Corrida',
      },
    ],
    events: [
      {
        id: 'evt-1',
        title: 'São Paulo Tech & AI Summit',
        category: 'Tech',
        date: in6Days,
        time: '09:30',
        venueName: 'Distrito Anhembi — Pavilhão Sul',
        address: 'Av. Olavo Fontoura, 1209 · Santana',
        cityUf: 'São Paulo, SP',
        mapsUrl:
          'https://www.google.com/maps/search/?api=1&query=Distrito+Anhembi+Sao+Paulo+SP',
        estimatedCost: 140,
        coverUrl: '/src/assets/images/event_tech_summit_1797660460470.jpg',
        monochromeCover: true,
        ambientHex: '#38BDF8',
        description:
          'Palestras sobre agentes autônomos, design de produto e networking com founders.',
        prepChecklist: [
          { id: 'ep-1', title: 'Baixar QR Code do ingresso no celular', done: true },
          { id: 'ep-2', title: 'Levar carregador portátil (powerbank)', done: false },
          { id: 'ep-3', title: 'Atualizar link do portfólio SGS no cartão digital', done: false },
        ],
      },
      {
        id: 'evt-2',
        title: 'Night Run Urbana 5K',
        category: 'Corrida',
        date: in3Days,
        time: '20:00',
        venueName: 'Largada · Parque Ibirapuera Portão 3',
        address: 'Av. Pedro Álvares Cabral · Vila Mariana',
        cityUf: 'São Paulo, SP',
        mapsUrl:
          'https://www.google.com/maps/search/?api=1&query=Parque+Ibirapuera+Portao+3+Sao+Paulo',
        estimatedCost: 95,
        coverUrl: '/src/assets/images/event_night_run_1797660459230.jpg',
        monochromeCover: false,
        ambientHex: '#60A5FA',
        description:
          'Corrida noturna de 5 km para testar ritmo abaixo de 5:15/km com galera da corrida.',
        prepChecklist: [
          { id: 'ep-4', title: 'Retirar kit da prova e número de peito', done: false },
          { id: 'ep-5', title: 'Separar tênis de rodagem e fone carregado', done: false },
        ],
      },
      {
        id: 'evt-3',
        title: 'Fim de Semana em Santos',
        category: 'Viagem',
        date: in10Days,
        time: '08:00',
        venueName: 'Orla do Gonzaga & Aquário',
        address: 'Av. Presidente Wilson · Gonzaga',
        cityUf: 'Santos, SP',
        mapsUrl:
          'https://www.google.com/maps/search/?api=1&query=Orla+do+Gonzaga+Santos+SP',
        estimatedCost: 420,
        coverUrl: '/src/assets/images/event_santos_coast_1797660460294.jpg',
        monochromeCover: false,
        ambientHex: '#F59E0B',
        description:
          'Descanso no litoral, caminhada na orla ao entardecer e jantar no canal 3.',
        prepChecklist: [
          { id: 'ep-6', title: 'Confirmar reserva da estadia', done: true },
          { id: 'ep-7', title: 'Separar protetor solar e roupa de praia', done: false },
          { id: 'ep-8', title: 'Checar pedágio Anchieta-Imigrantes', done: false },
        ],
      },
    ],
    transactions: [
      {
        id: 'tx-1',
        title: 'Entrada Site · Studio Odonto',
        type: 'income',
        amount: 1850,
        category: 'Projetos SGS',
        date: yesterday,
        source: 'direct',
        status: 'paid',
      },
      {
        id: 'tx-2',
        title: 'Mensalidade Academia',
        type: 'expense',
        amount: 139.9,
        category: 'Saúde & Treino',
        date: today,
        source: 'fixed',
        status: 'paid',
      },
      {
        id: 'tx-3',
        title: 'Fatura Cartão Principal (Previsão)',
        type: 'expense',
        amount: 842.5,
        category: 'Cartão',
        date: in3Days,
        source: 'card',
        status: 'pending',
      },
      {
        id: 'tx-4',
        title: 'Supermercado & Feira',
        type: 'expense',
        amount: 264.0,
        category: 'Alimentação',
        date: yesterday,
        source: 'card',
        status: 'paid',
      },
      {
        id: 'tx-5',
        title: 'Inscrição Night Run 5K',
        type: 'expense',
        amount: 95.0,
        category: 'Eventos',
        date: today,
        source: 'direct',
        status: 'paid',
      },
    ],
    budgets: [
      { id: 'b1', category: 'Alimentação', limit: 700 },
      { id: 'b2', category: 'Eventos', limit: 500 },
      { id: 'b3', category: 'Saúde & Treino', limit: 250 },
      { id: 'b4', category: 'Cartão', limit: 1400 },
    ],
    marketAssets: [
      {
        symbol: 'USD/BRL',
        name: 'Dólar Comercial',
        price: 'R$ 5,78',
        changePct: 0.34,
        sparkline: [5.71, 5.73, 5.72, 5.75, 5.74, 5.77, 5.78],
      },
      {
        symbol: 'IBOV',
        name: 'Ibovespa',
        price: '131.420',
        changePct: -0.28,
        sparkline: [132100, 131900, 131750, 132050, 131600, 131520, 131420],
      },
      {
        symbol: 'BTC',
        name: 'Bitcoin',
        price: '$ 97.450',
        changePct: 2.15,
        sparkline: [94200, 95100, 94800, 96000, 96400, 96900, 97450],
      },
      {
        symbol: 'NVDA',
        name: 'NVIDIA Corp.',
        price: '$ 144,20',
        changePct: 1.42,
        sparkline: [139.8, 140.5, 141.2, 140.9, 142.8, 143.5, 144.2],
      },
    ],
    habits: [
      {
        id: 'hab-1',
        title: 'Beber 2,5L de água',
        category: 'Saúde',
        xpReward: 25,
        streak: 6,
        completedDates: [yesterday],
      },
      {
        id: 'hab-2',
        title: 'Treino ou 30 min de movimento',
        category: 'Corpo',
        xpReward: 40,
        streak: 4,
        completedDates: [yesterday],
      },
      {
        id: 'hab-3',
        title: '15 min de estudo / revisão da faculdade',
        category: 'Foco',
        xpReward: 30,
        streak: 3,
        completedDates: [yesterday],
      },
      {
        id: 'hab-4',
        title: 'Fazer follow-up com 2 leads do dia',
        category: 'Negócios',
        xpReward: 35,
        streak: 5,
        completedDates: [yesterday],
      },
    ],
    workouts: [
      {
        id: 'wk-a',
        code: 'A',
        weekday: 'Segunda & Quinta',
        title: 'Treino A · Empurrar',
        focusLabel: 'Peito · Ombros · Tríceps',
        muscles: ['chest', 'shoulders', 'triceps'],
        exercises: [
          { id: 'ex-1', name: 'Supino Inclinado com Halteres', sets: '4 × 10', muscle: 'chest', done: false },
          { id: 'ex-2', name: 'Crucifixo Máquina (Peck Deck)', sets: '3 × 12', muscle: 'chest', done: false },
          { id: 'ex-3', name: 'Elevação Lateral', sets: '4 × 15', muscle: 'shoulders', done: false },
          { id: 'ex-4', name: 'Tríceps Corda na Polia', sets: '3 × 12', muscle: 'triceps', done: false },
          { id: 'ex-5', name: 'Tríceps Francês', sets: '3 × 10', muscle: 'triceps', done: false },
        ],
      },
      {
        id: 'wk-b',
        code: 'B',
        weekday: 'Terça & Sexta',
        title: 'Treino B · Puxar',
        focusLabel: 'Costas · Bíceps · Abdômen',
        muscles: ['back', 'biceps', 'abs'],
        exercises: [
          { id: 'ex-6', name: 'Puxada Alta Aberta', sets: '4 × 10', muscle: 'back', done: false },
          { id: 'ex-7', name: 'Remada Curvada', sets: '4 × 10', muscle: 'back', done: false },
          { id: 'ex-8', name: 'Face Pull na Polia', sets: '3 × 15', muscle: 'back', done: false },
          { id: 'ex-9', name: 'Rosca Direta Barra W', sets: '3 × 12', muscle: 'biceps', done: false },
          { id: 'ex-10', name: 'Prancha Isométrica', sets: '3 × 45s', muscle: 'abs', done: false },
        ],
      },
      {
        id: 'wk-c',
        code: 'C',
        weekday: 'Quarta',
        title: 'Treino C · Pernas',
        focusLabel: 'Quadríceps · Posterior · Panturrilha',
        muscles: ['quads', 'hamstrings', 'calves'],
        exercises: [
          { id: 'ex-11', name: 'Agachamento Livre', sets: '4 × 8', muscle: 'quads', done: false },
          { id: 'ex-12', name: 'Leg Press 45°', sets: '4 × 12', muscle: 'quads', done: false },
          { id: 'ex-13', name: 'Mesa Flexora', sets: '3 × 12', muscle: 'hamstrings', done: false },
          { id: 'ex-14', name: 'Stiff com Halteres', sets: '3 × 10', muscle: 'hamstrings', done: false },
          { id: 'ex-15', name: 'Panturrilha em Pé', sets: '4 × 15', muscle: 'calves', done: false },
        ],
      },
    ],
    workoutOverrides: [],
    trainedMusclesToday: [],
    crmLeads: [
      {
        id: 'lead-1',
        name: 'Dra. Camila Nogueira',
        company: 'Clínica Vitta Estética',
        contact: '(11) 98412-3310',
        stage: 'followup',
        valueEstimate: 1600,
        nextFollowUp: today,
        notes: 'Viu a prévia do site ontem, pediu valor com domínio incluso.',
      },
      {
        id: 'lead-2',
        name: 'Lucas Ferreira',
        company: 'Barbearia Norte Club',
        contact: '(11) 97220-8841',
        stage: 'building',
        valueEstimate: 1200,
        nextFollowUp: today,
        notes: 'Site sendo montado no SGS; alinhar botão WhatsApp às 15h.',
      },
      {
        id: 'lead-3',
        name: 'Renata Prado',
        company: 'Prado Arquitetura',
        contact: '(13) 99104-5520',
        stage: 'new',
        valueEstimate: 2200,
        nextFollowUp: tomorrow,
        notes: 'Chegou pela planilha de prospecção — precisa de portfólio minimalista.',
      },
      {
        id: 'lead-4',
        name: 'Studio Odonto Prime',
        company: 'Odonto Prime',
        contact: '(11) 96331-0092',
        stage: 'closed',
        valueEstimate: 1850,
        notes: 'Entrada paga e site publicado.',
      },
    ],
    quotes: [
      {
        id: 'q-1',
        text: 'Clareza elimina atrito: quando o próximo passo é óbvio, a preguiça perde força.',
        author: 'Caderno NOTYR',
      },
      {
        id: 'q-2',
        text: 'Consistência silenciosa supera intensidade esporádica todas as semanas.',
      },
      {
        id: 'q-3',
        text: 'Sistemas bons trabalham por você nos dias em que a motivação não aparece.',
        author: 'James Clear',
      },
    ],
    activeQuoteIndex: 0,
    agentMessages: [
      {
        id: 'msg-welcome',
        role: 'assistant',
        text: 'Fala, Enzo! Eu sou o Agente NOTYR. Pode gravar um áudio rápido, mandar foto de comprovante PIX ou print do Teams com uma frase curta, ou colar um link de evento — eu estruturo tudo em cards para você confirmar em 1 toque.',
        timestamp: new Date().toISOString(),
      },
    ],
  };

  return {
    ...base,
    dashboardBlueprint: buildLocalBlueprint(base, 'auto'),
  };
}
