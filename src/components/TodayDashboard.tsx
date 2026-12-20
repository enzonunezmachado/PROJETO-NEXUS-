import { useEffect, useMemo, useState } from 'react';
import { AnimatePresence, motion } from 'motion/react';
import {
  ArrowRight,
  ArrowUpRight,
  Calendar,
  Camera,
  Check,
  CheckCheck,
  CheckCircle2,
  ChevronLeft,
  ChevronRight,
  Circle,
  Compass,
  Dumbbell,
  Flame,
  Loader2,
  MapPin,
  MessageCircle,
  Moon,
  Phone,
  RefreshCw,
  Sun,
  Target,
  TrendingUp,
  Users,
  Wallet,
} from 'lucide-react';
import { getTodayIso } from '../data/seedData';
import { getLeadContactLinks } from '../utils/phoneLinks';
import type { KairoStore } from '../store/useKairoStore';
import type {
  BentoBlockSpec,
  DashboardBlueprint,
  EventItem,
  NavTab,
  TaskItem,
} from '../types/kairo';
import { HalftoneOrbit } from './HalftoneOrbit';

interface TodayDashboardProps {
  store: KairoStore;
  onNavigate: (tab: NavTab, subMode?: string) => void;
  onOpenAgent: (presetPrompt?: string, enableWebSearch?: boolean) => void;
  onSelectTask: (task: TaskItem) => void;
  onSelectEvent: (evt: EventItem) => void;
  onOpenQuotes: () => void;
  onAmbientChange?: (hex: string | null) => void;
}

function getGreeting(hour: number): string {
  if (hour < 12) return 'Bom dia';
  if (hour < 18) return 'Boa tarde';
  return 'Boa noite';
}

function getTimePeriodPt(hour: number): string {
  if (hour < 6) return 'da madrugada';
  if (hour < 12) return 'da manhã';
  if (hour < 18) return 'da tarde';
  return 'da noite';
}

function formatTodayPt(now: Date): string {
  return new Intl.DateTimeFormat('pt-BR', {
    weekday: 'long',
    day: '2-digit',
    month: 'long',
  }).format(now);
}

function formatLiveTimePt(now: Date): string {
  const hh = String(now.getHours()).padStart(2, '0');
  const mm = String(now.getMinutes()).padStart(2, '0');
  return `${hh}:${mm} ${getTimePeriodPt(now.getHours())}`;
}

function formatBRL(value: number): string {
  return new Intl.NumberFormat('pt-BR', {
    style: 'currency',
    currency: 'BRL',
  }).format(value);
}

function spanClasses(block: BentoBlockSpec): string {
  const col =
    block.colSpan === 4
      ? 'md:col-span-2 xl:col-span-4'
      : block.colSpan === 3
      ? 'md:col-span-2 xl:col-span-3'
      : block.colSpan === 2
      ? 'md:col-span-2 xl:col-span-2'
      : 'md:col-span-1 xl:col-span-1';
  const row = block.rowSpan === 2 ? 'xl:row-span-2' : 'xl:row-span-1';
  return `${col} ${row}`;
}

export function TodayDashboard({
  store,
  onNavigate,
  onOpenAgent,
  onSelectTask,
  onSelectEvent,
  onOpenQuotes,
  onAmbientChange,
}: TodayDashboardProps) {
  const { state } = store;
  const [isComposing, setIsComposing] = useState(false);
  const [composeError, setComposeError] = useState<string | null>(null);
  const [now, setNow] = useState(() => new Date());
  const [eventSlideIdx, setEventSlideIdx] = useState(0);
  const [briefingMode, setBriefingMode] = useState<'morning' | 'evening'>(() =>
    new Date().getHours() >= 18 ? 'evening' : 'morning'
  );
  const [briefingOpen, setBriefingOpen] = useState(true);

  useEffect(() => {
    const timer = window.setInterval(() => setNow(new Date()), 15_000);
    return () => window.clearInterval(timer);
  }, []);

  const today = getTodayIso(0);
  const tomorrow = getTodayIso(1);

  const metrics = useMemo(() => {
    const openTasks = state.tasks.filter((t) => t.status !== 'done');
    const overdueTasks = openTasks.filter((t) => t.dueDate && t.dueDate < today);
    const overdueIds = new Set(overdueTasks.map((t) => t.id));
    // Golden Rule: one record, one appearance
    const todayTasks = openTasks.filter(
      (t) => !overdueIds.has(t.id) && (t.dueDate === today || t.status === 'in_progress')
    );
    const tomorrowTasks = openTasks.filter((t) => t.dueDate === tomorrow);

    const todayAppointments = state.appointments
      .filter((a) => a.date === today)
      .sort((a, b) => a.startTime.localeCompare(b.startTime));
    const tomorrowAppointments = state.appointments
      .filter((a) => a.date === tomorrow)
      .sort((a, b) => a.startTime.localeCompare(b.startTime));

    const upcomingEvents = [...state.events]
      .filter((e) => e.date >= today)
      .sort((a, b) => a.date.localeCompare(b.date));

    const monthSpent = state.transactions
      .filter((t) => t.type === 'expense')
      .reduce((acc, t) => acc + t.amount, 0);
    const totalBudget = state.budgets.reduce((acc, b) => acc + b.limit, 0) || 2500;
    const pendingBills = state.transactions.filter(
      (t) => t.type === 'expense' && t.status === 'pending'
    );

    const habitsDoneToday = state.habits.filter((h) => h.completedDates.includes(today)).length;
    const activeWorkout = state.workouts[0];
    const followUpLeads = state.crmLeads.filter(
      (l) => l.stage === 'followup' || l.stage === 'new'
    );

    const level = Math.floor(state.xp / 250) + 1;
    const xpInLevel = state.xp % 250;

    return {
      openTasks,
      overdueTasks,
      todayTasks,
      tomorrowTasks,
      todayAppointments,
      tomorrowAppointments,
      upcomingEvents,
      monthSpent,
      totalBudget,
      pendingBills,
      habitsDoneToday,
      activeWorkout,
      followUpLeads,
      level,
      xpInLevel,
    };
  }, [state, today, tomorrow]);

  const activeQuote = state.quotes[state.activeQuoteIndex] ?? state.quotes[0];
  const blueprint = state.dashboardBlueprint;
  const safeSlideIdx =
    metrics.upcomingEvents.length > 0 ? eventSlideIdx % metrics.upcomingEvents.length : 0;
  const nextEvent = metrics.upcomingEvents[safeSlideIdx] ?? null;

  function cycleEventSlide(delta: number) {
    if (metrics.upcomingEvents.length <= 1) return;
    const total = metrics.upcomingEvents.length;
    const nextIdx = (safeSlideIdx + delta + total) % total;
    setEventSlideIdx(nextIdx);
    const target = metrics.upcomingEvents[nextIdx];
    if (target) onAmbientChange?.(target.ambientHex);
  }

  async function handleComposeWithAi() {
    setIsComposing(true);
    setComposeError(null);
    try {
      const enabledModules = Object.entries(state.enabledModules)
        .filter(([, enabled]) => enabled)
        .map(([k]) => k);

      const snapshot = {
        date: today,
        hour: new Date().getHours(),
        todayTasksCount: metrics.todayTasks.length,
        overdueCount: metrics.overdueTasks.length,
        totalOpenTasks: metrics.openTasks.length,
        todayAppointmentsCount: metrics.todayAppointments.length,
        nextAppointment: metrics.todayAppointments[0]?.title ?? null,
        nextEvent: nextEvent?.title ?? null,
        financeMonthSpent: metrics.monthSpent,
        financeBudget: metrics.totalBudget,
        pendingBillsCount: metrics.pendingBills.length,
        todayWorkoutTitle: metrics.activeWorkout?.title ?? null,
        habitsCompleted: metrics.habitsDoneToday,
        habitsTotal: state.habits.length,
        crmFollowUpsDue: metrics.followUpLeads.length,
        tomorrowAppointmentsCount: metrics.tomorrowAppointments.length,
        tomorrowTasksCount: metrics.tomorrowTasks.length,
        enabledModules,
      };

      const res = await fetch('/api/dashboard/compose', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ snapshot, densityOverride: 'auto' }),
      });
      const data = await res.json();
      if (!res.ok) {
        throw new Error(data.error || 'Falha ao compor o painel.');
      }
      const nextBlueprint: DashboardBlueprint = {
        ...data,
        generatedAt: new Date().toISOString(),
        source: 'ai',
      };
      store.setDashboardBlueprint(nextBlueprint);
    } catch (err) {
      setComposeError(err instanceof Error ? err.message : 'Erro ao conectar com o Gemini.');
    } finally {
      setIsComposing(false);
    }
  }

  function routeCta(target?: BentoBlockSpec['ctaTarget']) {
    if (!target) return;
    if (target === 'agent') {
      onOpenAgent();
    } else if (target === 'kanban') {
      onNavigate('tasks', 'kanban');
    } else {
      onNavigate(target as NavTab);
    }
  }

  return (
    <div className="space-y-5 pb-28">
      {/* Open OLED Header — Live Clock right beside Date, zero dead space */}
      <section className="relative pt-1">
        <HalftoneOrbit className="absolute -right-6 -top-10 w-44 h-44 md:w-52 md:h-52 opacity-70" />

        <div className="relative z-10 flex flex-col lg:flex-row lg:items-end justify-between gap-4">
          <div className="max-w-2xl space-y-2">
            <h1 className="font-display text-3xl md:text-4xl font-semibold tracking-tight text-white">
              {getGreeting(now.getHours())}, {state.userName}
            </h1>

            <div className="flex flex-wrap items-center gap-x-2 gap-y-1 text-xs text-zinc-400">
              <span className="capitalize text-zinc-300">{formatTodayPt(now)}</span>
              <span aria-hidden="true">·</span>
              <span className="font-mono tabular-nums text-white font-medium">
                {formatLiveTimePt(now)}
              </span>
              <span aria-hidden="true">·</span>
              <span className="font-mono tabular-nums text-zinc-400">
                Nível {metrics.level} ({state.xp} XP)
              </span>
            </div>

            {activeQuote && (
              <button
                type="button"
                onClick={onOpenQuotes}
                className="group text-left flex items-start gap-2.5 pt-0.5 focus-visible:outline-none"
                title="Abrir Biblioteca de Frases"
              >
                <span className="w-[1.5px] h-4 bg-zinc-600 group-hover:bg-zinc-300 transition-colors mt-0.5 shrink-0" />
                <p className="text-xs md:text-[13px] italic text-zinc-400 group-hover:text-zinc-200 transition-colors">
                  “{activeQuote.text}”
                  {activeQuote.author ? (
                    <span className="not-italic text-zinc-500"> — {activeQuote.author}</span>
                  ) : null}
                </p>
              </button>
            )}
          </div>

          {/* Compact inline Market Strip + Icon-Only AI Layout Adapt (ZERO dead whitespace!) */}
          <div className="flex items-center gap-2 shrink-0">
            {state.enabledModules.finance && (
              <button
                type="button"
                onClick={() => onNavigate('finance', 'market')}
                className="inline-flex items-center gap-3 px-3.5 py-2 rounded-full border border-white/[0.08] bg-white/[0.03] backdrop-blur-md text-[11px] text-zinc-400 hover:text-white hover:border-white/15 transition-colors overflow-x-auto max-w-full"
              >
                {state.marketAssets.slice(0, 3).map((asset) => (
                  <span
                    key={asset.symbol}
                    className="inline-flex items-center gap-1 font-mono tabular-nums whitespace-nowrap"
                  >
                    <span className="text-zinc-300 font-medium">{asset.symbol}</span>
                    <span>{asset.price}</span>
                    <span className={asset.changePct >= 0 ? 'text-emerald-400' : 'text-rose-400'}>
                      {asset.changePct >= 0 ? '+' : ''}
                      {asset.changePct.toFixed(1)}%
                    </span>
                  </span>
                ))}
              </button>
            )}

            <button
              type="button"
              onClick={handleComposeWithAi}
              disabled={isComposing}
              aria-label="Adaptar layout de hoje com IA"
              title="Reorganizar blocos de hoje com IA"
              className="w-9 h-9 rounded-full border border-white/[0.08] bg-white/[0.03] hover:bg-white/[0.1] text-zinc-400 hover:text-white flex items-center justify-center transition-colors disabled:opacity-50 shrink-0"
            >
              {isComposing ? (
                <Loader2 className="w-3.5 h-3.5 animate-spin" />
              ) : (
                <RefreshCw className="w-3.5 h-3.5" />
              )}
            </button>
          </div>
        </div>
      </section>

      {/* Panoramic Event Strip + Multi-Event Carousel (visible immediately on first fold without pushing Tasks down!) */}
      {state.enabledModules.events && nextEvent && (
        <section
          className="relative rounded-[22px] border border-white/[0.1] overflow-hidden"
          style={{
            boxShadow: `0 0 56px -20px ${nextEvent.ambientHex}77`,
          }}
        >
          <AnimatePresence mode="wait">
            <motion.div
              key={nextEvent.id}
              initial={{ opacity: 0.4 }}
              animate={{ opacity: 1 }}
              exit={{ opacity: 0.4 }}
              transition={{ duration: 0.25 }}
              className="relative min-h-[84px] flex items-center justify-between gap-4 px-5 py-3.5"
            >
              {nextEvent.coverUrl && (
                <>
                  <img
                    src={nextEvent.coverUrl}
                    alt=""
                    referrerPolicy="no-referrer"
                    className={`absolute inset-0 w-full h-full object-cover ${
                      nextEvent.monochromeCover ? 'grayscale contrast-125' : ''
                    }`}
                  />
                  <div
                    className="absolute inset-0"
                    style={{
                      background: `linear-gradient(95deg, rgba(5,5,6,0.92) 8%, rgba(5,5,6,0.72) 55%, ${nextEvent.ambientHex}38 100%)`,
                    }}
                  />
                </>
              )}

              <button
                type="button"
                onClick={() => onSelectEvent(nextEvent)}
                className="relative z-10 flex-1 min-w-0 text-left flex flex-col sm:flex-row sm:items-center justify-between gap-2 group"
              >
                <div className="min-w-0">
                  <div className="flex items-center gap-2 text-[11px] font-medium">
                    <span
                      className="w-1.5 h-1.5 rounded-full shrink-0"
                      style={{ backgroundColor: nextEvent.ambientHex }}
                    />
                    <span className="text-zinc-300">
                      {nextEvent.date === today
                        ? 'Evento hoje'
                        : nextEvent.date === tomorrow
                          ? 'Amanhã'
                          : 'Próximo evento'}{' '}
                      · {nextEvent.category}
                    </span>
                    <span className="font-mono tabular-nums text-zinc-400">
                      {nextEvent.date}
                      {nextEvent.time ? ` · ${nextEvent.time}` : ''}
                    </span>
                  </div>
                  <h2 className="font-display text-base sm:text-lg font-semibold text-white group-hover:text-zinc-100 truncate mt-0.5">
                    {nextEvent.title}
                  </h2>
                </div>

                <div className="flex items-center gap-3 text-xs text-zinc-300 shrink-0">
                  <span className="hidden md:inline-flex items-center gap-1 text-zinc-300 max-w-[240px] truncate">
                    <MapPin className="w-3.5 h-3.5 shrink-0 text-zinc-400" />
                    <span className="truncate">{nextEvent.venueName}</span>
                  </span>
                  <span className="font-mono tabular-nums text-zinc-300">
                    {formatBRL(nextEvent.estimatedCost)}
                  </span>
                </div>
              </button>

              {metrics.upcomingEvents.length > 1 && (
                <div className="relative z-10 flex items-center gap-1 pl-2 border-l border-white/10 shrink-0">
                  <button
                    type="button"
                    onClick={() => cycleEventSlide(-1)}
                    aria-label="Evento anterior"
                    className="w-7 h-7 rounded-full bg-black/45 hover:bg-black/70 border border-white/15 text-zinc-200 flex items-center justify-center transition-colors"
                  >
                    <ChevronLeft className="w-3.5 h-3.5" />
                  </button>
                  <span className="text-[11px] font-mono tabular-nums text-zinc-300 px-1">
                    {safeSlideIdx + 1}/{metrics.upcomingEvents.length}
                  </span>
                  <button
                    type="button"
                    onClick={() => cycleEventSlide(1)}
                    aria-label="Próximo evento"
                    className="w-7 h-7 rounded-full bg-black/45 hover:bg-black/70 border border-white/15 text-zinc-200 flex items-center justify-center transition-colors"
                  >
                    <ChevronRight className="w-3.5 h-3.5" />
                  </button>
                </div>
              )}
            </motion.div>
          </AnimatePresence>
        </section>
      )}

      {composeError && (
        <div className="rounded-xl border border-rose-500/30 bg-rose-500/10 px-4 py-3 text-xs text-rose-200">
          {composeError}
        </div>
      )}

      {/* Morning & Evening Briefing Strip (Morning reads Firestore CRM mirror instantly without OAuth; Evening 30s wrap-up) */}
      <section className="rounded-[22px] border border-white/[0.09] bg-[#0D0E13]/85 backdrop-blur-xl px-5 py-4 space-y-3.5">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <button
            type="button"
            onClick={() => setBriefingOpen((v) => !v)}
            className="flex items-center gap-2.5 text-left"
          >
            {briefingMode === 'morning' ? (
              <Sun className="w-4 h-4 text-amber-300 shrink-0" />
            ) : (
              <Moon className="w-4 h-4 text-sky-300 shrink-0" />
            )}
            <div>
              <h2 className="font-display text-sm font-semibold text-white">
                {briefingMode === 'morning' ? 'Briefing Matinal' : 'Fechamento da Noite (30s)'}
              </h2>
              <p className="text-[11px] text-zinc-400">
                {briefingMode === 'morning'
                  ? `${metrics.overdueTasks.length + metrics.todayTasks.length} prioridade(s) · ${metrics.followUpLeads.length} lead(s) do espelho CRM`
                  : `${metrics.overdueTasks.length + metrics.todayTasks.length} item(ns) ainda aberto(s) hoje`}
              </p>
            </div>
          </button>

          <div className="inline-flex items-center gap-1 p-0.5 rounded-xl border border-white/[0.08] bg-[#070709]">
            <button
              type="button"
              onClick={() => {
                setBriefingMode('morning');
                setBriefingOpen(true);
              }}
              className={`px-3 py-1 text-[11px] font-medium rounded-lg transition-colors ${
                briefingMode === 'morning' ? 'bg-white text-black' : 'text-zinc-400 hover:text-white'
              }`}
            >
              Manhã
            </button>
            <button
              type="button"
              onClick={() => {
                setBriefingMode('evening');
                setBriefingOpen(true);
              }}
              className={`px-3 py-1 text-[11px] font-medium rounded-lg transition-colors ${
                briefingMode === 'evening' ? 'bg-white text-black' : 'text-zinc-400 hover:text-white'
              }`}
            >
              Noite
            </button>
          </div>
        </div>

        {briefingOpen &&
          (briefingMode === 'morning' ? (
            <div className="grid grid-cols-1 md:grid-cols-3 gap-3 pt-1 border-t border-white/[0.06]">
              {/* Top 3 priorities */}
              <div className="space-y-1.5">
                <p className="text-[11px] text-zinc-500 font-medium">Top prioridades hoje</p>
                {[...metrics.overdueTasks, ...metrics.todayTasks].slice(0, 3).map((t) => (
                  <button
                    key={t.id}
                    type="button"
                    onClick={() => onSelectTask(t)}
                    className="w-full flex items-center gap-2 text-left text-xs text-zinc-200 hover:text-white truncate"
                  >
                    <span className="w-1.5 h-1.5 rounded-full bg-white/60 shrink-0" />
                    <span className="truncate">{t.title}</span>
                  </button>
                ))}
                {metrics.overdueTasks.length + metrics.todayTasks.length === 0 && (
                  <p className="text-xs text-zinc-400">Nenhuma entrega pendente hoje.</p>
                )}
              </div>

              {/* Next appointment + Workout 1-tap */}
              <div className="space-y-1.5">
                <p className="text-[11px] text-zinc-500 font-medium">Agenda & Treino</p>
                {metrics.todayAppointments[0] ? (
                  <p className="text-xs text-zinc-200 truncate">
                    <span className="font-mono tabular-nums text-zinc-400">
                      {metrics.todayAppointments[0].startTime}
                    </span>{' '}
                    · {metrics.todayAppointments[0].title}
                  </p>
                ) : (
                  <p className="text-xs text-zinc-400">Sem compromissos fixos hoje.</p>
                )}
                {metrics.activeWorkout && (
                  <div className="flex items-center justify-between gap-2 pt-0.5">
                    <span className="text-xs text-zinc-300 truncate">
                      {metrics.activeWorkout.title}
                    </span>
                    <button
                      type="button"
                      onClick={() => store.completeWorkoutSplit(metrics.activeWorkout.id)}
                      className="text-[11px] font-medium text-emerald-300 hover:text-emerald-200 whitespace-nowrap shrink-0"
                    >
                      {metrics.activeWorkout.muscles.every((m) =>
                        state.trainedMusclesToday.includes(m)
                      )
                        ? 'Feito ✓'
                        : 'Marcar feito'}
                    </button>
                  </div>
                )}
              </div>

              {/* CRM Mirror (Zero OAuth wait!) */}
              <div className="space-y-1.5">
                <div className="flex items-center justify-between gap-2">
                  <p className="text-[11px] text-zinc-500 font-medium">Leads p/ falar hoje</p>
                  <button
                    type="button"
                    onClick={() => onNavigate('crm')}
                    className="text-[11px] text-zinc-400 hover:text-white transition-colors"
                  >
                    {state.lastSheetsSyncAt
                      ? `Sync ${new Date(state.lastSheetsSyncAt).toLocaleTimeString('pt-BR', {
                          hour: '2-digit',
                          minute: '2-digit',
                        })}`
                      : 'Sincronizar →'}
                  </button>
                </div>
                {metrics.followUpLeads.slice(0, 2).map((lead) => {
                  const phoneLinks = getLeadContactLinks(lead.contact);
                  return (
                    <div
                      key={lead.id}
                      className="w-full flex items-center justify-between gap-2 text-xs text-zinc-200"
                    >
                      <button
                        type="button"
                        onClick={() => onNavigate('crm')}
                        className="truncate text-left hover:text-white min-w-0 flex-1"
                      >
                        {lead.company || lead.name}
                      </button>
                      <div className="flex items-center gap-1.5 shrink-0">
                        {phoneLinks && (
                          <>
                            <a
                              href={phoneLinks.whatsappHref}
                              target="_blank"
                              rel="noopener noreferrer"
                              title={`WhatsApp: ${lead.contact}`}
                              className="p-1 rounded-md text-emerald-400 hover:bg-emerald-500/15 transition-colors"
                            >
                              <MessageCircle className="w-3.5 h-3.5" />
                            </a>
                            <a
                              href={phoneLinks.telHref}
                              title={`Ligar: ${lead.contact}`}
                              className="p-1 rounded-md text-zinc-400 hover:text-white hover:bg-white/[0.08] transition-colors"
                            >
                              <Phone className="w-3.5 h-3.5" />
                            </a>
                          </>
                        )}
                        <span className="font-mono tabular-nums text-[11px] text-zinc-400">
                          {formatBRL(lead.valueEstimate)}
                        </span>
                      </div>
                    </div>
                  );
                })}
                {metrics.followUpLeads.length === 0 && (
                  <p className="text-xs text-zinc-400">Nenhum follow-up pendente no espelho.</p>
                )}
              </div>
            </div>
          ) : (
            <div className="space-y-2 pt-1 border-t border-white/[0.06]">
              {[...metrics.overdueTasks, ...metrics.todayTasks].slice(0, 4).map((t) => (
                <div
                  key={t.id}
                  className="flex items-center justify-between gap-3 py-1.5 border-b border-white/[0.05] last:border-0"
                >
                  <button
                    type="button"
                    onClick={() => onSelectTask(t)}
                    className="text-xs text-zinc-200 hover:text-white text-left truncate min-w-0 flex-1"
                  >
                    {t.title}
                  </button>
                  <div className="flex items-center gap-1.5 shrink-0">
                    <button
                      type="button"
                      onClick={() => store.updateTaskStatus(t.id, 'done')}
                      className="inline-flex items-center gap-1 px-2.5 py-1 rounded-lg bg-emerald-500/15 border border-emerald-500/35 text-[11px] font-medium text-emerald-200 hover:bg-emerald-500/25 transition-colors"
                    >
                      <Check className="w-3 h-3" />
                      <span>Feito</span>
                    </button>
                    <button
                      type="button"
                      onClick={() => store.updateTask(t.id, { dueDate: tomorrow })}
                      className="inline-flex items-center gap-1 px-2.5 py-1 rounded-lg border border-white/10 bg-white/[0.04] hover:bg-white/[0.1] text-[11px] text-zinc-300 hover:text-white transition-colors"
                    >
                      <span>Amanhã</span>
                      <ArrowRight className="w-3 h-3" />
                    </button>
                  </div>
                </div>
              ))}
              {metrics.overdueTasks.length + metrics.todayTasks.length === 0 && (
                <p className="text-xs text-emerald-300">
                  Dia fechado limpo — tudo concluído ou planejado para amanhã.
                </p>
              )}
            </div>
          ))}
      </section>

      {/* Scannable Modular Bento Grid — automatically shaped to the day */}
      <div className="grid grid-cols-1 md:grid-cols-2 xl:grid-cols-4 gap-4 auto-rows-[minmax(168px,auto)]">
        {blueprint.blocks.map((block) => {
          const isEventSpotlight = block.type === 'event_spotlight' && Boolean(nextEvent);
          return (
            <motion.section
              key={block.id}
              layout
              initial={{ opacity: 0, y: 10 }}
              animate={{ opacity: 1, y: 0 }}
              transition={{ type: 'spring', stiffness: 340, damping: 30 }}
              className={`${spanClasses(
                block
              )} relative flex flex-col justify-between rounded-[24px] border border-white/[0.09] bg-[#101115]/80 backdrop-blur-xl p-5 overflow-hidden`}
              style={
                isEventSpotlight && nextEvent
                  ? {
                      boxShadow: `0 0 64px -18px ${nextEvent.ambientHex}66`,
                    }
                  : undefined
              }
            >
              {/* 1. CRITICAL TRIAGE */}
              {block.type === 'critical_triage' && (
                <div className="flex flex-col md:flex-row md:items-center justify-between gap-4 h-full">
                  <div className="space-y-1">
                    <p className="text-xs text-amber-400 font-medium">{block.title}</p>
                    <p className="text-base md:text-lg font-display font-medium text-white">
                      {metrics.overdueTasks.length} atrasada(s) · {metrics.todayTasks.length} para hoje ·{' '}
                      {metrics.pendingBills.length} conta(s) · {metrics.followUpLeads.length} lead(s)
                    </p>
                  </div>
                  <button
                    type="button"
                    onClick={() => onNavigate('tasks', 'kanban')}
                    className="px-4 py-2 text-xs font-semibold rounded-xl bg-white text-black hover:bg-zinc-200 transition-colors whitespace-nowrap shrink-0 self-start md:self-center"
                  >
                    {block.ctaLabel || 'Abrir Kanban'}
                  </button>
                </div>
              )}

              {/* 2. TASK EXECUTION */}
              {block.type === 'task_execution' && (
                <div className="flex flex-col h-full justify-between gap-4">
                  <div className="flex items-start justify-between gap-3">
                    <div>
                      <h2 className="text-base font-display font-semibold text-white">
                        {block.title}
                      </h2>
                      <p className="text-xs text-zinc-400 mt-0.5">
                        {metrics.todayTasks.length} hoje · {metrics.overdueTasks.length} atrasadas
                      </p>
                    </div>
                    <button
                      type="button"
                      onClick={() => routeCta(block.ctaTarget || 'tasks')}
                      className="inline-flex items-center gap-1 text-xs text-zinc-400 hover:text-white transition-colors whitespace-nowrap shrink-0"
                    >
                      <span>{block.ctaLabel || 'Todas'}</span>
                      <ArrowUpRight className="w-3.5 h-3.5" />
                    </button>
                  </div>

                  <div className="space-y-1 divide-y divide-white/[0.06] flex-1">
                    {[...metrics.overdueTasks, ...metrics.todayTasks]
                      .slice(0, block.rowSpan === 2 ? 5 : 3)
                      .map((task) => {
                        const isOverdue = Boolean(task.dueDate && task.dueDate < today);
                        const proj = state.projects.find((p) => p.id === task.projectId);
                        return (
                          <div key={task.id} className="py-2.5 flex items-start gap-3 group">
                            <button
                              type="button"
                              onClick={() =>
                                store.updateTaskStatus(
                                  task.id,
                                  task.status === 'done' ? 'todo' : 'done'
                                )
                              }
                              aria-label={`Concluir ${task.title}`}
                              className="mt-0.5 text-zinc-500 hover:text-emerald-400 transition-colors shrink-0"
                            >
                              {task.status === 'done' ? (
                                <CheckCircle2 className="w-4 h-4 text-emerald-400" />
                              ) : (
                                <Circle className="w-4 h-4" />
                              )}
                            </button>
                            <button
                              type="button"
                              onClick={() => onSelectTask(task)}
                              className="flex-1 text-left min-w-0"
                            >
                              <p className="text-sm font-medium text-zinc-100 group-hover:text-white truncate">
                                {task.title}
                              </p>
                              <p className="text-xs text-zinc-400 mt-0.5 line-clamp-1">
                                {proj?.name ? `${proj.name} · ` : ''}
                                {isOverdue ? 'Atrasada · ' : ''}
                                {task.subtasks.length > 0
                                  ? `${task.subtasks.filter((s) => s.done).length}/${task.subtasks.length} passos`
                                  : task.simplifiedSummary || 'Toque para abrir detalhes'}
                              </p>
                            </button>
                          </div>
                        );
                      })}
                    {metrics.overdueTasks.length + metrics.todayTasks.length === 0 && (
                      <div className="py-6 text-center space-y-2">
                        <p className="text-sm text-zinc-300">Tudo limpo para hoje.</p>
                        <button
                          type="button"
                          onClick={() => onOpenAgent()}
                          className="text-xs text-sky-400 hover:text-sky-300 font-medium"
                        >
                          Mandar print ou pedido para a IA →
                        </button>
                      </div>
                    )}
                  </div>
                </div>
              )}

              {/* 3. NEXT UP (AGENDA) */}
              {block.type === 'next_up' && (
                <div className="flex flex-col h-full justify-between gap-3">
                  <div className="flex items-start justify-between gap-2">
                    <div>
                      <h2 className="text-base font-display font-semibold text-white">
                        {block.title}
                      </h2>
                      <p className="text-xs text-zinc-400 mt-0.5">
                        {metrics.todayAppointments.length} compromisso(s) hoje
                      </p>
                    </div>
                    <button
                      type="button"
                      onClick={() => onNavigate('agenda')}
                      className="inline-flex items-center gap-1 text-xs text-zinc-400 hover:text-white whitespace-nowrap shrink-0"
                    >
                      <span>Agenda</span>
                      <ArrowUpRight className="w-3.5 h-3.5" />
                    </button>
                  </div>

                  <div className="space-y-2.5 flex-1">
                    {metrics.todayAppointments.slice(0, block.rowSpan === 2 ? 4 : 2).map((apt) => (
                      <div
                        key={apt.id}
                        className="flex items-start justify-between gap-3 py-1.5 border-b border-white/[0.06] last:border-0"
                      >
                        <div className="min-w-0">
                          <p className="text-sm font-medium text-white truncate">{apt.title}</p>
                          <p className="text-xs text-zinc-400 mt-0.5 truncate">
                            {apt.category}
                            {apt.location ? ` · ${apt.location}` : ''}
                          </p>
                        </div>
                        <span className="text-xs font-mono tabular-nums text-zinc-300 shrink-0">
                          {apt.startTime}
                        </span>
                      </div>
                    ))}
                    {metrics.todayAppointments.length === 0 && (
                      <p className="text-xs text-zinc-400 pt-2">
                        Agenda livre hoje — aproveite o bloco aberto.
                      </p>
                    )}
                  </div>
                </div>
              )}

              {/* 4. EVENT SPOTLIGHT WITH BACKLIGHT BLEED */}
              {block.type === 'event_spotlight' && (
                <div className="flex flex-col h-full justify-between">
                  {nextEvent ? (
                    <button
                      type="button"
                      onClick={() => onSelectEvent(nextEvent)}
                      className="group relative -m-5 p-5 flex flex-col justify-between h-[calc(100%+2.5rem)] text-left"
                    >
                      {nextEvent.coverUrl && (
                        <>
                          <img
                            src={nextEvent.coverUrl}
                            alt={nextEvent.title}
                            referrerPolicy="no-referrer"
                            className={`absolute inset-0 w-full h-full object-cover transition-transform duration-500 group-hover:scale-105 ${
                              nextEvent.monochromeCover ? 'grayscale contrast-125' : ''
                            }`}
                          />
                          <div
                            className="absolute inset-0"
                            style={{
                              background: `linear-gradient(to top, #050506 8%, rgba(5,5,6,0.72) 52%, ${nextEvent.ambientHex}28 100%)`,
                            }}
                          />
                        </>
                      )}

                      <div className="relative z-10 flex items-center justify-between gap-2">
                        <span className="text-xs text-zinc-200 font-medium">
                          {block.title} · {nextEvent.category}
                        </span>
                        <ArrowUpRight className="w-4 h-4 text-zinc-200 group-hover:text-white transition-colors" />
                      </div>

                      <div className="relative z-10 mt-8 space-y-1.5">
                        <h3 className="font-display text-xl font-semibold text-white">
                          {nextEvent.title}
                        </h3>
                        <p className="text-xs text-zinc-300 flex items-center gap-1.5">
                          <MapPin className="w-3.5 h-3.5 shrink-0" />
                          <span className="truncate">
                            {nextEvent.venueName} · {nextEvent.cityUf}
                          </span>
                        </p>
                        <p className="text-xs font-mono tabular-nums text-zinc-400">
                          {nextEvent.date} · {formatBRL(nextEvent.estimatedCost)} ·{' '}
                          {nextEvent.prepChecklist.filter((p) => p.done).length}/
                          {nextEvent.prepChecklist.length} preparativos
                        </p>
                      </div>
                    </button>
                  ) : (
                    <div className="flex flex-col justify-between h-full gap-3">
                      <h2 className="text-base font-display font-semibold text-white">
                        {block.title}
                      </h2>
                      <p className="text-xs text-zinc-400">
                        Nenhum evento próximo. Peça à IA para sugerir corridas ou eventos tech.
                      </p>
                      <button
                        type="button"
                        onClick={() =>
                          onOpenAgent(
                            'Pesquise eventos de tecnologia ou corridas de rua interessantes nas próximas semanas',
                            true
                          )
                        }
                        className="text-xs font-medium text-white underline underline-offset-4 text-left"
                      >
                        Pesquisar com IA →
                      </button>
                    </div>
                  )}
                </div>
              )}

              {/* 5. FINANCE PULSE */}
              {block.type === 'finance_pulse' && (
                <div className="flex flex-col h-full justify-between gap-4">
                  <div className="flex items-start justify-between gap-2">
                    <div className="flex items-center gap-2">
                      <Wallet className="w-4 h-4 text-zinc-400" />
                      <h2 className="text-base font-display font-semibold text-white">
                        {block.title}
                      </h2>
                    </div>
                    <button
                      type="button"
                      onClick={() => onNavigate('finance')}
                      className="inline-flex items-center gap-1 text-xs text-zinc-400 hover:text-white whitespace-nowrap shrink-0"
                    >
                      <span>Finanças</span>
                      <ArrowUpRight className="w-3.5 h-3.5" />
                    </button>
                  </div>

                  <div>
                    <p className="text-xs text-zinc-400">Saldo atual</p>
                    <p className="font-mono tabular-nums text-2xl font-semibold text-white mt-0.5">
                      {formatBRL(state.declaredBalance)}
                    </p>
                  </div>

                  <div className="space-y-1.5">
                    <div className="flex items-center justify-between text-xs">
                      <span className="text-zinc-400">Ritmo do mês</span>
                      <span className="font-mono tabular-nums text-zinc-200">
                        {formatBRL(metrics.monthSpent)} / {formatBRL(metrics.totalBudget)}
                      </span>
                    </div>
                    <div className="h-1.5 w-full rounded-full bg-white/[0.08] overflow-hidden">
                      <div
                        className={`h-full rounded-full transition-all ${
                          metrics.monthSpent / metrics.totalBudget > 0.85
                            ? 'bg-amber-400'
                            : 'bg-white'
                        }`}
                        style={{
                          width: `${Math.min(
                            100,
                            Math.round((metrics.monthSpent / metrics.totalBudget) * 100)
                          )}%`,
                        }}
                      />
                    </div>
                  </div>
                </div>
              )}

              {/* 6. WORKOUT TODAY (Zero-friction 1-tap complete + quick reminder) */}
              {block.type === 'workout_today' && metrics.activeWorkout && (
                <div className="flex flex-col h-full justify-between gap-3">
                  <div className="flex items-start justify-between gap-2">
                    <div>
                      <h2 className="text-base font-display font-semibold text-white flex items-center gap-2">
                        <Dumbbell className="w-4 h-4 text-zinc-400" />
                        <span>Treino de hoje · {metrics.activeWorkout.code}</span>
                      </h2>
                      <p className="text-xs text-zinc-400 mt-0.5">
                        {metrics.activeWorkout.focusLabel}
                      </p>
                    </div>
                    <div className="flex items-center gap-2 shrink-0">
                      <button
                        type="button"
                        onClick={() => store.completeWorkoutSplit(metrics.activeWorkout.id)}
                        className={`inline-flex items-center gap-1 px-2.5 py-1 text-[11px] font-semibold rounded-lg transition-colors whitespace-nowrap ${
                          metrics.activeWorkout.muscles.every((m) =>
                            state.trainedMusclesToday.includes(m)
                          )
                            ? 'bg-emerald-500/20 text-emerald-300 border border-emerald-500/35'
                            : 'bg-white text-black hover:bg-zinc-200'
                        }`}
                      >
                        <CheckCheck className="w-3 h-3" />
                        <span>
                          {metrics.activeWorkout.muscles.every((m) =>
                            state.trainedMusclesToday.includes(m)
                          )
                            ? 'Feito'
                            : 'Fiz hoje'}
                        </span>
                      </button>
                      <button
                        type="button"
                        onClick={() => onNavigate('workout')}
                        aria-label="Abrir treino"
                        className="text-zinc-400 hover:text-white"
                      >
                        <ArrowUpRight className="w-4 h-4" />
                      </button>
                    </div>
                  </div>

                  <div className="space-y-1.5">
                    {metrics.activeWorkout.exercises.slice(0, 3).map((ex) => (
                      <button
                        key={ex.id}
                        type="button"
                        onClick={() =>
                          store.toggleWorkoutExercise(metrics.activeWorkout.id, ex.id)
                        }
                        className="w-full flex items-center justify-between gap-2 py-1 text-left group"
                      >
                        <span className="flex items-center gap-2 min-w-0">
                          <span
                            className={`w-4 h-4 rounded-md border flex items-center justify-center shrink-0 transition-colors ${
                              ex.done
                                ? 'bg-emerald-500 border-emerald-500 text-black'
                                : 'border-white/20 text-transparent group-hover:border-white/50'
                            }`}
                          >
                            <Check className="w-3 h-3" />
                          </span>
                          <span
                            className={`text-xs truncate ${
                              ex.done ? 'line-through text-zinc-500' : 'text-zinc-200'
                            }`}
                          >
                            {ex.name}
                          </span>
                        </span>
                        <span className="text-[11px] font-mono tabular-nums text-zinc-500 shrink-0">
                          {ex.sets}
                        </span>
                      </button>
                    ))}
                  </div>
                </div>
              )}

              {/* 7. HABIT XP + COMPACT GOALS */}
              {block.type === 'habit_xp' && (
                <div className="flex flex-col h-full justify-between gap-3">
                  <div className="flex items-start justify-between gap-2">
                    <div>
                      <h2 className="text-base font-display font-semibold text-white flex items-center gap-2">
                        <Flame className="w-4 h-4 text-amber-400" />
                        <span>Hábitos & Metas</span>
                      </h2>
                      <p className="text-xs text-zinc-400 font-mono tabular-nums mt-0.5">
                        {metrics.habitsDoneToday}/{state.habits.length} hábitos · {state.goals.length}{' '}
                        metas ativas
                      </p>
                    </div>
                    <button
                      type="button"
                      onClick={() => onNavigate('tasks', 'goals')}
                      className="inline-flex items-center gap-1 text-xs text-zinc-400 hover:text-white whitespace-nowrap shrink-0"
                    >
                      <Target className="w-3.5 h-3.5" />
                      <span>Metas</span>
                    </button>
                  </div>

                  <div className="space-y-1.5">
                    {state.habits.slice(0, 2).map((hab) => {
                      const done = hab.completedDates.includes(today);
                      return (
                        <button
                          key={hab.id}
                          type="button"
                          onClick={() => store.toggleHabitToday(hab.id)}
                          className={`w-full flex items-center justify-between gap-2 px-3 py-1.5 rounded-xl border text-left transition-colors ${
                            done
                              ? 'border-emerald-500/40 bg-emerald-500/10 text-emerald-100'
                              : 'border-white/[0.08] bg-white/[0.02] hover:border-white/20 text-zinc-200'
                          }`}
                        >
                          <span className="text-xs truncate">{hab.title}</span>
                          <span className="text-[11px] font-mono tabular-nums text-zinc-400 shrink-0">
                            +{hab.xpReward} XP
                          </span>
                        </button>
                      );
                    })}
                    {state.goals.slice(0, 1).map((g) => (
                      <button
                        key={g.id}
                        type="button"
                        onClick={() => onNavigate('tasks', 'goals')}
                        className="w-full pt-1.5 space-y-1 text-left group"
                      >
                        <div className="flex items-center justify-between text-xs">
                          <span className="text-zinc-300 group-hover:text-white truncate">
                            {g.title}
                          </span>
                          <span className="font-mono tabular-nums text-zinc-400 shrink-0">
                            {g.progress}%
                          </span>
                        </div>
                        <div className="h-1 rounded-full bg-white/[0.08] overflow-hidden">
                          <div
                            className="h-full bg-emerald-400 rounded-full"
                            style={{ width: `${g.progress}%` }}
                          />
                        </div>
                      </button>
                    ))}
                  </div>
                </div>
              )}

              {/* 8. CRM RADAR (SGS / LEADS) */}
              {block.type === 'crm_radar' && (
                <div className="flex flex-col h-full justify-between gap-3">
                  <div className="flex items-start justify-between gap-2">
                    <div>
                      <h2 className="text-base font-display font-semibold text-white flex items-center gap-2">
                        <Users className="w-4 h-4 text-zinc-400" />
                        <span>{block.title}</span>
                      </h2>
                      <p className="text-xs text-zinc-400 mt-0.5">
                        {metrics.followUpLeads.length} lead(s) no radar
                      </p>
                    </div>
                    <button
                      type="button"
                      onClick={() => onNavigate('crm')}
                      className="inline-flex items-center gap-1 text-xs text-zinc-400 hover:text-white whitespace-nowrap shrink-0"
                    >
                      <span>CRM</span>
                      <ArrowUpRight className="w-3.5 h-3.5" />
                    </button>
                  </div>

                  <div className="space-y-2">
                    {metrics.followUpLeads.slice(0, 2).map((lead) => {
                      const phoneLinks = getLeadContactLinks(lead.contact);
                      return (
                        <div
                          key={lead.id}
                          className="flex items-center justify-between gap-3 py-1.5 border-b border-white/[0.06] last:border-0"
                        >
                          <div className="min-w-0">
                            <p className="text-sm font-medium text-white truncate">{lead.company}</p>
                            <p className="text-xs text-zinc-400 truncate">
                              {lead.name} · {formatBRL(lead.valueEstimate)}
                            </p>
                          </div>
                          <div className="flex items-center gap-1.5 shrink-0">
                            {phoneLinks && (
                              <>
                                <a
                                  href={phoneLinks.whatsappHref}
                                  target="_blank"
                                  rel="noopener noreferrer"
                                  title={`WhatsApp: ${lead.contact}`}
                                  className="p-1.5 rounded-lg border border-emerald-400/25 bg-emerald-500/10 text-emerald-300 hover:bg-emerald-500/20 transition-colors"
                                >
                                  <MessageCircle className="w-3.5 h-3.5" />
                                </a>
                                <a
                                  href={phoneLinks.telHref}
                                  title={`Ligar: ${lead.contact}`}
                                  className="p-1.5 rounded-lg border border-white/12 bg-white/[0.04] text-zinc-200 hover:bg-white/[0.1] hover:text-white transition-colors"
                                >
                                  <Phone className="w-3.5 h-3.5" />
                                </a>
                              </>
                            )}
                            <button
                              type="button"
                              onClick={() =>
                                store.updateCrmLeadStage(
                                  lead.id,
                                  lead.stage === 'new' ? 'followup' : 'building'
                                )
                              }
                              className="px-3 py-1.5 text-xs font-medium rounded-lg border border-white/15 hover:bg-white hover:text-black transition-colors whitespace-nowrap"
                            >
                              {lead.stage === 'new' ? 'Follow-up' : 'Criar Site'}
                            </button>
                          </div>
                        </div>
                      );
                    })}
                  </div>
                </div>
              )}

              {/* 9. TOMORROW HORIZON */}
              {block.type === 'tomorrow_horizon' && (
                <div className="flex flex-col h-full justify-between gap-3">
                  <div className="flex items-start justify-between gap-2">
                    <div>
                      <h2 className="text-base font-display font-semibold text-white flex items-center gap-2">
                        <Calendar className="w-4 h-4 text-zinc-400" />
                        <span>{block.title}</span>
                      </h2>
                      <p className="text-xs text-zinc-400 mt-0.5">
                        {metrics.tomorrowAppointments.length} compromissos ·{' '}
                        {metrics.tomorrowTasks.length} entregas
                      </p>
                    </div>
                    <button
                      type="button"
                      onClick={() => onNavigate('agenda')}
                      className="inline-flex items-center gap-1 text-xs text-zinc-400 hover:text-white whitespace-nowrap shrink-0"
                    >
                      <span>Agenda</span>
                      <ArrowUpRight className="w-3.5 h-3.5" />
                    </button>
                  </div>

                  <div className="space-y-2 text-xs text-zinc-300">
                    {metrics.tomorrowAppointments.slice(0, 2).map((a) => (
                      <div key={a.id} className="flex items-center justify-between gap-2">
                        <span className="truncate">{a.title}</span>
                        <span className="font-mono tabular-nums text-zinc-400 shrink-0">
                          {a.startTime}
                        </span>
                      </div>
                    ))}
                    {metrics.tomorrowTasks.slice(0, 2).map((t) => (
                      <button
                        key={t.id}
                        type="button"
                        onClick={() => onSelectTask(t)}
                        className="block w-full text-left text-zinc-400 hover:text-white truncate"
                      >
                        Entrega: {t.title}
                      </button>
                    ))}
                    {metrics.tomorrowAppointments.length === 0 &&
                      metrics.tomorrowTasks.length === 0 && (
                        <p className="text-zinc-400">Amanhã livre no calendário.</p>
                      )}
                  </div>
                </div>
              )}

              {/* 10. QUICK ACTIONS */}
              {block.type === 'quick_actions' && (
                <div className="flex flex-col h-full justify-between gap-3">
                  <h2 className="text-base font-display font-semibold text-white">
                    {block.title}
                  </h2>
                  <div className="grid grid-cols-2 gap-2.5">
                    <button
                      type="button"
                      onClick={() =>
                        onOpenAgent(
                          'Vou mandar um print de tarefa do Teams. Mastigue em passos simples para mim.'
                        )
                      }
                      className="flex items-center gap-2 px-3 py-2.5 rounded-xl border border-white/[0.08] bg-white/[0.03] hover:bg-white/[0.08] text-left transition-colors"
                    >
                      <Camera className="w-4 h-4 text-sky-400 shrink-0" />
                      <span className="text-xs font-medium text-white truncate">Print Teams</span>
                    </button>
                    <button
                      type="button"
                      onClick={() =>
                        onOpenAgent(
                          'Pesquise eventos interessantes de tecnologia e corridas próximas',
                          true
                        )
                      }
                      className="flex items-center gap-2 px-3 py-2.5 rounded-xl border border-white/[0.08] bg-white/[0.03] hover:bg-white/[0.08] text-left transition-colors"
                    >
                      <Compass className="w-4 h-4 text-amber-400 shrink-0" />
                      <span className="text-xs font-medium text-white truncate">Eventos Web</span>
                    </button>
                    <button
                      type="button"
                      onClick={() => onNavigate('workout')}
                      className="flex items-center gap-2 px-3 py-2.5 rounded-xl border border-white/[0.08] bg-white/[0.03] hover:bg-white/[0.08] text-left transition-colors"
                    >
                      <Dumbbell className="w-4 h-4 text-emerald-400 shrink-0" />
                      <span className="text-xs font-medium text-white truncate">Treino</span>
                    </button>
                    <button
                      type="button"
                      onClick={() => onNavigate('crm')}
                      className="flex items-center gap-2 px-3 py-2.5 rounded-xl border border-white/[0.08] bg-white/[0.03] hover:bg-white/[0.08] text-left transition-colors"
                    >
                      <TrendingUp className="w-4 h-4 text-violet-400 shrink-0" />
                      <span className="text-xs font-medium text-white truncate">Leads SGS</span>
                    </button>
                  </div>
                </div>
              )}

              {/* 11. WEEK PULSE */}
              {block.type === 'week_pulse' && (
                <div className="flex flex-col h-full justify-between gap-3">
                  <div>
                    <h2 className="text-base font-display font-semibold text-white">
                      {block.title}
                    </h2>
                    <p className="text-xs text-zinc-400 mt-0.5">Ritmo dos últimos 7 dias</p>
                  </div>
                  <div className="grid grid-cols-7 gap-2 items-end pt-2">
                    {['S', 'T', 'Q', 'Q', 'S', 'S', 'D'].map((dayLetter, idx) => {
                      const intensity = [3, 4, 2, 5, 4, 3, 2][idx];
                      return (
                        <div key={idx} className="flex flex-col items-center gap-1.5">
                          <div className="flex flex-col gap-1">
                            {[0, 1, 2, 3, 4].map((dot) => (
                              <span
                                key={dot}
                                className={`w-2 h-2 rounded-full ${
                                  5 - dot <= intensity ? 'bg-white' : 'bg-white/10'
                                }`}
                              />
                            ))}
                          </div>
                          <span className="text-[11px] font-mono text-zinc-500">{dayLetter}</span>
                        </div>
                      );
                    })}
                  </div>
                </div>
              )}
            </motion.section>
          );
        })}
      </div>
    </div>
  );
}
