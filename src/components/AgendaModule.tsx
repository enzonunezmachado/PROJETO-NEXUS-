import { useMemo, useState } from 'react';
import { AnimatePresence, motion } from 'motion/react';
import {
  Calendar as CalendarIcon,
  Clock,
  MapPin,
  Pencil,
  Plus,
  SlidersHorizontal,
  Trash2,
  X,
} from 'lucide-react';
import { getTodayIso } from '../data/seedData';
import type { KairoStore } from '../store/useKairoStore';
import type { EventItem, TaskItem } from '../types/kairo';

type AgendaMode = 'day' | 'week' | 'month' | 'horizons';

interface AgendaModuleProps {
  store: KairoStore;
  onSelectTask: (task: TaskItem) => void;
  onSelectEvent: (evt: EventItem) => void;
}

export function AgendaModule({ store, onSelectTask, onSelectEvent }: AgendaModuleProps) {
  const { state } = store;
  const today = getTodayIso(0);
  const tomorrow = getTodayIso(1);
  const in7Days = getTodayIso(7);

  const [mode, setMode] = useState<AgendaMode>('week');
  const [selectedDate, setSelectedDate] = useState(today);
  const [categoryFilter, setCategoryFilter] = useState<string>('all');
  const [showFilters, setShowFilters] = useState(false);

  const [showAdd, setShowAdd] = useState(false);
  const [title, setTitle] = useState('');
  const [date, setDate] = useState(today);
  const [startTime, setStartTime] = useState('14:00');
  const [location, setLocation] = useState('');
  const [category, setCategory] = useState('Trabalho');

  const weekDates = useMemo(() => {
    return Array.from({ length: 7 }, (_, i) => {
      const iso = getTodayIso(i);
      const d = new Date(`${iso}T12:00:00`);
      return {
        iso,
        weekday: new Intl.DateTimeFormat('pt-BR', { weekday: 'short' }).format(d),
        dayNum: d.getDate(),
      };
    });
  }, []);

  const monthDates = useMemo(() => {
    const now = new Date();
    const year = now.getFullYear();
    const month = now.getMonth();
    const daysInMonth = new Date(year, month + 1, 0).getDate();
    return Array.from({ length: daysInMonth }, (_, idx) => {
      const day = idx + 1;
      const iso = `${year}-${String(month + 1).padStart(2, '0')}-${String(day).padStart(2, '0')}`;
      return { iso, day };
    });
  }, []);

  const categories = useMemo(() => {
    const set = new Set(state.appointments.map((a) => a.category));
    return ['all', ...Array.from(set)];
  }, [state.appointments]);

  function getDayEntries(iso: string) {
    const appointments = state.appointments
      .filter((a) => a.date === iso && (categoryFilter === 'all' || a.category === categoryFilter))
      .sort((a, b) => a.startTime.localeCompare(b.startTime));
    const events = state.events.filter((e) => e.date === iso);
    const tasks = state.tasks.filter((t) => t.dueDate === iso && t.status !== 'done');
    return { appointments, events, tasks };
  }

  const selectedDayData = getDayEntries(selectedDate);

  function handleAddAppointment(e: React.FormEvent) {
    e.preventDefault();
    if (!title.trim()) return;
    store.addAppointment({
      title: title.trim(),
      date,
      startTime,
      location: location.trim() || undefined,
      category,
    });
    setTitle('');
    setLocation('');
    setShowAdd(false);
  }

  // Horizon groups (fixes the infinite-scroll list problem!)
  const horizonGroups = useMemo(() => {
    const makeGroup = (label: string, filterFn: (iso: string) => boolean) => ({
      label,
      appointments: state.appointments
        .filter((a) => filterFn(a.date) && (categoryFilter === 'all' || a.category === categoryFilter))
        .sort((a, b) => `${a.date}${a.startTime}`.localeCompare(`${b.date}${b.startTime}`)),
      events: state.events.filter((e) => filterFn(e.date)),
      tasks: state.tasks.filter((t) => t.dueDate && filterFn(t.dueDate) && t.status !== 'done'),
    });
    return [
      makeGroup('Hoje', (iso) => iso === today),
      makeGroup('Amanhã', (iso) => iso === tomorrow),
      makeGroup('Próximos 7 dias', (iso) => iso > tomorrow && iso <= in7Days),
    ];
  }, [state, today, tomorrow, in7Days, categoryFilter]);

  return (
    <div className="space-y-6 pb-24 lg:pb-10">
      {/* Top Bar: Unified Segmented Mode + Identical Filter Button */}
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="inline-flex items-center gap-1 p-1 rounded-xl border border-white/[0.08] bg-[#0D0E12]">
          {(
            [
              { id: 'day', label: 'Dia' },
              { id: 'week', label: 'Semana' },
              { id: 'month', label: 'Mês' },
              { id: 'horizons', label: 'Próximos' },
            ] as const
          ).map((m) => (
            <button
              key={m.id}
              type="button"
              onClick={() => setMode(m.id)}
              className={`px-3.5 py-2 text-xs font-medium rounded-lg transition-colors whitespace-nowrap shrink-0 ${
                mode === m.id ? 'bg-white text-black' : 'text-zinc-400 hover:text-white'
              }`}
            >
              {m.label}
            </button>
          ))}
        </div>

        <div className="flex items-center gap-2.5">
          <button
            type="button"
            onClick={() => setShowFilters((v) => !v)}
            className={`inline-flex items-center gap-2 px-3.5 py-2 text-xs font-medium rounded-xl border transition-colors whitespace-nowrap shrink-0 ${
              showFilters
                ? 'border-white/30 bg-white/10 text-white'
                : 'border-white/[0.08] bg-[#0D0E12] text-zinc-300 hover:text-white'
            }`}
          >
            <SlidersHorizontal className="w-3.5 h-3.5" />
            <span>Filtros</span>
          </button>

          <button
            type="button"
            onClick={() => setShowAdd(true)}
            className="inline-flex items-center gap-1.5 px-4 py-2 text-xs font-semibold rounded-xl bg-white text-black hover:bg-zinc-200 transition-colors whitespace-nowrap shrink-0"
          >
            <Plus className="w-3.5 h-3.5" />
            <span>Compromisso</span>
          </button>
        </div>
      </div>

      {showFilters && (
        <div className="rounded-2xl border border-white/[0.08] bg-[#0D0E12] p-3.5 flex flex-wrap items-center gap-2">
          {categories.map((cat) => (
            <button
              key={cat}
              type="button"
              onClick={() => setCategoryFilter(cat)}
              className={`px-3 py-1.5 text-xs font-medium rounded-lg whitespace-nowrap shrink-0 ${
                categoryFilter === cat
                  ? 'bg-white text-black'
                  : 'text-zinc-400 hover:text-white bg-white/[0.03]'
              }`}
            >
              {cat === 'all' ? 'Todas categorias' : cat}
            </button>
          ))}
        </div>
      )}

      {/* HORIZONS MODE (Smart grouped preview instead of infinite list dump!) */}
      {mode === 'horizons' ? (
        <div className="grid grid-cols-1 lg:grid-cols-3 gap-4 items-start">
          {horizonGroups.map((grp) => (
            <div
              key={grp.label}
              className="rounded-2xl border border-white/[0.08] bg-[#0D0E12] p-5 space-y-4"
            >
              <div className="flex items-center justify-between border-b border-white/[0.06] pb-3">
                <h3 className="font-display text-base font-semibold text-white">{grp.label}</h3>
                <span className="text-xs font-mono tabular-nums text-zinc-500">
                  {grp.appointments.length + grp.events.length + grp.tasks.length} itens
                </span>
              </div>

              <div className="space-y-3">
                {grp.appointments.map((apt) => (
                  <div
                    key={apt.id}
                    className="flex items-start justify-between gap-2 text-sm border-b border-white/[0.05] pb-2.5 last:border-0"
                  >
                    <div className="min-w-0">
                      <p className="font-medium text-white truncate">{apt.title}</p>
                      <p className="text-xs text-zinc-400">
                        {apt.category}
                        {apt.location ? ` · ${apt.location}` : ''}
                      </p>
                    </div>
                    <span className="text-xs font-mono tabular-nums text-zinc-400 shrink-0">
                      {apt.startTime}
                    </span>
                  </div>
                ))}

                {grp.events.map((evt) => (
                  <button
                    key={evt.id}
                    type="button"
                    onClick={() => onSelectEvent(evt)}
                    className="w-full text-left flex items-center justify-between gap-2 py-2 px-3 rounded-xl bg-white/[0.04] hover:bg-white/[0.08] transition-colors"
                  >
                    <div className="min-w-0">
                      <p className="text-xs text-sky-400 font-medium">Evento · {evt.category}</p>
                      <p className="text-sm font-medium text-white truncate">{evt.title}</p>
                    </div>
                    <span className="text-xs font-mono tabular-nums text-zinc-400 shrink-0">
                      {evt.date.slice(5)}
                    </span>
                  </button>
                ))}

                {/* Tasks in Agenda use a crisp Pencil icon (non-selectable checklist, per Enzo's request) */}
                {grp.tasks.map((task) => (
                  <button
                    key={task.id}
                    type="button"
                    onClick={() => onSelectTask(task)}
                    className="w-full text-left flex items-center justify-between gap-2 py-2 text-zinc-300 hover:text-white transition-colors"
                  >
                    <span className="flex items-center gap-2 min-w-0">
                      <Pencil className="w-3.5 h-3.5 text-zinc-500 shrink-0" />
                      <span className="text-xs truncate">{task.title}</span>
                    </span>
                    <span className="text-[11px] font-mono text-zinc-500 shrink-0">Tarefa</span>
                  </button>
                ))}

                {grp.appointments.length + grp.events.length + grp.tasks.length === 0 && (
                  <p className="text-xs text-zinc-500 py-4 text-center">Nada previsto neste bloco.</p>
                )}
              </div>
            </div>
          ))}
        </div>
      ) : (
        /* 2-Panel Adaptive Calendar + Day Timeline (works on Tablet Portrait & Desktop!) */
        <div className="grid grid-cols-1 md:grid-cols-12 gap-5 items-start">
          {/* Left Panel: Week Strip or Month Grid */}
          <div className="md:col-span-5 rounded-2xl border border-white/[0.08] bg-[#0D0E12] p-5 space-y-4">
            <div className="flex items-center justify-between">
              <h2 className="font-display text-base font-semibold text-white flex items-center gap-2">
                <CalendarIcon className="w-4 h-4 text-zinc-400" />
                <span>{mode === 'month' ? 'Calendário do Mês' : 'Próximos 7 dias'}</span>
              </h2>
              <button
                type="button"
                onClick={() => setSelectedDate(today)}
                className="text-xs text-zinc-400 hover:text-white"
              >
                Ir para hoje
              </button>
            </div>

            {mode === 'month' ? (
              <div className="grid grid-cols-7 gap-1.5">
                {monthDates.map((d) => {
                  const active = selectedDate === d.iso;
                  const count =
                    state.appointments.filter((a) => a.date === d.iso).length +
                    state.events.filter((e) => e.date === d.iso).length +
                    state.tasks.filter((t) => t.dueDate === d.iso && t.status !== 'done').length;
                  return (
                    <button
                      key={d.iso}
                      type="button"
                      onClick={() => setSelectedDate(d.iso)}
                      className={`h-11 rounded-xl flex flex-col items-center justify-center text-xs font-mono tabular-nums transition-colors ${
                        active
                          ? 'bg-white text-black font-semibold'
                          : d.iso === today
                          ? 'border border-white/25 text-white'
                          : 'text-zinc-400 hover:bg-white/[0.06] hover:text-white'
                      }`}
                    >
                      <span>{d.day}</span>
                      {count > 0 && (
                        <span
                          className={`text-[9px] leading-none mt-0.5 ${
                            active ? 'text-black/70' : 'text-zinc-500'
                          }`}
                        >
                          {count}
                        </span>
                      )}
                    </button>
                  );
                })}
              </div>
            ) : (
              <div className="grid grid-cols-7 gap-2">
                {weekDates.map((d) => {
                  const active = selectedDate === d.iso;
                  return (
                    <button
                      key={d.iso}
                      type="button"
                      onClick={() => setSelectedDate(d.iso)}
                      className={`py-3 rounded-xl flex flex-col items-center gap-1 transition-colors ${
                        active
                          ? 'bg-white text-black'
                          : 'border border-white/[0.06] text-zinc-400 hover:text-white hover:border-white/20'
                      }`}
                    >
                      <span className="text-[11px] capitalize">{d.weekday.replace('.', '')}</span>
                      <span className="text-sm font-mono font-semibold tabular-nums">
                        {d.dayNum}
                      </span>
                    </button>
                  );
                })}
              </div>
            )}
          </div>

          {/* Right Panel: Selected Day Timeline */}
          <div className="md:col-span-7 rounded-2xl border border-white/[0.08] bg-[#0D0E12] p-5 space-y-5">
            <div className="flex items-center justify-between border-b border-white/[0.06] pb-3">
              <div>
                <h3 className="font-display text-lg font-semibold text-white">
                  {selectedDate === today
                    ? 'Hoje'
                    : selectedDate === tomorrow
                    ? 'Amanhã'
                    : selectedDate}
                </h3>
                <p className="text-xs text-zinc-400 font-mono tabular-nums">{selectedDate}</p>
              </div>
              <span className="text-xs text-zinc-400">
                {selectedDayData.appointments.length} compromissos · {selectedDayData.tasks.length}{' '}
                entregas
              </span>
            </div>

            <div className="space-y-3">
              {selectedDayData.appointments.map((apt) => (
                <div
                  key={apt.id}
                  className="rounded-xl border border-white/[0.08] bg-[#121319] p-4 flex items-start justify-between gap-4"
                >
                  <div className="space-y-1 min-w-0">
                    <div className="flex items-center gap-2 text-xs text-zinc-400 font-mono tabular-nums">
                      <Clock className="w-3.5 h-3.5" />
                      <span>
                        {apt.startTime}
                        {apt.endTime ? ` – ${apt.endTime}` : ''}
                      </span>
                      <span aria-hidden="true">·</span>
                      <span className="font-sans">{apt.category}</span>
                    </div>
                    <p className="text-sm font-medium text-white">{apt.title}</p>
                    {apt.location && (
                      <p className="text-xs text-zinc-400 flex items-center gap-1">
                        <MapPin className="w-3 h-3" />
                        <span>{apt.location}</span>
                      </p>
                    )}
                  </div>
                  <button
                    type="button"
                    onClick={() => store.deleteAppointment(apt.id)}
                    aria-label="Excluir compromisso"
                    className="p-1.5 text-zinc-500 hover:text-rose-400 shrink-0"
                  >
                    <Trash2 className="w-3.5 h-3.5" />
                  </button>
                </div>
              ))}

              {selectedDayData.events.map((evt) => (
                <button
                  key={evt.id}
                  type="button"
                  onClick={() => onSelectEvent(evt)}
                  className="w-full text-left rounded-xl border border-sky-400/20 bg-sky-500/[0.06] p-4 hover:border-sky-400/40 transition-colors"
                >
                  <p className="text-xs text-sky-300 font-medium">Evento · {evt.category}</p>
                  <p className="text-sm font-semibold text-white mt-0.5">{evt.title}</p>
                  <p className="text-xs text-zinc-400 mt-1">
                    {evt.venueName} · {evt.cityUf}
                  </p>
                </button>
              ))}

              {/* Tasks shown with crisp Pencil edit icon (never checkbox) */}
              {selectedDayData.tasks.length > 0 && (
                <div className="pt-2 space-y-2">
                  <p className="text-xs font-medium text-zinc-400">Tarefas com prazo neste dia</p>
                  {selectedDayData.tasks.map((t) => (
                    <button
                      key={t.id}
                      type="button"
                      onClick={() => onSelectTask(t)}
                      className="w-full flex items-center justify-between gap-3 px-3.5 py-2.5 rounded-xl border border-white/[0.06] bg-white/[0.02] hover:border-white/20 text-left transition-colors"
                    >
                      <span className="flex items-center gap-2.5 min-w-0">
                        <Pencil className="w-3.5 h-3.5 text-zinc-400 shrink-0" />
                        <span className="text-xs font-medium text-zinc-200 truncate">{t.title}</span>
                      </span>
                      <span className="text-[11px] text-zinc-500 shrink-0">Ver ficha</span>
                    </button>
                  ))}
                </div>
              )}

              {selectedDayData.appointments.length === 0 &&
                selectedDayData.events.length === 0 &&
                selectedDayData.tasks.length === 0 && (
                  <p className="py-10 text-center text-sm text-zinc-500">
                    Dia completamente livre.
                  </p>
                )}
            </div>
          </div>
        </div>
      )}

      {/* Add Appointment Modal */}
      <AnimatePresence>
        {showAdd && (
          <motion.div
            initial={{ opacity: 0 }}
            animate={{ opacity: 1 }}
            exit={{ opacity: 0 }}
            className="fixed inset-0 z-50 flex items-center justify-center bg-black/75 backdrop-blur-sm p-4"
            onClick={() => setShowAdd(false)}
          >
            <motion.form
              initial={{ opacity: 0, scale: 0.96 }}
              animate={{ opacity: 1, scale: 1 }}
              exit={{ opacity: 0, scale: 0.96 }}
              onClick={(e) => e.stopPropagation()}
              onSubmit={handleAddAppointment}
              className="w-full max-w-md rounded-2xl border border-white/10 bg-[#0D0E12] p-6 space-y-4"
            >
              <div className="flex items-center justify-between">
                <h2 className="font-display text-lg font-semibold text-white">Novo Compromisso</h2>
                <button
                  type="button"
                  onClick={() => setShowAdd(false)}
                  className="p-1.5 text-zinc-400 hover:text-white"
                >
                  <X className="w-4 h-4" />
                </button>
              </div>
              <input
                type="text"
                required
                value={title}
                onChange={(e) => setTitle(e.target.value)}
                placeholder="Ex: Reunião de alinhamento, Dentista..."
                className="w-full rounded-xl border border-white/10 bg-[#070709] px-3.5 py-2.5 text-sm text-white placeholder:text-zinc-500 focus:outline-none focus:border-white/30"
              />
              <div className="grid grid-cols-2 gap-3">
                <input
                  type="date"
                  value={date}
                  onChange={(e) => setDate(e.target.value)}
                  className="rounded-xl border border-white/10 bg-[#070709] px-3 py-2 text-xs text-white font-mono"
                />
                <input
                  type="time"
                  value={startTime}
                  onChange={(e) => setStartTime(e.target.value)}
                  className="rounded-xl border border-white/10 bg-[#070709] px-3 py-2 text-xs text-white font-mono"
                />
              </div>
              <input
                type="text"
                value={location}
                onChange={(e) => setLocation(e.target.value)}
                placeholder="Local ou link (opcional)"
                className="w-full rounded-xl border border-white/10 bg-[#070709] px-3.5 py-2 text-xs text-white placeholder:text-zinc-500"
              />
              <select
                value={category}
                onChange={(e) => setCategory(e.target.value)}
                className="w-full rounded-xl border border-white/10 bg-[#070709] px-3 py-2 text-xs text-white"
              >
                <option value="Trabalho">Trabalho</option>
                <option value="Faculdade">Faculdade</option>
                <option value="Treino">Treino</option>
                <option value="Corrida">Corrida</option>
                <option value="Pessoal">Pessoal</option>
              </select>
              <div className="flex justify-end gap-2">
                <button
                  type="button"
                  onClick={() => setShowAdd(false)}
                  className="px-4 py-2 text-xs text-zinc-400 hover:text-white"
                >
                  Cancelar
                </button>
                <button
                  type="submit"
                  className="px-4 py-2 text-xs font-semibold rounded-xl bg-white text-black hover:bg-zinc-200"
                >
                  Salvar
                </button>
              </div>
            </motion.form>
          </motion.div>
        )}
      </AnimatePresence>
    </div>
  );
}
