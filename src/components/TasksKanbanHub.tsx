import { useEffect, useMemo, useState } from 'react';
import { AnimatePresence, motion } from 'motion/react';
import {
  Check,
  CheckCircle2,
  ChevronRight,
  Circle,
  Columns3,
  FolderKanban,
  History,
  ListTodo,
  Plus,
  Search,
  SlidersHorizontal,
  Sparkles,
  Target,
  Trash2,
  X,
} from 'lucide-react';
import { getTodayIso } from '../data/seedData';
import { getCutoffDateIso, type KairoStore } from '../store/useKairoStore';
import type { TaskItem } from '../types/kairo';

export type TasksSubView = 'tasks' | 'kanban' | 'projects' | 'goals';

interface TasksKanbanHubProps {
  store: KairoStore;
  initialSubView?: TasksSubView;
  selectedTask: TaskItem | null;
  onSelectTask: (task: TaskItem | null) => void;
  onOpenAgent: (presetPrompt?: string) => void;
}

const PRIORITY_LABELS: Record<TaskItem['priority'], string> = {
  urgent: 'Urgente',
  high: 'Alta',
  medium: 'Média',
  low: 'Baixa',
};

const COLUMNS: Array<{ id: TaskItem['status']; label: string }> = [
  { id: 'todo', label: 'A Fazer' },
  { id: 'in_progress', label: 'Em Andamento' },
  { id: 'done', label: 'Concluído' },
];

const VIEW_ITEMS: Array<{ id: TasksSubView; label: string; icon: typeof ListTodo }> = [
  { id: 'tasks', label: 'Lista', icon: ListTodo },
  { id: 'kanban', label: 'Kanban', icon: Columns3 },
  { id: 'projects', label: 'Projetos', icon: FolderKanban },
  { id: 'goals', label: 'Objetivos', icon: Target },
];

type RetractablePanel = 'none' | 'view' | 'project' | 'filter' | 'create';

export function TasksKanbanHub({
  store,
  initialSubView = 'tasks',
  selectedTask,
  onSelectTask,
  onOpenAgent,
}: TasksKanbanHubProps) {
  const { state } = store;
  const [subView, setSubView] = useState<TasksSubView>(initialSubView);
  const [openDrawer, setOpenDrawer] = useState<RetractablePanel>('none');
  const [selectedProjectId, setSelectedProjectId] = useState<string>('all');
  const [search, setSearch] = useState('');
  const [priorityFilter, setPriorityFilter] = useState<'all' | TaskItem['priority']>('all');

  useEffect(() => {
    setSubView(initialSubView);
  }, [initialSubView]);

  // Quick creation states
  const [showNewTask, setShowNewTask] = useState(false);
  const [newTitle, setNewTitle] = useState('');
  const [newSummary, setNewSummary] = useState('');
  const [newPriority, setNewPriority] = useState<TaskItem['priority']>('medium');
  const [newDue, setNewDue] = useState(getTodayIso(0));
  const [newProjId, setNewProjId] = useState(state.projects[0]?.id ?? '');

  const [showNewProject, setShowNewProject] = useState(false);
  const [projName, setProjName] = useState('');
  const [projDesc, setProjDesc] = useState('');

  const cutoff90d = useMemo(() => getCutoffDateIso(90), []);

  const filteredTasks = useMemo(() => {
    const q = search.trim().toLowerCase();
    return state.tasks.filter((t) => {
      if (!store.historyExpanded && t.status === 'done') {
        const refDate = t.dueDate || t.createdAt;
        if (refDate && refDate < cutoff90d) return false;
      }
      if (selectedProjectId !== 'all' && t.projectId !== selectedProjectId) return false;
      if (priorityFilter !== 'all' && t.priority !== priorityFilter) return false;
      if (
        q &&
        !t.title.toLowerCase().includes(q) &&
        !(t.simplifiedSummary ?? '').toLowerCase().includes(q)
      ) {
        return false;
      }
      return true;
    });
  }, [state.tasks, store.historyExpanded, cutoff90d, selectedProjectId, priorityFilter, search]);

  const hiddenOldDoneCount = useMemo(() => {
    if (store.historyExpanded) return 0;
    return state.tasks.filter((t) => {
      if (t.status !== 'done') return false;
      const refDate = t.dueDate || t.createdAt;
      return Boolean(refDate && refDate < cutoff90d);
    }).length;
  }, [state.tasks, store.historyExpanded, cutoff90d]);

  const liveSelectedTask = selectedTask
    ? state.tasks.find((t) => t.id === selectedTask.id) ?? null
    : null;

  const activeViewMeta = VIEW_ITEMS.find((v) => v.id === subView) ?? VIEW_ITEMS[0];
  const ActiveViewIcon = activeViewMeta.icon;
  const activeProject = state.projects.find((p) => p.id === selectedProjectId);
  const hasActiveFilter = Boolean(search.trim()) || priorityFilter !== 'all';

  function toggleDrawer(panel: RetractablePanel) {
    setOpenDrawer((curr) => (curr === panel ? 'none' : panel));
  }

  function handleCreateTask(e: React.FormEvent) {
    e.preventDefault();
    if (!newTitle.trim()) return;
    store.addTask({
      title: newTitle.trim(),
      simplifiedSummary: newSummary.trim() || undefined,
      status: 'todo',
      priority: newPriority,
      dueDate: newDue || undefined,
      projectId: newProjId || undefined,
      subtasks: [],
    });
    setNewTitle('');
    setNewSummary('');
    setShowNewTask(false);
  }

  function handleCreateProject(e: React.FormEvent) {
    e.preventDefault();
    if (!projName.trim()) return;
    store.addProject({
      name: projName.trim(),
      description: projDesc.trim() || 'Projeto ativo no NOTYR.',
      status: 'active',
      accent: 'sky',
    });
    setProjName('');
    setProjDesc('');
    setShowNewProject(false);
  }

  return (
    <div className="space-y-5 pb-28 lg:pb-12">
      {/* Compact Morphing Retractable Command Bar (1 single row, zero HUD bloat!) */}
      <div className="flex flex-wrap items-center justify-between gap-2.5">
        <div className="flex flex-wrap items-center gap-2 min-w-0">
          {/* 1. Retractable View Switcher Capsule (Lista · Kanban · Projetos · Objetivos) */}
          <motion.div
            layout
            transition={{ type: 'spring', stiffness: 440, damping: 32 }}
            className="inline-flex items-center gap-1 p-1 rounded-full border border-white/[0.12] bg-[#0D0E12] max-w-full overflow-x-auto"
          >
            {openDrawer === 'view' ? (
              VIEW_ITEMS.map((tab) => {
                const Icon = tab.icon;
                const active = subView === tab.id;
                return (
                  <motion.button
                    key={tab.id}
                    layout
                    type="button"
                    onClick={() => {
                      setSubView(tab.id);
                      setOpenDrawer('none');
                    }}
                    className={`inline-flex items-center gap-1.5 px-3.5 py-1.5 text-xs font-medium rounded-full transition-colors whitespace-nowrap shrink-0 ${
                      active ? 'bg-white text-black' : 'text-zinc-400 hover:text-white'
                    }`}
                  >
                    <Icon className="w-3.5 h-3.5" />
                    <span>{tab.label}</span>
                  </motion.button>
                );
              })
            ) : (
              <>
                <motion.button
                  layout
                  type="button"
                  onClick={() => toggleDrawer('view')}
                  className="inline-flex items-center gap-1.5 px-3.5 py-1.5 text-xs font-semibold rounded-full bg-white text-black whitespace-nowrap shrink-0"
                >
                  <ActiveViewIcon className="w-3.5 h-3.5" />
                  <span>{activeViewMeta.label}</span>
                  <ChevronRight className="w-3.5 h-3.5 opacity-60" />
                </motion.button>
                {/* Direct 1-tap Kanban shortcut when on Lista so Kanban is NEVER hidden */}
                <motion.button
                  layout
                  type="button"
                  onClick={() => setSubView(subView === 'kanban' ? 'tasks' : 'kanban')}
                  className="inline-flex items-center gap-1.5 px-3 py-1.5 text-xs font-medium rounded-full text-zinc-300 hover:text-white transition-colors whitespace-nowrap shrink-0"
                >
                  {subView === 'kanban' ? (
                    <>
                      <ListTodo className="w-3.5 h-3.5" />
                      <span>Lista</span>
                    </>
                  ) : (
                    <>
                      <Columns3 className="w-3.5 h-3.5" />
                      <span>Kanban</span>
                    </>
                  )}
                </motion.button>
              </>
            )}
          </motion.div>

          {/* 2. Retractable Project Capsule (expands horizontally on click) */}
          {(subView === 'tasks' || subView === 'kanban') && (
            <motion.div
              layout
              transition={{ type: 'spring', stiffness: 440, damping: 32 }}
              className="inline-flex items-center gap-1 p-1 rounded-full border border-white/[0.1] bg-[#0D0E12] max-w-full overflow-x-auto"
            >
              {openDrawer === 'project' ? (
                <>
                  <button
                    type="button"
                    onClick={() => {
                      setSelectedProjectId('all');
                      setOpenDrawer('none');
                    }}
                    className={`px-3 py-1.5 text-xs font-medium rounded-full whitespace-nowrap shrink-0 ${
                      selectedProjectId === 'all'
                        ? 'bg-white text-black'
                        : 'text-zinc-400 hover:text-white'
                    }`}
                  >
                    Todos ({state.tasks.length})
                  </button>
                  {state.projects.map((proj) => {
                    const count = state.tasks.filter((t) => t.projectId === proj.id).length;
                    return (
                      <button
                        key={proj.id}
                        type="button"
                        onClick={() => {
                          setSelectedProjectId(proj.id);
                          setOpenDrawer('none');
                        }}
                        className={`px-3 py-1.5 text-xs font-medium rounded-full whitespace-nowrap shrink-0 ${
                          selectedProjectId === proj.id
                            ? 'bg-white text-black'
                            : 'text-zinc-400 hover:text-white'
                        }`}
                      >
                        {proj.name} ({count})
                      </button>
                    );
                  })}
                </>
              ) : (
                <button
                  type="button"
                  onClick={() => toggleDrawer('project')}
                  className="inline-flex items-center gap-1.5 px-3 py-1.5 text-xs font-medium text-zinc-300 hover:text-white rounded-full whitespace-nowrap shrink-0"
                >
                  <FolderKanban className="w-3.5 h-3.5 text-zinc-400" />
                  <span>{activeProject ? activeProject.name : 'Projetos'}</span>
                  <ChevronRight className="w-3 h-3 opacity-60" />
                </button>
              )}
            </motion.div>
          )}
        </div>

        {/* Right: Retractable Filter + Retractable "+" Split Action */}
        <div className="flex items-center gap-2 shrink-0">
          {(subView === 'tasks' || subView === 'kanban') && (
            <button
              type="button"
              onClick={() => toggleDrawer('filter')}
              aria-label="Filtrar tarefas"
              className={`h-9 px-3 rounded-full border inline-flex items-center gap-1.5 text-xs font-medium transition-colors ${
                openDrawer === 'filter' || hasActiveFilter
                  ? 'border-white/30 bg-white/10 text-white'
                  : 'border-white/[0.1] bg-[#0D0E12] text-zinc-400 hover:text-white'
              }`}
            >
              <SlidersHorizontal className="w-3.5 h-3.5" />
              {hasActiveFilter && <span className="w-1.5 h-1.5 rounded-full bg-sky-400" />}
            </button>
          )}

          {/* Retractable "+" Split Capsule */}
          <motion.div
            layout
            transition={{ type: 'spring', stiffness: 440, damping: 32 }}
            className="inline-flex items-center gap-1 p-1 rounded-full border border-white/[0.14] bg-white text-black"
          >
            {openDrawer === 'create' ? (
              <>
                <button
                  type="button"
                  onClick={() => {
                    setOpenDrawer('none');
                    setShowNewTask(true);
                  }}
                  className="px-3 py-1 text-xs font-semibold rounded-full hover:bg-black/10 whitespace-nowrap"
                >
                  Tarefa
                </button>
                <button
                  type="button"
                  onClick={() => {
                    setOpenDrawer('none');
                    onOpenAgent(
                      'Quero enviar um print ou texto de uma tarefa longa (ex: faculdade/Teams) para você mastigar em passos simples.'
                    );
                  }}
                  className="inline-flex items-center gap-1 px-3 py-1 text-xs font-semibold rounded-full hover:bg-black/10 whitespace-nowrap"
                >
                  <Sparkles className="w-3 h-3" />
                  <span>Print IA</span>
                </button>
                <button
                  type="button"
                  onClick={() => {
                    setOpenDrawer('none');
                    setShowNewProject(true);
                  }}
                  className="px-3 py-1 text-xs font-semibold rounded-full hover:bg-black/10 whitespace-nowrap"
                >
                  Projeto
                </button>
                <button
                  type="button"
                  onClick={() => setOpenDrawer('none')}
                  aria-label="Fechar ações"
                  className="p-1 rounded-full hover:bg-black/10"
                >
                  <X className="w-3.5 h-3.5" />
                </button>
              </>
            ) : (
              <button
                type="button"
                onClick={() => toggleDrawer('create')}
                className="inline-flex items-center gap-1.5 px-3 py-1 text-xs font-semibold rounded-full whitespace-nowrap"
              >
                <Plus className="w-3.5 h-3.5" />
                <span>Criar</span>
              </button>
            )}
          </motion.div>
        </div>
      </div>

      {/* Collapsible Filter Drawer (opens cleanly right below when Filter capsule is active) */}
      <AnimatePresence>
        {openDrawer === 'filter' && (
          <motion.div
            initial={{ opacity: 0, y: -6, height: 0 }}
            animate={{ opacity: 1, y: 0, height: 'auto' }}
            exit={{ opacity: 0, y: -6, height: 0 }}
            className="overflow-hidden"
          >
            <div className="rounded-2xl border border-white/[0.08] bg-[#0D0E12] p-3.5 flex flex-wrap items-center gap-3">
              <div className="relative flex-1 min-w-[200px]">
                <Search className="w-3.5 h-3.5 text-zinc-500 absolute left-3 top-1/2 -translate-y-1/2" />
                <input
                  type="text"
                  value={search}
                  onChange={(e) => setSearch(e.target.value)}
                  placeholder="Buscar tarefa ou passo..."
                  className="w-full rounded-xl border border-white/10 bg-[#070709] pl-9 pr-3 py-2 text-xs text-white placeholder:text-zinc-500 focus:outline-none focus:border-white/30"
                />
              </div>
              <div className="inline-flex items-center gap-1 p-1 rounded-xl border border-white/[0.08] bg-[#070709]">
                {(['all', 'urgent', 'high', 'medium', 'low'] as const).map((p) => (
                  <button
                    key={p}
                    type="button"
                    onClick={() => setPriorityFilter(p)}
                    className={`px-3 py-1.5 text-xs font-medium rounded-lg whitespace-nowrap shrink-0 ${
                      priorityFilter === p ? 'bg-white text-black' : 'text-zinc-400 hover:text-white'
                    }`}
                  >
                    {p === 'all' ? 'Todas' : PRIORITY_LABELS[p]}
                  </button>
                ))}
              </div>
            </div>
          </motion.div>
        )}
      </AnimatePresence>

      {/* VIEW 1: TASKS LIST */}
      {subView === 'tasks' && (
        <div className="rounded-2xl border border-white/[0.08] bg-[#0D0E12] divide-y divide-white/[0.06]">
          {filteredTasks.map((task) => {
            const proj = state.projects.find((p) => p.id === task.projectId);
            const doneSteps = task.subtasks.filter((s) => s.done).length;
            return (
              <div
                key={task.id}
                className="px-5 py-4 flex items-start justify-between gap-4 hover:bg-white/[0.02] transition-colors"
              >
                <div className="flex items-start gap-3.5 min-w-0 flex-1">
                  <button
                    type="button"
                    onClick={() =>
                      store.updateTaskStatus(task.id, task.status === 'done' ? 'todo' : 'done')
                    }
                    className="mt-0.5 text-zinc-500 hover:text-emerald-400 transition-colors shrink-0"
                  >
                    {task.status === 'done' ? (
                      <CheckCircle2 className="w-5 h-5 text-emerald-400" />
                    ) : (
                      <Circle className="w-5 h-5" />
                    )}
                  </button>
                  <button
                    type="button"
                    onClick={() => onSelectTask(task)}
                    className="text-left min-w-0 flex-1 space-y-1"
                  >
                    <p
                      className={`text-sm font-medium ${
                        task.status === 'done' ? 'line-through text-zinc-500' : 'text-white'
                      }`}
                    >
                      {task.title}
                    </p>
                    {task.simplifiedSummary && (
                      <p className="text-xs text-zinc-400 line-clamp-2 leading-relaxed">
                        {task.simplifiedSummary}
                      </p>
                    )}
                    <div className="flex flex-wrap items-center gap-2 text-xs text-zinc-500">
                      {proj && <span>{proj.name}</span>}
                      {proj && <span aria-hidden="true">·</span>}
                      <span
                        className={
                          task.priority === 'urgent'
                            ? 'text-rose-400'
                            : task.priority === 'high'
                            ? 'text-amber-400'
                            : 'text-zinc-400'
                        }
                      >
                        {PRIORITY_LABELS[task.priority]}
                      </span>
                      {task.dueDate && (
                        <>
                          <span aria-hidden="true">·</span>
                          <span className="font-mono tabular-nums">{task.dueDate}</span>
                        </>
                      )}
                      {task.subtasks.length > 0 && (
                        <>
                          <span aria-hidden="true">·</span>
                          <span className="font-mono tabular-nums">
                            {doneSteps}/{task.subtasks.length} etapas
                          </span>
                        </>
                      )}
                    </div>
                  </button>
                </div>

                <button
                  type="button"
                  onClick={() => onSelectTask(task)}
                  className="px-3 py-1.5 text-xs text-zinc-400 hover:text-white border border-white/[0.08] rounded-lg whitespace-nowrap shrink-0"
                >
                  Abrir ficha
                </button>
              </div>
            );
          })}
          {filteredTasks.length === 0 && (
            <div className="p-10 text-center space-y-2">
              <p className="text-sm text-zinc-300">Nenhuma tarefa neste recorte.</p>
              <button
                type="button"
                onClick={() => setShowNewTask(true)}
                className="text-xs text-white underline underline-offset-4"
              >
                Criar primeira tarefa
              </button>
            </div>
          )}
          {!store.historyExpanded && (
            <div className="px-5 py-3 flex items-center justify-between gap-2 bg-[#0A0B0F] rounded-b-2xl">
              <span className="text-[11px] text-zinc-500">
                {hiddenOldDoneCount > 0
                  ? `${hiddenOldDoneCount} concluída(s) há mais de 90 dias oculta(s)`
                  : 'Concluídas limitadas aos últimos 90 dias'}
              </span>
              <button
                type="button"
                onClick={store.loadOlderHistory}
                className="inline-flex items-center gap-1.5 text-xs font-medium text-zinc-300 hover:text-white transition-colors whitespace-nowrap"
              >
                <History className="w-3.5 h-3.5" />
                <span>Carregar concluídas anteriores</span>
              </button>
            </div>
          )}
        </div>
      )}

      {/* VIEW 2: KANBAN (Directly visible, clean project filter, 1-click move) */}
      {subView === 'kanban' && (
        <div className="grid grid-cols-1 lg:grid-cols-3 gap-4 items-start">
          {COLUMNS.map((col) => {
            const colTasks = filteredTasks.filter((t) => t.status === col.id);
            return (
              <div
                key={col.id}
                className="rounded-2xl border border-white/[0.08] bg-[#0D0E12] p-4 space-y-3"
              >
                <div className="flex items-center justify-between pb-2 border-b border-white/[0.06]">
                  <h3 className="text-sm font-display font-semibold text-white">{col.label}</h3>
                  <span className="text-xs font-mono tabular-nums text-zinc-400">
                    {colTasks.length}
                  </span>
                </div>

                <div className="space-y-2.5">
                  {colTasks.map((task) => {
                    const proj = state.projects.find((p) => p.id === task.projectId);
                    return (
                      <motion.div
                        key={task.id}
                        layout
                        className="rounded-xl border border-white/[0.08] bg-[#121319] p-3.5 space-y-2.5"
                      >
                        <button
                          type="button"
                          onClick={() => onSelectTask(task)}
                          className="text-left w-full space-y-1"
                        >
                          <p className="text-sm font-medium text-white leading-snug">
                            {task.title}
                          </p>
                          {task.simplifiedSummary && (
                            <p className="text-xs text-zinc-400 line-clamp-2">
                              {task.simplifiedSummary}
                            </p>
                          )}
                        </button>

                        <div className="flex items-center justify-between gap-2 text-[11px] text-zinc-500">
                          <span className="truncate">
                            {proj?.name || 'Geral'} · {PRIORITY_LABELS[task.priority]}
                          </span>
                          {task.dueDate && (
                            <span className="font-mono tabular-nums shrink-0">{task.dueDate}</span>
                          )}
                        </div>

                        <div className="flex items-center gap-1.5 pt-1 border-t border-white/[0.06]">
                          {COLUMNS.filter((c) => c.id !== col.id).map((targetCol) => (
                            <button
                              key={targetCol.id}
                              type="button"
                              onClick={() => store.updateTaskStatus(task.id, targetCol.id)}
                              className="flex-1 py-1 text-[11px] font-medium text-zinc-400 hover:text-white rounded-lg bg-white/[0.03] hover:bg-white/[0.08] transition-colors whitespace-nowrap"
                            >
                              → {targetCol.label}
                            </button>
                          ))}
                        </div>
                      </motion.div>
                    );
                  })}
                  {colTasks.length === 0 && (
                    <p className="py-6 text-center text-xs text-zinc-500">Coluna vazia</p>
                  )}
                </div>
              </div>
            );
          })}
        </div>
      )}

      {/* VIEW 3: PROJECTS */}
      {subView === 'projects' && (
        <div className="grid grid-cols-1 md:grid-cols-2 xl:grid-cols-3 gap-4">
          {state.projects.map((proj) => {
            const pTasks = state.tasks.filter((t) => t.projectId === proj.id);
            const done = pTasks.filter((t) => t.status === 'done').length;
            const pct = pTasks.length ? Math.round((done / pTasks.length) * 100) : 0;
            return (
              <div
                key={proj.id}
                className="rounded-2xl border border-white/[0.08] bg-[#0D0E12] p-5 flex flex-col justify-between gap-4"
              >
                <div className="space-y-1.5">
                  <div className="flex items-center justify-between gap-2">
                    <h3 className="font-display text-lg font-semibold text-white">{proj.name}</h3>
                    <span className="text-xs font-mono tabular-nums text-zinc-400">{pct}%</span>
                  </div>
                  <p className="text-xs text-zinc-400 leading-relaxed">{proj.description}</p>
                </div>

                <div className="space-y-3">
                  <div className="h-1.5 rounded-full bg-white/[0.08] overflow-hidden">
                    <div className="h-full bg-white rounded-full" style={{ width: `${pct}%` }} />
                  </div>
                  <div className="flex items-center justify-between text-xs text-zinc-400">
                    <span className="font-mono tabular-nums">
                      {done}/{pTasks.length} tarefas concluídas
                    </span>
                    <button
                      type="button"
                      onClick={() => {
                        setSelectedProjectId(proj.id);
                        setSubView('kanban');
                      }}
                      className="text-white font-medium hover:underline underline-offset-4"
                    >
                      Abrir no Kanban →
                    </button>
                  </div>
                </div>
              </div>
            );
          })}
        </div>
      )}

      {/* VIEW 4: GOALS */}
      {subView === 'goals' && (
        <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
          {state.goals.map((goal) => (
            <div
              key={goal.id}
              className="rounded-2xl border border-white/[0.08] bg-[#0D0E12] p-5 space-y-4"
            >
              <div className="flex items-start justify-between gap-3">
                <div>
                  <p className="text-xs text-zinc-400">{goal.horizon}</p>
                  <h3 className="font-display text-lg font-semibold text-white mt-0.5">
                    {goal.title}
                  </h3>
                </div>
                <span className="font-mono tabular-nums text-base font-semibold text-white">
                  {goal.progress}%
                </span>
              </div>

              <div className="h-1.5 rounded-full bg-white/[0.08] overflow-hidden">
                <div
                  className="h-full bg-emerald-400 rounded-full transition-all"
                  style={{ width: `${goal.progress}%` }}
                />
              </div>

              <div className="space-y-2 pt-1">
                {goal.milestones.map((m) => (
                  <button
                    key={m.id}
                    type="button"
                    onClick={() => store.toggleGoalMilestone(goal.id, m.id)}
                    className="w-full flex items-center gap-2.5 text-left py-1 group"
                  >
                    <span
                      className={`w-4 h-4 rounded-md border flex items-center justify-center shrink-0 ${
                        m.done
                          ? 'bg-emerald-500 border-emerald-500 text-black'
                          : 'border-white/20 text-transparent group-hover:border-white/50'
                      }`}
                    >
                      <Check className="w-3 h-3" />
                    </span>
                    <span
                      className={`text-xs ${m.done ? 'line-through text-zinc-500' : 'text-zinc-200'}`}
                    >
                      {m.title}
                    </span>
                  </button>
                ))}
              </div>
            </div>
          ))}
        </div>
      )}

      {/* Rich Task Detail Sheet (Shows AI-Simplified "Mastigada" View + Subtasks) */}
      <AnimatePresence>
        {liveSelectedTask && (
          <motion.div
            initial={{ opacity: 0 }}
            animate={{ opacity: 1 }}
            exit={{ opacity: 0 }}
            className="fixed inset-0 z-50 flex justify-end bg-black/70 backdrop-blur-sm"
            onClick={() => onSelectTask(null)}
          >
            <motion.div
              initial={{ x: '100%' }}
              animate={{ x: 0 }}
              exit={{ x: '100%' }}
              transition={{ type: 'spring', stiffness: 360, damping: 34 }}
              onClick={(e) => e.stopPropagation()}
              className="w-full max-w-xl bg-[#0B0C10] border-l border-white/10 h-full overflow-y-auto p-6 flex flex-col justify-between gap-6"
            >
              <div className="space-y-6">
                <div className="flex items-start justify-between gap-4">
                  <div className="space-y-1">
                    <p className="text-xs text-zinc-400">
                      {state.projects.find((p) => p.id === liveSelectedTask.projectId)?.name ||
                        'Tarefa pessoal'}{' '}
                      · {PRIORITY_LABELS[liveSelectedTask.priority]}
                      {liveSelectedTask.dueDate ? ` · Prazo ${liveSelectedTask.dueDate}` : ''}
                    </p>
                    <h2 className="font-display text-2xl font-semibold text-white">
                      {liveSelectedTask.title}
                    </h2>
                  </div>
                  <button
                    type="button"
                    onClick={() => onSelectTask(null)}
                    className="p-2 rounded-lg text-zinc-400 hover:text-white hover:bg-white/[0.06]"
                  >
                    <X className="w-4 h-4" />
                  </button>
                </div>

                {/* Status Segmented Bar */}
                <div className="inline-flex items-center gap-1 p-1 rounded-xl border border-white/[0.08] bg-[#070709]">
                  {COLUMNS.map((c) => (
                    <button
                      key={c.id}
                      type="button"
                      onClick={() => store.updateTaskStatus(liveSelectedTask.id, c.id)}
                      className={`px-3.5 py-1.5 text-xs font-medium rounded-lg transition-colors ${
                        liveSelectedTask.status === c.id
                          ? 'bg-white text-black'
                          : 'text-zinc-400 hover:text-white'
                      }`}
                    >
                      {c.label}
                    </button>
                  ))}
                </div>

                {/* Mastigada / Intuitive Explanation */}
                <div className="rounded-2xl border border-white/[0.08] bg-[#111218] p-5 space-y-2">
                  <p className="text-xs font-medium text-sky-400">
                    Explicação direta (sem enrolação)
                  </p>
                  <p className="text-sm text-zinc-200 leading-relaxed">
                    {liveSelectedTask.simplifiedSummary ||
                      'Sem resumo detalhado ainda. Você pode pedir ao Agente IA para destrinchar esta tarefa em etapas.'}
                  </p>
                  {liveSelectedTask.originalContext && (
                    <p className="text-xs text-zinc-500 pt-2 border-t border-white/[0.06]">
                      Origem: {liveSelectedTask.originalContext}
                    </p>
                  )}
                </div>

                {/* Actionable Step-by-Step Subtasks */}
                <div className="space-y-3">
                  <div className="flex items-center justify-between">
                    <h3 className="text-sm font-display font-semibold text-white">
                      Etapas para concluir
                    </h3>
                    <span className="text-xs font-mono tabular-nums text-zinc-400">
                      {liveSelectedTask.subtasks.filter((s) => s.done).length}/
                      {liveSelectedTask.subtasks.length}
                    </span>
                  </div>
                  <div className="space-y-2">
                    {liveSelectedTask.subtasks.map((st) => (
                      <button
                        key={st.id}
                        type="button"
                        onClick={() => store.toggleTaskSubtask(liveSelectedTask.id, st.id)}
                        className="w-full flex items-center gap-3 p-3 rounded-xl border border-white/[0.08] bg-[#0E0F14] hover:border-white/20 text-left transition-colors"
                      >
                        <span
                          className={`w-4 h-4 rounded-md border flex items-center justify-center shrink-0 ${
                            st.done
                              ? 'bg-emerald-500 border-emerald-500 text-black'
                              : 'border-white/25 text-transparent'
                          }`}
                        >
                          <Check className="w-3 h-3" />
                        </span>
                        <span
                          className={`text-sm ${
                            st.done ? 'line-through text-zinc-500' : 'text-zinc-100'
                          }`}
                        >
                          {st.title}
                        </span>
                      </button>
                    ))}
                    {liveSelectedTask.subtasks.length === 0 && (
                      <p className="text-xs text-zinc-500">Nenhuma subtarefa listada.</p>
                    )}
                  </div>
                </div>
              </div>

              <div className="flex items-center justify-between pt-4 border-t border-white/[0.08]">
                <button
                  type="button"
                  onClick={() => {
                    store.deleteTask(liveSelectedTask.id);
                    onSelectTask(null);
                  }}
                  className="inline-flex items-center gap-1.5 text-xs text-rose-400 hover:text-rose-300"
                >
                  <Trash2 className="w-3.5 h-3.5" />
                  <span>Excluir tarefa</span>
                </button>
                <button
                  type="button"
                  onClick={() => onSelectTask(null)}
                  className="px-4 py-2 text-xs font-semibold rounded-xl bg-white text-black hover:bg-zinc-200"
                >
                  Fechar
                </button>
              </div>
            </motion.div>
          </motion.div>
        )}
      </AnimatePresence>

      {/* New Task Modal */}
      <AnimatePresence>
        {showNewTask && (
          <motion.div
            initial={{ opacity: 0 }}
            animate={{ opacity: 1 }}
            exit={{ opacity: 0 }}
            className="fixed inset-0 z-50 flex items-center justify-center bg-black/75 backdrop-blur-sm p-4"
            onClick={() => setShowNewTask(false)}
          >
            <motion.form
              initial={{ opacity: 0, scale: 0.96 }}
              animate={{ opacity: 1, scale: 1 }}
              exit={{ opacity: 0, scale: 0.96 }}
              onClick={(e) => e.stopPropagation()}
              onSubmit={handleCreateTask}
              className="w-full max-w-md rounded-2xl border border-white/10 bg-[#0D0E12] p-6 space-y-4"
            >
              <div className="flex items-center justify-between">
                <h2 className="font-display text-lg font-semibold text-white">Nova Tarefa</h2>
                <button
                  type="button"
                  onClick={() => setShowNewTask(false)}
                  className="p-1.5 text-zinc-400 hover:text-white"
                >
                  <X className="w-4 h-4" />
                </button>
              </div>
              <input
                type="text"
                required
                value={newTitle}
                onChange={(e) => setNewTitle(e.target.value)}
                placeholder="Título claro da tarefa"
                className="w-full rounded-xl border border-white/10 bg-[#070709] px-3.5 py-2.5 text-sm text-white placeholder:text-zinc-500 focus:outline-none focus:border-white/30"
              />
              <textarea
                rows={3}
                value={newSummary}
                onChange={(e) => setNewSummary(e.target.value)}
                placeholder="O que realmente precisa ser entregue (opcional)"
                className="w-full rounded-xl border border-white/10 bg-[#070709] px-3.5 py-2.5 text-xs text-white placeholder:text-zinc-500 focus:outline-none focus:border-white/30"
              />
              <div className="grid grid-cols-2 gap-3">
                <select
                  value={newPriority}
                  onChange={(e) => setNewPriority(e.target.value as TaskItem['priority'])}
                  className="rounded-xl border border-white/10 bg-[#070709] px-3 py-2 text-xs text-white"
                >
                  <option value="low">Prioridade Baixa</option>
                  <option value="medium">Prioridade Média</option>
                  <option value="high">Prioridade Alta</option>
                  <option value="urgent">Prioridade Urgente</option>
                </select>
                <input
                  type="date"
                  value={newDue}
                  onChange={(e) => setNewDue(e.target.value)}
                  className="rounded-xl border border-white/10 bg-[#070709] px-3 py-2 text-xs text-white font-mono"
                />
              </div>
              <select
                value={newProjId}
                onChange={(e) => setNewProjId(e.target.value)}
                className="w-full rounded-xl border border-white/10 bg-[#070709] px-3 py-2 text-xs text-white"
              >
                <option value="">Sem projeto</option>
                {state.projects.map((p) => (
                  <option key={p.id} value={p.id}>
                    {p.name}
                  </option>
                ))}
              </select>
              <div className="flex justify-end gap-2 pt-2">
                <button
                  type="button"
                  onClick={() => setShowNewTask(false)}
                  className="px-4 py-2 text-xs text-zinc-400 hover:text-white"
                >
                  Cancelar
                </button>
                <button
                  type="submit"
                  className="px-4 py-2 text-xs font-semibold rounded-xl bg-white text-black hover:bg-zinc-200"
                >
                  Criar tarefa
                </button>
              </div>
            </motion.form>
          </motion.div>
        )}
      </AnimatePresence>

      {/* New Project Modal */}
      <AnimatePresence>
        {showNewProject && (
          <motion.div
            initial={{ opacity: 0 }}
            animate={{ opacity: 1 }}
            exit={{ opacity: 0 }}
            className="fixed inset-0 z-50 flex items-center justify-center bg-black/75 backdrop-blur-sm p-4"
            onClick={() => setShowNewProject(false)}
          >
            <motion.form
              initial={{ opacity: 0, scale: 0.96 }}
              animate={{ opacity: 1, scale: 1 }}
              exit={{ opacity: 0, scale: 0.96 }}
              onClick={(e) => e.stopPropagation()}
              onSubmit={handleCreateProject}
              className="w-full max-w-md rounded-2xl border border-white/10 bg-[#0D0E12] p-6 space-y-4"
            >
              <h2 className="font-display text-lg font-semibold text-white">Novo Projeto</h2>
              <input
                type="text"
                required
                value={projName}
                onChange={(e) => setProjName(e.target.value)}
                placeholder="Nome do projeto (ex: Faculdade 2027)"
                className="w-full rounded-xl border border-white/10 bg-[#070709] px-3.5 py-2.5 text-sm text-white placeholder:text-zinc-500 focus:outline-none focus:border-white/30"
              />
              <textarea
                rows={2}
                value={projDesc}
                onChange={(e) => setProjDesc(e.target.value)}
                placeholder="Objetivo principal do projeto"
                className="w-full rounded-xl border border-white/10 bg-[#070709] px-3.5 py-2.5 text-xs text-white placeholder:text-zinc-500 focus:outline-none focus:border-white/30"
              />
              <div className="flex justify-end gap-2">
                <button
                  type="button"
                  onClick={() => setShowNewProject(false)}
                  className="px-4 py-2 text-xs text-zinc-400 hover:text-white"
                >
                  Cancelar
                </button>
                <button
                  type="submit"
                  className="px-4 py-2 text-xs font-semibold rounded-xl bg-white text-black hover:bg-zinc-200"
                >
                  Criar projeto
                </button>
              </div>
            </motion.form>
          </motion.div>
        )}
      </AnimatePresence>
    </div>
  );
}
