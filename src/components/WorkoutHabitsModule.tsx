import { useState } from 'react';
import { AnimatePresence, motion } from 'motion/react';
import {
  CalendarPlus,
  Check,
  CheckCheck,
  ChevronDown,
  Dumbbell,
  Flame,
  Plus,
  Sparkles,
  Trash2,
  Trophy,
} from 'lucide-react';
import { getTodayIso } from '../data/seedData';
import type { KairoStore } from '../store/useKairoStore';
import type { MuscleGroupId } from '../types/kairo';

interface WorkoutHabitsModuleProps {
  store: KairoStore;
  onOpenAgent?: (presetPrompt?: string) => void;
}

const MUSCLE_META: Record<MuscleGroupId, { label: string; short: string; recovery: string }> = {
  chest: { label: 'Peitoral', short: 'Peito', recovery: 'Pronto para treino' },
  shoulders: { label: 'Ombros', short: 'Ombro', recovery: 'Pronto para treino' },
  biceps: { label: 'Bíceps', short: 'Bíceps', recovery: 'Recuperado' },
  abs: { label: 'Core & Abdômen', short: 'Abdômen', recovery: 'Recuperado' },
  quads: { label: 'Quadríceps', short: 'Quadríceps', recovery: 'Recuperado' },
  back: { label: 'Costas & Dorsal', short: 'Costas', recovery: 'Pronto para treino' },
  triceps: { label: 'Tríceps', short: 'Tríceps', recovery: 'Pronto para treino' },
  hamstrings: { label: 'Posterior & Glúteos', short: 'Posterior', recovery: 'Recuperado' },
  calves: { label: 'Panturrilhas', short: 'Panturrilha', recovery: 'Recuperado' },
};

const QUICK_MUSCLES: MuscleGroupId[] = [
  'chest',
  'shoulders',
  'triceps',
  'back',
  'biceps',
  'quads',
  'hamstrings',
  'abs',
];

export function WorkoutHabitsModule({ store, onOpenAgent }: WorkoutHabitsModuleProps) {
  const { state } = store;
  const today = getTodayIso(0);
  const [selectedWorkoutId, setSelectedWorkoutId] = useState(state.workouts[0]?.id ?? '');
  const [bodySide, setBodySide] = useState<'front' | 'back'>('front');
  const [selectedMuscle, setSelectedMuscle] = useState<MuscleGroupId | null>(null);
  const [showExerciseGuide, setShowExerciseGuide] = useState(false);

  // One-off dated extra drawer ("mover só 1 músculo para 1 data específica")
  const [showDeferBox, setShowDeferBox] = useState(false);
  const [deferMuscle, setDeferMuscle] = useState<MuscleGroupId>('shoulders');
  const [deferDate, setDeferDate] = useState(getTodayIso(2));

  const [newHabitTitle, setNewHabitTitle] = useState('');

  const activeWorkout =
    state.workouts.find((w) => w.id === selectedWorkoutId) ?? state.workouts[0];
  const level = Math.floor(state.xp / 250) + 1;
  const xpInLevel = state.xp % 250;
  const xpPct = Math.round((xpInLevel / 250) * 100);

  const trainedSet = new Set(state.trainedMusclesToday);
  const targetSet = new Set(activeWorkout?.muscles ?? []);
  const splitAllTrained =
    Boolean(activeWorkout) &&
    activeWorkout.muscles.every((m) => trainedSet.has(m));

  const upcomingOverrides = [...(state.workoutOverrides ?? [])].sort((a, b) =>
    a.date.localeCompare(b.date)
  );

  function muscleFill(id: MuscleGroupId): string {
    if (trainedSet.has(id)) return '#34D399';
    if (selectedMuscle === id) return '#38BDF8';
    if (targetSet.has(id)) return '#E4E4E7';
    return '#27272A';
  }

  function handleAddHabit(e: React.FormEvent) {
    e.preventDefault();
    if (!newHabitTitle.trim()) return;
    store.addHabit({
      title: newHabitTitle.trim(),
      category: 'Rotina',
      xpReward: 30,
    });
    setNewHabitTitle('');
  }

  function handleSaveOneOffDefer(e: React.FormEvent) {
    e.preventDefault();
    store.addWorkoutOverride(
      deferDate,
      `${MUSCLE_META[deferMuscle].short} (extra pontual)`,
      [deferMuscle],
      'Extra agendado somente para esta data sem alterar sua divisão semanal.'
    );
    setShowDeferBox(false);
  }

  return (
    <div className="space-y-6 pb-28 lg:pb-12">
      {/* Gamification XP & Level Header */}
      <section className="rounded-2xl border border-white/[0.08] bg-[#0D0E12] p-5 md:p-6 flex flex-col md:flex-row md:items-center justify-between gap-5">
        <div className="flex items-center gap-4">
          <div className="w-12 h-12 rounded-2xl border border-white/15 bg-white/[0.06] flex items-center justify-center shrink-0">
            <Trophy className="w-5 h-5 text-amber-400" />
          </div>
          <div>
            <p className="text-xs text-zinc-400">Treino sem fricção · Hábitos & XP</p>
            <h2 className="font-display text-2xl font-semibold text-white">
              Nível {level}{' '}
              <span className="text-zinc-400 font-mono text-base">({state.xp} XP)</span>
            </h2>
          </div>
        </div>

        <div className="w-full md:w-72 space-y-1.5">
          <div className="flex items-center justify-between text-xs font-mono tabular-nums">
            <span className="text-zinc-400">Próximo nível</span>
            <span className="text-zinc-200">{xpInLevel} / 250 XP</span>
          </div>
          <div className="h-2 rounded-full bg-white/[0.08] overflow-hidden">
            <motion.div
              className="h-full bg-gradient-to-r from-sky-400 to-emerald-400 rounded-full"
              initial={false}
              animate={{ width: `${xpPct}%` }}
              transition={{ type: 'spring', stiffness: 280, damping: 28 }}
            />
          </div>
        </div>
      </section>

      {/* Main Split: Interactive Anatomical Muscle Map + Zero-Friction Workout Logger */}
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-5 items-start">
        {/* Left: Interactive Anatomical Muscle Map (tap any muscle to log it instantly!) */}
        <section className="lg:col-span-5 rounded-2xl border border-white/[0.08] bg-[#0D0E12] p-5 space-y-4">
          <div className="flex items-center justify-between gap-2">
            <div>
              <h3 className="font-display text-base font-semibold text-white">Mapa Muscular</h3>
              <p className="text-xs text-zinc-400">
                Toque no músculo para marcar que treinou hoje
              </p>
            </div>
            <div className="inline-flex items-center gap-1 p-1 rounded-xl border border-white/[0.08] bg-[#070709]">
              <button
                type="button"
                onClick={() => setBodySide('front')}
                className={`px-3 py-1 text-xs font-medium rounded-lg ${
                  bodySide === 'front' ? 'bg-white text-black' : 'text-zinc-400 hover:text-white'
                }`}
              >
                Frente
              </button>
              <button
                type="button"
                onClick={() => setBodySide('back')}
                className={`px-3 py-1 text-xs font-medium rounded-lg ${
                  bodySide === 'back' ? 'bg-white text-black' : 'text-zinc-400 hover:text-white'
                }`}
              >
                Costas
              </button>
            </div>
          </div>

          <div className="relative flex items-center justify-center py-4 bg-[#07080B] rounded-2xl border border-white/[0.06]">
            <svg
              viewBox="0 0 220 340"
              className="w-56 h-80 select-none"
              role="img"
              aria-label="Mapa muscular interativo"
            >
              <circle cx="110" cy="30" r="18" fill="#18181B" stroke="#3F3F46" strokeWidth="1.5" />
              <rect x="102" y="48" width="16" height="12" rx="4" fill="#18181B" />

              {bodySide === 'front' ? (
                <>
                  <rect
                    x="52"
                    y="62"
                    width="24"
                    height="24"
                    rx="10"
                    fill={muscleFill('shoulders')}
                    className="cursor-pointer transition-colors duration-200 hover:opacity-90"
                    onClick={() => {
                      setSelectedMuscle('shoulders');
                      store.toggleMuscleToday('shoulders');
                    }}
                  />
                  <rect
                    x="144"
                    y="62"
                    width="24"
                    height="24"
                    rx="10"
                    fill={muscleFill('shoulders')}
                    className="cursor-pointer transition-colors duration-200 hover:opacity-90"
                    onClick={() => {
                      setSelectedMuscle('shoulders');
                      store.toggleMuscleToday('shoulders');
                    }}
                  />
                  <rect
                    x="79"
                    y="64"
                    width="29"
                    height="30"
                    rx="7"
                    fill={muscleFill('chest')}
                    className="cursor-pointer transition-colors duration-200 hover:opacity-90"
                    onClick={() => {
                      setSelectedMuscle('chest');
                      store.toggleMuscleToday('chest');
                    }}
                  />
                  <rect
                    x="112"
                    y="64"
                    width="29"
                    height="30"
                    rx="7"
                    fill={muscleFill('chest')}
                    className="cursor-pointer transition-colors duration-200 hover:opacity-90"
                    onClick={() => {
                      setSelectedMuscle('chest');
                      store.toggleMuscleToday('chest');
                    }}
                  />
                  <rect
                    x="48"
                    y="90"
                    width="20"
                    height="48"
                    rx="9"
                    fill={muscleFill('biceps')}
                    className="cursor-pointer transition-colors duration-200 hover:opacity-90"
                    onClick={() => {
                      setSelectedMuscle('biceps');
                      store.toggleMuscleToday('biceps');
                    }}
                  />
                  <rect
                    x="152"
                    y="90"
                    width="20"
                    height="48"
                    rx="9"
                    fill={muscleFill('biceps')}
                    className="cursor-pointer transition-colors duration-200 hover:opacity-90"
                    onClick={() => {
                      setSelectedMuscle('biceps');
                      store.toggleMuscleToday('biceps');
                    }}
                  />
                  <rect x="44" y="142" width="16" height="44" rx="7" fill="#18181B" />
                  <rect x="160" y="142" width="16" height="44" rx="7" fill="#18181B" />
                  <rect
                    x="86"
                    y="99"
                    width="48"
                    height="64"
                    rx="10"
                    fill={muscleFill('abs')}
                    className="cursor-pointer transition-colors duration-200 hover:opacity-90"
                    onClick={() => {
                      setSelectedMuscle('abs');
                      store.toggleMuscleToday('abs');
                    }}
                  />
                  <rect
                    x="76"
                    y="170"
                    width="30"
                    height="78"
                    rx="12"
                    fill={muscleFill('quads')}
                    className="cursor-pointer transition-colors duration-200 hover:opacity-90"
                    onClick={() => {
                      setSelectedMuscle('quads');
                      store.toggleMuscleToday('quads');
                    }}
                  />
                  <rect
                    x="114"
                    y="170"
                    width="30"
                    height="78"
                    rx="12"
                    fill={muscleFill('quads')}
                    className="cursor-pointer transition-colors duration-200 hover:opacity-90"
                    onClick={() => {
                      setSelectedMuscle('quads');
                      store.toggleMuscleToday('quads');
                    }}
                  />
                  <rect
                    x="79"
                    y="254"
                    width="24"
                    height="68"
                    rx="10"
                    fill={muscleFill('calves')}
                    className="cursor-pointer transition-colors duration-200 hover:opacity-90"
                    onClick={() => {
                      setSelectedMuscle('calves');
                      store.toggleMuscleToday('calves');
                    }}
                  />
                  <rect
                    x="117"
                    y="254"
                    width="24"
                    height="68"
                    rx="10"
                    fill={muscleFill('calves')}
                    className="cursor-pointer transition-colors duration-200 hover:opacity-90"
                    onClick={() => {
                      setSelectedMuscle('calves');
                      store.toggleMuscleToday('calves');
                    }}
                  />
                </>
              ) : (
                <>
                  <path
                    d="M72 64 H148 L136 154 H84 Z"
                    fill={muscleFill('back')}
                    className="cursor-pointer transition-colors duration-200 hover:opacity-90"
                    onClick={() => {
                      setSelectedMuscle('back');
                      store.toggleMuscleToday('back');
                    }}
                  />
                  <rect
                    x="48"
                    y="72"
                    width="20"
                    height="62"
                    rx="9"
                    fill={muscleFill('triceps')}
                    className="cursor-pointer transition-colors duration-200 hover:opacity-90"
                    onClick={() => {
                      setSelectedMuscle('triceps');
                      store.toggleMuscleToday('triceps');
                    }}
                  />
                  <rect
                    x="152"
                    y="72"
                    width="20"
                    height="62"
                    rx="9"
                    fill={muscleFill('triceps')}
                    className="cursor-pointer transition-colors duration-200 hover:opacity-90"
                    onClick={() => {
                      setSelectedMuscle('triceps');
                      store.toggleMuscleToday('triceps');
                    }}
                  />
                  <rect x="44" y="138" width="16" height="44" rx="7" fill="#18181B" />
                  <rect x="160" y="138" width="16" height="44" rx="7" fill="#18181B" />
                  <rect
                    x="76"
                    y="162"
                    width="30"
                    height="86"
                    rx="12"
                    fill={muscleFill('hamstrings')}
                    className="cursor-pointer transition-colors duration-200 hover:opacity-90"
                    onClick={() => {
                      setSelectedMuscle('hamstrings');
                      store.toggleMuscleToday('hamstrings');
                    }}
                  />
                  <rect
                    x="114"
                    y="162"
                    width="30"
                    height="86"
                    rx="12"
                    fill={muscleFill('hamstrings')}
                    className="cursor-pointer transition-colors duration-200 hover:opacity-90"
                    onClick={() => {
                      setSelectedMuscle('hamstrings');
                      store.toggleMuscleToday('hamstrings');
                    }}
                  />
                  <rect
                    x="79"
                    y="254"
                    width="24"
                    height="68"
                    rx="10"
                    fill={muscleFill('calves')}
                    className="cursor-pointer transition-colors duration-200 hover:opacity-90"
                    onClick={() => {
                      setSelectedMuscle('calves');
                      store.toggleMuscleToday('calves');
                    }}
                  />
                  <rect
                    x="117"
                    y="254"
                    width="24"
                    height="68"
                    rx="10"
                    fill={muscleFill('calves')}
                    className="cursor-pointer transition-colors duration-200 hover:opacity-90"
                    onClick={() => {
                      setSelectedMuscle('calves');
                      store.toggleMuscleToday('calves');
                    }}
                  />
                </>
              )}
            </svg>
          </div>

          <p className="text-xs text-zinc-400">
            {selectedMuscle
              ? `${MUSCLE_META[selectedMuscle].label} · ${
                  trainedSet.has(selectedMuscle)
                    ? 'Marcado como treinado hoje'
                    : 'Toque novamente para marcar'
                }`
              : 'Branco: previsto no treino · Verde: feito hoje'}
          </p>
        </section>

        {/* Right: Quick 1-Tap Gym Logger + One-Off Overrides + Optional Exercise Guide */}
        <div className="lg:col-span-7 space-y-5">
          {/* 1. Zero-Friction Quick Log */}
          <section className="rounded-2xl border border-white/[0.08] bg-[#0D0E12] p-5 space-y-4">
            <div className="flex flex-wrap items-center justify-between gap-3">
              <div className="inline-flex items-center gap-1 p-1 rounded-xl border border-white/[0.08] bg-[#070709]">
                {state.workouts.map((wk) => (
                  <button
                    key={wk.id}
                    type="button"
                    onClick={() => setSelectedWorkoutId(wk.id)}
                    className={`px-3.5 py-1.5 text-xs font-medium rounded-lg transition-colors whitespace-nowrap shrink-0 ${
                      activeWorkout?.id === wk.id
                        ? 'bg-white text-black'
                        : 'text-zinc-400 hover:text-white'
                    }`}
                  >
                    Treino {wk.code}
                  </button>
                ))}
              </div>
              {activeWorkout && (
                <span className="text-xs text-zinc-400">{activeWorkout.weekday}</span>
              )}
            </div>

            {activeWorkout && (
              <>
                {/* 1-Tap Complete Split Banner */}
                <div className="rounded-xl border border-white/[0.08] bg-[#121319] p-4 flex flex-col sm:flex-row sm:items-center justify-between gap-3">
                  <div>
                    <h3 className="font-display text-lg font-semibold text-white flex items-center gap-2">
                      <Dumbbell className="w-4 h-4 text-zinc-400" />
                      <span>{activeWorkout.title}</span>
                    </h3>
                    <p className="text-xs text-zinc-400 mt-0.5">{activeWorkout.focusLabel}</p>
                  </div>

                  <button
                    type="button"
                    onClick={() => store.completeWorkoutSplit(activeWorkout.id)}
                    className={`inline-flex items-center justify-center gap-2 px-4 py-2.5 text-xs font-semibold rounded-xl transition-colors whitespace-nowrap shrink-0 ${
                      splitAllTrained
                        ? 'bg-emerald-500/20 border border-emerald-500/40 text-emerald-300'
                        : 'bg-white text-black hover:bg-zinc-200'
                    }`}
                  >
                    <CheckCheck className="w-4 h-4" />
                    <span>
                      {splitAllTrained
                        ? `Treino ${activeWorkout.code} concluído`
                        : `Fiz o Treino ${activeWorkout.code} hoje`}
                    </span>
                  </button>
                </div>

                {/* Quick 1-Tap Muscle Group Check-in ("Só marcar que fiz Peito e acabou") */}
                <div className="space-y-2.5">
                  <div className="flex items-center justify-between gap-2">
                    <p className="text-xs font-medium text-zinc-300">
                      Registro rápido por grupo (1 toque — sem precisar anotar série por série)
                    </p>
                  </div>
                  <div className="flex flex-wrap gap-2">
                    {QUICK_MUSCLES.map((m) => {
                      const done = trainedSet.has(m);
                      const inSplit = targetSet.has(m);
                      return (
                        <button
                          key={m}
                          type="button"
                          onClick={() => store.toggleMuscleToday(m)}
                          className={`inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl text-xs font-medium border transition-colors ${
                            done
                              ? 'border-emerald-500/45 bg-emerald-500/15 text-emerald-200'
                              : inSplit
                                ? 'border-white/25 bg-white/[0.06] text-white hover:bg-white/[0.12]'
                                : 'border-white/[0.08] bg-[#121319] text-zinc-400 hover:text-white'
                          }`}
                        >
                          {done && <Check className="w-3 h-3 text-emerald-400" />}
                          <span>{MUSCLE_META[m].short}</span>
                        </button>
                      );
                    })}
                  </div>
                </div>

                {/* One-Off Defer Action ("Pulei ombro hoje → mandar só para sábado") */}
                <div className="pt-2 border-t border-white/[0.06] flex flex-wrap items-center justify-between gap-2">
                  <button
                    type="button"
                    onClick={() => setShowDeferBox((v) => !v)}
                    className="inline-flex items-center gap-1.5 text-xs text-zinc-300 hover:text-white transition-colors"
                  >
                    <CalendarPlus className="w-3.5 h-3.5 text-sky-400" />
                    <span>Pulei um músculo hoje → jogar só para 1 data</span>
                  </button>

                  {onOpenAgent && (
                    <button
                      type="button"
                      onClick={() =>
                        onOpenAgent(
                          'Fiz o treino de hoje, mas não quis fazer ombro. Marca o que eu fiz e manda ombro só para este sábado.'
                        )
                      }
                      className="inline-flex items-center gap-1 text-xs text-sky-400 hover:text-sky-300"
                    >
                      <Sparkles className="w-3 h-3" />
                      <span>Falar com a IA</span>
                    </button>
                  )}
                </div>

                <AnimatePresence>
                  {showDeferBox && (
                    <motion.form
                      initial={{ opacity: 0, height: 0 }}
                      animate={{ opacity: 1, height: 'auto' }}
                      exit={{ opacity: 0, height: 0 }}
                      onSubmit={handleSaveOneOffDefer}
                      className="overflow-hidden rounded-xl border border-white/[0.08] bg-[#070709] p-3.5 flex flex-wrap items-center gap-2.5"
                    >
                      <select
                        value={deferMuscle}
                        onChange={(e) => setDeferMuscle(e.target.value as MuscleGroupId)}
                        className="rounded-lg border border-white/10 bg-[#121319] px-3 py-2 text-xs text-white"
                      >
                        {QUICK_MUSCLES.map((m) => (
                          <option key={m} value={m}>
                            {MUSCLE_META[m].label}
                          </option>
                        ))}
                      </select>
                      <input
                        type="date"
                        value={deferDate}
                        onChange={(e) => setDeferDate(e.target.value)}
                        className="rounded-lg border border-white/10 bg-[#121319] px-3 py-2 text-xs text-white font-mono"
                      />
                      <button
                        type="submit"
                        className="px-3.5 py-2 text-xs font-semibold rounded-lg bg-white text-black hover:bg-zinc-200 whitespace-nowrap"
                      >
                        Agendar só nesse dia
                      </button>
                    </motion.form>
                  )}
                </AnimatePresence>

                {/* Active One-Off Dated Overrides */}
                {upcomingOverrides.length > 0 && (
                  <div className="space-y-2 pt-2 border-t border-white/[0.06]">
                    <p className="text-[11px] font-medium text-sky-400">
                      Extras pontuais (não repetem nas próximas semanas)
                    </p>
                    {upcomingOverrides.map((ov) => (
                      <div
                        key={ov.id}
                        className={`flex items-center justify-between gap-3 px-3.5 py-2.5 rounded-xl border ${
                          ov.done
                            ? 'border-emerald-500/35 bg-emerald-500/[0.08]'
                            : 'border-sky-500/25 bg-sky-500/[0.06]'
                        }`}
                      >
                        <button
                          type="button"
                          onClick={() => store.toggleWorkoutOverride(ov.id)}
                          className="flex items-center gap-2.5 text-left min-w-0 flex-1"
                        >
                          <span
                            className={`w-4 h-4 rounded-md border flex items-center justify-center shrink-0 ${
                              ov.done
                                ? 'bg-emerald-500 border-emerald-500 text-black'
                                : 'border-white/30 text-transparent'
                            }`}
                          >
                            <Check className="w-3 h-3" />
                          </span>
                          <div className="min-w-0">
                            <p
                              className={`text-xs font-medium truncate ${
                                ov.done ? 'line-through text-zinc-400' : 'text-white'
                              }`}
                            >
                              {ov.title}
                            </p>
                            <p className="text-[11px] font-mono tabular-nums text-zinc-400">
                              Somente em {ov.date}
                            </p>
                          </div>
                        </button>
                        <button
                          type="button"
                          onClick={() => store.deleteWorkoutOverride(ov.id)}
                          aria-label="Remover extra"
                          className="p-1.5 text-zinc-500 hover:text-rose-400"
                        >
                          <Trash2 className="w-3.5 h-3.5" />
                        </button>
                      </div>
                    ))}
                  </div>
                )}

                {/* Collapsible Exercise Reminder Guide (pure reference, optional check) */}
                <div className="pt-2 border-t border-white/[0.06]">
                  <button
                    type="button"
                    onClick={() => setShowExerciseGuide((v) => !v)}
                    className="w-full flex items-center justify-between py-1 text-xs text-zinc-400 hover:text-white transition-colors"
                  >
                    <span>
                      Ver guia opcional de exercícios ({activeWorkout.exercises.length}) — só para
                      lembrar na academia
                    </span>
                    <ChevronDown
                      className={`w-4 h-4 transition-transform ${
                        showExerciseGuide ? 'rotate-180' : ''
                      }`}
                    />
                  </button>

                  <AnimatePresence>
                    {showExerciseGuide && (
                      <motion.div
                        initial={{ opacity: 0, height: 0 }}
                        animate={{ opacity: 1, height: 'auto' }}
                        exit={{ opacity: 0, height: 0 }}
                        className="overflow-hidden pt-2.5 space-y-2"
                      >
                        {activeWorkout.exercises.map((ex) => (
                          <button
                            key={ex.id}
                            type="button"
                            onClick={() => store.toggleWorkoutExercise(activeWorkout.id, ex.id)}
                            className={`w-full flex items-center justify-between gap-4 p-3 rounded-xl border text-left transition-colors ${
                              ex.done
                                ? 'border-emerald-500/35 bg-emerald-500/[0.08]'
                                : 'border-white/[0.07] bg-[#121319] hover:border-white/20'
                            }`}
                          >
                            <div className="flex items-center gap-3 min-w-0">
                              <span
                                className={`w-4 h-4 rounded-md border flex items-center justify-center shrink-0 ${
                                  ex.done
                                    ? 'bg-emerald-500 border-emerald-500 text-black'
                                    : 'border-white/25 text-transparent'
                                }`}
                              >
                                <Check className="w-3 h-3" />
                              </span>
                              <div className="min-w-0">
                                <p
                                  className={`text-xs font-medium truncate ${
                                    ex.done ? 'line-through text-zinc-400' : 'text-white'
                                  }`}
                                >
                                  {ex.name}
                                </p>
                                <p className="text-[11px] text-zinc-500">
                                  {MUSCLE_META[ex.muscle].short}
                                </p>
                              </div>
                            </div>
                            <span className="text-xs font-mono tabular-nums text-zinc-400 shrink-0">
                              {ex.sets}
                            </span>
                          </button>
                        ))}
                      </motion.div>
                    )}
                  </AnimatePresence>
                </div>
              </>
            )}
          </section>

          {/* 2. Daily Gamified Habits */}
          <section className="rounded-2xl border border-white/[0.08] bg-[#0D0E12] p-5 space-y-4">
            <div className="flex items-center justify-between">
              <h3 className="font-display text-base font-semibold text-white flex items-center gap-2">
                <Flame className="w-4 h-4 text-amber-400" />
                <span>Hábitos Diários</span>
              </h3>
              <span className="text-xs font-mono tabular-nums text-zinc-400">
                {state.habits.filter((h) => h.completedDates.includes(today)).length}/
                {state.habits.length} concluídos
              </span>
            </div>

            <div className="space-y-2">
              {state.habits.map((hab) => {
                const done = hab.completedDates.includes(today);
                return (
                  <button
                    key={hab.id}
                    type="button"
                    onClick={() => store.toggleHabitToday(hab.id)}
                    className={`w-full flex items-center justify-between gap-3 p-3.5 rounded-xl border text-left transition-colors ${
                      done
                        ? 'border-emerald-500/35 bg-emerald-500/10'
                        : 'border-white/[0.07] bg-[#121319] hover:border-white/20'
                    }`}
                  >
                    <div className="flex items-center gap-3 min-w-0">
                      <span
                        className={`w-5 h-5 rounded-md border flex items-center justify-center shrink-0 ${
                          done
                            ? 'bg-emerald-500 border-emerald-500 text-black'
                            : 'border-white/25 text-transparent'
                        }`}
                      >
                        <Check className="w-3.5 h-3.5" />
                      </span>
                      <div className="min-w-0">
                        <p
                          className={`text-sm font-medium truncate ${
                            done ? 'line-through text-zinc-400' : 'text-white'
                          }`}
                        >
                          {hab.title}
                        </p>
                        <p className="text-xs text-zinc-500">
                          {hab.category} · Sequência {hab.streak}d
                        </p>
                      </div>
                    </div>
                    <span className="text-xs font-mono tabular-nums text-amber-300 shrink-0">
                      +{hab.xpReward} XP
                    </span>
                  </button>
                );
              })}
            </div>

            <form onSubmit={handleAddHabit} className="flex items-center gap-2 pt-2">
              <input
                type="text"
                value={newHabitTitle}
                onChange={(e) => setNewHabitTitle(e.target.value)}
                placeholder="Novo hábito (ex: Ler 10 páginas, 2L de água...)"
                className="flex-1 rounded-xl border border-white/10 bg-[#070709] px-3.5 py-2 text-xs text-white placeholder:text-zinc-500 focus:outline-none focus:border-white/30"
              />
              <button
                type="submit"
                className="inline-flex items-center gap-1.5 px-3.5 py-2 text-xs font-semibold rounded-xl bg-white text-black hover:bg-zinc-200 whitespace-nowrap shrink-0"
              >
                <Plus className="w-3.5 h-3.5" />
                <span>Adicionar</span>
              </button>
            </form>
          </section>
        </div>
      </div>
    </div>
  );
}
