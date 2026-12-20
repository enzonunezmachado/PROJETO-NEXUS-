import { useCallback, useEffect, useRef, useState } from 'react';
import { onAuthStateChanged, type User } from 'firebase/auth';
import { auth, signInWithGoogle, signOutUser } from '../firebase';
import { buildLocalBlueprint, createInitialKairoState, getTodayIso } from '../data/seedData';
import {
  createSubDoc,
  createWorkspaceDoc,
  deleteSubDoc,
  migrateLocalStateToCloud,
  sanitizeDocId,
  serializeAppointmentFields,
  serializeCrmLeadFields,
  serializeCustomModuleFields,
  serializeEventFields,
  serializeGoalFields,
  serializeHabitFields,
  serializeProjectFields,
  serializeQuoteFields,
  serializeTaskFields,
  serializeTransactionFields,
  serializeWorkoutFields,
  subscribeSubcollection,
  subscribeWorkspace,
  updateSubDoc,
  updateWorkspaceDoc,
  type KairoSubcollection,
} from '../services/kairoFirestore';
import type {
  AgentMessage,
  AppointmentItem,
  BuiltInModuleId,
  CrmLead,
  CustomModule,
  DashboardBlueprint,
  EventItem,
  HabitItem,
  KairoState,
  MuscleGroupId,
  PersonalGoal,
  ProjectItem,
  QuoteItem,
  TaskItem,
  TransactionItem,
  WorkoutDay,
  WorkoutOverride,
  WordmarkStyleId,
} from '../types/kairo';

const STORAGE_KEY = 'kairo_life_os_v1';
const BRAND_UPGRADED_KEY = 'notyr_brand_migrated_v1';

export function getCutoffDateIso(daysAgo = 90): string {
  return getTodayIso(-daysAgo);
}

function normalizeTokens(text: string): string[] {
  return text
    .toLowerCase()
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .replace(/[^a-z0-9\s]/g, ' ')
    .split(/\s+/)
    .filter((w) => w.length >= 3);
}

function dayDiffAbs(isoA: string, isoB: string): number {
  const a = new Date(`${isoA}T12:00:00`).getTime();
  const b = new Date(`${isoB}T12:00:00`).getTime();
  if (Number.isNaN(a) || Number.isNaN(b)) return 999;
  return Math.abs(a - b) / (1000 * 60 * 60 * 24);
}

/**
 * Checks whether a candidate transaction likely duplicates an existing entry
 * (same amount within R$ 0.01, date within ±1 day, and similar title or same category).
 */
export function findDuplicateTransaction(
  existing: TransactionItem[],
  candidate: { title: string; amount: number; date?: string; type?: TransactionItem['type'] }
): TransactionItem | null {
  const amount = Math.abs(Number(candidate.amount || 0));
  if (amount <= 0) return null;
  const targetDate = candidate.date || getTodayIso(0);
  const candTokens = normalizeTokens(candidate.title || '');

  for (const tx of existing) {
    if (candidate.type && tx.type !== candidate.type) continue;
    if (Math.abs(tx.amount - amount) > 0.01) continue;
    if (dayDiffAbs(tx.date, targetDate) > 1.5) continue;

    const txTokens = normalizeTokens(tx.title);
    const overlap = candTokens.filter((t) => txTokens.includes(t));
    if (
      overlap.length > 0 ||
      tx.title.trim().toLowerCase() === (candidate.title || '').trim().toLowerCase() ||
      tx.date === targetDate
    ) {
      return tx;
    }
  }
  return null;
}

function loadStoredState(): KairoState {
  try {
    const raw = localStorage.getItem(STORAGE_KEY);
    if (!raw) return createInitialKairoState();
    const parsed = JSON.parse(raw) as Partial<KairoState>;
    const initial = createInitialKairoState();
    let appName = parsed.appName || initial.appName;
    if (!localStorage.getItem(BRAND_UPGRADED_KEY)) {
      if (appName.trim().toUpperCase() === 'KAIRO' || appName.trim().toUpperCase() === 'NEXUS') {
        appName = 'NOTYR';
      }
      localStorage.setItem(BRAND_UPGRADED_KEY, '1');
    }
    return {
      ...initial,
      ...parsed,
      appName,
      declaredBalanceAt: parsed.declaredBalanceAt || initial.declaredBalanceAt,
      wordmarkStyle: parsed.wordmarkStyle ?? initial.wordmarkStyle,
      enabledModules: {
        ...initial.enabledModules,
        ...(parsed.enabledModules ?? {}),
      },
      workoutOverrides: Array.isArray(parsed.workoutOverrides)
        ? parsed.workoutOverrides
        : [],
      dashboardBlueprint: parsed.dashboardBlueprint?.blocks?.length
        ? parsed.dashboardBlueprint
        : initial.dashboardBlueprint,
    };
  } catch {
    return createInitialKairoState();
  }
}

function uid(prefix: string) {
  return `${prefix}-${Date.now().toString(36)}-${Math.random().toString(36).slice(2, 6)}`;
}

function createEmptyIdMap(): Record<KairoSubcollection, Set<string>> {
  return {
    tasks: new Set(),
    projects: new Set(),
    goals: new Set(),
    appointments: new Set(),
    events: new Set(),
    transactions: new Set(),
    habits: new Set(),
    workouts: new Set(),
    crmLeads: new Set(),
    customModules: new Set(),
    quotes: new Set(),
  };
}

export function useKairoStore() {
  const [state, setState] = useState<KairoState>(() => loadStoredState());
  const stateRef = useRef<KairoState>(state);
  stateRef.current = state;

  // Firebase Auth & Cloud Sync State
  const [authUser, setAuthUser] = useState<User | null>(null);
  const [authReady, setAuthReady] = useState(false);
  const [authLoading, setAuthLoading] = useState(false);
  const [authMessage, setAuthMessage] = useState<string | null>(null);
  const [cloudSeeded, setCloudSeeded] = useState(false);
  const [cloudMigrating, setCloudMigrating] = useState(false);
  const [historyExpanded, setHistoryExpanded] = useState(false);
  const [fatalCloudError, setFatalCloudError] = useState<Error | null>(null);

  const authUserRef = useRef<User | null>(null);
  authUserRef.current = authUser;

  const workspaceExistsRef = useRef(false);
  const workspaceBootstrappedRef = useRef<string | null>(null);
  const cloudSeededRef = useRef(false);
  cloudSeededRef.current = cloudSeeded;
  const cloudIdsRef = useRef<Record<KairoSubcollection, Set<string>>>(createEmptyIdMap());

  // Surface fatal Firestore errors to FirebaseErrorBoundary
  if (fatalCloudError) {
    throw fatalCloudError;
  }

  // Persist local cache safely
  useEffect(() => {
    try {
      localStorage.setItem(STORAGE_KEY, JSON.stringify(state));
    } catch {
      // ignore storage quota errors gracefully
    }
  }, [state]);

  // Listen to Firebase Auth state
  useEffect(() => {
    const unsub = onAuthStateChanged(auth, (user) => {
      setAuthUser(user);
      setAuthReady(true);
      if (!user) {
        workspaceExistsRef.current = false;
        workspaceBootstrappedRef.current = null;
        setCloudSeeded(false);
        cloudIdsRef.current = createEmptyIdMap();
      }
    });
    return () => unsub();
  }, []);

  const runCloudOp = useCallback((op: () => Promise<void>) => {
    void op().catch((err) => {
      const error = err instanceof Error ? err : new Error(String(err));
      setFatalCloudError(error);
    });
  }, []);

  const upsertSubDocInCloud = useCallback(
    (sub: KairoSubcollection, docId: string, fields: Record<string, unknown>) => {
      const user = authUserRef.current;
      if (!user) return;
      const safeId = sanitizeDocId(docId, sub);
      const existsInCloud = cloudIdsRef.current[sub].has(safeId);
      runCloudOp(async () => {
        if (existsInCloud) {
          await updateSubDoc(user.uid, sub, safeId, fields);
        } else {
          cloudIdsRef.current[sub].add(safeId);
          await createSubDoc(user.uid, sub, safeId, fields);
        }
      });
    },
    [runCloudOp]
  );

  const removeSubDocInCloud = useCallback(
    (sub: KairoSubcollection, docId: string) => {
      const user = authUserRef.current;
      if (!user) return;
      const safeId = sanitizeDocId(docId, sub);
      if (!cloudIdsRef.current[sub].has(safeId)) return;
      cloudIdsRef.current[sub].delete(safeId);
      runCloudOp(() => deleteSubDoc(user.uid, sub, safeId));
    },
    [runCloudOp]
  );

  // Subscribe to Firestore only after Auth is ready & user is signed in
  // Growing collections (tasks, transactions) start bounded to a recent window and expand on demand.
  useEffect(() => {
    if (!authReady || !authUser) return;
    const uidVal = authUser.uid;
    const handleSubError = (err: Error) => setFatalCloudError(err);
    const growingCollectionLimit = historyExpanded ? 200 : 45;

    const unsubs = [
      subscribeWorkspace(
        uidVal,
        (docData) => {
          if (!docData) {
            workspaceExistsRef.current = false;
            setCloudSeeded(false);
            // Bootstrap a single workspace document once on first sign-in
            if (workspaceBootstrappedRef.current !== uidVal) {
              workspaceBootstrappedRef.current = uidVal;
              const initialSnapshot: KairoState = {
                ...stateRef.current,
                userName: authUser.displayName?.split(' ')[0] || stateRef.current.userName,
              };
              runCloudOp(async () => {
                await createWorkspaceDoc(uidVal, initialSnapshot, false);
                workspaceExistsRef.current = true;
              });
            }
            return;
          }

          workspaceExistsRef.current = true;
          setCloudSeeded(Boolean(docData.seeded));
          setState((prev) => ({
            ...prev,
            appName: docData.appName || prev.appName,
            userName: docData.userName || prev.userName,
            userProfile: docData.userProfile ?? prev.userProfile,
            xp: typeof docData.xp === 'number' ? docData.xp : prev.xp,
            declaredBalance:
              typeof docData.declaredBalance === 'number'
                ? docData.declaredBalance
                : prev.declaredBalance,
            sheetsCsvUrl: docData.sheetsCsvUrl ?? prev.sheetsCsvUrl,
            enabledModules: docData.enabledModules ?? prev.enabledModules,
            activeQuoteIndex:
              typeof docData.activeQuoteIndex === 'number'
                ? docData.activeQuoteIndex
                : prev.activeQuoteIndex,
            trainedMusclesToday: Array.isArray(docData.trainedMusclesToday)
              ? docData.trainedMusclesToday
              : prev.trainedMusclesToday,
          }));
        },
        handleSubError
      ),

      subscribeSubcollection<TaskItem>(
        uidVal,
        'tasks',
        (id, d) => ({
          id,
          title: String(d.title ?? 'Tarefa'),
          simplifiedSummary: String(d.simplifiedSummary ?? '') || undefined,
          originalContext: String(d.originalContext ?? '') || undefined,
          status: (d.status as TaskItem['status']) ?? 'todo',
          priority: (d.priority as TaskItem['priority']) ?? 'medium',
          dueDate: String(d.dueDate ?? '') || undefined,
          projectId: String(d.projectId ?? '') || undefined,
          estimatedMinutes:
            typeof d.estimatedMinutes === 'number' && d.estimatedMinutes > 0
              ? d.estimatedMinutes
              : undefined,
          subtasks: Array.isArray(d.subtasks) ? (d.subtasks as TaskItem['subtasks']) : [],
          createdAt: String(d.createdDate ?? getTodayIso(0)),
        }),
        (items, ids) => {
          cloudIdsRef.current.tasks = ids;
          if (cloudSeededRef.current || items.length > 0) {
            setState((prev) => ({ ...prev, tasks: items }));
          }
        },
        handleSubError,
        growingCollectionLimit
      ),

      subscribeSubcollection<ProjectItem>(
        uidVal,
        'projects',
        (id, d) => ({
          id,
          name: String(d.name ?? 'Projeto'),
          description: String(d.description ?? ''),
          status: (d.status as ProjectItem['status']) ?? 'active',
          deadline: String(d.deadline ?? '') || undefined,
          accent: (d.accent as ProjectItem['accent']) ?? 'sky',
        }),
        (items, ids) => {
          cloudIdsRef.current.projects = ids;
          if (cloudSeededRef.current || items.length > 0) {
            setState((prev) => ({ ...prev, projects: items }));
          }
        },
        handleSubError
      ),

      subscribeSubcollection<PersonalGoal>(
        uidVal,
        'goals',
        (id, d) => ({
          id,
          title: String(d.title ?? 'Objetivo'),
          horizon: String(d.horizon ?? ''),
          progress: typeof d.progress === 'number' ? d.progress : 0,
          milestones: Array.isArray(d.milestones)
            ? (d.milestones as PersonalGoal['milestones'])
            : [],
        }),
        (items, ids) => {
          cloudIdsRef.current.goals = ids;
          if (cloudSeededRef.current || items.length > 0) {
            setState((prev) => ({ ...prev, goals: items }));
          }
        },
        handleSubError
      ),

      subscribeSubcollection<AppointmentItem>(
        uidVal,
        'appointments',
        (id, d) => ({
          id,
          title: String(d.title ?? 'Compromisso'),
          date: String(d.date ?? getTodayIso(0)),
          startTime: String(d.startTime ?? '09:00'),
          endTime: String(d.endTime ?? '') || undefined,
          location: String(d.location ?? '') || undefined,
          category: String(d.category ?? 'Agenda'),
          notes: String(d.notes ?? '') || undefined,
        }),
        (items, ids) => {
          cloudIdsRef.current.appointments = ids;
          if (cloudSeededRef.current || items.length > 0) {
            setState((prev) => ({ ...prev, appointments: items }));
          }
        },
        handleSubError
      ),

      subscribeSubcollection<EventItem>(
        uidVal,
        'events',
        (id, d) => ({
          id,
          title: String(d.title ?? 'Evento'),
          category: (d.category as EventItem['category']) ?? 'Social',
          date: String(d.date ?? getTodayIso(0)),
          time: String(d.time ?? '') || undefined,
          venueName: String(d.venueName ?? ''),
          address: String(d.address ?? ''),
          cityUf: String(d.cityUf ?? ''),
          mapsUrl: String(d.mapsUrl ?? '') || undefined,
          ticketUrl: String(d.ticketUrl ?? '') || undefined,
          estimatedCost: typeof d.estimatedCost === 'number' ? d.estimatedCost : 0,
          coverUrl: String(d.coverUrl ?? '') || undefined,
          monochromeCover: Boolean(d.monochromeCover),
          ambientHex: String(d.ambientHex ?? '#38BDF8'),
          description: String(d.description ?? ''),
          prepChecklist: Array.isArray(d.prepChecklist)
            ? (d.prepChecklist as EventItem['prepChecklist'])
            : [],
        }),
        (items, ids) => {
          cloudIdsRef.current.events = ids;
          if (cloudSeededRef.current || items.length > 0) {
            setState((prev) => ({ ...prev, events: items }));
          }
        },
        handleSubError
      ),

      subscribeSubcollection<TransactionItem>(
        uidVal,
        'transactions',
        (id, d) => ({
          id,
          title: String(d.title ?? 'Lançamento'),
          type: (d.type as TransactionItem['type']) ?? 'expense',
          amount: typeof d.amount === 'number' ? d.amount : 0,
          category: String(d.category ?? 'Geral'),
          date: String(d.date ?? getTodayIso(0)),
          source: (d.source as TransactionItem['source']) ?? 'direct',
          status: (d.status as TransactionItem['status']) ?? 'paid',
        }),
        (items, ids) => {
          cloudIdsRef.current.transactions = ids;
          if (cloudSeededRef.current || items.length > 0) {
            setState((prev) => ({ ...prev, transactions: items }));
          }
        },
        handleSubError,
        growingCollectionLimit
      ),

      subscribeSubcollection<HabitItem>(
        uidVal,
        'habits',
        (id, d) => ({
          id,
          title: String(d.title ?? 'Hábito'),
          category: String(d.category ?? 'Rotina'),
          xpReward: typeof d.xpReward === 'number' ? d.xpReward : 20,
          streak: typeof d.streak === 'number' ? d.streak : 0,
          completedDates: Array.isArray(d.completedDates) ? (d.completedDates as string[]) : [],
        }),
        (items, ids) => {
          cloudIdsRef.current.habits = ids;
          if (cloudSeededRef.current || items.length > 0) {
            setState((prev) => ({ ...prev, habits: items }));
          }
        },
        handleSubError
      ),

      subscribeSubcollection<WorkoutDay>(
        uidVal,
        'workouts',
        (id, d) => ({
          id,
          code: String(d.code ?? 'A'),
          weekday: String(d.weekday ?? ''),
          title: String(d.title ?? 'Treino'),
          focusLabel: String(d.focusLabel ?? ''),
          muscles: Array.isArray(d.muscles) ? (d.muscles as MuscleGroupId[]) : [],
          exercises: Array.isArray(d.exercises) ? (d.exercises as WorkoutDay['exercises']) : [],
        }),
        (items, ids) => {
          cloudIdsRef.current.workouts = ids;
          if (cloudSeededRef.current || items.length > 0) {
            setState((prev) => ({ ...prev, workouts: items }));
          }
        },
        handleSubError
      ),

      subscribeSubcollection<CrmLead>(
        uidVal,
        'crmLeads',
        (id, d) => ({
          id,
          name: String(d.name ?? 'Lead'),
          company: String(d.company ?? ''),
          contact: String(d.contact ?? ''),
          stage: (d.stage as CrmLead['stage']) ?? 'new',
          valueEstimate: typeof d.valueEstimate === 'number' ? d.valueEstimate : 0,
          nextFollowUp: String(d.nextFollowUp ?? '') || undefined,
          notes: String(d.notes ?? ''),
          siteUrl: String(d.siteUrl ?? '') || undefined,
        }),
        (items, ids) => {
          cloudIdsRef.current.crmLeads = ids;
          if (cloudSeededRef.current || items.length > 0) {
            setState((prev) => ({ ...prev, crmLeads: items }));
          }
        },
        handleSubError
      ),

      subscribeSubcollection<CustomModule>(
        uidVal,
        'customModules',
        (id, d) => ({
          id,
          name: String(d.name ?? 'Módulo'),
          description: String(d.description ?? ''),
          accent: (d.accent as CustomModule['accent']) ?? 'sky',
          items: Array.isArray(d.items) ? (d.items as CustomModule['items']) : [],
        }),
        (items, ids) => {
          cloudIdsRef.current.customModules = ids;
          if (cloudSeededRef.current || items.length > 0) {
            setState((prev) => ({ ...prev, customModules: items }));
          }
        },
        handleSubError
      ),

      subscribeSubcollection<QuoteItem>(
        uidVal,
        'quotes',
        (id, d) => ({
          id,
          text: String(d.text ?? ''),
          author: String(d.author ?? '') || undefined,
        }),
        (items, ids) => {
          cloudIdsRef.current.quotes = ids;
          if (cloudSeededRef.current || items.length > 0) {
            setState((prev) => ({ ...prev, quotes: items }));
          }
        },
        handleSubError
      ),
    ];

    return () => {
      for (const unsub of unsubs) {
        unsub();
      }
    };
  }, [authReady, authUser, historyExpanded, runCloudOp]);

  const loadOlderHistory = useCallback(() => {
    setHistoryExpanded(true);
  }, []);

  // Auth actions
  const signInWithGoogleAccount = useCallback(async () => {
    setAuthLoading(true);
    setAuthMessage(null);
    try {
      await signInWithGoogle();
      setAuthMessage('Conta Google conectada com sucesso.');
    } catch (err) {
      const code = (err as { code?: string })?.code ?? '';
      if (code === 'auth/popup-closed-by-user' || code === 'auth/cancelled-popup-request') {
        setAuthMessage('Login cancelado.');
      } else {
        setAuthMessage('Não foi possível entrar com o Google agora. Tente novamente.');
      }
    } finally {
      setAuthLoading(false);
    }
  }, []);

  const signOutAccount = useCallback(async () => {
    setAuthLoading(true);
    setAuthMessage(null);
    try {
      await signOutUser();
      setAuthMessage('Desconectado. Modo local ativo.');
    } finally {
      setAuthLoading(false);
    }
  }, []);

  const syncLocalToCloud = useCallback(async () => {
    const user = authUserRef.current;
    if (!user) return;
    setCloudMigrating(true);
    setAuthMessage(null);
    try {
      await migrateLocalStateToCloud(user.uid, stateRef.current, workspaceExistsRef.current);
      workspaceExistsRef.current = true;
      setCloudSeeded(true);
      setAuthMessage('Seus dados locais foram enviados e sincronizados na nuvem.');
    } catch (err) {
      setFatalCloudError(err instanceof Error ? err : new Error(String(err)));
    } finally {
      setCloudMigrating(false);
    }
  }, []);

  // Workspace Settings
  const setAppName = useCallback(
    (appName: string) => {
      const clean = appName.trim() || 'NOTYR';
      setState((prev) => ({ ...prev, appName: clean }));
      const user = authUserRef.current;
      if (user && workspaceExistsRef.current) {
        runCloudOp(() => updateWorkspaceDoc(user.uid, { appName: clean }));
      }
    },
    [runCloudOp]
  );

  const setWordmarkStyle = useCallback((wordmarkStyle: WordmarkStyleId) => {
    setState((prev) => ({ ...prev, wordmarkStyle }));
  }, []);

  const setUserProfile = useCallback(
    (userProfile: string) => {
      setState((prev) => ({ ...prev, userProfile }));
      const user = authUserRef.current;
      if (user && workspaceExistsRef.current) {
        runCloudOp(() => updateWorkspaceDoc(user.uid, { userProfile }));
      }
    },
    [runCloudOp]
  );

  const setDashboardBlueprint = useCallback((blueprint: DashboardBlueprint) => {
    setState((prev) => ({ ...prev, dashboardBlueprint: blueprint }));
  }, []);

  const applyLocalDensityMode = useCallback((override: 'auto' | 'focus' | 'horizon') => {
    setState((prev) => ({
      ...prev,
      dashboardBlueprint: buildLocalBlueprint(prev, override),
    }));
  }, []);

  // Tasks & Kanban
  const addTask = useCallback(
    (task: Omit<TaskItem, 'id' | 'createdAt'>) => {
      const newTask: TaskItem = {
        ...task,
        id: uid('task'),
        createdAt: getTodayIso(0),
      };
      setState((prev) => ({ ...prev, tasks: [newTask, ...prev.tasks] }));
      upsertSubDocInCloud('tasks', newTask.id, serializeTaskFields(newTask));
      return newTask;
    },
    [upsertSubDocInCloud]
  );

  const updateTaskStatus = useCallback(
    (taskId: string, status: TaskItem['status']) => {
      const prev = stateRef.current;
      const target = prev.tasks.find((t) => t.id === taskId);
      if (!target) return;
      const gainedXp = target.status !== 'done' && status === 'done' ? 20 : 0;
      const nextXp = prev.xp + gainedXp;
      const updatedTask: TaskItem = { ...target, status };

      setState((curr) => ({
        ...curr,
        xp: curr.xp + gainedXp,
        tasks: curr.tasks.map((t) => (t.id === taskId ? { ...t, status } : t)),
      }));

      upsertSubDocInCloud('tasks', taskId, serializeTaskFields(updatedTask));
      const user = authUserRef.current;
      if (user && workspaceExistsRef.current && gainedXp > 0) {
        runCloudOp(() => updateWorkspaceDoc(user.uid, { xp: nextXp }));
      }
    },
    [runCloudOp, upsertSubDocInCloud]
  );

  const toggleTaskSubtask = useCallback(
    (taskId: string, subtaskId: string) => {
      const target = stateRef.current.tasks.find((t) => t.id === taskId);
      if (!target) return;
      const updatedTask: TaskItem = {
        ...target,
        subtasks: target.subtasks.map((st) =>
          st.id === subtaskId ? { ...st, done: !st.done } : st
        ),
      };
      setState((prev) => ({
        ...prev,
        tasks: prev.tasks.map((t) => (t.id === taskId ? updatedTask : t)),
      }));
      upsertSubDocInCloud('tasks', taskId, serializeTaskFields(updatedTask));
    },
    [upsertSubDocInCloud]
  );

  const updateTask = useCallback(
    (taskId: string, patch: Partial<TaskItem>) => {
      const target = stateRef.current.tasks.find((t) => t.id === taskId);
      if (!target) return;
      const updatedTask: TaskItem = { ...target, ...patch };
      setState((prev) => ({
        ...prev,
        tasks: prev.tasks.map((t) => (t.id === taskId ? updatedTask : t)),
      }));
      upsertSubDocInCloud('tasks', taskId, serializeTaskFields(updatedTask));
    },
    [upsertSubDocInCloud]
  );

  const deleteTask = useCallback(
    (taskId: string) => {
      setState((prev) => ({
        ...prev,
        tasks: prev.tasks.filter((t) => t.id !== taskId),
      }));
      removeSubDocInCloud('tasks', taskId);
    },
    [removeSubDocInCloud]
  );

  // Projects & Goals
  const addProject = useCallback(
    (project: Omit<ProjectItem, 'id'>) => {
      const created: ProjectItem = { ...project, id: uid('proj') };
      setState((prev) => ({ ...prev, projects: [...prev.projects, created] }));
      upsertSubDocInCloud('projects', created.id, serializeProjectFields(created));
      return created;
    },
    [upsertSubDocInCloud]
  );

  const toggleGoalMilestone = useCallback(
    (goalId: string, milestoneId: string) => {
      const target = stateRef.current.goals.find((g) => g.id === goalId);
      if (!target) return;
      const milestones = target.milestones.map((m) =>
        m.id === milestoneId ? { ...m, done: !m.done } : m
      );
      const doneCount = milestones.filter((m) => m.done).length;
      const progress = milestones.length
        ? Math.round((doneCount / milestones.length) * 100)
        : target.progress;
      const updatedGoal: PersonalGoal = { ...target, milestones, progress };

      setState((prev) => ({
        ...prev,
        goals: prev.goals.map((g) => (g.id === goalId ? updatedGoal : g)),
      }));
      upsertSubDocInCloud('goals', goalId, serializeGoalFields(updatedGoal));
    },
    [upsertSubDocInCloud]
  );

  // Appointments
  const addAppointment = useCallback(
    (apt: Omit<AppointmentItem, 'id'>) => {
      const created: AppointmentItem = { ...apt, id: uid('apt') };
      setState((prev) => ({
        ...prev,
        appointments: [...prev.appointments, created],
      }));
      upsertSubDocInCloud('appointments', created.id, serializeAppointmentFields(created));
    },
    [upsertSubDocInCloud]
  );

  const deleteAppointment = useCallback(
    (id: string) => {
      setState((prev) => ({
        ...prev,
        appointments: prev.appointments.filter((a) => a.id !== id),
      }));
      removeSubDocInCloud('appointments', id);
    },
    [removeSubDocInCloud]
  );

  const rescheduleAppointment = useCallback(
    (id: string, date: string, startTime?: string) => {
      const target = stateRef.current.appointments.find((a) => a.id === id);
      if (!target) return;
      const updated: AppointmentItem = {
        ...target,
        date,
        startTime: startTime || target.startTime,
      };
      setState((prev) => ({
        ...prev,
        appointments: prev.appointments.map((a) => (a.id === id ? updated : a)),
      }));
      upsertSubDocInCloud('appointments', id, serializeAppointmentFields(updated));
    },
    [upsertSubDocInCloud]
  );

  // Events
  const addEvent = useCallback(
    (evt: Omit<EventItem, 'id'>) => {
      const created: EventItem = { ...evt, id: uid('evt') };
      setState((prev) => ({
        ...prev,
        events: [created, ...prev.events],
      }));
      upsertSubDocInCloud('events', created.id, serializeEventFields(created));
    },
    [upsertSubDocInCloud]
  );

  const updateEvent = useCallback(
    (id: string, patch: Partial<EventItem>) => {
      const target = stateRef.current.events.find((e) => e.id === id);
      if (!target) return;
      const updatedEvent: EventItem = { ...target, ...patch };
      setState((prev) => ({
        ...prev,
        events: prev.events.map((e) => (e.id === id ? updatedEvent : e)),
      }));
      upsertSubDocInCloud('events', id, serializeEventFields(updatedEvent));
    },
    [upsertSubDocInCloud]
  );

  const toggleEventChecklist = useCallback(
    (eventId: string, itemId: string) => {
      const target = stateRef.current.events.find((e) => e.id === eventId);
      if (!target) return;
      const updatedEvent: EventItem = {
        ...target,
        prepChecklist: target.prepChecklist.map((p) =>
          p.id === itemId ? { ...p, done: !p.done } : p
        ),
      };
      setState((prev) => ({
        ...prev,
        events: prev.events.map((e) => (e.id === eventId ? updatedEvent : e)),
      }));
      upsertSubDocInCloud('events', eventId, serializeEventFields(updatedEvent));
    },
    [upsertSubDocInCloud]
  );

  const deleteEvent = useCallback(
    (id: string) => {
      setState((prev) => ({
        ...prev,
        events: prev.events.filter((e) => e.id !== id),
      }));
      removeSubDocInCloud('events', id);
    },
    [removeSubDocInCloud]
  );

  // Finance — Single-source balance contract:
  // Only paid transactions dated on or after declaredBalanceAt move declaredBalance automatically.
  // Manual balance adjustments create an explicit reconciliation entry to prevent double-counting.
  const addTransaction = useCallback(
    (tx: Omit<TransactionItem, 'id'>) => {
      const prev = stateRef.current;
      const created: TransactionItem = { ...tx, id: uid('tx') };
      const cutoff = prev.declaredBalanceAt || getTodayIso(0);
      const affectsBalance = tx.status === 'paid' && tx.date >= cutoff;
      const delta = affectsBalance ? (tx.type === 'income' ? tx.amount : -tx.amount) : 0;
      const nextBalance = Number((prev.declaredBalance + delta).toFixed(2));

      setState((curr) => ({
        ...curr,
        declaredBalance: Number((curr.declaredBalance + delta).toFixed(2)),
        transactions: [created, ...curr.transactions],
      }));

      upsertSubDocInCloud('transactions', created.id, serializeTransactionFields(created));
      const user = authUserRef.current;
      if (user && workspaceExistsRef.current && delta !== 0) {
        runCloudOp(() => updateWorkspaceDoc(user.uid, { declaredBalance: nextBalance }));
      }
      return created;
    },
    [runCloudOp, upsertSubDocInCloud]
  );

  const toggleTransactionPaid = useCallback(
    (txId: string) => {
      const prev = stateRef.current;
      const tx = prev.transactions.find((t) => t.id === txId);
      if (!tx) return;
      const nextStatus: TransactionItem['status'] = tx.status === 'paid' ? 'pending' : 'paid';
      const cutoff = prev.declaredBalanceAt || getTodayIso(0);
      const affectsBalance = tx.date >= cutoff;
      const sign = nextStatus === 'paid' ? 1 : -1;
      const delta = affectsBalance ? sign * (tx.type === 'income' ? tx.amount : -tx.amount) : 0;
      const nextBalance = Number((prev.declaredBalance + delta).toFixed(2));
      const updatedTx: TransactionItem = { ...tx, status: nextStatus };

      setState((curr) => ({
        ...curr,
        declaredBalance: Number((curr.declaredBalance + delta).toFixed(2)),
        transactions: curr.transactions.map((t) => (t.id === txId ? updatedTx : t)),
      }));

      upsertSubDocInCloud('transactions', txId, serializeTransactionFields(updatedTx));
      const user = authUserRef.current;
      if (user && workspaceExistsRef.current && delta !== 0) {
        runCloudOp(() => updateWorkspaceDoc(user.uid, { declaredBalance: nextBalance }));
      }
    },
    [runCloudOp, upsertSubDocInCloud]
  );

  const updateTransaction = useCallback(
    (txId: string, patch: Partial<TransactionItem>) => {
      const prev = stateRef.current;
      const existing = prev.transactions.find((t) => t.id === txId);
      if (!existing) return;

      const updated: TransactionItem = { ...existing, ...patch, id: existing.id };
      const cutoff = prev.declaredBalanceAt || getTodayIso(0);
      const oldImpact =
        existing.status === 'paid' && existing.date >= cutoff
          ? existing.type === 'income'
            ? existing.amount
            : -existing.amount
          : 0;
      const newImpact =
        updated.status === 'paid' && updated.date >= cutoff
          ? updated.type === 'income'
            ? updated.amount
            : -updated.amount
          : 0;
      const delta = Number((newImpact - oldImpact).toFixed(2));
      const nextBalance = Number((prev.declaredBalance + delta).toFixed(2));

      setState((curr) => ({
        ...curr,
        declaredBalance: Number((curr.declaredBalance + delta).toFixed(2)),
        transactions: curr.transactions.map((t) => (t.id === txId ? updated : t)),
      }));

      upsertSubDocInCloud('transactions', txId, serializeTransactionFields(updated));
      const user = authUserRef.current;
      if (user && workspaceExistsRef.current && delta !== 0) {
        runCloudOp(() => updateWorkspaceDoc(user.uid, { declaredBalance: nextBalance }));
      }
    },
    [runCloudOp, upsertSubDocInCloud]
  );

  const reconcileBalance = useCallback(
    (targetBalance: number, note?: string) => {
      const prev = stateRef.current;
      const cleanTarget = Number(targetBalance.toFixed(2));
      const diff = Number((cleanTarget - prev.declaredBalance).toFixed(2));
      if (Math.abs(diff) < 0.01) return;

      const reconTx: TransactionItem = {
        id: uid('tx'),
        title: note?.trim() ? `Ajuste de saldo · ${note.trim()}` : 'Ajuste de saldo (reconciliação)',
        type: diff >= 0 ? 'income' : 'expense',
        amount: Math.abs(diff),
        category: 'Reconciliação',
        date: getTodayIso(0),
        source: 'direct',
        status: 'paid',
      };

      setState((curr) => ({
        ...curr,
        declaredBalance: cleanTarget,
        transactions: [reconTx, ...curr.transactions],
      }));

      upsertSubDocInCloud('transactions', reconTx.id, serializeTransactionFields(reconTx));
      const user = authUserRef.current;
      if (user && workspaceExistsRef.current) {
        runCloudOp(() => updateWorkspaceDoc(user.uid, { declaredBalance: cleanTarget }));
      }
    },
    [runCloudOp, upsertSubDocInCloud]
  );

  const setInitialBalance = useCallback(
    (amount: number, cutoffDate?: string) => {
      const cleanAmount = Number(amount.toFixed(2));
      const cleanCutoff = cutoffDate || getTodayIso(0);
      setState((curr) => ({
        ...curr,
        declaredBalance: cleanAmount,
        declaredBalanceAt: cleanCutoff,
      }));
      const user = authUserRef.current;
      if (user && workspaceExistsRef.current) {
        runCloudOp(() => updateWorkspaceDoc(user.uid, { declaredBalance: cleanAmount }));
      }
    },
    [runCloudOp]
  );

  const markSheetsSynced = useCallback((isoTimestamp?: string) => {
    setState((curr) => ({
      ...curr,
      lastSheetsSyncAt: isoTimestamp || new Date().toISOString(),
    }));
  }, []);

  // Habits & Workouts
  const toggleHabitToday = useCallback(
    (habitId: string) => {
      const today = getTodayIso(0);
      const prev = stateRef.current;
      const target = prev.habits.find((h) => h.id === habitId);
      if (!target) return;

      const doneToday = target.completedDates.includes(today);
      const xpDelta = doneToday ? -target.xpReward : target.xpReward;
      const updatedHabit: HabitItem = doneToday
        ? {
            ...target,
            streak: Math.max(0, target.streak - 1),
            completedDates: target.completedDates.filter((d) => d !== today),
          }
        : {
            ...target,
            streak: target.streak + 1,
            completedDates: [...target.completedDates, today],
          };
      const nextXp = Math.max(0, prev.xp + xpDelta);

      setState((curr) => ({
        ...curr,
        xp: Math.max(0, curr.xp + xpDelta),
        habits: curr.habits.map((h) => (h.id === habitId ? updatedHabit : h)),
      }));

      upsertSubDocInCloud('habits', habitId, serializeHabitFields(updatedHabit));
      const user = authUserRef.current;
      if (user && workspaceExistsRef.current) {
        runCloudOp(() => updateWorkspaceDoc(user.uid, { xp: nextXp }));
      }
    },
    [runCloudOp, upsertSubDocInCloud]
  );

  const addHabit = useCallback(
    (habit: Omit<HabitItem, 'id' | 'streak' | 'completedDates'>) => {
      const created: HabitItem = { ...habit, id: uid('hab'), streak: 0, completedDates: [] };
      setState((prev) => ({
        ...prev,
        habits: [...prev.habits, created],
      }));
      upsertSubDocInCloud('habits', created.id, serializeHabitFields(created));
    },
    [upsertSubDocInCloud]
  );

  const toggleWorkoutExercise = useCallback(
    (workoutId: string, exerciseId: string) => {
      const prev = stateRef.current;
      let xpDelta = 0;
      let touchedMuscle: MuscleGroupId | null = null;
      let becameDone = false;
      let updatedWorkout: WorkoutDay | null = null;

      const workouts = prev.workouts.map((w) => {
        if (w.id !== workoutId) return w;
        const nextW: WorkoutDay = {
          ...w,
          exercises: w.exercises.map((ex) => {
            if (ex.id !== exerciseId) return ex;
            becameDone = !ex.done;
            touchedMuscle = ex.muscle;
            xpDelta = becameDone ? 15 : -15;
            return { ...ex, done: becameDone };
          }),
        };
        updatedWorkout = nextW;
        return nextW;
      });

      if (!updatedWorkout) return;

      const trained = new Set(prev.trainedMusclesToday);
      if (touchedMuscle) {
        if (becameDone) {
          trained.add(touchedMuscle);
        } else {
          const stillHasDone = workouts.some((w) =>
            w.exercises.some((ex) => ex.muscle === touchedMuscle && ex.done)
          );
          if (!stillHasDone) trained.delete(touchedMuscle);
        }
      }

      const nextTrained = Array.from(trained);
      const nextXp = Math.max(0, prev.xp + xpDelta);

      setState((curr) => ({
        ...curr,
        xp: nextXp,
        workouts,
        trainedMusclesToday: nextTrained,
      }));

      upsertSubDocInCloud('workouts', workoutId, serializeWorkoutFields(updatedWorkout));
      const user = authUserRef.current;
      if (user && workspaceExistsRef.current) {
        runCloudOp(() =>
          updateWorkspaceDoc(user.uid, { xp: nextXp, trainedMusclesToday: nextTrained })
        );
      }
    },
    [runCloudOp, upsertSubDocInCloud]
  );

  // Zero-friction 1-tap muscle group logging ("Fiz peito hoje, acabou")
  const toggleMuscleToday = useCallback(
    (muscle: MuscleGroupId) => {
      const prev = stateRef.current;
      const has = prev.trainedMusclesToday.includes(muscle);
      const nextTrained = has
        ? prev.trainedMusclesToday.filter((m) => m !== muscle)
        : [...prev.trainedMusclesToday, muscle];
      const nextXp = Math.max(0, prev.xp + (has ? -20 : 20));

      setState((curr) => ({
        ...curr,
        xp: nextXp,
        trainedMusclesToday: nextTrained,
      }));

      const user = authUserRef.current;
      if (user && workspaceExistsRef.current) {
        runCloudOp(() =>
          updateWorkspaceDoc(user.uid, { xp: nextXp, trainedMusclesToday: nextTrained })
        );
      }
    },
    [runCloudOp]
  );

  // 1-tap complete entire workout split (or specific muscles) without ticking each exercise manually
  const completeWorkoutSplit = useCallback(
    (workoutId?: string, overrideMuscles?: MuscleGroupId[]) => {
      const prev = stateRef.current;
      const targetWorkout = workoutId
        ? prev.workouts.find((w) => w.id === workoutId)
        : prev.workouts[0];
      const musclesToMark =
        overrideMuscles && overrideMuscles.length > 0
          ? overrideMuscles
          : targetWorkout?.muscles ?? [];

      const trained = new Set(prev.trainedMusclesToday);
      let newlyMarked = 0;
      for (const m of musclesToMark) {
        if (!trained.has(m)) newlyMarked += 1;
        trained.add(m);
      }
      const nextTrained = Array.from(trained);
      const nextXp = prev.xp + Math.max(25, newlyMarked * 20);

      const updatedWorkout: WorkoutDay | null = targetWorkout
        ? {
            ...targetWorkout,
            exercises: targetWorkout.exercises.map((ex) =>
              musclesToMark.includes(ex.muscle) ? { ...ex, done: true } : ex
            ),
          }
        : null;

      const workouts = updatedWorkout
        ? prev.workouts.map((w) => (w.id === updatedWorkout.id ? updatedWorkout : w))
        : prev.workouts;

      setState((curr) => ({
        ...curr,
        xp: nextXp,
        workouts,
        trainedMusclesToday: nextTrained,
      }));

      if (updatedWorkout) {
        upsertSubDocInCloud('workouts', updatedWorkout.id, serializeWorkoutFields(updatedWorkout));
      }
      const user = authUserRef.current;
      if (user && workspaceExistsRef.current) {
        runCloudOp(() =>
          updateWorkspaceDoc(user.uid, { xp: nextXp, trainedMusclesToday: nextTrained })
        );
      }
    },
    [runCloudOp, upsertSubDocInCloud]
  );

  // One-off dated workout override (e.g., "manda ombro só pra este sábado" — never alters recurring schedule)
  const addWorkoutOverride = useCallback(
    (date: string, title: string, muscles: MuscleGroupId[], notes?: string) => {
      const created: WorkoutOverride = {
        id: uid('wko'),
        date,
        title: title.trim() || 'Treino Extra Pontual',
        muscles,
        done: false,
        notes,
      };
      const mirroredApt: AppointmentItem = {
        id: `apt-${created.id}`,
        title: `${created.title} (só nesta data)`,
        date,
        startTime: '10:00',
        category: 'Treino Extra',
        notes: notes || 'Extra pontual movido para este dia sem alterar sua grade semanal.',
      };
      setState((prev) => ({
        ...prev,
        workoutOverrides: [created, ...prev.workoutOverrides],
        appointments: [...prev.appointments, mirroredApt],
      }));
      upsertSubDocInCloud('appointments', mirroredApt.id, serializeAppointmentFields(mirroredApt));
      return created;
    },
    [upsertSubDocInCloud]
  );

  const toggleWorkoutOverride = useCallback(
    (overrideId: string) => {
      const prev = stateRef.current;
      const target = prev.workoutOverrides.find((o) => o.id === overrideId);
      if (!target) return;
      const nextDone = !target.done;
      const trained = new Set(prev.trainedMusclesToday);
      if (nextDone) {
        for (const m of target.muscles) trained.add(m);
      }
      const nextTrained = Array.from(trained);
      const nextXp = Math.max(0, prev.xp + (nextDone ? 25 : -25));

      setState((curr) => ({
        ...curr,
        xp: nextXp,
        trainedMusclesToday: nextTrained,
        workoutOverrides: curr.workoutOverrides.map((o) =>
          o.id === overrideId ? { ...o, done: nextDone } : o
        ),
      }));

      const user = authUserRef.current;
      if (user && workspaceExistsRef.current) {
        runCloudOp(() =>
          updateWorkspaceDoc(user.uid, { xp: nextXp, trainedMusclesToday: nextTrained })
        );
      }
    },
    [runCloudOp]
  );

  const deleteWorkoutOverride = useCallback(
    (overrideId: string) => {
      setState((prev) => ({
        ...prev,
        workoutOverrides: prev.workoutOverrides.filter((o) => o.id !== overrideId),
        appointments: prev.appointments.filter((a) => a.id !== `apt-${overrideId}`),
      }));
      removeSubDocInCloud('appointments', `apt-${overrideId}`);
    },
    [removeSubDocInCloud]
  );

  // CRM & Sheets
  const addCrmLead = useCallback(
    (lead: Omit<CrmLead, 'id'>) => {
      const created: CrmLead = { ...lead, id: uid('lead') };
      setState((prev) => ({
        ...prev,
        crmLeads: [created, ...prev.crmLeads],
      }));
      upsertSubDocInCloud('crmLeads', created.id, serializeCrmLeadFields(created));
    },
    [upsertSubDocInCloud]
  );

  const updateCrmLeadStage = useCallback(
    (leadId: string, stage: CrmLead['stage']) => {
      const prev = stateRef.current;
      const target = prev.crmLeads.find((l) => l.id === leadId);
      if (!target) return;
      const bonusXp = target.stage !== 'closed' && stage === 'closed' ? 50 : 0;
      const nextXp = prev.xp + bonusXp;
      const updatedLead: CrmLead = { ...target, stage };

      setState((curr) => ({
        ...curr,
        xp: curr.xp + bonusXp,
        crmLeads: curr.crmLeads.map((l) => (l.id === leadId ? updatedLead : l)),
      }));

      upsertSubDocInCloud('crmLeads', leadId, serializeCrmLeadFields(updatedLead));
      const user = authUserRef.current;
      if (user && workspaceExistsRef.current && bonusXp > 0) {
        runCloudOp(() => updateWorkspaceDoc(user.uid, { xp: nextXp }));
      }
    },
    [runCloudOp, upsertSubDocInCloud]
  );

  const importCrmLeads = useCallback(
    (leads: Array<Omit<CrmLead, 'id'>>, sourceUrl?: string) => {
      const prev = stateRef.current;
      const existingNames = new Set(
        prev.crmLeads.map((l) => `${l.name.toLowerCase()}|${l.company.toLowerCase()}`)
      );
      const fresh: CrmLead[] = leads
        .filter((l) => !existingNames.has(`${l.name.toLowerCase()}|${l.company.toLowerCase()}`))
        .slice(0, 30)
        .map((l) => ({ ...l, id: uid('lead') }));

      setState((curr) => ({
        ...curr,
        sheetsCsvUrl: sourceUrl ?? curr.sheetsCsvUrl,
        crmLeads: [...fresh, ...curr.crmLeads],
      }));

      for (const lead of fresh) {
        upsertSubDocInCloud('crmLeads', lead.id, serializeCrmLeadFields(lead));
      }
      const user = authUserRef.current;
      if (user && workspaceExistsRef.current && sourceUrl) {
        runCloudOp(() => updateWorkspaceDoc(user.uid, { sheetsCsvUrl: sourceUrl }));
      }
    },
    [runCloudOp, upsertSubDocInCloud]
  );

  const updateCrmLead = useCallback(
    (leadId: string, patch: Partial<CrmLead>) => {
      const prev = stateRef.current;
      const target = prev.crmLeads.find((l) => l.id === leadId);
      if (!target) return;
      const updatedLead: CrmLead = { ...target, ...patch, id: target.id };
      setState((curr) => ({
        ...curr,
        crmLeads: curr.crmLeads.map((l) => (l.id === leadId ? updatedLead : l)),
      }));
      upsertSubDocInCloud('crmLeads', leadId, serializeCrmLeadFields(updatedLead));
    },
    [upsertSubDocInCloud]
  );

  const syncCrmLeadsFromSheets = useCallback(
    (incoming: Array<Omit<CrmLead, 'id'>>, sourceUrl?: string) => {
      const prev = stateRef.current;
      const makeKey = (company: string, name: string) =>
        `${company.trim().toLowerCase()}|${name.trim().toLowerCase()}`;

      const existingMap = new Map<string, CrmLead>();
      for (const lead of prev.crmLeads) {
        existingMap.set(makeKey(lead.company, lead.name), lead);
      }

      const toUpsertInCloud: CrmLead[] = [];
      const updatedMap = new Map<string, CrmLead>();
      const newlyCreated: CrmLead[] = [];

      for (const item of incoming.slice(0, 100)) {
        const key = makeKey(item.company, item.name);
        const existing = existingMap.get(key);
        if (existing) {
          const merged: CrmLead = {
            ...existing,
            ...item,
            id: existing.id,
          };
          updatedMap.set(existing.id, merged);
          toUpsertInCloud.push(merged);
        } else {
          const created: CrmLead = { ...item, id: uid('lead') };
          newlyCreated.push(created);
          toUpsertInCloud.push(created);
        }
      }

      const syncedIso = new Date().toISOString();
      setState((curr) => ({
        ...curr,
        sheetsCsvUrl: sourceUrl ?? curr.sheetsCsvUrl,
        lastSheetsSyncAt: syncedIso,
        crmLeads: [
          ...newlyCreated,
          ...curr.crmLeads.map((l) => updatedMap.get(l.id) ?? l),
        ],
      }));

      for (const lead of toUpsertInCloud) {
        upsertSubDocInCloud('crmLeads', lead.id, serializeCrmLeadFields(lead));
      }
      const user = authUserRef.current;
      if (user && workspaceExistsRef.current && sourceUrl) {
        runCloudOp(() => updateWorkspaceDoc(user.uid, { sheetsCsvUrl: sourceUrl }));
      }
      return { added: newlyCreated.length, updated: updatedMap.size };
    },
    [runCloudOp, upsertSubDocInCloud]
  );

  // Modules & Quotes
  const toggleBuiltInModule = useCallback(
    (moduleId: BuiltInModuleId) => {
      const prev = stateRef.current;
      const nextModules = {
        ...prev.enabledModules,
        [moduleId]: !prev.enabledModules[moduleId],
      };
      setState((curr) => ({
        ...curr,
        enabledModules: nextModules,
        dashboardBlueprint: buildLocalBlueprint(
          { ...curr, enabledModules: nextModules },
          'auto'
        ),
      }));
      const user = authUserRef.current;
      if (user && workspaceExistsRef.current) {
        runCloudOp(() => updateWorkspaceDoc(user.uid, { enabledModules: nextModules }));
      }
    },
    [runCloudOp]
  );

  const addCustomModule = useCallback(
    (name: string, description: string, accent: CustomModule['accent']) => {
      const created: CustomModule = {
        id: uid('mod'),
        name: name.trim(),
        description: description.trim(),
        accent,
        items: [],
      };
      setState((prev) => ({
        ...prev,
        customModules: [...prev.customModules, created],
      }));
      upsertSubDocInCloud('customModules', created.id, serializeCustomModuleFields(created));
      return created;
    },
    [upsertSubDocInCloud]
  );

  const addCustomModuleItem = useCallback(
    (moduleId: string, title: string, meta: string) => {
      const target = stateRef.current.customModules.find((m) => m.id === moduleId);
      if (!target) return;
      const updatedMod: CustomModule = {
        ...target,
        items: [{ id: uid('ci'), title, meta, done: false }, ...target.items],
      };
      setState((prev) => ({
        ...prev,
        customModules: prev.customModules.map((m) => (m.id === moduleId ? updatedMod : m)),
      }));
      upsertSubDocInCloud('customModules', moduleId, serializeCustomModuleFields(updatedMod));
    },
    [upsertSubDocInCloud]
  );

  const toggleCustomModuleItem = useCallback(
    (moduleId: string, itemId: string) => {
      const target = stateRef.current.customModules.find((m) => m.id === moduleId);
      if (!target) return;
      const updatedMod: CustomModule = {
        ...target,
        items: target.items.map((it) => (it.id === itemId ? { ...it, done: !it.done } : it)),
      };
      setState((prev) => ({
        ...prev,
        customModules: prev.customModules.map((m) => (m.id === moduleId ? updatedMod : m)),
      }));
      upsertSubDocInCloud('customModules', moduleId, serializeCustomModuleFields(updatedMod));
    },
    [upsertSubDocInCloud]
  );

  const deleteCustomModule = useCallback(
    (moduleId: string) => {
      setState((prev) => ({
        ...prev,
        customModules: prev.customModules.filter((m) => m.id !== moduleId),
      }));
      removeSubDocInCloud('customModules', moduleId);
    },
    [removeSubDocInCloud]
  );

  const cycleQuote = useCallback(() => {
    const prev = stateRef.current;
    const nextIdx = prev.quotes.length ? (prev.activeQuoteIndex + 1) % prev.quotes.length : 0;
    setState((curr) => ({
      ...curr,
      activeQuoteIndex: nextIdx,
    }));
    const user = authUserRef.current;
    if (user && workspaceExistsRef.current) {
      runCloudOp(() => updateWorkspaceDoc(user.uid, { activeQuoteIndex: nextIdx }));
    }
  }, [runCloudOp]);

  const addQuote = useCallback(
    (text: string, author?: string) => {
      const created: QuoteItem = {
        id: uid('q'),
        text: text.trim(),
        author: author?.trim() || undefined,
      };
      setState((prev) => ({
        ...prev,
        quotes: [created, ...prev.quotes],
        activeQuoteIndex: 0,
      }));
      upsertSubDocInCloud('quotes', created.id, serializeQuoteFields(created));
    },
    [upsertSubDocInCloud]
  );

  const deleteQuote = useCallback(
    (id: string) => {
      setState((prev) => ({
        ...prev,
        quotes: prev.quotes.filter((q) => q.id !== id),
        activeQuoteIndex: 0,
      }));
      removeSubDocInCloud('quotes', id);
    },
    [removeSubDocInCloud]
  );

  // Agent Chat & Applying Approved Proposals
  const appendAgentMessage = useCallback((msg: AgentMessage) => {
    setState((prev) => ({
      ...prev,
      agentMessages: [...prev.agentMessages, msg],
    }));
  }, []);

  const applyProposal = useCallback(
    (messageId: string, proposalId: string) => {
      const prev = stateRef.current;
      const msg = prev.agentMessages.find((m) => m.id === messageId);
      const proposal = msg?.proposals?.find((p) => p.id === proposalId);
      if (!proposal || proposal.applied) return;

      const today = getTodayIso(0);
      const next: KairoState = { ...prev };

      if (proposal.kind === 'create_task') {
        let projectId: string | undefined;
        if (proposal.projectName) {
          const found = prev.projects.find(
            (p) => p.name.toLowerCase() === proposal.projectName?.toLowerCase()
          );
          if (found) {
            projectId = found.id;
          } else {
            const createdProj: ProjectItem = {
              id: uid('proj'),
              name: proposal.projectName,
              description: 'Criado automaticamente pelo Agente NOTYR.',
              status: 'active',
              accent: 'sky',
            };
            next.projects = [...prev.projects, createdProj];
            projectId = createdProj.id;
            upsertSubDocInCloud('projects', createdProj.id, serializeProjectFields(createdProj));
          }
        }
        const newTask: TaskItem = {
          id: uid('task'),
          title: proposal.title,
          simplifiedSummary: proposal.description,
          originalContext: proposal.originalContext || 'Gerado pelo Agente NOTYR',
          status: 'todo',
          priority: proposal.priority ?? 'medium',
          dueDate: proposal.dueDate || today,
          projectId,
          subtasks: (proposal.subtasks ?? []).map((st) => ({
            id: uid('st'),
            title: st,
            done: false,
          })),
          createdAt: today,
        };
        next.tasks = [newTask, ...prev.tasks];
        upsertSubDocInCloud('tasks', newTask.id, serializeTaskFields(newTask));
      } else if (proposal.kind === 'create_event') {
        const venue = proposal.venueName || proposal.title;
        const city = proposal.cityUf || 'São Paulo, SP';
        const addr = proposal.address || venue;
        const mapsQuery = encodeURIComponent(`${venue} ${addr} ${city}`);
        const validCats: EventItem['category'][] = [
          'Show',
          'Bar',
          'Tech',
          'Corrida',
          'Viagem',
          'Social',
        ];
        const cat = validCats.includes(proposal.category as EventItem['category'])
          ? (proposal.category as EventItem['category'])
          : 'Social';
        const newEvent: EventItem = {
          id: uid('evt'),
          title: proposal.title,
          category: cat,
          date: proposal.dueDate || getTodayIso(5),
          time: proposal.time || '19:00',
          venueName: venue,
          address: addr,
          cityUf: city,
          mapsUrl: `https://www.google.com/maps/search/?api=1&query=${mapsQuery}`,
          estimatedCost: Number(proposal.estimatedCost ?? 0),
          monochromeCover: true,
          ambientHex: cat === 'Viagem' ? '#F59E0B' : cat === 'Tech' ? '#38BDF8' : '#A78BFA',
          description: proposal.description || 'Evento organizado pelo Agente NOTYR.',
          prepChecklist: (proposal.subtasks ?? []).map((st) => ({
            id: uid('ep'),
            title: st,
            done: false,
          })),
        };
        next.events = [newEvent, ...prev.events];
        upsertSubDocInCloud('events', newEvent.id, serializeEventFields(newEvent));
      } else if (proposal.kind === 'create_appointment') {
        const newApt: AppointmentItem = {
          id: uid('apt'),
          title: proposal.title,
          date: proposal.dueDate || today,
          startTime: proposal.time || '10:00',
          location: proposal.venueName || proposal.address,
          category: proposal.category || 'Agenda',
          notes: proposal.description,
        };
        next.appointments = [...prev.appointments, newApt];
        upsertSubDocInCloud('appointments', newApt.id, serializeAppointmentFields(newApt));
      } else if (proposal.kind === 'create_transaction') {
        const amount = Math.abs(Number(proposal.amount ?? proposal.estimatedCost ?? 0));
        const txType = proposal.transactionType ?? 'expense';
        const txDate = proposal.dueDate || today;
        const txStatus = proposal.transactionStatus ?? 'paid';
        const newTx: TransactionItem = {
          id: uid('tx'),
          title: proposal.title,
          type: txType,
          amount,
          category: proposal.category || 'Geral',
          date: txDate,
          source: proposal.transactionSource ?? 'direct',
          status: txStatus,
        };
        const cutoff = prev.declaredBalanceAt || today;
        const affectsBalance = txStatus === 'paid' && txDate >= cutoff;
        next.transactions = [newTx, ...prev.transactions];
        if (affectsBalance) {
          next.declaredBalance = Number(
            (prev.declaredBalance + (txType === 'income' ? amount : -amount)).toFixed(2)
          );
        }
        upsertSubDocInCloud('transactions', newTx.id, serializeTransactionFields(newTx));
      } else if (proposal.kind === 'update_transaction') {
        const target =
          (proposal.targetId && prev.transactions.find((t) => t.id === proposal.targetId)) ||
          prev.transactions.find((t) =>
            t.title.toLowerCase().includes(proposal.title.toLowerCase())
          );
        if (target) {
          const updatedTx: TransactionItem = {
            ...target,
            title: proposal.title || target.title,
            amount:
              proposal.amount !== undefined
                ? Math.abs(Number(proposal.amount))
                : target.amount,
            category: proposal.category || target.category,
            date: proposal.dueDate || target.date,
            status: proposal.transactionStatus || target.status,
            source: proposal.transactionSource || target.source,
            type: proposal.transactionType || target.type,
          };
          const cutoff = prev.declaredBalanceAt || today;
          const oldImpact =
            target.status === 'paid' && target.date >= cutoff
              ? target.type === 'income'
                ? target.amount
                : -target.amount
              : 0;
          const newImpact =
            updatedTx.status === 'paid' && updatedTx.date >= cutoff
              ? updatedTx.type === 'income'
                ? updatedTx.amount
                : -updatedTx.amount
              : 0;
          next.declaredBalance = Number((prev.declaredBalance + (newImpact - oldImpact)).toFixed(2));
          next.transactions = prev.transactions.map((t) => (t.id === target.id ? updatedTx : t));
          upsertSubDocInCloud('transactions', target.id, serializeTransactionFields(updatedTx));
        }
      } else if (proposal.kind === 'adjust_balance') {
        const targetBal = Number(proposal.amount ?? prev.declaredBalance);
        const diff = Number((targetBal - prev.declaredBalance).toFixed(2));
        if (Math.abs(diff) >= 0.01) {
          const reconTx: TransactionItem = {
            id: uid('tx'),
            title: proposal.title || 'Ajuste de saldo (reconciliação)',
            type: diff >= 0 ? 'income' : 'expense',
            amount: Math.abs(diff),
            category: 'Reconciliação',
            date: today,
            source: 'direct',
            status: 'paid',
          };
          next.declaredBalance = Number(targetBal.toFixed(2));
          next.transactions = [reconTx, ...prev.transactions];
          upsertSubDocInCloud('transactions', reconTx.id, serializeTransactionFields(reconTx));
        }
      } else if (proposal.kind === 'update_lead_stage') {
        const target =
          (proposal.targetId && prev.crmLeads.find((l) => l.id === proposal.targetId)) ||
          prev.crmLeads.find(
            (l) =>
              l.name.toLowerCase().includes(proposal.title.toLowerCase()) ||
              l.company.toLowerCase().includes(proposal.title.toLowerCase())
          );
        if (target && proposal.leadStatus) {
          const updatedLead: CrmLead = {
            ...target,
            stage: proposal.leadStatus,
            nextFollowUp: proposal.dueDate || target.nextFollowUp,
            notes: proposal.leadNotes || proposal.description || target.notes,
          };
          next.crmLeads = prev.crmLeads.map((l) => (l.id === target.id ? updatedLead : l));
          if (target.stage !== 'closed' && proposal.leadStatus === 'closed') {
            next.xp = prev.xp + 50;
          }
          upsertSubDocInCloud('crmLeads', target.id, serializeCrmLeadFields(updatedLead));
        }
      } else if (proposal.kind === 'create_habit') {
        const newHabit: HabitItem = {
          id: uid('hab'),
          title: proposal.title,
          category: proposal.category || 'Rotina',
          xpReward: Number(proposal.xpReward ?? 30),
          streak: 0,
          completedDates: [],
        };
        next.habits = [...prev.habits, newHabit];
        upsertSubDocInCloud('habits', newHabit.id, serializeHabitFields(newHabit));
      } else if (proposal.kind === 'create_lead') {
        const newLead: CrmLead = {
          id: uid('lead'),
          name: proposal.title,
          company: proposal.leadCompany || proposal.title,
          contact: proposal.leadContact || 'A definir',
          stage: proposal.leadStatus || 'new',
          valueEstimate: Number(proposal.amount ?? proposal.estimatedCost ?? 1500),
          nextFollowUp: proposal.dueDate || today,
          notes: proposal.leadNotes || proposal.description || '',
        };
        next.crmLeads = [newLead, ...prev.crmLeads];
        upsertSubDocInCloud('crmLeads', newLead.id, serializeCrmLeadFields(newLead));
      } else if (proposal.kind === 'create_project') {
        const newProj: ProjectItem = {
          id: uid('proj'),
          name: proposal.title,
          description: proposal.description || 'Novo projeto criado pelo agente.',
          status: 'active',
          deadline: proposal.dueDate,
          accent: 'sky',
        };
        next.projects = [...prev.projects, newProj];
        upsertSubDocInCloud('projects', newProj.id, serializeProjectFields(newProj));
      } else if (proposal.kind === 'complete_task') {
        const target =
          (proposal.targetId && prev.tasks.find((t) => t.id === proposal.targetId)) ||
          prev.tasks.find((t) => t.title.toLowerCase().includes(proposal.title.toLowerCase()));
        if (target) {
          const updated: TaskItem = { ...target, status: 'done' };
          next.tasks = prev.tasks.map((t) => (t.id === target.id ? updated : t));
          next.xp = prev.xp + 20;
          upsertSubDocInCloud('tasks', target.id, serializeTaskFields(updated));
        }
      } else if (proposal.kind === 'reschedule_task') {
        const target =
          (proposal.targetId && prev.tasks.find((t) => t.id === proposal.targetId)) ||
          prev.tasks.find((t) => t.title.toLowerCase().includes(proposal.title.toLowerCase()));
        if (target && proposal.dueDate) {
          const updated: TaskItem = { ...target, dueDate: proposal.dueDate };
          next.tasks = prev.tasks.map((t) => (t.id === target.id ? updated : t));
          upsertSubDocInCloud('tasks', target.id, serializeTaskFields(updated));
        }
      } else if (proposal.kind === 'reschedule_appointment') {
        const target =
          (proposal.targetId && prev.appointments.find((a) => a.id === proposal.targetId)) ||
          prev.appointments.find((a) =>
            a.title.toLowerCase().includes(proposal.title.toLowerCase())
          );
        if (target && proposal.dueDate) {
          const updated: AppointmentItem = {
            ...target,
            date: proposal.dueDate,
            startTime: proposal.time || target.startTime,
          };
          next.appointments = prev.appointments.map((a) => (a.id === target.id ? updated : a));
          upsertSubDocInCloud('appointments', target.id, serializeAppointmentFields(updated));
        }
      } else if (proposal.kind === 'complete_workout') {
        const targetWorkout =
          (proposal.targetId && prev.workouts.find((w) => w.id === proposal.targetId)) ||
          prev.workouts[0];
        const muscles =
          proposal.muscles && proposal.muscles.length > 0
            ? proposal.muscles
            : targetWorkout?.muscles ?? ['chest'];
        const trained = new Set(prev.trainedMusclesToday);
        for (const m of muscles) trained.add(m);
        next.trainedMusclesToday = Array.from(trained);
        next.xp = prev.xp + 30;
        if (targetWorkout) {
          const updatedWorkout: WorkoutDay = {
            ...targetWorkout,
            exercises: targetWorkout.exercises.map((ex) =>
              muscles.includes(ex.muscle) ? { ...ex, done: true } : ex
            ),
          };
          next.workouts = prev.workouts.map((w) =>
            w.id === targetWorkout.id ? updatedWorkout : w
          );
          upsertSubDocInCloud('workouts', targetWorkout.id, serializeWorkoutFields(updatedWorkout));
        }
      } else if (proposal.kind === 'defer_workout_muscle') {
        const targetDate = proposal.dueDate || getTodayIso(1);
        const muscles =
          proposal.muscles && proposal.muscles.length > 0 ? proposal.muscles : ['shoulders' as MuscleGroupId];
        const overrideItem: WorkoutOverride = {
          id: uid('wko'),
          date: targetDate,
          title: proposal.title || 'Treino Extra Pontual',
          muscles,
          done: false,
          notes:
            proposal.description ||
            'Movido apenas para esta data específica sem alterar sua rotina fixa.',
        };
        const mirroredApt: AppointmentItem = {
          id: `apt-${overrideItem.id}`,
          title: `${overrideItem.title} (só nesta data)`,
          date: targetDate,
          startTime: proposal.time || '10:00',
          category: 'Treino Extra',
          notes: overrideItem.notes,
        };
        next.workoutOverrides = [overrideItem, ...prev.workoutOverrides];
        next.appointments = [...prev.appointments, mirroredApt];
        upsertSubDocInCloud('appointments', mirroredApt.id, serializeAppointmentFields(mirroredApt));
      }

      next.agentMessages = prev.agentMessages.map((m) =>
        m.id === messageId
          ? {
              ...m,
              proposals: m.proposals?.map((p) =>
                p.id === proposalId ? { ...p, applied: true } : p
              ),
            }
          : m
      );
      next.xp = Math.max(next.xp, prev.xp + 10);
      setState(next);

      const user = authUserRef.current;
      if (user && workspaceExistsRef.current) {
        runCloudOp(() =>
          updateWorkspaceDoc(user.uid, {
            xp: next.xp,
            declaredBalance: next.declaredBalance,
            trainedMusclesToday: next.trainedMusclesToday,
          })
        );
      }
    },
    [runCloudOp, upsertSubDocInCloud]
  );

  const dismissProposal = useCallback((messageId: string, proposalId: string) => {
    setState((prev) => ({
      ...prev,
      agentMessages: prev.agentMessages.map((m) =>
        m.id === messageId
          ? {
              ...m,
              proposals: m.proposals?.map((p) =>
                p.id === proposalId ? { ...p, dismissed: true } : p
              ),
            }
          : m
      ),
    }));
  }, []);

  const clearAgentHistory = useCallback(() => {
    setState((prev) => ({
      ...prev,
      agentMessages: [prev.agentMessages[0]].filter(Boolean),
    }));
  }, []);

  const exportBackupJson = useCallback(() => {
    return JSON.stringify(
      {
        formatVersion: 6,
        appVersion: 'NOTYR-1.0',
        exportedAt: new Date().toISOString(),
        data: state,
      },
      null,
      2
    );
  }, [state]);

  const importBackupJson = useCallback((raw: string): { ok: boolean; message: string } => {
    try {
      const parsed = JSON.parse(raw) as { data?: Partial<KairoState>; tasks?: unknown[] };
      if (parsed.data && typeof parsed.data === 'object') {
        setState((prev) => ({ ...prev, ...parsed.data }));
        return { ok: true, message: 'Backup NOTYR restaurado com sucesso.' };
      }
      return {
        ok: false,
        message: 'Formato JSON válido, mas sem payload NOTYR reconhecido.',
      };
    } catch {
      return { ok: false, message: 'JSON malformado. Verifique o arquivo.' };
    }
  }, []);

  const resetDemoData = useCallback(() => {
    setState(createInitialKairoState());
  }, []);

  return {
    state,
    authUser,
    authReady,
    authLoading,
    authMessage,
    cloudSeeded,
    cloudMigrating,
    historyExpanded,
    loadOlderHistory,
    signInWithGoogleAccount,
    signOutAccount,
    syncLocalToCloud,
    setAppName,
    setWordmarkStyle,
    setUserProfile,
    setDashboardBlueprint,
    applyLocalDensityMode,
    addTask,
    updateTaskStatus,
    toggleTaskSubtask,
    updateTask,
    deleteTask,
    addProject,
    toggleGoalMilestone,
    addAppointment,
    deleteAppointment,
    rescheduleAppointment,
    addEvent,
    updateEvent,
    toggleEventChecklist,
    deleteEvent,
    addTransaction,
    toggleTransactionPaid,
    updateTransaction,
    reconcileBalance,
    setInitialBalance,
    markSheetsSynced,
    toggleHabitToday,
    addHabit,
    toggleWorkoutExercise,
    toggleMuscleToday,
    completeWorkoutSplit,
    addWorkoutOverride,
    toggleWorkoutOverride,
    deleteWorkoutOverride,
    addCrmLead,
    updateCrmLead,
    updateCrmLeadStage,
    importCrmLeads,
    syncCrmLeadsFromSheets,
    toggleBuiltInModule,
    addCustomModule,
    addCustomModuleItem,
    toggleCustomModuleItem,
    deleteCustomModule,
    cycleQuote,
    addQuote,
    deleteQuote,
    appendAgentMessage,
    applyProposal,
    dismissProposal,
    clearAgentHistory,
    exportBackupJson,
    importBackupJson,
    resetDemoData,
  };
}

export type KairoStore = ReturnType<typeof useKairoStore>;
