import { useEffect, useRef, useState } from 'react';
import { AnimatePresence, motion } from 'motion/react';
import {
  AlertTriangle,
  ArrowUpRight,
  Calendar,
  Check,
  CheckCheck,
  CheckCircle2,
  Circle,
  Dumbbell,
  ExternalLink,
  Globe,
  ImagePlus,
  Loader2,
  MapPin,
  Mic,
  MoreHorizontal,
  Send,
  Sparkles,
  Square,
  Trash2,
  X,
} from 'lucide-react';
import { findDuplicateTransaction, type KairoStore } from '../store/useKairoStore';
import type { SharedInboxPayload } from '../hooks/usePwaAndBackNav';
import { blobToDataUrl, compressImageFile, pickPreferredAudioMime } from '../utils/mediaCapture';
import type {
  AgentInlineCardRef,
  AgentMessage,
  AgentProposal,
  EventItem,
  MuscleGroupId,
  TaskItem,
} from '../types/kairo';

interface AgentStudioDrawerProps {
  open: boolean;
  onClose: () => void;
  store: KairoStore;
  presetPrompt?: string;
  presetWebSearch?: boolean;
  autoPickImage?: boolean;
  sharedPayload?: SharedInboxPayload | null;
  onConsumeSharedPayload?: () => void;
  onSelectTask?: (task: TaskItem) => void;
  onSelectEvent?: (evt: EventItem) => void;
}

const MAX_AUDIO_SECONDS = 90;

const KIND_LABELS: Record<AgentProposal['kind'], string> = {
  create_task: 'Nova Tarefa',
  create_event: 'Novo Evento',
  create_appointment: 'Novo Compromisso',
  create_transaction: 'Lançamento Financeiro',
  update_transaction: 'Atualizar Lançamento',
  adjust_balance: 'Reconciliar Saldo',
  create_habit: 'Novo Hábito',
  create_lead: 'Novo Lead no CRM',
  update_lead_stage: 'Atualizar Lead no CRM',
  create_project: 'Novo Projeto',
  complete_task: 'Concluir Tarefa',
  reschedule_task: 'Remarcar Tarefa',
  reschedule_appointment: 'Remarcar Compromisso',
  complete_workout: 'Registrar Treino Feito',
  defer_workout_muscle: 'Treino Extra Pontual (1 data)',
};

function formatTimer(sec: number) {
  const m = String(Math.floor(sec / 60)).padStart(2, '0');
  const s = String(sec % 60).padStart(2, '0');
  return `${m}:${s}`;
}

const MUSCLE_SHORT: Record<MuscleGroupId, string> = {
  chest: 'Peito',
  shoulders: 'Ombro',
  biceps: 'Bíceps',
  abs: 'Abdômen',
  quads: 'Quadríceps',
  back: 'Costas',
  triceps: 'Tríceps',
  hamstrings: 'Posterior',
  calves: 'Panturrilha',
};

function formatBRL(v: number) {
  return new Intl.NumberFormat('pt-BR', { style: 'currency', currency: 'BRL' }).format(v);
}

export function AgentStudioDrawer({
  open,
  onClose,
  store,
  presetPrompt,
  presetWebSearch = false,
  autoPickImage = false,
  sharedPayload = null,
  onConsumeSharedPayload,
  onSelectTask,
  onSelectEvent,
}: AgentStudioDrawerProps) {
  const { state } = store;
  const [input, setInput] = useState('');
  const [useWebSearch, setUseWebSearch] = useState(presetWebSearch);
  const [menuOpen, setMenuOpen] = useState(false);
  const [imageBase64, setImageBase64] = useState<string | null>(null);
  const [imageMime, setImageMime] = useState<string>('image/webp');
  const [imageSizeKb, setImageSizeKb] = useState<number | null>(null);
  const [isCompressing, setIsCompressing] = useState(false);
  const [isSending, setIsSending] = useState(false);
  const [isRecording, setIsRecording] = useState(false);
  const [isTranscribing, setIsTranscribing] = useState(false);
  const [recordSeconds, setRecordSeconds] = useState(0);
  const [error, setError] = useState<string | null>(null);

  const fileRef = useRef<HTMLInputElement | null>(null);
  const bottomRef = useRef<HTMLDivElement | null>(null);
  const mediaRecorderRef = useRef<MediaRecorder | null>(null);
  const audioChunksRef = useRef<Blob[]>([]);
  const streamRef = useRef<MediaStream | null>(null);
  const timerRef = useRef<number | null>(null);

  useEffect(() => {
    if (open && presetPrompt) {
      setInput(presetPrompt);
      setUseWebSearch(presetWebSearch);
    }
  }, [open, presetPrompt, presetWebSearch]);

  useEffect(() => {
    if (open && autoPickImage) {
      const id = window.setTimeout(() => fileRef.current?.click(), 220);
      return () => window.clearTimeout(id);
    }
  }, [open, autoPickImage]);

  // Consume Android Web Share Target payload (PIX print, WhatsApp receipt, event link)
  useEffect(() => {
    if (!open || !sharedPayload) return;
    let active = true;
    (async () => {
      const parts = [sharedPayload.title, sharedPayload.text, sharedPayload.url].filter(Boolean);
      if (parts.length > 0) {
        setInput(parts.join(' — '));
      }
      if (sharedPayload.imageDataUrl) {
        try {
          setIsCompressing(true);
          const resp = await fetch(sharedPayload.imageDataUrl);
          const blob = await resp.blob();
          const compressed = await compressImageFile(blob, 1400, 0.82);
          if (!active) return;
          setImageBase64(compressed.dataUrl);
          setImageMime(compressed.mimeType);
          setImageSizeKb(compressed.sizeKb);
        } catch {
          if (!active) return;
          setImageBase64(sharedPayload.imageDataUrl);
          setImageMime(sharedPayload.imageMimeType || 'image/png');
        } finally {
          if (active) setIsCompressing(false);
        }
      }
      onConsumeSharedPayload?.();
    })();
    return () => {
      active = false;
    };
  }, [open, sharedPayload, onConsumeSharedPayload]);

  useEffect(() => {
    if (open) {
      setTimeout(() => bottomRef.current?.scrollIntoView({ behavior: 'smooth' }), 80);
    } else {
      setMenuOpen(false);
      stopAudioResources();
    }
  }, [open, state.agentMessages.length]);

  function stopAudioResources() {
    if (timerRef.current) {
      window.clearInterval(timerRef.current);
      timerRef.current = null;
    }
    if (streamRef.current) {
      streamRef.current.getTracks().forEach((t) => t.stop());
      streamRef.current = null;
    }
    mediaRecorderRef.current = null;
    setIsRecording(false);
    setRecordSeconds(0);
  }

  async function handleFileSelected(file: File | Blob) {
    if (!file.type.startsWith('image/')) return;
    setError(null);
    setIsCompressing(true);
    try {
      const compressed = await compressImageFile(file, 1400, 0.82);
      setImageBase64(compressed.dataUrl);
      setImageMime(compressed.mimeType);
      setImageSizeKb(compressed.sizeKb);
    } catch {
      const fallback = await blobToDataUrl(file);
      setImageBase64(fallback);
      setImageMime(file.type || 'image/jpeg');
      setImageSizeKb(Math.max(1, Math.round(file.size / 1024)));
    } finally {
      setIsCompressing(false);
    }
  }

  function handlePaste(e: React.ClipboardEvent) {
    const items = e.clipboardData?.items;
    if (!items) return;
    for (const item of Array.from(items)) {
      if (item.type.startsWith('image/')) {
        const file = item.getAsFile();
        if (file) {
          void handleFileSelected(file);
          e.preventDefault();
          break;
        }
      }
    }
  }

  function buildLifeSnapshot() {
    return {
      tasks: state.tasks.slice(0, 18).map((t) => ({
        id: t.id,
        title: t.title,
        status: t.status,
        dueDate: t.dueDate,
        priority: t.priority,
        project: state.projects.find((p) => p.id === t.projectId)?.name ?? null,
        summary: t.simplifiedSummary,
        subtasks: t.subtasks.map((s) => ({ title: s.title, done: s.done })),
      })),
      projects: state.projects.map((p) => ({ id: p.id, name: p.name })),
      appointments: state.appointments.slice(0, 15).map((a) => ({
        id: a.id,
        title: a.title,
        date: a.date,
        startTime: a.startTime,
        location: a.location,
        category: a.category,
      })),
      workouts: state.workouts.map((w) => ({
        id: w.id,
        code: w.code,
        weekday: w.weekday,
        title: w.title,
        muscles: w.muscles,
        exercises: w.exercises.map((ex) => ({ name: ex.name, muscle: ex.muscle, done: ex.done })),
      })),
      trainedMusclesToday: state.trainedMusclesToday,
      workoutOverrides: (state.workoutOverrides ?? []).slice(0, 8),
      upcomingEvents: state.events.slice(0, 6).map((ev) => ({
        id: ev.id,
        title: ev.title,
        date: ev.date,
        city: ev.cityUf,
        venue: ev.venueName,
      })),
      recentTransactions: state.transactions.slice(0, 10).map((tx) => ({
        id: tx.id,
        title: tx.title,
        type: tx.type,
        amount: tx.amount,
        date: tx.date,
        category: tx.category,
        status: tx.status,
      })),
      crmLeads: state.crmLeads.slice(0, 10).map((l) => ({
        id: l.id,
        company: l.company,
        name: l.name,
        stage: l.stage,
        notes: l.notes,
      })),
      balance: state.declaredBalance,
      declaredBalanceAt: state.declaredBalanceAt,
    };
  }

  async function dispatchAgentTurn(
    text: string,
    payloadImage: string | null,
    payloadMime: string,
    appendUserBubble = true
  ) {
    setError(null);
    if (appendUserBubble) {
      const userMsg: AgentMessage = {
        id: `u-${Date.now()}`,
        role: 'user',
        text: text || 'Imagem enviada para análise.',
        imagePreview: payloadImage ?? undefined,
        timestamp: new Date().toISOString(),
      };
      store.appendAgentMessage(userMsg);
    }

    setIsSending(true);
    try {
      const res = await fetch('/api/agent/chat', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          message: text,
          imageBase64: payloadImage,
          imageMimeType: payloadMime,
          useWebSearch,
          userProfile: state.userProfile,
          lifeSnapshot: buildLifeSnapshot(),
          history: state.agentMessages.slice(-6).map((m) => ({
            role: m.role,
            text: m.text,
          })),
        }),
      });
      const data = await res.json();
      if (!res.ok) {
        throw new Error(data.error || 'Não foi possível falar com a IA.');
      }

      const proposals: AgentProposal[] = Array.isArray(data.proposals)
        ? data.proposals.map((p: AgentProposal, idx: number) => ({
            ...p,
            id: p.id || `prop-${Date.now()}-${idx}`,
          }))
        : [];

      const inlineCards: AgentInlineCardRef[] = Array.isArray(data.inlineCards)
        ? data.inlineCards.filter(
            (c: AgentInlineCardRef) => c && typeof c.targetId === 'string' && c.type
          )
        : [];

      const assistantMsg: AgentMessage = {
        id: `a-${Date.now()}`,
        role: 'assistant',
        text: data.reply,
        inlineCards,
        proposals,
        sources: Array.isArray(data.sources) ? data.sources : [],
        timestamp: new Date().toISOString(),
      };
      store.appendAgentMessage(assistantMsg);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Erro ao consultar o Gemini.');
    } finally {
      setIsSending(false);
    }
  }

  async function handleSend(e?: React.FormEvent) {
    e?.preventDefault();
    const text = input.trim();
    if ((!text && !imageBase64) || isSending || isTranscribing) return;

    const payloadImage = imageBase64;
    const payloadMime = imageMime;
    setInput('');
    setImageBase64(null);
    setImageSizeKb(null);

    await dispatchAgentTurn(text, payloadImage, payloadMime, true);
  }

  async function startVoiceRecording() {
    if (isRecording || isSending || isTranscribing) return;
    if (!navigator.mediaDevices?.getUserMedia || typeof MediaRecorder === 'undefined') {
      setError('Gravação de áudio não suportada neste navegador.');
      return;
    }
    setError(null);
    try {
      const stream = await navigator.mediaDevices.getUserMedia({ audio: true });
      streamRef.current = stream;
      const mimeType = pickPreferredAudioMime();
      const recorder = new MediaRecorder(stream, { mimeType });
      mediaRecorderRef.current = recorder;
      audioChunksRef.current = [];

      recorder.ondataavailable = (ev) => {
        if (ev.data && ev.data.size > 0) {
          audioChunksRef.current.push(ev.data);
        }
      };

      recorder.onstop = async () => {
        const chunks = audioChunksRef.current;
        const usedMime = recorder.mimeType || mimeType;
        stopAudioResources();
        if (!chunks.length) return;

        const blob = new Blob(chunks, { type: usedMime });
        if (blob.size < 400) return;

        setIsTranscribing(true);
        try {
          const audioDataUrl = await blobToDataUrl(blob);
          const trRes = await fetch('/api/audio/transcribe', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({
              audioBase64: audioDataUrl,
              mimeType: usedMime,
            }),
          });
          const trData = await trRes.json();
          if (!trRes.ok) {
            throw new Error(trData.error || 'Falha na transcrição do áudio.');
          }
          const transcript = String(trData.text || '').trim();
          if (!transcript) {
            throw new Error('Não consegui identificar fala nesse áudio.');
          }

          // Step 1 complete: immediately show the transcribed bubble in chat while proposals load!
          const attachedImg = imageBase64;
          const attachedMime = imageMime;
          const combinedText = input.trim() ? `${input.trim()} — ${transcript}` : transcript;
          setInput('');
          setImageBase64(null);
          setImageSizeKb(null);

          const userMsg: AgentMessage = {
            id: `u-voice-${Date.now()}`,
            role: 'user',
            text: combinedText,
            imagePreview: attachedImg ?? undefined,
            timestamp: new Date().toISOString(),
          };
          store.appendAgentMessage(userMsg);
          setIsTranscribing(false);

          // Step 2: run operator model without duplicating the user bubble
          await dispatchAgentTurn(combinedText, attachedImg, attachedMime, false);
        } catch (err) {
          setIsTranscribing(false);
          setError(err instanceof Error ? err.message : 'Erro ao processar áudio.');
        }
      };

      recorder.start();
      setIsRecording(true);
      setRecordSeconds(0);

      timerRef.current = window.setInterval(() => {
        setRecordSeconds((prev) => {
          const next = prev + 1;
          if (next >= MAX_AUDIO_SECONDS) {
            mediaRecorderRef.current?.stop();
            return MAX_AUDIO_SECONDS;
          }
          return next;
        });
      }, 1000);
    } catch {
      stopAudioResources();
      setError('Permissão do microfone negada. Libere o microfone no navegador para gravar.');
    }
  }

  function stopVoiceRecording() {
    if (mediaRecorderRef.current && mediaRecorderRef.current.state === 'recording') {
      mediaRecorderRef.current.stop();
    } else {
      stopAudioResources();
    }
  }

  // Render live, interactive cards directly inside the chat thread!
  function renderInlineCard(card: AgentInlineCardRef, idx: number) {
    if (card.type === 'task') {
      const task = state.tasks.find((t) => t.id === card.targetId);
      if (!task) return null;
      const proj = state.projects.find((p) => p.id === task.projectId);
      const doneCount = task.subtasks.filter((s) => s.done).length;
      return (
        <div
          key={`ic-task-${task.id}-${idx}`}
          className="rounded-2xl border border-white/[0.12] bg-[#0F1017] p-4 space-y-3"
        >
          <div className="flex items-start justify-between gap-3">
            <div className="flex items-start gap-2.5 min-w-0">
              <button
                type="button"
                onClick={() =>
                  store.updateTaskStatus(task.id, task.status === 'done' ? 'todo' : 'done')
                }
                aria-label={`Alternar status de ${task.title}`}
                className="mt-0.5 text-zinc-400 hover:text-emerald-400 shrink-0"
              >
                {task.status === 'done' ? (
                  <CheckCircle2 className="w-4 h-4 text-emerald-400" />
                ) : (
                  <Circle className="w-4 h-4" />
                )}
              </button>
              <div className="min-w-0">
                <p className="text-[11px] text-zinc-400">
                  {proj ? `${proj.name} · ` : ''}
                  {task.dueDate ? `Prazo ${task.dueDate}` : 'Sem data'}
                </p>
                <h4
                  className={`font-display text-sm font-semibold ${
                    task.status === 'done' ? 'line-through text-zinc-500' : 'text-white'
                  }`}
                >
                  {task.title}
                </h4>
              </div>
            </div>

            {onSelectTask && (
              <button
                type="button"
                onClick={() => {
                  onClose();
                  onSelectTask(task);
                }}
                className="inline-flex items-center gap-1 text-[11px] text-zinc-400 hover:text-white shrink-0"
              >
                <span>Abrir</span>
                <ArrowUpRight className="w-3.5 h-3.5" />
              </button>
            )}
          </div>

          {task.simplifiedSummary && (
            <p className="text-xs text-zinc-300 leading-relaxed">{task.simplifiedSummary}</p>
          )}

          {task.subtasks.length > 0 && (
            <div className="space-y-1.5 pt-2 border-t border-white/[0.06]">
              <p className="text-[11px] font-mono tabular-nums text-zinc-500">
                Checklist ({doneCount}/{task.subtasks.length}) — marque direto aqui:
              </p>
              {task.subtasks.map((st) => (
                <button
                  key={st.id}
                  type="button"
                  onClick={() => store.toggleTaskSubtask(task.id, st.id)}
                  className="w-full flex items-center gap-2.5 py-1 text-left group"
                >
                  <span
                    className={`w-4 h-4 rounded-md border flex items-center justify-center shrink-0 transition-colors ${
                      st.done
                        ? 'bg-emerald-500 border-emerald-500 text-black'
                        : 'border-white/25 text-transparent group-hover:border-white/50'
                    }`}
                  >
                    <Check className="w-3 h-3" />
                  </span>
                  <span
                    className={`text-xs ${
                      st.done ? 'line-through text-zinc-500' : 'text-zinc-200'
                    }`}
                  >
                    {st.title}
                  </span>
                </button>
              ))}
            </div>
          )}
        </div>
      );
    }

    if (card.type === 'workout') {
      const wk = state.workouts.find((w) => w.id === card.targetId) ?? state.workouts[0];
      if (!wk) return null;
      const allTrained = wk.muscles.every((m) => state.trainedMusclesToday.includes(m));
      return (
        <div
          key={`ic-wk-${wk.id}-${idx}`}
          className="rounded-2xl border border-white/[0.12] bg-[#0F1017] p-4 space-y-3"
        >
          <div className="flex items-center justify-between gap-3">
            <div>
              <p className="text-[11px] text-emerald-400 font-medium flex items-center gap-1.5">
                <Dumbbell className="w-3 h-3" />
                <span>{wk.weekday}</span>
              </p>
              <h4 className="font-display text-sm font-semibold text-white">{wk.title}</h4>
            </div>
            <button
              type="button"
              onClick={() => store.completeWorkoutSplit(wk.id)}
              className={`px-3 py-1.5 rounded-xl text-[11px] font-semibold transition-colors whitespace-nowrap ${
                allTrained
                  ? 'bg-emerald-500/20 text-emerald-300 border border-emerald-500/35'
                  : 'bg-white text-black hover:bg-zinc-200'
              }`}
            >
              {allTrained ? 'Treino concluído' : 'Marcar feito'}
            </button>
          </div>

          <div className="flex flex-wrap gap-1.5">
            {wk.muscles.map((m) => {
              const done = state.trainedMusclesToday.includes(m);
              return (
                <button
                  key={m}
                  type="button"
                  onClick={() => store.toggleMuscleToday(m)}
                  className={`inline-flex items-center gap-1 px-2.5 py-1 rounded-lg text-[11px] font-medium border transition-colors ${
                    done
                      ? 'border-emerald-500/40 bg-emerald-500/15 text-emerald-200'
                      : 'border-white/10 bg-white/[0.04] text-zinc-300 hover:text-white'
                  }`}
                >
                  {done && <Check className="w-3 h-3 text-emerald-400" />}
                  <span>{MUSCLE_SHORT[m]}</span>
                </button>
              );
            })}
          </div>
        </div>
      );
    }

    if (card.type === 'event') {
      const evt = state.events.find((e) => e.id === card.targetId);
      if (!evt) return null;
      return (
        <div
          key={`ic-evt-${evt.id}-${idx}`}
          className="rounded-2xl border border-white/[0.12] bg-[#0F1017] p-4 space-y-2.5"
        >
          <div className="flex items-start justify-between gap-2">
            <div>
              <p className="text-[11px] font-mono tabular-nums text-zinc-400">
                {evt.category} · {evt.date}
                {evt.time ? ` ${evt.time}` : ''}
              </p>
              <h4 className="font-display text-sm font-semibold text-white">{evt.title}</h4>
            </div>
            {onSelectEvent && (
              <button
                type="button"
                onClick={() => {
                  onClose();
                  onSelectEvent(evt);
                }}
                className="inline-flex items-center gap-1 text-[11px] text-zinc-400 hover:text-white"
              >
                <span>Abrir</span>
                <ArrowUpRight className="w-3.5 h-3.5" />
              </button>
            )}
          </div>
          <p className="text-xs text-zinc-400 flex items-center gap-1.5">
            <MapPin className="w-3.5 h-3.5 shrink-0" />
            <span>
              {evt.venueName} · {evt.cityUf}
            </span>
          </p>
          {evt.prepChecklist.length > 0 && (
            <div className="space-y-1 pt-2 border-t border-white/[0.06]">
              {evt.prepChecklist.map((item) => (
                <button
                  key={item.id}
                  type="button"
                  onClick={() => store.toggleEventChecklist(evt.id, item.id)}
                  className="w-full flex items-center gap-2 py-0.5 text-left"
                >
                  <span
                    className={`w-3.5 h-3.5 rounded border flex items-center justify-center shrink-0 ${
                      item.done
                        ? 'bg-emerald-500 border-emerald-500 text-black'
                        : 'border-white/25 text-transparent'
                    }`}
                  >
                    <Check className="w-2.5 h-2.5" />
                  </span>
                  <span
                    className={`text-xs ${
                      item.done ? 'line-through text-zinc-500' : 'text-zinc-200'
                    }`}
                  >
                    {item.title}
                  </span>
                </button>
              ))}
            </div>
          )}
        </div>
      );
    }

    if (card.type === 'appointment') {
      const apt = state.appointments.find((a) => a.id === card.targetId);
      if (!apt) return null;
      return (
        <div
          key={`ic-apt-${apt.id}-${idx}`}
          className="rounded-2xl border border-white/[0.12] bg-[#0F1017] p-3.5 flex items-center justify-between gap-3"
        >
          <div className="flex items-center gap-2.5 min-w-0">
            <Calendar className="w-4 h-4 text-sky-400 shrink-0" />
            <div className="min-w-0">
              <p className="text-xs font-medium text-white truncate">{apt.title}</p>
              <p className="text-[11px] text-zinc-400 truncate">
                {apt.category}
                {apt.location ? ` · ${apt.location}` : ''}
              </p>
            </div>
          </div>
          <span className="text-xs font-mono tabular-nums text-zinc-300 shrink-0">
            {apt.date} · {apt.startTime}
          </span>
        </div>
      );
    }

    return null;
  }

  return (
    <AnimatePresence>
      {open && (
        <motion.div
          initial={{ opacity: 0 }}
          animate={{ opacity: 1 }}
          exit={{ opacity: 0 }}
          className="fixed inset-0 z-50 flex justify-end bg-black/75 backdrop-blur-sm"
          onClick={onClose}
        >
          <motion.div
            initial={{ x: '100%' }}
            animate={{ x: 0 }}
            exit={{ x: '100%' }}
            transition={{ type: 'spring', stiffness: 360, damping: 34 }}
            onClick={(e) => e.stopPropagation()}
            className="w-full max-w-xl h-full bg-[#090A0E] border-l border-white/10 flex flex-col"
          >
            {/* Ultra-clean conversational header */}
            <div className="relative px-5 py-4 border-b border-white/[0.08] flex items-center justify-between gap-4">
              <div className="flex items-center gap-2.5 min-w-0">
                <span className="w-8 h-8 rounded-full bg-white text-black flex items-center justify-center shrink-0">
                  <Sparkles className="w-4 h-4" />
                </span>
                <div className="min-w-0">
                  <h2 className="font-display text-base font-semibold text-white truncate">
                    {state.appName} IA
                  </h2>
                  <p className="text-xs text-zinc-400 truncate">
                    Consulta, remarca, conclui treinos e abre fichas no chat
                  </p>
                </div>
              </div>

              <div className="flex items-center gap-1 shrink-0">
                <button
                  type="button"
                  onClick={() => setMenuOpen((v) => !v)}
                  aria-label="Opções da IA"
                  className="p-2 rounded-full text-zinc-400 hover:text-white hover:bg-white/[0.08] transition-colors"
                >
                  <MoreHorizontal className="w-4 h-4" />
                </button>
                <button
                  type="button"
                  onClick={onClose}
                  aria-label="Fechar"
                  className="p-2 rounded-full text-zinc-400 hover:text-white hover:bg-white/[0.08] transition-colors"
                >
                  <X className="w-4 h-4" />
                </button>
              </div>

              <AnimatePresence>
                {menuOpen && (
                  <motion.div
                    initial={{ opacity: 0, scale: 0.95, y: -4 }}
                    animate={{ opacity: 1, scale: 1, y: 0 }}
                    exit={{ opacity: 0, scale: 0.95, y: -4 }}
                    className="absolute right-5 top-14 z-20 w-60 rounded-2xl border border-white/12 bg-[#111218]/95 backdrop-blur-xl p-2 shadow-2xl space-y-1"
                  >
                    <button
                      type="button"
                      onClick={() => {
                        setUseWebSearch((v) => !v);
                        setMenuOpen(false);
                      }}
                      className="w-full flex items-center justify-between gap-2 px-3 py-2 rounded-xl text-xs text-zinc-200 hover:bg-white/[0.07]"
                    >
                      <span className="flex items-center gap-2">
                        <Globe className="w-3.5 h-3.5 text-sky-400" />
                        <span>Pesquisa na Web</span>
                      </span>
                      <span className="text-[11px] font-mono text-zinc-400">
                        {useWebSearch ? 'ON' : 'OFF'}
                      </span>
                    </button>
                    <button
                      type="button"
                      onClick={() => {
                        store.clearAgentHistory();
                        setMenuOpen(false);
                      }}
                      className="w-full flex items-center gap-2 px-3 py-2 rounded-xl text-xs text-zinc-300 hover:text-rose-300 hover:bg-white/[0.07]"
                    >
                      <Trash2 className="w-3.5 h-3.5" />
                      <span>Limpar conversa</span>
                    </button>
                  </motion.div>
                )}
              </AnimatePresence>
            </div>

            {/* Conversation Stream */}
            <div className="flex-1 overflow-y-auto px-5 py-5 space-y-5">
              {state.agentMessages.map((msg) => {
                const pendingProposals = (msg.proposals ?? []).filter(
                  (p) => !p.applied && !p.dismissed
                );
                return (
                  <div
                    key={msg.id}
                    className={`flex flex-col gap-3 ${
                      msg.role === 'user' ? 'items-end' : 'items-start'
                    }`}
                  >
                    <div
                      className={`max-w-[90%] rounded-2xl px-4 py-3 text-sm leading-relaxed space-y-2.5 ${
                        msg.role === 'user'
                          ? 'bg-white text-black font-medium'
                          : 'bg-[#121319] border border-white/[0.08] text-zinc-100'
                      }`}
                    >
                      {msg.imagePreview && (
                        <img
                          src={msg.imagePreview}
                          alt="Print enviado"
                          className="max-h-48 rounded-xl border border-black/10 object-contain"
                        />
                      )}
                      <p className="whitespace-pre-wrap">{msg.text}</p>

                      {msg.sources && msg.sources.length > 0 && (
                        <div className="pt-2 border-t border-white/[0.08] space-y-1">
                          <p className="text-[11px] text-zinc-400">Fontes:</p>
                          <div className="flex flex-wrap gap-2">
                            {msg.sources.slice(0, 4).map((src) => (
                              <a
                                key={src.url}
                                href={src.url}
                                target="_blank"
                                rel="noreferrer"
                                className="inline-flex items-center gap-1 text-[11px] text-sky-400 hover:text-sky-300 underline underline-offset-2"
                              >
                                <span className="truncate max-w-[200px]">{src.title}</span>
                                <ExternalLink className="w-3 h-3 shrink-0" />
                              </a>
                            ))}
                          </div>
                        </div>
                      )}
                    </div>

                    {/* Interactive Live Cards Directly Inside Chat */}
                    {msg.inlineCards && msg.inlineCards.length > 0 && (
                      <div className="w-full space-y-2.5">
                        {msg.inlineCards.map((card, idx) => renderInlineCard(card, idx))}
                      </div>
                    )}

                    {/* Visual Proposal Preview Cards (Create & Mutate) */}
                    {msg.proposals && msg.proposals.length > 0 && (
                      <div className="w-full space-y-2.5">
                        {pendingProposals.length > 1 && (
                          <div className="flex justify-end">
                            <button
                              type="button"
                              onClick={() => {
                                for (const p of pendingProposals) {
                                  store.applyProposal(msg.id, p.id);
                                }
                              }}
                              className="inline-flex items-center gap-1.5 px-3.5 py-1.5 text-xs font-semibold rounded-xl bg-emerald-400 text-black hover:bg-emerald-300 transition-colors"
                            >
                              <CheckCheck className="w-3.5 h-3.5" />
                              <span>Confirmar todos ({pendingProposals.length})</span>
                            </button>
                          </div>
                        )}

                        {msg.proposals.map((prop) => {
                          if (prop.dismissed) return null;
                          const duplicateMatch =
                            !prop.applied && prop.kind === 'create_transaction'
                              ? findDuplicateTransaction(state.transactions, {
                                  title: prop.title,
                                  amount: Number(prop.amount ?? prop.estimatedCost ?? 0),
                                  date: prop.dueDate,
                                  type: prop.transactionType ?? 'expense',
                                })
                              : null;

                          return (
                            <motion.div
                              key={prop.id}
                              layout
                              className={`rounded-2xl border p-4 space-y-3 ${
                                prop.applied
                                  ? 'border-emerald-500/30 bg-emerald-500/[0.06]'
                                  : 'border-white/[0.12] bg-[#101118]'
                              }`}
                            >
                              <div className="flex items-start justify-between gap-3">
                                <div className="space-y-0.5 min-w-0">
                                  <p className="text-[11px] text-sky-400 font-medium">
                                    {KIND_LABELS[prop.kind] ?? prop.summaryLabel}
                                    {prop.projectName ? ` · ${prop.projectName}` : ''}
                                  </p>
                                  <h4 className="font-display text-base font-semibold text-white">
                                    {prop.title}
                                  </h4>
                                </div>
                                {prop.dueDate && (
                                  <span className="text-xs font-mono tabular-nums text-zinc-400 shrink-0">
                                    {prop.dueDate}
                                    {prop.time ? ` ${prop.time}` : ''}
                                  </span>
                                )}
                              </div>

                              {duplicateMatch && (
                                <div className="rounded-xl border border-amber-500/35 bg-amber-500/10 px-3 py-2 flex items-start gap-2 text-xs text-amber-200">
                                  <AlertTriangle className="w-3.5 h-3.5 text-amber-400 mt-0.5 shrink-0" />
                                  <span>
                                    Possível duplicidade: já existe{' '}
                                    <strong>{duplicateMatch.title}</strong> ({formatBRL(duplicateMatch.amount)}{' '}
                                    em {duplicateMatch.date}).
                                  </span>
                                </div>
                              )}

                              {prop.muscles && prop.muscles.length > 0 && (
                                <div className="flex flex-wrap gap-1.5">
                                  {prop.muscles.map((m) => (
                                    <span
                                      key={m}
                                      className="px-2.5 py-0.5 rounded-lg bg-white/[0.06] border border-white/10 text-[11px] text-zinc-200"
                                    >
                                      {MUSCLE_SHORT[m] ?? m}
                                    </span>
                                  ))}
                                </div>
                              )}

                              {prop.description && (
                                <p className="text-xs text-zinc-300 leading-relaxed">
                                  {prop.description}
                                </p>
                              )}

                              {(prop.venueName || prop.address || prop.cityUf) && (
                                <p className="text-xs text-zinc-400 flex items-center gap-1.5">
                                  <MapPin className="w-3.5 h-3.5 shrink-0" />
                                  <span>
                                    {[prop.venueName, prop.address, prop.cityUf]
                                      .filter(Boolean)
                                      .join(' · ')}
                                  </span>
                                </p>
                              )}

                              {(prop.estimatedCost !== undefined || prop.amount !== undefined) && (
                                <p className="text-xs font-mono tabular-nums text-zinc-300">
                                  {prop.kind === 'adjust_balance' ? 'Novo saldo real: ' : 'Valor: '}
                                  {formatBRL(Number(prop.amount ?? prop.estimatedCost ?? 0))}
                                  {prop.kind === 'create_event'
                                    ? ' · estimativa editável'
                                    : ''}
                                </p>
                              )}

                              {prop.subtasks && prop.subtasks.length > 0 && (
                                <ul className="space-y-1 border-t border-white/[0.06] pt-2.5 text-xs text-zinc-300">
                                  {prop.subtasks.map((st, idx) => (
                                    <li key={idx} className="flex items-start gap-2">
                                      <span className="text-zinc-500 font-mono">{idx + 1}.</span>
                                      <span>{st}</span>
                                    </li>
                                  ))}
                                </ul>
                              )}

                              <div className="pt-2 border-t border-white/[0.06] flex items-center justify-between gap-2">
                                {prop.applied ? (
                                  <span className="inline-flex items-center gap-1.5 text-xs font-medium text-emerald-400">
                                    <Check className="w-3.5 h-3.5" />
                                    <span>Aplicado no {state.appName}</span>
                                  </span>
                                ) : (
                                  <>
                                    <button
                                      type="button"
                                      onClick={() => store.dismissProposal(msg.id, prop.id)}
                                      className="text-xs text-zinc-400 hover:text-zinc-200"
                                    >
                                      Descartar
                                    </button>
                                    <button
                                      type="button"
                                      onClick={() => store.applyProposal(msg.id, prop.id)}
                                      className="inline-flex items-center gap-1.5 px-3.5 py-1.5 text-xs font-semibold rounded-xl bg-white text-black hover:bg-zinc-200 transition-colors"
                                    >
                                      <Check className="w-3.5 h-3.5" />
                                      <span>{duplicateMatch ? 'Confirmar mesmo assim' : 'Confirmar'}</span>
                                    </button>
                                  </>
                                )}
                              </div>
                            </motion.div>
                          );
                        })}
                      </div>
                    )}
                  </div>
                );
              })}

              {(isSending || isTranscribing) && (
                <div className="flex items-center gap-2.5 text-xs text-zinc-400">
                  <Loader2 className="w-4 h-4 animate-spin text-white" />
                  <span>
                    {isTranscribing
                      ? 'Transcrevendo seu áudio...'
                      : useWebSearch
                      ? 'Pesquisando na web e organizando...'
                      : 'Montando propostas...'}
                  </span>
                </div>
              )}

              {error && (
                <div className="rounded-xl border border-rose-500/30 bg-rose-500/10 px-4 py-3 text-xs text-rose-200">
                  {error}
                </div>
              )}

              <div ref={bottomRef} />
            </div>

            {/* Minimal Composer Footer */}
            <form
              onSubmit={handleSend}
              onPaste={handlePaste}
              className="p-4 border-t border-white/[0.08] bg-[#0B0C11] space-y-2.5"
            >
              {(imageBase64 || isCompressing) && (
                <div className="flex items-center justify-between gap-3 p-2.5 rounded-xl border border-white/10 bg-[#121319]">
                  <div className="flex items-center gap-2.5 min-w-0">
                    {imageBase64 ? (
                      <img
                        src={imageBase64}
                        alt="Print anexado"
                        className="w-10 h-10 rounded-lg object-cover shrink-0"
                      />
                    ) : (
                      <div className="w-10 h-10 rounded-lg bg-white/[0.06] flex items-center justify-center shrink-0">
                        <Loader2 className="w-4 h-4 animate-spin text-zinc-300" />
                      </div>
                    )}
                    <div className="min-w-0">
                      <p className="text-xs text-zinc-200 truncate">
                        {isCompressing ? 'Otimizando imagem...' : 'Foto pronta para envio'}
                      </p>
                      {imageSizeKb && !isCompressing && (
                        <p className="text-[11px] font-mono tabular-nums text-zinc-500">
                          Comprimida · {imageSizeKb} KB
                        </p>
                      )}
                    </div>
                  </div>
                  <button
                    type="button"
                    onClick={() => {
                      setImageBase64(null);
                      setImageSizeKb(null);
                    }}
                    className="p-1 text-zinc-400 hover:text-white"
                  >
                    <X className="w-4 h-4" />
                  </button>
                </div>
              )}

              {isRecording && (
                <div className="flex items-center justify-between gap-3 px-3.5 py-2.5 rounded-xl border border-rose-500/35 bg-rose-500/10">
                  <div className="flex items-center gap-2.5">
                    <span className="w-2.5 h-2.5 rounded-full bg-rose-400" />
                    <span className="text-xs font-medium text-rose-100">Gravando áudio (Opus)</span>
                  </div>
                  <span className="text-xs font-mono tabular-nums text-rose-200">
                    {formatTimer(recordSeconds)} / {formatTimer(MAX_AUDIO_SECONDS)}
                  </span>
                </div>
              )}

              <div className="flex items-end gap-2">
                <button
                  type="button"
                  onClick={() => fileRef.current?.click()}
                  disabled={isRecording}
                  title="Anexar print ou foto"
                  aria-label="Anexar print ou foto"
                  className="h-11 w-11 rounded-xl border border-white/10 bg-white/[0.04] hover:bg-white/[0.1] disabled:opacity-40 text-zinc-200 flex items-center justify-center shrink-0 transition-colors"
                >
                  <ImagePlus className="w-4 h-4" />
                </button>
                <input
                  ref={fileRef}
                  type="file"
                  accept="image/*"
                  className="hidden"
                  onChange={(e) => {
                    const f = e.target.files?.[0];
                    if (f) void handleFileSelected(f);
                    e.target.value = '';
                  }}
                />

                <button
                  type="button"
                  onClick={isRecording ? stopVoiceRecording : startVoiceRecording}
                  disabled={isSending || isTranscribing}
                  title={isRecording ? 'Parar e transcrever' : 'Gravar áudio (até 90s)'}
                  aria-label={isRecording ? 'Parar gravação' : 'Gravar áudio'}
                  className={`h-11 w-11 rounded-xl border flex items-center justify-center shrink-0 transition-colors ${
                    isRecording
                      ? 'border-rose-400 bg-rose-500 text-white hover:bg-rose-400'
                      : 'border-white/10 bg-white/[0.04] hover:bg-white/[0.1] text-zinc-200 disabled:opacity-40'
                  }`}
                >
                  {isRecording ? <Square className="w-4 h-4" /> : <Mic className="w-4 h-4" />}
                </button>

                <textarea
                  rows={1}
                  value={input}
                  onChange={(e) => setInput(e.target.value)}
                  onKeyDown={(e) => {
                    if (e.key === 'Enter' && !e.shiftKey) {
                      e.preventDefault();
                      void handleSend();
                    }
                  }}
                  placeholder={
                    isRecording
                      ? 'Fale naturalmente e toque no quadrado para enviar...'
                      : useWebSearch
                      ? 'Pergunte, planeje ou pesquise na web...'
                      : 'Fale, mande foto de PIX/Teams + frase curta ou peça algo...'
                  }
                  className="flex-1 rounded-xl border border-white/10 bg-[#070709] px-3.5 py-2.5 text-sm text-white placeholder:text-zinc-500 focus:outline-none focus:border-white/30 resize-none min-h-[44px]"
                />

                <button
                  type="submit"
                  disabled={isSending || isTranscribing || isRecording || (!input.trim() && !imageBase64)}
                  aria-label="Enviar"
                  className="h-11 w-11 rounded-xl bg-white text-black hover:bg-zinc-200 disabled:opacity-40 flex items-center justify-center transition-colors shrink-0"
                >
                  <Send className="w-4 h-4" />
                </button>
              </div>
            </form>
          </motion.div>
        </motion.div>
      )}
    </AnimatePresence>
  );
}
