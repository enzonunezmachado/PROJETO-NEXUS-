import {
  collection,
  deleteDoc,
  doc,
  limit,
  onSnapshot,
  query,
  serverTimestamp,
  setDoc,
  updateDoc,
  where,
  writeBatch,
  type Unsubscribe,
} from 'firebase/firestore';
import { db, handleFirestoreError, OperationType } from '../firebase';
import type {
  AppointmentItem,
  BuiltInModuleId,
  CrmLead,
  CustomModule,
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
} from '../types/kairo';

export type KairoSubcollection =
  | 'tasks'
  | 'projects'
  | 'goals'
  | 'appointments'
  | 'events'
  | 'transactions'
  | 'habits'
  | 'workouts'
  | 'crmLeads'
  | 'customModules'
  | 'quotes';

export interface WorkspaceCloudDoc {
  ownerId: string;
  appName: string;
  userName: string;
  userProfile: string;
  xp: number;
  declaredBalance: number;
  sheetsCsvUrl: string;
  enabledModules: Record<BuiltInModuleId, boolean>;
  activeQuoteIndex: number;
  trainedMusclesToday: MuscleGroupId[];
  seeded: boolean;
}

const VALID_DOC_ID = /^[a-zA-Z0-9_-]{1,128}$/;

export function sanitizeDocId(raw: string, prefix = 'doc'): string {
  const cleaned = raw.replace(/[^a-zA-Z0-9_-]/g, '').slice(0, 120);
  if (cleaned && VALID_DOC_ID.test(cleaned)) return cleaned;
  return `${prefix}-${Date.now().toString(36)}-${Math.random().toString(36).slice(2, 6)}`;
}

function clampStr(val: string | undefined | null, maxLen: number, fallback = ''): string {
  const str = (val ?? fallback).trim();
  return str.length > maxLen ? str.slice(0, maxLen) : str;
}

function clampNonEmptyStr(val: string | undefined | null, maxLen: number, fallback: string): string {
  const str = clampStr(val, maxLen);
  return str.length > 0 ? str : fallback.slice(0, maxLen);
}

function clampNum(val: number | undefined | null, min: number, max: number, fallback = 0): number {
  const n = typeof val === 'number' && Number.isFinite(val) ? val : fallback;
  return Math.min(max, Math.max(min, n));
}

function sanitizeOptionalUrl(val: string | undefined | null, maxLen = 500): string {
  const str = clampStr(val, maxLen);
  if (!str) return '';
  if (str.startsWith('https://') || str.startsWith('/')) return str;
  return '';
}

function sanitizeEnabledModules(
  m: Partial<Record<BuiltInModuleId, boolean>> | undefined
): Record<BuiltInModuleId, boolean> {
  return {
    tasks: m?.tasks !== false,
    agenda: m?.agenda !== false,
    events: m?.events !== false,
    finance: m?.finance !== false,
    workout: m?.workout !== false,
    habits: m?.habits !== false,
    crm: m?.crm !== false,
  };
}

// ============================================================================
// Serializers matching firestore.rules + firebase-blueprint.json verbatim
// ============================================================================

export function serializeWorkspaceFields(
  state: Pick<
    KairoState,
    | 'appName'
    | 'userName'
    | 'userProfile'
    | 'xp'
    | 'declaredBalance'
    | 'sheetsCsvUrl'
    | 'enabledModules'
    | 'activeQuoteIndex'
    | 'trainedMusclesToday'
  >,
  seeded: boolean
) {
  return {
    appName: clampNonEmptyStr(state.appName, 40, 'NOTYR'),
    userName: clampNonEmptyStr(state.userName, 80, 'Usuário'),
    userProfile: clampStr(state.userProfile, 2000),
    xp: clampNum(state.xp, 0, 10000000, 0),
    declaredBalance: clampNum(state.declaredBalance, -100000000, 100000000, 0),
    sheetsCsvUrl: sanitizeOptionalUrl(state.sheetsCsvUrl, 500),
    enabledModules: sanitizeEnabledModules(state.enabledModules),
    activeQuoteIndex: clampNum(state.activeQuoteIndex, 0, 1000, 0),
    trainedMusclesToday: (state.trainedMusclesToday ?? []).slice(0, 12),
    seeded: Boolean(seeded),
  };
}

export function serializeTaskFields(t: TaskItem) {
  const validStatus: TaskItem['status'][] = ['todo', 'in_progress', 'done'];
  const validPriority: TaskItem['priority'][] = ['low', 'medium', 'high', 'urgent'];
  return {
    title: clampNonEmptyStr(t.title, 200, 'Tarefa'),
    simplifiedSummary: clampStr(t.simplifiedSummary, 2000),
    originalContext: clampStr(t.originalContext, 4000),
    status: validStatus.includes(t.status) ? t.status : 'todo',
    priority: validPriority.includes(t.priority) ? t.priority : 'medium',
    dueDate: clampStr(t.dueDate, 20),
    projectId: clampStr(t.projectId, 128),
    estimatedMinutes: clampNum(t.estimatedMinutes, 0, 10000, 0),
    subtasks: (t.subtasks ?? []).slice(0, 40).map((s) => ({
      id: clampNonEmptyStr(s.id, 64, 'st'),
      title: clampNonEmptyStr(s.title, 160, 'Etapa'),
      done: Boolean(s.done),
    })),
    createdDate: clampStr(t.createdAt, 20),
  };
}

export function serializeProjectFields(p: ProjectItem) {
  const validStatus: ProjectItem['status'][] = ['active', 'paused', 'completed'];
  const validAccent: ProjectItem['accent'][] = ['sky', 'emerald', 'amber', 'violet', 'silver'];
  return {
    name: clampNonEmptyStr(p.name, 100, 'Projeto'),
    description: clampStr(p.description, 1000),
    status: validStatus.includes(p.status) ? p.status : 'active',
    deadline: clampStr(p.deadline, 20),
    accent: validAccent.includes(p.accent) ? p.accent : 'sky',
  };
}

export function serializeGoalFields(g: PersonalGoal) {
  return {
    title: clampNonEmptyStr(g.title, 200, 'Objetivo'),
    horizon: clampNonEmptyStr(g.horizon, 80, 'Ano atual'),
    progress: clampNum(g.progress, 0, 100, 0),
    milestones: (g.milestones ?? []).slice(0, 30).map((m) => ({
      id: clampNonEmptyStr(m.id, 64, 'ms'),
      title: clampNonEmptyStr(m.title, 160, 'Marco'),
      done: Boolean(m.done),
    })),
  };
}

export function serializeAppointmentFields(a: AppointmentItem) {
  return {
    title: clampNonEmptyStr(a.title, 200, 'Compromisso'),
    date: clampNonEmptyStr(a.date, 20, new Date().toISOString().slice(0, 10)),
    startTime: clampNonEmptyStr(a.startTime, 10, '09:00'),
    endTime: clampStr(a.endTime, 10),
    location: clampStr(a.location, 200),
    category: clampNonEmptyStr(a.category, 60, 'Agenda'),
    notes: clampStr(a.notes, 1500),
  };
}

export function serializeEventFields(e: EventItem) {
  const validCats: EventItem['category'][] = ['Show', 'Bar', 'Tech', 'Corrida', 'Viagem', 'Social'];
  return {
    title: clampNonEmptyStr(e.title, 200, 'Evento'),
    category: validCats.includes(e.category) ? e.category : 'Social',
    date: clampNonEmptyStr(e.date, 20, new Date().toISOString().slice(0, 10)),
    time: clampStr(e.time, 10),
    venueName: clampNonEmptyStr(e.venueName, 200, 'Local'),
    address: clampStr(e.address, 300),
    cityUf: clampStr(e.cityUf, 100),
    mapsUrl: sanitizeOptionalUrl(e.mapsUrl, 500),
    ticketUrl: sanitizeOptionalUrl(e.ticketUrl, 500),
    estimatedCost: clampNum(e.estimatedCost, 0, 10000000, 0),
    coverUrl: sanitizeOptionalUrl(e.coverUrl, 500),
    monochromeCover: Boolean(e.monochromeCover),
    ambientHex: clampNonEmptyStr(e.ambientHex, 16, '#38BDF8'),
    description: clampStr(e.description, 2000),
    prepChecklist: (e.prepChecklist ?? []).slice(0, 40).map((p) => ({
      id: clampNonEmptyStr(p.id, 64, 'ep'),
      title: clampNonEmptyStr(p.title, 160, 'Item'),
      done: Boolean(p.done),
    })),
  };
}

export function serializeTransactionFields(tx: TransactionItem) {
  const validTypes: TransactionItem['type'][] = ['income', 'expense'];
  const validSources: TransactionItem['source'][] = ['card', 'fixed', 'installment', 'direct'];
  const validStatuses: TransactionItem['status'][] = ['paid', 'pending'];
  return {
    title: clampNonEmptyStr(tx.title, 200, 'Lançamento'),
    type: validTypes.includes(tx.type) ? tx.type : 'expense',
    amount: clampNum(Math.abs(tx.amount), 0, 100000000, 0),
    category: clampNonEmptyStr(tx.category, 80, 'Geral'),
    date: clampNonEmptyStr(tx.date, 20, new Date().toISOString().slice(0, 10)),
    source: validSources.includes(tx.source) ? tx.source : 'direct',
    status: validStatuses.includes(tx.status) ? tx.status : 'paid',
  };
}

export function serializeHabitFields(h: HabitItem) {
  return {
    title: clampNonEmptyStr(h.title, 160, 'Hábito'),
    category: clampNonEmptyStr(h.category, 60, 'Rotina'),
    xpReward: clampNum(h.xpReward, 0, 500, 20),
    streak: clampNum(h.streak, 0, 10000, 0),
    completedDates: (h.completedDates ?? []).slice(-366),
  };
}

export function serializeWorkoutFields(w: WorkoutDay) {
  return {
    code: clampNonEmptyStr(w.code, 16, 'A'),
    weekday: clampNonEmptyStr(w.weekday, 40, 'Segunda'),
    title: clampNonEmptyStr(w.title, 160, 'Treino'),
    focusLabel: clampNonEmptyStr(w.focusLabel, 160, 'Foco'),
    muscles: (w.muscles ?? []).slice(0, 12),
    exercises: (w.exercises ?? []).slice(0, 30).map((ex) => ({
      id: clampNonEmptyStr(ex.id, 64, 'ex'),
      name: clampNonEmptyStr(ex.name, 160, 'Exercício'),
      sets: clampNonEmptyStr(ex.sets, 40, '3x10'),
      muscle: ex.muscle,
      done: Boolean(ex.done),
    })),
  };
}

export function serializeCrmLeadFields(l: CrmLead) {
  const validStages: CrmLead['stage'][] = ['new', 'followup', 'building', 'closed'];
  return {
    name: clampNonEmptyStr(l.name, 160, 'Lead'),
    company: clampStr(l.company, 160),
    contact: clampStr(l.contact, 160),
    stage: validStages.includes(l.stage) ? l.stage : 'new',
    valueEstimate: clampNum(l.valueEstimate, 0, 100000000, 0),
    nextFollowUp: clampStr(l.nextFollowUp, 20),
    notes: clampStr(l.notes, 2000),
    siteUrl: sanitizeOptionalUrl(l.siteUrl, 500),
  };
}

export function serializeCustomModuleFields(m: CustomModule) {
  const validAccent: CustomModule['accent'][] = ['sky', 'emerald', 'amber', 'violet', 'silver'];
  return {
    name: clampNonEmptyStr(m.name, 80, 'Módulo'),
    description: clampStr(m.description, 400),
    accent: validAccent.includes(m.accent) ? m.accent : 'sky',
    items: (m.items ?? []).slice(0, 100).map((it) => ({
      id: clampNonEmptyStr(it.id, 64, 'ci'),
      title: clampNonEmptyStr(it.title, 160, 'Item'),
      meta: clampStr(it.meta, 160),
      done: Boolean(it.done),
    })),
  };
}

export function serializeQuoteFields(q: QuoteItem) {
  return {
    text: clampNonEmptyStr(q.text, 400, 'Consistência supera intensidade.'),
    author: clampStr(q.author, 100),
  };
}

// ============================================================================
// Firestore Read / Write / Subscribe Operations
// ============================================================================

export async function createWorkspaceDoc(
  uid: string,
  state: KairoState,
  seeded: boolean
): Promise<void> {
  const path = `users/${uid}`;
  try {
    await setDoc(doc(db, 'users', uid), {
      ownerId: uid,
      ...serializeWorkspaceFields(state, seeded),
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    });
  } catch (error) {
    handleFirestoreError(error, OperationType.CREATE, path);
  }
}

export async function updateWorkspaceDoc(
  uid: string,
  patch: Partial<Omit<WorkspaceCloudDoc, 'ownerId'>>
): Promise<void> {
  const path = `users/${uid}`;
  const cleanPatch: Record<string, unknown> = {
    updatedAt: serverTimestamp(),
  };
  if (patch.appName !== undefined) cleanPatch.appName = clampNonEmptyStr(patch.appName, 40, 'NOTYR');
  if (patch.userName !== undefined) cleanPatch.userName = clampNonEmptyStr(patch.userName, 80, 'Usuário');
  if (patch.userProfile !== undefined) cleanPatch.userProfile = clampStr(patch.userProfile, 2000);
  if (patch.xp !== undefined) cleanPatch.xp = clampNum(patch.xp, 0, 10000000, 0);
  if (patch.declaredBalance !== undefined) {
    cleanPatch.declaredBalance = clampNum(patch.declaredBalance, -100000000, 100000000, 0);
  }
  if (patch.sheetsCsvUrl !== undefined) {
    cleanPatch.sheetsCsvUrl = sanitizeOptionalUrl(patch.sheetsCsvUrl, 500);
  }
  if (patch.enabledModules !== undefined) {
    cleanPatch.enabledModules = sanitizeEnabledModules(patch.enabledModules);
  }
  if (patch.activeQuoteIndex !== undefined) {
    cleanPatch.activeQuoteIndex = clampNum(patch.activeQuoteIndex, 0, 1000, 0);
  }
  if (patch.trainedMusclesToday !== undefined) {
    cleanPatch.trainedMusclesToday = patch.trainedMusclesToday.slice(0, 12);
  }
  if (patch.seeded !== undefined) {
    cleanPatch.seeded = Boolean(patch.seeded);
  }

  try {
    await updateDoc(doc(db, 'users', uid), cleanPatch);
  } catch (error) {
    handleFirestoreError(error, OperationType.UPDATE, path);
  }
}

export async function createSubDoc(
  uid: string,
  subcollection: KairoSubcollection,
  docId: string,
  fields: Record<string, unknown>
): Promise<void> {
  const safeId = sanitizeDocId(docId, subcollection);
  const path = `users/${uid}/${subcollection}/${safeId}`;
  try {
    await setDoc(doc(db, 'users', uid, subcollection, safeId), {
      ownerId: uid,
      ...fields,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    });
  } catch (error) {
    handleFirestoreError(error, OperationType.CREATE, path);
  }
}

export async function updateSubDoc(
  uid: string,
  subcollection: KairoSubcollection,
  docId: string,
  fields: Record<string, unknown>
): Promise<void> {
  const safeId = sanitizeDocId(docId, subcollection);
  const path = `users/${uid}/${subcollection}/${safeId}`;
  try {
    await updateDoc(doc(db, 'users', uid, subcollection, safeId), {
      ...fields,
      updatedAt: serverTimestamp(),
    });
  } catch (error) {
    handleFirestoreError(error, OperationType.UPDATE, path);
  }
}

export async function deleteSubDoc(
  uid: string,
  subcollection: KairoSubcollection,
  docId: string
): Promise<void> {
  const safeId = sanitizeDocId(docId, subcollection);
  const path = `users/${uid}/${subcollection}/${safeId}`;
  try {
    await deleteDoc(doc(db, 'users', uid, subcollection, safeId));
  } catch (error) {
    handleFirestoreError(error, OperationType.DELETE, path);
  }
}

/**
 * Explicit one-time batch migration pushing the user's current local KAIRO data
 * into their private Firestore workspace. Always bounded well below batch limits.
 */
export async function migrateLocalStateToCloud(
  uid: string,
  state: KairoState,
  workspaceExists: boolean
): Promise<void> {
  const path = `users/${uid}`;
  try {
    const batch = writeBatch(db);
    const userRef = doc(db, 'users', uid);

    if (workspaceExists) {
      batch.update(userRef, {
        ...serializeWorkspaceFields(state, true),
        updatedAt: serverTimestamp(),
      });
    } else {
      batch.set(userRef, {
        ownerId: uid,
        ...serializeWorkspaceFields(state, true),
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
    }

    const addItems = <T extends { id: string }>(
      sub: KairoSubcollection,
      items: T[],
      serialize: (item: T) => Record<string, unknown>,
      maxItems: number
    ) => {
      for (const item of items.slice(0, maxItems)) {
        const safeId = sanitizeDocId(item.id, sub);
        batch.set(doc(db, 'users', uid, sub, safeId), {
          ownerId: uid,
          ...serialize(item),
          createdAt: serverTimestamp(),
          updatedAt: serverTimestamp(),
        });
      }
    };

    addItems('tasks', state.tasks, serializeTaskFields, 30);
    addItems('projects', state.projects, serializeProjectFields, 15);
    addItems('goals', state.goals, serializeGoalFields, 10);
    addItems('appointments', state.appointments, serializeAppointmentFields, 30);
    addItems('events', state.events, serializeEventFields, 20);
    addItems('transactions', state.transactions, serializeTransactionFields, 40);
    addItems('habits', state.habits, serializeHabitFields, 20);
    addItems('workouts', state.workouts, serializeWorkoutFields, 10);
    addItems('crmLeads', state.crmLeads, serializeCrmLeadFields, 30);
    addItems('customModules', state.customModules, serializeCustomModuleFields, 10);
    addItems('quotes', state.quotes, serializeQuoteFields, 20);

    await batch.commit();
  } catch (error) {
    handleFirestoreError(error, OperationType.WRITE, path);
  }
}

export function subscribeWorkspace(
  uid: string,
  onData: (data: WorkspaceCloudDoc | null) => void,
  onError: (err: Error) => void
): Unsubscribe {
  const path = `users/${uid}`;
  return onSnapshot(
    doc(db, 'users', uid),
    (snap) => {
      if (!snap.exists()) {
        onData(null);
        return;
      }
      onData(snap.data() as WorkspaceCloudDoc);
    },
    (error) => {
      try {
        handleFirestoreError(error, OperationType.GET, path);
      } catch (wrapped) {
        onError(wrapped instanceof Error ? wrapped : new Error(String(wrapped)));
      }
    }
  );
}

export function subscribeSubcollection<T>(
  uid: string,
  subcollection: KairoSubcollection,
  mapDoc: (id: string, data: Record<string, unknown>) => T,
  onData: (items: T[], ids: Set<string>) => void,
  onError: (err: Error) => void,
  maxDocs = 50
): Unsubscribe {
  const path = `users/${uid}/${subcollection}`;
  const q = query(
    collection(db, 'users', uid, subcollection),
    where('ownerId', '==', uid),
    limit(maxDocs)
  );
  return onSnapshot(
    q,
    (snap) => {
      const ids = new Set<string>();
      const items: T[] = snap.docs.map((d) => {
        ids.add(d.id);
        return mapDoc(d.id, d.data() as Record<string, unknown>);
      });
      onData(items, ids);
    },
    (error) => {
      try {
        handleFirestoreError(error, OperationType.LIST, path);
      } catch (wrapped) {
        onError(wrapped instanceof Error ? wrapped : new Error(String(wrapped)));
      }
    }
  );
}
