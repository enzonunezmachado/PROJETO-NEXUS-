import { useCallback, useEffect, useMemo, useState } from 'react';
import { AnimatePresence, MotionConfig, motion } from 'motion/react';
import {
  Calendar,
  CheckSquare,
  Cloud,
  Compass,
  Download,
  Dumbbell,
  Home,
  Layers,
  LogIn,
  LogOut,
  MoreHorizontal,
  Plus,
  Search,
  Sliders,
  Sparkles,
  Table2,
  Target,
  Type,
  Wallet,
  WifiOff,
  X,
} from 'lucide-react';
import { AgendaModule } from './components/AgendaModule';
import { AgentStudioDrawer } from './components/AgentStudioDrawer';
import { BrandStudioPage } from './components/BrandStudioPage';
import { CrmSheetsModule } from './components/CrmSheetsModule';
import { EventsModule } from './components/EventsModule';
import { FinanceModule } from './components/FinanceModule';
import { GlobalSearchModal } from './components/GlobalSearchModal';
import { DynamicAmbientWash } from './components/HalftoneOrbit';
import { KairoWordmark } from './components/KairoWordmark';
import { CustomModuleView, ModulesSettingsHub } from './components/ModulesSettingsHub';
import { QuoteLibraryModal } from './components/QuoteLibraryModal';
import { TasksKanbanHub, type TasksSubView } from './components/TasksKanbanHub';
import { TodayDashboard } from './components/TodayDashboard';
import { WorkoutHabitsModule } from './components/WorkoutHabitsModule';
import { getTodayIso } from './data/seedData';
import {
  consumePendingSharePayload,
  useBackButtonOverlay,
  useOnlineStatus,
  usePWAInstall,
  type SharedInboxPayload,
} from './hooks/usePwaAndBackNav';
import { useKairoStore } from './store/useKairoStore';
import type { EventItem, NavTab, TaskItem } from './types/kairo';

export default function App() {
  const store = useKairoStore();
  const { state } = store;
  const isOnline = useOnlineStatus();
  const pwa = usePWAInstall();

  const [activeTab, setActiveTab] = useState<NavTab>('today');
  const [tasksSubMode, setTasksSubMode] = useState<TasksSubView>('tasks');
  const [financeSubMode, setFinanceSubMode] = useState<'personal' | 'market'>('personal');

  const [agentOpen, setAgentOpen] = useState(false);
  const [agentPreset, setAgentPreset] = useState<string | undefined>(undefined);
  const [agentWebSearch, setAgentWebSearch] = useState(false);
  const [agentAutoPickImage, setAgentAutoPickImage] = useState(false);
  const [sharedPayload, setSharedPayload] = useState<SharedInboxPayload | null>(null);

  const [searchOpen, setSearchOpen] = useState(false);
  const [topMenuOpen, setTopMenuOpen] = useState(false);
  const [hotbarOpen, setHotbarOpen] = useState(false);
  const [iosInstallOpen, setIosInstallOpen] = useState(false);

  const [selectedTask, setSelectedTask] = useState<TaskItem | null>(null);
  const [selectedEvent, setSelectedEvent] = useState<EventItem | null>(null);
  const [quotesOpen, setQuotesOpen] = useState(false);
  const [hoverEventHex, setHoverEventHex] = useState<string | null>(null);

  // Android native Back gesture closes active overlays instead of minimizing the standalone PWA
  useBackButtonOverlay(agentOpen, () => setAgentOpen(false), 'agent');
  useBackButtonOverlay(searchOpen, () => setSearchOpen(false), 'search');
  useBackButtonOverlay(quotesOpen, () => setQuotesOpen(false), 'quotes');
  useBackButtonOverlay(Boolean(selectedTask), () => setSelectedTask(null), 'task-detail');
  useBackButtonOverlay(Boolean(selectedEvent), () => setSelectedEvent(null), 'event-detail');
  useBackButtonOverlay(iosInstallOpen, () => setIosInstallOpen(false), 'ios-install');

  // Consume Android Web Share Target handoff (Compartilhar -> NOTYR)
  useEffect(() => {
    const params = new URLSearchParams(window.location.search);
    if (params.get('shared') !== '1') return;
    let active = true;
    void consumePendingSharePayload().then((payload) => {
      if (!active) return;
      try {
        window.history.replaceState({}, '', window.location.pathname);
      } catch {
        // ignore history error
      }
      if (payload) {
        setSharedPayload(payload);
        setAgentPreset(undefined);
        setAgentWebSearch(false);
        setAgentAutoPickImage(false);
        setAgentOpen(true);
      }
    });
    return () => {
      active = false;
    };
  }, []);

  const handleConsumeSharedPayload = useCallback(() => {
    setSharedPayload(null);
  }, []);

  // Sync page title
  useEffect(() => {
    document.title = `${state.appName} — Centro de Comando Pessoal`;
  }, [state.appName]);

  // Global shortcuts: Cmd/Ctrl + K for Search, Cmd/Ctrl + J for AI Agent, Esc closes popovers
  useEffect(() => {
    function onKey(e: KeyboardEvent) {
      if ((e.metaKey || e.ctrlKey) && e.key.toLowerCase() === 'k') {
        e.preventDefault();
        setSearchOpen((v) => !v);
      } else if ((e.metaKey || e.ctrlKey) && e.key.toLowerCase() === 'j') {
        e.preventDefault();
        setAgentOpen((v) => !v);
      } else if (e.key === 'Escape') {
        setHotbarOpen(false);
        setTopMenuOpen(false);
      }
    }
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, []);

  // Next upcoming event backlight bleeds subtly into the Hoje screen too (exact NEXUS ambient DNA!)
  const nextEventHex = useMemo(() => {
    const today = getTodayIso(0);
    const next = [...state.events]
      .filter((e) => e.date >= today)
      .sort((a, b) => a.date.localeCompare(b.date))[0];
    return next?.ambientHex ?? null;
  }, [state.events]);

  const activeAmbientHex =
    hoverEventHex ?? (activeTab === 'today' || activeTab === 'events' ? nextEventHex : null);

  // Primary 5 floating dock tabs in Enzo's EXACT NEXUS order: Tarefas · Agenda · [Início] · Finanças · Eventos
  const dockTabs: Array<{ id: NavTab; label: string; icon: typeof Home }> = [
    { id: 'tasks', label: 'Tarefas', icon: CheckSquare },
    { id: 'agenda', label: 'Agenda', icon: Calendar },
    { id: 'today', label: 'Início', icon: Home },
    { id: 'finance', label: 'Finanças', icon: Wallet },
    { id: 'events', label: 'Eventos', icon: Compass },
  ];

  // Swiss-Army Hotbar items rising smoothly from the Orbital "+" button
  const hotbarItems = useMemo(() => {
    const list: Array<{
      id: string;
      label: string;
      icon: typeof Dumbbell;
      onClick: () => void;
      accent?: string;
    }> = [
      {
        id: 'ai-quick',
        label: 'Cadastro rápido IA',
        icon: Sparkles,
        accent: 'text-sky-400',
        onClick: () => {
          setHotbarOpen(false);
          handleOpenAgent();
        },
      },
    ];
    if (state.enabledModules.workout || state.enabledModules.habits) {
      list.push({
        id: 'workout',
        label: 'Treino & Mapa',
        icon: Dumbbell,
        accent: 'text-emerald-400',
        onClick: () => {
          setHotbarOpen(false);
          handleNavigate('workout');
        },
      });
    }
    if (state.enabledModules.crm) {
      list.push({
        id: 'crm',
        label: 'CRM & Planilha',
        icon: Table2,
        accent: 'text-amber-400',
        onClick: () => {
          setHotbarOpen(false);
          handleNavigate('crm');
        },
      });
    }
    list.push({
      id: 'goals',
      label: 'Objetivos & Metas',
      icon: Target,
      onClick: () => {
        setHotbarOpen(false);
        handleNavigate('tasks', 'goals');
      },
    });
    for (const cm of state.customModules) {
      list.push({
        id: `custom:${cm.id}`,
        label: cm.name,
        icon: Layers,
        onClick: () => {
          setHotbarOpen(false);
          handleNavigate(`custom:${cm.id}`);
        },
      });
    }
    list.push({
      id: 'brand',
      label: 'Wordmarks & Marca',
      icon: Type,
      onClick: () => {
        setHotbarOpen(false);
        handleNavigate('brand');
      },
    });
    list.push({
      id: 'modules',
      label: 'Módulos & Config',
      icon: Sliders,
      onClick: () => {
        setHotbarOpen(false);
        handleNavigate('modules');
      },
    });
    return list;
  }, [state.enabledModules, state.customModules]);

  function handleNavigate(tab: NavTab, subMode?: string) {
    if (tab === 'tasks' && subMode) {
      setTasksSubMode(subMode as TasksSubView);
    }
    if (tab === 'finance' && subMode) {
      setFinanceSubMode(subMode as 'personal' | 'market');
    }
    setHoverEventHex(null);
    setTopMenuOpen(false);
    setHotbarOpen(false);
    setActiveTab(tab);
  }

  function handleOpenAgent(
    presetPrompt?: string,
    enableWebSearch = false,
    autoPickImage = false
  ) {
    setAgentPreset(presetPrompt);
    setAgentWebSearch(enableWebSearch);
    setAgentAutoPickImage(autoPickImage);
    setAgentOpen(true);
  }

  function handleSelectTaskFromAnywhere(task: TaskItem) {
    setSelectedTask(task);
    if (activeTab !== 'tasks') {
      setActiveTab('tasks');
    }
  }

  function handleSelectEventFromAnywhere(evt: EventItem) {
    setSelectedEvent(evt);
    if (activeTab !== 'events') {
      setActiveTab('events');
    }
  }

  const activeCustomModule = activeTab.startsWith('custom:')
    ? state.customModules.find((m) => `custom:${m.id}` === activeTab) ?? null
    : null;

  return (
    <MotionConfig reducedMotion="user">
      <div className="min-h-screen bg-[#050506] text-[#F4F4F6] flex flex-col relative overflow-x-clip">
        <DynamicAmbientWash
          mood={state.dashboardBlueprint.moodAccent}
          customHex={activeAmbientHex}
        />

        {/* Pure NEXUS-DNA Top Bar: Geometric KAIRO Wordmark left + [✦ IA] [🔍 Busca] [••• Config] right */}
        <header className="sticky top-0 z-30 bg-[#050506]/75 backdrop-blur-xl">
          <div className="max-w-[1180px] mx-auto px-4 sm:px-6 h-16 flex items-center justify-between gap-4">
            <button
              type="button"
              onClick={() => handleNavigate('today')}
              className="text-white hover:opacity-90 transition-opacity focus-visible:outline-none"
              aria-label={`Ir para Início do ${state.appName}`}
            >
              <KairoWordmark
                name={state.appName}
                styleVariant={state.wordmarkStyle}
                height={19}
              />
            </button>

            <div className="relative flex items-center gap-2 shrink-0">
              <button
                type="button"
                onClick={() => handleOpenAgent()}
                aria-label="Abrir IA"
                title="Abrir IA"
                className="w-10 h-10 rounded-full border border-white/[0.12] bg-white/[0.05] hover:bg-white/[0.12] text-white flex items-center justify-center transition-colors backdrop-blur-md"
              >
                <Sparkles className="w-4 h-4" />
              </button>

              <button
                type="button"
                onClick={() => setSearchOpen(true)}
                aria-label="Buscar no aplicativo"
                title="Busca global (⌘K)"
                className="w-10 h-10 rounded-full border border-white/[0.12] bg-white/[0.05] hover:bg-white/[0.12] text-zinc-200 hover:text-white flex items-center justify-center transition-colors backdrop-blur-md"
              >
                <Search className="w-4 h-4" />
              </button>

              <button
                type="button"
                onClick={() => setTopMenuOpen((v) => !v)}
                aria-label="Menu e configurações"
                title="Configurações e módulos"
                className="w-10 h-10 rounded-full border border-white/[0.12] bg-white/[0.05] hover:bg-white/[0.12] text-zinc-200 hover:text-white flex items-center justify-center transition-colors backdrop-blur-md"
              >
                <MoreHorizontal className="w-4 h-4" />
              </button>

              {/* Compact Top-Right Glass Menu */}
              <AnimatePresence>
                {topMenuOpen && (
                  <motion.div
                    initial={{ opacity: 0, scale: 0.95, y: -4 }}
                    animate={{ opacity: 1, scale: 1, y: 0 }}
                    exit={{ opacity: 0, scale: 0.95, y: -4 }}
                    transition={{ duration: 0.16 }}
                    className="absolute right-0 top-12 z-40 w-64 rounded-2xl border border-white/12 bg-[#101116]/95 backdrop-blur-2xl p-2 shadow-2xl space-y-1"
                  >
                    {/* Google Account & Cloud Sync */}
                    {store.authUser ? (
                      <div className="px-2.5 py-2 mb-1 rounded-xl bg-white/[0.04] border border-white/[0.06] space-y-2">
                        <div className="flex items-center gap-2.5 min-w-0">
                          {store.authUser.photoURL ? (
                            <img
                              src={store.authUser.photoURL}
                              alt=""
                              referrerPolicy="no-referrer"
                              className="w-7 h-7 rounded-full object-cover shrink-0 border border-white/15"
                            />
                          ) : (
                            <span className="w-7 h-7 rounded-full bg-white/10 text-white text-xs font-semibold flex items-center justify-center shrink-0">
                              {(store.authUser.displayName || store.authUser.email || 'K')[0].toUpperCase()}
                            </span>
                          )}
                          <div className="min-w-0">
                            <p className="text-xs font-medium text-white truncate">
                              {store.authUser.displayName || 'Conta Google'}
                            </p>
                            <p className="text-[11px] text-zinc-400 truncate">
                              {store.authUser.email}
                            </p>
                          </div>
                        </div>

                        {!store.cloudSeeded && (
                          <button
                            type="button"
                            disabled={store.cloudMigrating}
                            onClick={() => {
                              void store.syncLocalToCloud();
                            }}
                            className="w-full flex items-center justify-center gap-1.5 px-2.5 py-1.5 rounded-lg bg-white text-black text-[11px] font-semibold hover:bg-zinc-200 transition-colors disabled:opacity-60"
                          >
                            <Cloud className="w-3.5 h-3.5" />
                            <span>
                              {store.cloudMigrating ? 'Enviando...' : 'Enviar dados para nuvem'}
                            </span>
                          </button>
                        )}
                      </div>
                    ) : (
                      <button
                        type="button"
                        disabled={store.authLoading}
                        onClick={() => {
                          setTopMenuOpen(false);
                          void store.signInWithGoogleAccount();
                        }}
                        className="w-full flex items-center gap-2.5 px-3 py-2 mb-1 rounded-xl text-xs font-semibold bg-white text-black hover:bg-zinc-200 transition-colors text-left disabled:opacity-60"
                      >
                        <LogIn className="w-3.5 h-3.5" />
                        <span>{store.authLoading ? 'Conectando...' : 'Entrar com Google (Nuvem)'}</span>
                      </button>
                    )}

                    <button
                      type="button"
                      onClick={() => handleNavigate('modules')}
                      className="w-full flex items-center gap-2.5 px-3 py-2 rounded-xl text-xs font-medium text-zinc-100 hover:bg-white/[0.08] text-left"
                    >
                      <Sliders className="w-3.5 h-3.5 text-zinc-400" />
                      <span>Módulos & Configurações</span>
                    </button>
                    <button
                      type="button"
                      onClick={() => handleNavigate('workout')}
                      className="w-full flex items-center gap-2.5 px-3 py-2 rounded-xl text-xs font-medium text-zinc-100 hover:bg-white/[0.08] text-left"
                    >
                      <Dumbbell className="w-3.5 h-3.5 text-zinc-400" />
                      <span>Treino & Mapa Muscular</span>
                    </button>
                    <button
                      type="button"
                      onClick={() => handleNavigate('crm')}
                      className="w-full flex items-center gap-2.5 px-3 py-2 rounded-xl text-xs font-medium text-zinc-100 hover:bg-white/[0.08] text-left"
                    >
                      <Table2 className="w-3.5 h-3.5 text-zinc-400" />
                      <span>CRM & Planilha (SGS)</span>
                    </button>
                    <button
                      type="button"
                      onClick={() => handleNavigate('brand')}
                      className="w-full flex items-center gap-2.5 px-3 py-2 rounded-xl text-xs font-medium text-zinc-100 hover:bg-white/[0.08] text-left"
                    >
                      <Type className="w-3.5 h-3.5 text-zinc-400" />
                      <span>Wordmarks & Protótipos</span>
                    </button>
                    <button
                      type="button"
                      onClick={() => {
                        setTopMenuOpen(false);
                        setQuotesOpen(true);
                      }}
                      className="w-full flex items-center gap-2.5 px-3 py-2 rounded-xl text-xs font-medium text-zinc-100 hover:bg-white/[0.08] text-left"
                    >
                      <Sparkles className="w-3.5 h-3.5 text-zinc-400" />
                      <span>Biblioteca de Frases</span>
                    </button>

                    {!pwa.isInstalled && (pwa.canPromptInstall || pwa.isIOS) && (
                      <button
                        type="button"
                        onClick={() => {
                          setTopMenuOpen(false);
                          if (pwa.canPromptInstall) {
                            void pwa.triggerInstall();
                          } else {
                            setIosInstallOpen(true);
                          }
                        }}
                        className="w-full flex items-center gap-2.5 px-3 py-2 rounded-xl text-xs font-medium text-sky-300 hover:bg-white/[0.08] text-left"
                      >
                        <Download className="w-3.5 h-3.5" />
                        <span>Instalar {state.appName} no dispositivo</span>
                      </button>
                    )}

                    {store.authUser && (
                      <button
                        type="button"
                        onClick={() => {
                          setTopMenuOpen(false);
                          void store.signOutAccount();
                        }}
                        className="w-full flex items-center gap-2.5 px-3 py-2 rounded-xl text-xs font-medium text-zinc-400 hover:text-rose-300 hover:bg-white/[0.06] text-left border-t border-white/[0.06] mt-1 pt-2"
                      >
                        <LogOut className="w-3.5 h-3.5" />
                        <span>Sair da conta</span>
                      </button>
                    )}
                  </motion.div>
                )}
              </AnimatePresence>
            </div>
          </div>

          {!isOnline && (
            <div className="border-t border-white/[0.06] bg-amber-500/10 px-4 py-1.5">
              <div className="max-w-[1180px] mx-auto flex items-center justify-center gap-2 text-[11px] text-amber-200">
                <WifiOff className="w-3.5 h-3.5 shrink-0" />
                <span>Sem conexão — seus dados em cache continuam disponíveis e sincronizam ao reconectar.</span>
              </div>
            </div>
          )}
        </header>

        {/* Main Centered OLED Viewport */}
        <main
          className="flex-1 max-w-[1180px] w-full mx-auto px-4 sm:px-6 pt-3 relative z-10"
          onClick={() => {
            if (topMenuOpen) setTopMenuOpen(false);
            if (hotbarOpen) setHotbarOpen(false);
          }}
        >
          <AnimatePresence mode="wait">
            <motion.div
              key={activeTab}
              initial={{ opacity: 0, y: 8 }}
              animate={{ opacity: 1, y: 0 }}
              exit={{ opacity: 0, y: -6 }}
              transition={{ duration: 0.18, ease: [0.16, 1, 0.3, 1] }}
            >
              {activeTab === 'today' && (
                <TodayDashboard
                  store={store}
                  onNavigate={handleNavigate}
                  onOpenAgent={handleOpenAgent}
                  onSelectTask={handleSelectTaskFromAnywhere}
                  onSelectEvent={handleSelectEventFromAnywhere}
                  onOpenQuotes={() => setQuotesOpen(true)}
                  onAmbientChange={setHoverEventHex}
                />
              )}

              {activeTab === 'tasks' && (
                <TasksKanbanHub
                  store={store}
                  initialSubView={tasksSubMode}
                  selectedTask={selectedTask}
                  onSelectTask={setSelectedTask}
                  onOpenAgent={handleOpenAgent}
                />
              )}

              {activeTab === 'agenda' && (
                <AgendaModule
                  store={store}
                  onSelectTask={handleSelectTaskFromAnywhere}
                  onSelectEvent={handleSelectEventFromAnywhere}
                />
              )}

              {activeTab === 'events' && (
                <EventsModule
                  store={store}
                  selectedEvent={selectedEvent}
                  onSelectEvent={setSelectedEvent}
                  onAmbientChange={setHoverEventHex}
                  onOpenAgent={handleOpenAgent}
                />
              )}

              {activeTab === 'finance' && (
                <FinanceModule store={store} initialSubTab={financeSubMode} />
              )}

              {activeTab === 'workout' && (
                <WorkoutHabitsModule store={store} onOpenAgent={handleOpenAgent} />
              )}

              {activeTab === 'crm' && (
                <CrmSheetsModule store={store} onOpenAgent={handleOpenAgent} />
              )}

              {activeTab === 'modules' && (
                <ModulesSettingsHub store={store} onNavigate={handleNavigate} />
              )}

              {activeTab === 'brand' && (
                <BrandStudioPage store={store} onNavigate={handleNavigate} />
              )}

              {activeCustomModule && (
                <CustomModuleView module={activeCustomModule} store={store} />
              )}
            </motion.div>
          </AnimatePresence>
        </main>

        {/* Bottom Floating Glass Dock (EXACT NEXUS ORDER) + Animated Swiss-Army "+" Hotbar */}
        <div className="fixed bottom-4 inset-x-0 z-30 flex justify-center px-3 pointer-events-none">
          <div className="relative flex items-center gap-2.5 pointer-events-auto">
            {/* 5-Tab Translucent Glass Capsule */}
            <nav
              aria-label="Navegação principal"
              className="flex items-center gap-1 p-1.5 rounded-full border border-white/[0.14] bg-[#121318]/85 backdrop-blur-2xl shadow-[0_12px_40px_rgba(0,0,0,0.65)]"
            >
              {dockTabs.map((tab) => {
                const Icon = tab.icon;
                const active = activeTab === tab.id;
                return (
                  <button
                    key={tab.id}
                    type="button"
                    onClick={() => handleNavigate(tab.id)}
                    aria-label={tab.label}
                    className={`relative flex items-center gap-1.5 px-3 sm:px-4 py-2.5 rounded-full text-xs font-medium transition-colors whitespace-nowrap shrink-0 ${
                      active ? 'text-black' : 'text-zinc-400 hover:text-white'
                    }`}
                  >
                    {active && (
                      <motion.span
                        layoutId="kairo-dock-pill"
                        transition={{ type: 'spring', stiffness: 420, damping: 32 }}
                        className="absolute inset-0 rounded-full bg-white"
                      />
                    )}
                    <Icon className="w-4 h-4 relative z-10 shrink-0" />
                    <span className="hidden sm:inline relative z-10">{tab.label}</span>
                  </button>
                );
              })}
            </nav>

            {/* Orbital "+" Swiss-Army Button + Rising Spring Hotbar */}
            <div className="relative">
              <AnimatePresence>
                {hotbarOpen && (
                  <motion.div
                    initial={{ opacity: 0 }}
                    animate={{ opacity: 1 }}
                    exit={{ opacity: 0 }}
                    className="absolute bottom-16 right-0 flex flex-col items-end gap-2 pb-1"
                  >
                    {hotbarItems.map((item, idx) => {
                      const Icon = item.icon;
                      return (
                        <motion.button
                          key={item.id}
                          type="button"
                          initial={{ opacity: 0, y: 18, scale: 0.85 }}
                          animate={{ opacity: 1, y: 0, scale: 1 }}
                          exit={{ opacity: 0, y: 12, scale: 0.88 }}
                          transition={{
                            type: 'spring',
                            stiffness: 420,
                            damping: 26,
                            delay: (hotbarItems.length - 1 - idx) * 0.035,
                          }}
                          onClick={item.onClick}
                          className="group flex items-center gap-2.5 pl-3.5 pr-2 py-2 rounded-full border border-white/[0.14] bg-[#121318]/95 backdrop-blur-2xl shadow-[0_8px_28px_rgba(0,0,0,0.65)] hover:border-white/30 hover:bg-[#191B22] transition-colors whitespace-nowrap"
                        >
                          <span className="text-xs font-medium text-zinc-100 group-hover:text-white">
                            {item.label}
                          </span>
                          <span
                            className={`w-8 h-8 rounded-full bg-white/[0.08] flex items-center justify-center ${
                              item.accent ?? 'text-white'
                            }`}
                          >
                            <Icon className="w-4 h-4" />
                          </span>
                        </motion.button>
                      );
                    })}
                  </motion.div>
                )}
              </AnimatePresence>

              <motion.button
                type="button"
                onClick={() => setHotbarOpen((v) => !v)}
                aria-label="Abrir menu rápido canivete suíço"
                aria-expanded={hotbarOpen}
                whileTap={{ scale: 0.92 }}
                className="w-12 h-12 rounded-full bg-white text-black shadow-[0_8px_28px_rgba(255,255,255,0.2)] flex items-center justify-center hover:bg-zinc-200 transition-colors"
              >
                <motion.span
                  animate={{ rotate: hotbarOpen ? 45 : 0 }}
                  transition={{ type: 'spring', stiffness: 420, damping: 26 }}
                  className="flex items-center justify-center"
                >
                  <Plus className="w-5 h-5 stroke-[2.25]" />
                </motion.span>
              </motion.button>
            </div>
          </div>
        </div>

        {/* Global Overlays */}
        <AgentStudioDrawer
          open={agentOpen}
          onClose={() => {
            setAgentOpen(false);
            setAgentAutoPickImage(false);
          }}
          store={store}
          presetPrompt={agentPreset}
          presetWebSearch={agentWebSearch}
          autoPickImage={agentAutoPickImage}
          sharedPayload={sharedPayload}
          onConsumeSharedPayload={handleConsumeSharedPayload}
          onSelectTask={handleSelectTaskFromAnywhere}
          onSelectEvent={handleSelectEventFromAnywhere}
        />

        <GlobalSearchModal
          open={searchOpen}
          onClose={() => setSearchOpen(false)}
          store={store}
          onSelectTask={handleSelectTaskFromAnywhere}
          onSelectEvent={handleSelectEventFromAnywhere}
          onNavigate={handleNavigate}
          onAskAgent={(q) => handleOpenAgent(q)}
        />

        <QuoteLibraryModal
          open={quotesOpen}
          onClose={() => setQuotesOpen(false)}
          store={store}
        />

        {/* iOS Safari Install Guide Modal */}
        <AnimatePresence>
          {iosInstallOpen && (
            <motion.div
              initial={{ opacity: 0 }}
              animate={{ opacity: 1 }}
              exit={{ opacity: 0 }}
              className="fixed inset-0 z-50 flex items-center justify-center bg-black/75 backdrop-blur-sm p-4"
              onClick={() => setIosInstallOpen(false)}
            >
              <motion.div
                initial={{ opacity: 0, scale: 0.96 }}
                animate={{ opacity: 1, scale: 1 }}
                exit={{ opacity: 0, scale: 0.96 }}
                onClick={(e) => e.stopPropagation()}
                className="w-full max-w-sm rounded-2xl border border-white/10 bg-[#0D0E12] p-6 space-y-4"
              >
                <div className="flex items-center justify-between">
                  <h2 className="font-display text-base font-semibold text-white">
                    Instalar {state.appName} no iPhone/iPad
                  </h2>
                  <button
                    type="button"
                    onClick={() => setIosInstallOpen(false)}
                    className="p-1 text-zinc-400 hover:text-white"
                  >
                    <X className="w-4 h-4" />
                  </button>
                </div>
                <ol className="space-y-2 text-xs text-zinc-300 leading-relaxed list-decimal pl-4">
                  <li>Toque no ícone de Compartilhar na barra inferior do Safari.</li>
                  <li>Role a lista e toque em &ldquo;Adicionar à Tela de Início&rdquo;.</li>
                  <li>Confirme em &ldquo;Adicionar&rdquo; para abrir o {state.appName} em tela cheia.</li>
                </ol>
              </motion.div>
            </motion.div>
          )}
        </AnimatePresence>
      </div>
    </MotionConfig>
  );
}
