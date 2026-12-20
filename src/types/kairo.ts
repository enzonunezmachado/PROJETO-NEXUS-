export type NavTab =
  | 'today'
  | 'tasks'
  | 'agenda'
  | 'events'
  | 'finance'
  | 'workout'
  | 'crm'
  | 'modules'
  | 'brand'
  | `custom:${string}`;

export type WordmarkStyleId =
  | 'monolith_kinetik'
  | 'monolith_solid'
  | 'stencil_surgical'
  | 'industrial_wide'
  | 'architect_thin'
  | 'monogram_clean'
  | 'halftone_kinetik'
  | 'diagonal_blade'
  | 'swiss_condensed'
  | 'blueprint_inline'
  | 'orbit_beacon'
  | 'editorial_dot';

export type BuiltInModuleId =
  | 'tasks'
  | 'agenda'
  | 'events'
  | 'finance'
  | 'workout'
  | 'habits'
  | 'crm';

export interface SubtaskItem {
  id: string;
  title: string;
  done: boolean;
}

export interface TaskItem {
  id: string;
  title: string;
  simplifiedSummary?: string;
  originalContext?: string;
  status: 'todo' | 'in_progress' | 'done';
  priority: 'low' | 'medium' | 'high' | 'urgent';
  dueDate?: string; // YYYY-MM-DD
  projectId?: string;
  estimatedMinutes?: number;
  subtasks: SubtaskItem[];
  createdAt: string;
}

export interface ProjectItem {
  id: string;
  name: string;
  description: string;
  status: 'active' | 'paused' | 'completed';
  deadline?: string;
  accent: 'sky' | 'emerald' | 'amber' | 'violet' | 'silver';
}

export interface PersonalGoal {
  id: string;
  title: string;
  horizon: string;
  progress: number; // 0..100
  milestones: Array<{ id: string; title: string; done: boolean }>;
}

export interface AppointmentItem {
  id: string;
  title: string;
  date: string; // YYYY-MM-DD
  startTime: string; // HH:mm
  endTime?: string;
  location?: string;
  category: string;
  notes?: string;
}

export interface EventItem {
  id: string;
  title: string;
  category: 'Show' | 'Bar' | 'Tech' | 'Corrida' | 'Viagem' | 'Social';
  date: string; // YYYY-MM-DD
  time?: string;
  venueName: string;
  address: string;
  cityUf: string;
  mapsUrl?: string;
  ticketUrl?: string;
  estimatedCost: number;
  coverUrl?: string;
  monochromeCover: boolean;
  ambientHex: string;
  description: string;
  prepChecklist: SubtaskItem[];
}

export interface TransactionItem {
  id: string;
  title: string;
  type: 'income' | 'expense';
  amount: number;
  category: string;
  date: string; // YYYY-MM-DD
  source: 'card' | 'fixed' | 'installment' | 'direct';
  status: 'paid' | 'pending';
}

export interface BudgetItem {
  id: string;
  category: string;
  limit: number;
}

export interface MarketAsset {
  symbol: string;
  name: string;
  price: string;
  changePct: number;
  sparkline: number[];
}

export interface HabitItem {
  id: string;
  title: string;
  category: string;
  xpReward: number;
  streak: number;
  completedDates: string[]; // YYYY-MM-DD
}

export type MuscleGroupId =
  | 'chest'
  | 'shoulders'
  | 'biceps'
  | 'abs'
  | 'quads'
  | 'back'
  | 'triceps'
  | 'hamstrings'
  | 'calves';

export interface WorkoutExercise {
  id: string;
  name: string;
  sets: string;
  muscle: MuscleGroupId;
  done: boolean;
}

export interface WorkoutDay {
  id: string;
  code: string; // A, B, C, RUN
  weekday: string;
  title: string;
  focusLabel: string;
  muscles: MuscleGroupId[];
  exercises: WorkoutExercise[];
}

export interface CrmLead {
  id: string;
  name: string;
  company: string;
  contact: string;
  stage: 'new' | 'followup' | 'building' | 'closed';
  valueEstimate: number;
  nextFollowUp?: string;
  notes: string;
  siteUrl?: string;
}

export interface CustomTrackerItem {
  id: string;
  title: string;
  meta: string;
  done: boolean;
}

export interface CustomModule {
  id: string;
  name: string;
  description: string;
  accent: 'sky' | 'emerald' | 'amber' | 'violet' | 'silver';
  items: CustomTrackerItem[];
}

export interface QuoteItem {
  id: string;
  text: string;
  author?: string;
}

export type BentoBlockType =
  | 'critical_triage'
  | 'task_execution'
  | 'next_up'
  | 'event_spotlight'
  | 'finance_pulse'
  | 'workout_today'
  | 'habit_xp'
  | 'crm_radar'
  | 'tomorrow_horizon'
  | 'quick_actions'
  | 'week_pulse';

export interface BentoBlockSpec {
  id: string;
  type: BentoBlockType;
  colSpan: 1 | 2 | 3 | 4;
  rowSpan: 1 | 2;
  title: string;
  highlightNote?: string;
  ctaLabel?: string;
  ctaTarget?: 'tasks' | 'kanban' | 'agenda' | 'events' | 'finance' | 'workout' | 'crm' | 'agent';
}

export interface DashboardBlueprint {
  mode: 'focus' | 'balanced' | 'horizon';
  headline: string;
  reasoning: string;
  moodAccent: 'silver' | 'amber' | 'emerald' | 'sky' | 'violet';
  generatedAt: string;
  source: 'ai' | 'adaptive_local';
  blocks: BentoBlockSpec[];
}

export interface WorkoutOverride {
  id: string;
  date: string; // YYYY-MM-DD (one-off date only, never repeats weekly)
  title: string;
  muscles: MuscleGroupId[];
  done: boolean;
  notes?: string;
}

export interface AgentInlineCardRef {
  type: 'task' | 'workout' | 'event' | 'appointment';
  targetId: string;
}

export interface AgentProposal {
  id: string;
  kind:
    | 'create_task'
    | 'create_event'
    | 'create_appointment'
    | 'create_transaction'
    | 'create_habit'
    | 'create_lead'
    | 'create_project'
    | 'complete_task'
    | 'reschedule_task'
    | 'reschedule_appointment'
    | 'complete_workout'
    | 'defer_workout_muscle'
    | 'update_transaction'
    | 'adjust_balance'
    | 'update_lead_stage';
  summaryLabel: string;
  title: string;
  targetId?: string;
  muscles?: MuscleGroupId[];
  description?: string;
  originalContext?: string;
  dueDate?: string;
  time?: string;
  priority?: 'low' | 'medium' | 'high' | 'urgent';
  category?: string;
  projectName?: string;
  subtasks?: string[];
  venueName?: string;
  address?: string;
  cityUf?: string;
  estimatedCost?: number;
  transactionType?: 'income' | 'expense';
  transactionSource?: 'card' | 'fixed' | 'installment' | 'direct';
  transactionStatus?: 'paid' | 'pending';
  amount?: number;
  xpReward?: number;
  leadCompany?: string;
  leadContact?: string;
  leadStatus?: 'new' | 'followup' | 'building' | 'closed';
  leadNotes?: string;
  applied?: boolean;
  dismissed?: boolean;
}

export interface AgentMessage {
  id: string;
  role: 'user' | 'assistant';
  text: string;
  imagePreview?: string;
  inlineCards?: AgentInlineCardRef[];
  proposals?: AgentProposal[];
  sources?: Array<{ url: string; title: string }>;
  timestamp: string;
}

export interface KairoState {
  appName: string;
  wordmarkStyle: WordmarkStyleId;
  userName: string;
  userProfile: string;
  xp: number;
  declaredBalance: number;
  declaredBalanceAt: string; // YYYY-MM-DD cutoff date for single-source-of-truth balance math
  sheetsCsvUrl: string;
  lastSheetsSyncAt?: string; // ISO timestamp for frictionless Morning Briefing indicator
  enabledModules: Record<BuiltInModuleId, boolean>;
  customModules: CustomModule[];
  tasks: TaskItem[];
  projects: ProjectItem[];
  goals: PersonalGoal[];
  appointments: AppointmentItem[];
  events: EventItem[];
  transactions: TransactionItem[];
  budgets: BudgetItem[];
  marketAssets: MarketAsset[];
  habits: HabitItem[];
  workouts: WorkoutDay[];
  workoutOverrides: WorkoutOverride[];
  trainedMusclesToday: MuscleGroupId[];
  crmLeads: CrmLead[];
  quotes: QuoteItem[];
  activeQuoteIndex: number;
  dashboardBlueprint: DashboardBlueprint;
  agentMessages: AgentMessage[];
}
