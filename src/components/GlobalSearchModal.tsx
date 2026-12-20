import { useEffect, useMemo, useRef, useState } from 'react';
import { AnimatePresence, motion } from 'motion/react';
import {
  Calendar,
  CheckSquare,
  Compass,
  Search,
  Sparkles,
  Table2,
  X,
} from 'lucide-react';
import type { KairoStore } from '../store/useKairoStore';
import type { EventItem, NavTab, TaskItem } from '../types/kairo';

interface GlobalSearchModalProps {
  open: boolean;
  onClose: () => void;
  store: KairoStore;
  onSelectTask: (t: TaskItem) => void;
  onSelectEvent: (e: EventItem) => void;
  onNavigate: (tab: NavTab) => void;
  onAskAgent: (query: string) => void;
}

export function GlobalSearchModal({
  open,
  onClose,
  store,
  onSelectTask,
  onSelectEvent,
  onNavigate,
  onAskAgent,
}: GlobalSearchModalProps) {
  const { state } = store;
  const [query, setQuery] = useState('');
  const inputRef = useRef<HTMLInputElement | null>(null);

  useEffect(() => {
    if (open) {
      setQuery('');
      setTimeout(() => inputRef.current?.focus(), 60);
    }
  }, [open]);

  const results = useMemo(() => {
    const q = query.trim().toLowerCase();
    const tasks = state.tasks
      .filter(
        (t) =>
          !q ||
          t.title.toLowerCase().includes(q) ||
          (t.simplifiedSummary ?? '').toLowerCase().includes(q)
      )
      .slice(0, 4);

    const events = state.events
      .filter(
        (e) =>
          !q ||
          e.title.toLowerCase().includes(q) ||
          e.venueName.toLowerCase().includes(q) ||
          e.cityUf.toLowerCase().includes(q)
      )
      .slice(0, 3);

    const appointments = state.appointments
      .filter(
        (a) =>
          !q ||
          a.title.toLowerCase().includes(q) ||
          (a.location ?? '').toLowerCase().includes(q)
      )
      .slice(0, 3);

    const leads = state.crmLeads
      .filter(
        (l) =>
          !q ||
          l.company.toLowerCase().includes(q) ||
          l.name.toLowerCase().includes(q)
      )
      .slice(0, 3);

    return { tasks, events, appointments, leads };
  }, [query, state]);

  const hasAny =
    results.tasks.length +
      results.events.length +
      results.appointments.length +
      results.leads.length >
    0;

  return (
    <AnimatePresence>
      {open && (
        <motion.div
          initial={{ opacity: 0 }}
          animate={{ opacity: 1 }}
          exit={{ opacity: 0 }}
          className="fixed inset-0 z-50 flex items-start justify-center bg-black/75 backdrop-blur-md pt-20 px-4"
          onClick={onClose}
        >
          <motion.div
            initial={{ opacity: 0, scale: 0.96, y: -8 }}
            animate={{ opacity: 1, scale: 1, y: 0 }}
            exit={{ opacity: 0, scale: 0.96, y: -8 }}
            transition={{ type: 'spring', stiffness: 380, damping: 32 }}
            onClick={(e) => e.stopPropagation()}
            className="w-full max-w-xl rounded-2xl border border-white/12 bg-[#0D0E12]/95 backdrop-blur-2xl overflow-hidden shadow-2xl"
          >
            <div className="flex items-center gap-3 px-4 py-3.5 border-b border-white/[0.08]">
              <Search className="w-4 h-4 text-zinc-400 shrink-0" />
              <input
                ref={inputRef}
                type="text"
                value={query}
                onChange={(e) => setQuery(e.target.value)}
                placeholder="Buscar tarefas, eventos, agenda, leads..."
                className="flex-1 bg-transparent text-sm text-white placeholder:text-zinc-500 focus:outline-none"
              />
              <button
                type="button"
                onClick={onClose}
                aria-label="Fechar busca"
                className="p-1.5 rounded-lg text-zinc-400 hover:text-white"
              >
                <X className="w-4 h-4" />
              </button>
            </div>

            <div className="max-h-[420px] overflow-y-auto p-3 space-y-4">
              {results.tasks.length > 0 && (
                <div className="space-y-1">
                  <p className="px-2 text-[11px] font-medium text-zinc-500">Tarefas</p>
                  {results.tasks.map((t) => (
                    <button
                      key={t.id}
                      type="button"
                      onClick={() => {
                        onSelectTask(t);
                        onClose();
                      }}
                      className="w-full flex items-center justify-between gap-3 px-3 py-2 rounded-xl hover:bg-white/[0.06] text-left transition-colors"
                    >
                      <span className="flex items-center gap-2.5 min-w-0">
                        <CheckSquare className="w-3.5 h-3.5 text-zinc-400 shrink-0" />
                        <span className="text-sm text-zinc-100 truncate">{t.title}</span>
                      </span>
                      {t.dueDate && (
                        <span className="text-xs font-mono tabular-nums text-zinc-500 shrink-0">
                          {t.dueDate}
                        </span>
                      )}
                    </button>
                  ))}
                </div>
              )}

              {results.events.length > 0 && (
                <div className="space-y-1">
                  <p className="px-2 text-[11px] font-medium text-zinc-500">Eventos</p>
                  {results.events.map((e) => (
                    <button
                      key={e.id}
                      type="button"
                      onClick={() => {
                        onSelectEvent(e);
                        onClose();
                      }}
                      className="w-full flex items-center justify-between gap-3 px-3 py-2 rounded-xl hover:bg-white/[0.06] text-left transition-colors"
                    >
                      <span className="flex items-center gap-2.5 min-w-0">
                        <Compass className="w-3.5 h-3.5 text-zinc-400 shrink-0" />
                        <span className="text-sm text-zinc-100 truncate">
                          {e.title} · {e.cityUf}
                        </span>
                      </span>
                      <span className="text-xs font-mono tabular-nums text-zinc-500 shrink-0">
                        {e.date}
                      </span>
                    </button>
                  ))}
                </div>
              )}

              {results.appointments.length > 0 && (
                <div className="space-y-1">
                  <p className="px-2 text-[11px] font-medium text-zinc-500">Agenda</p>
                  {results.appointments.map((a) => (
                    <button
                      key={a.id}
                      type="button"
                      onClick={() => {
                        onNavigate('agenda');
                        onClose();
                      }}
                      className="w-full flex items-center justify-between gap-3 px-3 py-2 rounded-xl hover:bg-white/[0.06] text-left transition-colors"
                    >
                      <span className="flex items-center gap-2.5 min-w-0">
                        <Calendar className="w-3.5 h-3.5 text-zinc-400 shrink-0" />
                        <span className="text-sm text-zinc-100 truncate">{a.title}</span>
                      </span>
                      <span className="text-xs font-mono tabular-nums text-zinc-500 shrink-0">
                        {a.date} {a.startTime}
                      </span>
                    </button>
                  ))}
                </div>
              )}

              {results.leads.length > 0 && (
                <div className="space-y-1">
                  <p className="px-2 text-[11px] font-medium text-zinc-500">CRM & Planilha</p>
                  {results.leads.map((l) => (
                    <button
                      key={l.id}
                      type="button"
                      onClick={() => {
                        onNavigate('crm');
                        onClose();
                      }}
                      className="w-full flex items-center justify-between gap-3 px-3 py-2 rounded-xl hover:bg-white/[0.06] text-left transition-colors"
                    >
                      <span className="flex items-center gap-2.5 min-w-0">
                        <Table2 className="w-3.5 h-3.5 text-zinc-400 shrink-0" />
                        <span className="text-sm text-zinc-100 truncate">
                          {l.company} · {l.name}
                        </span>
                      </span>
                      <span className="text-xs text-zinc-500 shrink-0">{l.stage}</span>
                    </button>
                  ))}
                </div>
              )}

              {query.trim() && (
                <div className="pt-2 border-t border-white/[0.07]">
                  <button
                    type="button"
                    onClick={() => {
                      onAskAgent(query.trim());
                      onClose();
                    }}
                    className="w-full flex items-center gap-2.5 px-3 py-2.5 rounded-xl bg-white/[0.05] hover:bg-white/[0.1] text-left text-xs font-medium text-white transition-colors"
                  >
                    <Sparkles className="w-3.5 h-3.5 text-sky-400 shrink-0" />
                    <span className="truncate">
                      Perguntar ou criar com Agente IA: “{query.trim()}”
                    </span>
                  </button>
                </div>
              )}

              {!hasAny && !query.trim() && (
                <p className="py-8 text-center text-xs text-zinc-500">
                  Digite para localizar qualquer item no {state.appName}.
                </p>
              )}
            </div>
          </motion.div>
        </motion.div>
      )}
    </AnimatePresence>
  );
}
