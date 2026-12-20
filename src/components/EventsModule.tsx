import { useRef, useState } from 'react';
import { AnimatePresence, motion } from 'motion/react';
import {
  AlertCircle,
  Camera,
  Check,
  ExternalLink,
  Image as ImageIcon,
  Link2,
  Loader2,
  MapPin,
  Sparkles,
  Trash2,
  X,
} from 'lucide-react';
import { getTodayIso } from '../data/seedData';
import type { KairoStore } from '../store/useKairoStore';
import type { EventItem } from '../types/kairo';

interface EventsModuleProps {
  store: KairoStore;
  selectedEvent: EventItem | null;
  onSelectEvent: (evt: EventItem | null) => void;
  onAmbientChange: (hex: string | null) => void;
  onOpenAgent: (presetPrompt?: string, enableWebSearch?: boolean, autoPickImage?: boolean) => void;
}

interface EventDraftState {
  title: string;
  category: EventItem['category'];
  date: string;
  time: string;
  venueName: string;
  address: string;
  cityUf: string;
  mapsUrl: string;
  ticketUrl: string;
  estimatedCost: string;
  costNote: string;
  ambientHex: string;
  description: string;
  prepChecklist: string[];
}

function formatBRL(v: number) {
  return new Intl.NumberFormat('pt-BR', { style: 'currency', currency: 'BRL' }).format(v);
}

export function EventsModule({
  store,
  selectedEvent,
  onSelectEvent,
  onAmbientChange,
  onOpenAgent,
}: EventsModuleProps) {
  const { state } = store;
  const [categoryFilter, setCategoryFilter] = useState<string>('all');
  const fileInputRef = useRef<HTMLInputElement | null>(null);
  const queryInputRef = useRef<HTMLInputElement | null>(null);

  // Quick-capture by Link / Name + Closed-link fallback
  const [showQuickCapture, setShowQuickCapture] = useState(false);
  const [captureInput, setCaptureInput] = useState('');
  const [isEnriching, setIsEnriching] = useState(false);
  const [closedFallbackMsg, setClosedFallbackMsg] = useState<string | null>(null);
  const [enrichError, setEnrichError] = useState<string | null>(null);
  const [draft, setDraft] = useState<EventDraftState | null>(null);

  const liveEvent = selectedEvent
    ? state.events.find((e) => e.id === selectedEvent.id) ?? null
    : null;

  const categories = ['all', 'Tech', 'Corrida', 'Viagem', 'Show', 'Bar', 'Social'];
  const filtered = state.events
    .filter((e) => categoryFilter === 'all' || e.category === categoryFilter)
    .sort((a, b) => a.date.localeCompare(b.date));

  const totalEstimated = filtered.reduce((acc, e) => acc + e.estimatedCost, 0);

  function handleCoverUpload(evtId: string, file: File) {
    const reader = new FileReader();
    reader.onload = () => {
      if (typeof reader.result === 'string') {
        store.updateEvent(evtId, { coverUrl: reader.result });
      }
    };
    reader.readAsDataURL(file);
  }

  async function handleEnrichEvent(e: React.FormEvent) {
    e.preventDefault();
    const q = captureInput.trim();
    if (!q || isEnriching) return;
    setIsEnriching(true);
    setClosedFallbackMsg(null);
    setEnrichError(null);
    setDraft(null);
    try {
      const res = await fetch('/api/events/enrich', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ input: q }),
      });
      const data = await res.json();
      if (!res.ok) {
        throw new Error(data.error || 'Não foi possível buscar dados do evento.');
      }
      if (data.closedLinkDetected || !data.draft) {
        setClosedFallbackMsg(
          data.fallbackReason ||
            'Esse link não expõe detalhes na busca web. Envie um print do evento ou informe nome e cidade.'
        );
        return;
      }
      setDraft({
        title: data.draft.title || '',
        category: data.draft.category || 'Social',
        date: data.draft.date || getTodayIso(3),
        time: data.draft.time || '19:00',
        venueName: data.draft.venueName || '',
        address: data.draft.address || '',
        cityUf: data.draft.cityUf || 'São Paulo, SP',
        mapsUrl: data.draft.mapsUrl || '',
        ticketUrl: data.draft.ticketUrl || '',
        estimatedCost: String(data.draft.estimatedCost ?? 0),
        costNote: data.draft.costNote || 'Estimativa da IA — rascunho editável',
        ambientHex: data.draft.ambientHex || '#38BDF8',
        description: data.draft.description || '',
        prepChecklist: Array.isArray(data.draft.prepChecklist) ? data.draft.prepChecklist : [],
      });
    } catch (err) {
      setEnrichError(err instanceof Error ? err.message : 'Erro ao buscar evento.');
    } finally {
      setIsEnriching(false);
    }
  }

  function handleSaveDraft(e: React.FormEvent) {
    e.preventDefault();
    if (!draft || !draft.title.trim()) return;
    const costNum = Math.max(0, Number(draft.estimatedCost.replace(',', '.')) || 0);
    const venue = draft.venueName.trim() || draft.title.trim();
    const city = draft.cityUf.trim() || 'São Paulo, SP';
    const addr = draft.address.trim() || venue;

    store.addEvent({
      title: draft.title.trim(),
      category: draft.category,
      date: draft.date || getTodayIso(3),
      time: draft.time || undefined,
      venueName: venue,
      address: addr,
      cityUf: city,
      mapsUrl:
        draft.mapsUrl ||
        `https://www.google.com/maps/search/?api=1&query=${encodeURIComponent(
          `${venue} ${addr} ${city}`
        )}`,
      ticketUrl: draft.ticketUrl || undefined,
      estimatedCost: costNum,
      monochromeCover: true,
      ambientHex: draft.ambientHex,
      description: draft.description.trim() || 'Evento salvo pelo NOTYR.',
      prepChecklist: draft.prepChecklist.map((title, idx) => ({
        id: `ep-${Date.now()}-${idx}`,
        title,
        done: false,
      })),
    });

    setShowQuickCapture(false);
    setCaptureInput('');
    setDraft(null);
    setClosedFallbackMsg(null);
  }

  return (
    <div className="space-y-6 pb-24 lg:pb-10">
      {/* Header Toolbar */}
      <div className="flex flex-col md:flex-row md:items-center justify-between gap-4">
        <div className="inline-flex items-center gap-1 p-1 rounded-xl border border-white/[0.08] bg-[#0D0E12] overflow-x-auto max-w-full">
          {categories.map((cat) => (
            <button
              key={cat}
              type="button"
              onClick={() => setCategoryFilter(cat)}
              className={`px-3.5 py-1.5 text-xs font-medium rounded-lg transition-colors whitespace-nowrap shrink-0 ${
                categoryFilter === cat ? 'bg-white text-black' : 'text-zinc-400 hover:text-white'
              }`}
            >
              {cat === 'all' ? 'Todos' : cat}
            </button>
          ))}
        </div>

        <div className="flex items-center gap-2.5 flex-wrap">
          <span className="text-xs font-mono tabular-nums text-zinc-400 hidden sm:inline">
            Previsto: {formatBRL(totalEstimated)}
          </span>
          <button
            type="button"
            onClick={() =>
              onOpenAgent(
                'Quero planejar um novo evento ou viagem. Me sugira ou pesquise endereço, custo estimado e checklist completo para eu confirmar.',
                true
              )
            }
            className="inline-flex items-center gap-1.5 px-3.5 py-2 text-xs font-medium rounded-xl border border-white/10 bg-white/[0.04] hover:bg-white/[0.09] text-zinc-200 transition-colors whitespace-nowrap shrink-0"
          >
            <Sparkles className="w-3.5 h-3.5" />
            <span>Sugerir com IA</span>
          </button>
          <button
            type="button"
            onClick={() => {
              setClosedFallbackMsg(null);
              setEnrichError(null);
              setDraft(null);
              setShowQuickCapture(true);
            }}
            className="inline-flex items-center gap-1.5 px-4 py-2 text-xs font-semibold rounded-xl bg-white text-black hover:bg-zinc-200 transition-colors whitespace-nowrap shrink-0"
          >
            <Link2 className="w-3.5 h-3.5" />
            <span>Link / Print</span>
          </button>
        </div>
      </div>

      {/* Poster & Typographic Event Grid */}
      <div className="grid grid-cols-1 md:grid-cols-2 xl:grid-cols-3 gap-5">
        {filtered.map((evt) => {
          const donePrep = evt.prepChecklist.filter((p) => p.done).length;
          return (
            <motion.button
              key={evt.id}
              type="button"
              layout
              whileHover={{ y: -3 }}
              transition={{ duration: 0.18, ease: [0.16, 1, 0.3, 1] }}
              onMouseEnter={() => onAmbientChange(evt.ambientHex)}
              onMouseLeave={() => onAmbientChange(null)}
              onClick={() => onSelectEvent(evt)}
              className="group relative rounded-2xl border border-white/[0.09] bg-[#0D0E12] overflow-hidden text-left flex flex-col justify-between min-h-[290px]"
            >
              {evt.coverUrl ? (
                <>
                  <img
                    src={evt.coverUrl}
                    alt={evt.title}
                    referrerPolicy="no-referrer"
                    className={`absolute inset-0 w-full h-full object-cover transition-transform duration-500 group-hover:scale-105 ${
                      evt.monochromeCover ? 'grayscale contrast-125' : ''
                    }`}
                  />
                  <div className="absolute inset-0 bg-gradient-to-t from-[#060608] via-[#060608]/70 to-[#060608]/25" />
                </>
              ) : (
                <div
                  className="absolute inset-0 opacity-25"
                  style={{
                    background: `radial-gradient(circle at 85% 15%, ${evt.ambientHex}55, transparent 60%)`,
                  }}
                />
              )}

              <div className="relative z-10 p-5 flex items-center justify-between text-xs text-zinc-300">
                <span className="font-medium">{evt.category}</span>
                <span className="font-mono tabular-nums text-zinc-300">
                  {evt.date}
                  {evt.time ? ` · ${evt.time}` : ''}
                </span>
              </div>

              <div className="relative z-10 p-5 pt-16 space-y-2">
                <h3 className="font-display text-xl font-semibold text-white leading-tight">
                  {evt.title}
                </h3>
                <p className="text-xs text-zinc-300 flex items-center gap-1.5">
                  <MapPin className="w-3.5 h-3.5 shrink-0 text-zinc-400" />
                  <span className="truncate">
                    {evt.venueName} · {evt.cityUf}
                  </span>
                </p>
                <div className="pt-2 border-t border-white/10 flex items-center justify-between text-xs font-mono tabular-nums text-zinc-400">
                  <span>{formatBRL(evt.estimatedCost)}</span>
                  <span>
                    {donePrep}/{evt.prepChecklist.length} preparativos
                  </span>
                </div>
              </div>
            </motion.button>
          );
        })}
      </div>

      {filtered.length === 0 && (
        <div className="rounded-2xl border border-white/[0.08] bg-[#0D0E12] p-12 text-center space-y-3">
          <p className="text-sm text-zinc-300">Nenhum evento nesta categoria.</p>
          <button
            type="button"
            onClick={() =>
              onOpenAgent('Pesquise eventos legais de tecnologia ou corridas para mim', true)
            }
            className="text-xs text-white underline underline-offset-4"
          >
            Pedir sugestões reais para o Agente IA →
          </button>
        </div>
      )}

      {/* Full Immersive Event Detail Drawer */}
      <AnimatePresence>
        {liveEvent && (
          <motion.div
            initial={{ opacity: 0 }}
            animate={{ opacity: 1 }}
            exit={{ opacity: 0 }}
            className="fixed inset-0 z-50 flex justify-end bg-black/75 backdrop-blur-sm"
            onClick={() => onSelectEvent(null)}
          >
            <motion.div
              initial={{ x: '100%' }}
              animate={{ x: 0 }}
              exit={{ x: '100%' }}
              transition={{ type: 'spring', stiffness: 360, damping: 34 }}
              onClick={(e) => e.stopPropagation()}
              className="w-full max-w-2xl bg-[#090A0E] border-l border-white/10 h-full overflow-y-auto flex flex-col"
            >
              {/* Hero Cover */}
              <div className="relative h-64 shrink-0 bg-[#111218] overflow-hidden">
                {liveEvent.coverUrl ? (
                  <>
                    <img
                      src={liveEvent.coverUrl}
                      alt={liveEvent.title}
                      referrerPolicy="no-referrer"
                      className={`w-full h-full object-cover ${
                        liveEvent.monochromeCover ? 'grayscale contrast-125' : ''
                      }`}
                    />
                    <div className="absolute inset-0 bg-gradient-to-t from-[#090A0E] via-[#090A0E]/55 to-transparent" />
                  </>
                ) : (
                  <div
                    className="w-full h-full"
                    style={{
                      background: `radial-gradient(circle at 80% 20%, ${liveEvent.ambientHex}44, #090A0E 70%)`,
                    }}
                  />
                )}

                <div className="absolute top-4 left-4 right-4 flex items-center justify-between gap-2">
                  <div className="flex items-center gap-2">
                    <button
                      type="button"
                      onClick={() => fileInputRef.current?.click()}
                      className="inline-flex items-center gap-1.5 px-3 py-1.5 text-xs font-medium rounded-lg bg-black/60 backdrop-blur-md border border-white/15 text-white hover:bg-black/80"
                    >
                      <ImageIcon className="w-3.5 h-3.5" />
                      <span>{liveEvent.coverUrl ? 'Trocar capa' : 'Adicionar capa'}</span>
                    </button>
                    {liveEvent.coverUrl && (
                      <button
                        type="button"
                        onClick={() =>
                          store.updateEvent(liveEvent.id, {
                            monochromeCover: !liveEvent.monochromeCover,
                          })
                        }
                        className="px-3 py-1.5 text-xs font-medium rounded-lg bg-black/60 backdrop-blur-md border border-white/15 text-zinc-200 hover:text-white"
                      >
                        {liveEvent.monochromeCover ? 'Ver colorido' : 'Filtro P&B'}
                      </button>
                    )}
                    <input
                      ref={fileInputRef}
                      type="file"
                      accept="image/*"
                      className="hidden"
                      onChange={(e) => {
                        const f = e.target.files?.[0];
                        if (f) handleCoverUpload(liveEvent.id, f);
                      }}
                    />
                  </div>

                  <button
                    type="button"
                    onClick={() => onSelectEvent(null)}
                    aria-label="Fechar"
                    className="p-2 rounded-lg bg-black/60 backdrop-blur-md border border-white/15 text-white"
                  >
                    <X className="w-4 h-4" />
                  </button>
                </div>

                <div className="absolute bottom-4 left-6 right-6">
                  <p className="text-xs text-zinc-300">
                    {liveEvent.category} · {liveEvent.date}
                    {liveEvent.time ? ` às ${liveEvent.time}` : ''}
                  </p>
                  <h2 className="font-display text-2xl md:text-3xl font-semibold text-white mt-1">
                    {liveEvent.title}
                  </h2>
                </div>
              </div>

              {/* Body */}
              <div className="p-6 space-y-6 flex-1">
                <p className="text-sm text-zinc-300 leading-relaxed">{liveEvent.description}</p>

                {/* Metrics Strip */}
                <div className="grid grid-cols-3 gap-3 border-y border-white/[0.08] py-4">
                  <div>
                    <p className="text-xs text-zinc-500">Data</p>
                    <p className="font-mono tabular-nums text-sm font-medium text-white mt-0.5">
                      {liveEvent.date}
                    </p>
                  </div>
                  <div>
                    <p className="text-xs text-zinc-500">Horário</p>
                    <p className="font-mono tabular-nums text-sm font-medium text-white mt-0.5">
                      {liveEvent.time || 'A definir'}
                    </p>
                  </div>
                  <div>
                    <p className="text-xs text-zinc-500">Custo estimado</p>
                    <p className="font-mono tabular-nums text-sm font-medium text-white mt-0.5">
                      {formatBRL(liveEvent.estimatedCost)}
                    </p>
                  </div>
                </div>

                {/* Location + Zero-Friction Google Maps Preview Card */}
                <div className="rounded-2xl border border-white/[0.08] bg-[#0F1016] p-4 flex flex-col sm:flex-row sm:items-center justify-between gap-4">
                  <div className="space-y-1">
                    <p className="text-xs text-zinc-400">Localização</p>
                    <p className="text-sm font-semibold text-white">{liveEvent.venueName}</p>
                    <p className="text-xs text-zinc-400">
                      {liveEvent.address} · {liveEvent.cityUf}
                    </p>
                  </div>
                  <a
                    href={
                      liveEvent.mapsUrl ||
                      `https://www.google.com/maps/search/?api=1&query=${encodeURIComponent(
                        `${liveEvent.venueName} ${liveEvent.address} ${liveEvent.cityUf}`
                      )}`
                    }
                    target="_blank"
                    rel="noreferrer"
                    className="inline-flex items-center gap-1.5 px-4 py-2 text-xs font-semibold rounded-xl bg-white text-black hover:bg-zinc-200 transition-colors whitespace-nowrap shrink-0"
                  >
                    <MapPin className="w-3.5 h-3.5" />
                    <span>Abrir no Maps</span>
                    <ExternalLink className="w-3 h-3" />
                  </a>
                </div>

                {/* Interactive Prep Checklist */}
                <div className="space-y-3">
                  <div className="flex items-center justify-between">
                    <h3 className="font-display text-sm font-semibold text-white">
                      Checklist de preparativos
                    </h3>
                    <span className="text-xs font-mono tabular-nums text-zinc-400">
                      {liveEvent.prepChecklist.filter((p) => p.done).length}/
                      {liveEvent.prepChecklist.length}
                    </span>
                  </div>
                  <div className="space-y-2">
                    {liveEvent.prepChecklist.map((item) => (
                      <button
                        key={item.id}
                        type="button"
                        onClick={() => store.toggleEventChecklist(liveEvent.id, item.id)}
                        className="w-full flex items-center gap-3 p-3 rounded-xl border border-white/[0.08] bg-[#0E0F14] hover:border-white/20 text-left transition-colors"
                      >
                        <span
                          className={`w-4 h-4 rounded-md border flex items-center justify-center shrink-0 ${
                            item.done
                              ? 'bg-emerald-500 border-emerald-500 text-black'
                              : 'border-white/25 text-transparent'
                          }`}
                        >
                          <Check className="w-3 h-3" />
                        </span>
                        <span
                          className={`text-sm ${
                            item.done ? 'line-through text-zinc-500' : 'text-zinc-100'
                          }`}
                        >
                          {item.title}
                        </span>
                      </button>
                    ))}
                  </div>
                </div>
              </div>

              <div className="p-5 border-t border-white/[0.08] flex items-center justify-between">
                <button
                  type="button"
                  onClick={() => {
                    store.deleteEvent(liveEvent.id);
                    onSelectEvent(null);
                  }}
                  className="inline-flex items-center gap-1.5 text-xs text-rose-400 hover:text-rose-300"
                >
                  <Trash2 className="w-3.5 h-3.5" />
                  <span>Excluir evento</span>
                </button>
                <button
                  type="button"
                  onClick={() => onSelectEvent(null)}
                  className="px-4 py-2 text-xs font-semibold rounded-xl bg-white text-black hover:bg-zinc-200"
                >
                  Fechar
                </button>
              </div>
            </motion.div>
          </motion.div>
        )}
      </AnimatePresence>

      {/* Quick-Capture Event Modal (Link / Name + Closed-Link Fallback + Editable Cost Draft) */}
      <AnimatePresence>
        {showQuickCapture && (
          <motion.div
            initial={{ opacity: 0 }}
            animate={{ opacity: 1 }}
            exit={{ opacity: 0 }}
            className="fixed inset-0 z-50 flex items-center justify-center bg-black/75 backdrop-blur-sm p-4"
            onClick={() => setShowQuickCapture(false)}
          >
            <motion.div
              initial={{ opacity: 0, scale: 0.96 }}
              animate={{ opacity: 1, scale: 1 }}
              exit={{ opacity: 0, scale: 0.96 }}
              onClick={(e) => e.stopPropagation()}
              className="w-full max-w-lg max-h-[90vh] overflow-y-auto rounded-2xl border border-white/10 bg-[#0D0E12] p-6 space-y-4"
            >
              <div className="flex items-start justify-between gap-3">
                <div>
                  <h2 className="font-display text-lg font-semibold text-white">
                    Adicionar evento sem preguiça
                  </h2>
                  <p className="text-xs text-zinc-400 mt-0.5">
                    Cole um link público ou digite nome + cidade para preenchimento automático.
                  </p>
                </div>
                <button
                  type="button"
                  onClick={() => setShowQuickCapture(false)}
                  className="p-1.5 text-zinc-400 hover:text-white"
                >
                  <X className="w-4 h-4" />
                </button>
              </div>

              <form onSubmit={handleEnrichEvent} className="flex gap-2">
                <input
                  ref={queryInputRef}
                  type="text"
                  value={captureInput}
                  onChange={(e) => setCaptureInput(e.target.value)}
                  placeholder="https://sympla.com.br/... ou 'SP Tech Summit São Paulo'"
                  className="flex-1 rounded-xl border border-white/10 bg-[#070709] px-3.5 py-2.5 text-xs text-white placeholder:text-zinc-500 focus:outline-none focus:border-white/30"
                />
                <button
                  type="submit"
                  disabled={isEnriching || !captureInput.trim()}
                  className="px-4 py-2.5 text-xs font-semibold rounded-xl bg-white text-black hover:bg-zinc-200 disabled:opacity-40 whitespace-nowrap shrink-0 inline-flex items-center gap-1.5"
                >
                  {isEnriching ? (
                    <Loader2 className="w-3.5 h-3.5 animate-spin" />
                  ) : (
                    <Sparkles className="w-3.5 h-3.5" />
                  )}
                  <span>Buscar</span>
                </button>
              </form>

              {enrichError && (
                <div className="rounded-xl border border-rose-500/30 bg-rose-500/10 px-3.5 py-2.5 text-xs text-rose-200">
                  {enrichError}
                </div>
              )}

              {/* Explicit Zero-Hallucination Closed-Link Fallback */}
              {closedFallbackMsg && (
                <div className="rounded-2xl border border-amber-500/30 bg-amber-500/[0.08] p-4 space-y-3">
                  <div className="flex items-start gap-2.5">
                    <AlertCircle className="w-4 h-4 text-amber-400 shrink-0 mt-0.5" />
                    <p className="text-xs text-amber-100 leading-relaxed">{closedFallbackMsg}</p>
                  </div>
                  <div className="flex flex-wrap items-center gap-2">
                    <button
                      type="button"
                      onClick={() => {
                        setShowQuickCapture(false);
                        onOpenAgent(
                          'Extraia os dados deste evento (título, data, horário, local, cidade, estimativa de custo e preparativos) do print que estou enviando:',
                          false,
                          true
                        );
                      }}
                      className="inline-flex items-center gap-1.5 px-3.5 py-2 text-xs font-semibold rounded-xl bg-white text-black hover:bg-zinc-200 transition-colors"
                    >
                      <Camera className="w-3.5 h-3.5" />
                      <span>Enviar print do evento</span>
                    </button>
                    <button
                      type="button"
                      onClick={() => {
                        setClosedFallbackMsg(null);
                        setCaptureInput('');
                        setTimeout(() => queryInputRef.current?.focus(), 40);
                      }}
                      className="px-3.5 py-2 text-xs font-medium rounded-xl border border-white/15 bg-white/[0.04] hover:bg-white/[0.1] text-zinc-200 transition-colors"
                    >
                      Digitar nome e cidade
                    </button>
                  </div>
                </div>
              )}

              {/* Editable AI Draft Preview */}
              {draft && (
                <form onSubmit={handleSaveDraft} className="space-y-3 pt-2 border-t border-white/[0.08]">
                  <div className="grid grid-cols-1 sm:grid-cols-3 gap-2.5">
                    <input
                      type="text"
                      required
                      value={draft.title}
                      onChange={(e) => setDraft({ ...draft, title: e.target.value })}
                      placeholder="Nome do evento"
                      className="sm:col-span-2 rounded-xl border border-white/10 bg-[#070709] px-3 py-2 text-sm text-white"
                    />
                    <select
                      value={draft.category}
                      onChange={(e) =>
                        setDraft({ ...draft, category: e.target.value as EventItem['category'] })
                      }
                      className="rounded-xl border border-white/10 bg-[#070709] px-3 py-2 text-xs text-white"
                    >
                      <option value="Tech">Tech</option>
                      <option value="Show">Show</option>
                      <option value="Corrida">Corrida</option>
                      <option value="Viagem">Viagem</option>
                      <option value="Bar">Bar</option>
                      <option value="Social">Social</option>
                    </select>
                  </div>

                  <div className="grid grid-cols-2 gap-2.5">
                    <input
                      type="date"
                      value={draft.date}
                      onChange={(e) => setDraft({ ...draft, date: e.target.value })}
                      className="rounded-xl border border-white/10 bg-[#070709] px-3 py-2 text-xs font-mono text-white"
                    />
                    <input
                      type="time"
                      value={draft.time}
                      onChange={(e) => setDraft({ ...draft, time: e.target.value })}
                      className="rounded-xl border border-white/10 bg-[#070709] px-3 py-2 text-xs font-mono text-white"
                    />
                  </div>

                  <div className="grid grid-cols-1 sm:grid-cols-2 gap-2.5">
                    <input
                      type="text"
                      value={draft.venueName}
                      onChange={(e) => setDraft({ ...draft, venueName: e.target.value })}
                      placeholder="Local / Arena"
                      className="rounded-xl border border-white/10 bg-[#070709] px-3 py-2 text-xs text-white"
                    />
                    <input
                      type="text"
                      value={draft.cityUf}
                      onChange={(e) => setDraft({ ...draft, cityUf: e.target.value })}
                      placeholder="Cidade, UF"
                      className="rounded-xl border border-white/10 bg-[#070709] px-3 py-2 text-xs text-white"
                    />
                  </div>

                  <div className="rounded-xl border border-amber-500/25 bg-amber-500/[0.05] p-3 space-y-1.5">
                    <div className="flex items-center justify-between gap-2">
                      <label className="text-xs font-medium text-white">Custo estimado (R$)</label>
                      <span className="text-[11px] text-amber-300">
                        Estimativa da IA — rascunho editável
                      </span>
                    </div>
                    <input
                      type="number"
                      step="0.01"
                      min="0"
                      value={draft.estimatedCost}
                      onChange={(e) => setDraft({ ...draft, estimatedCost: e.target.value })}
                      className="w-full rounded-lg border border-white/10 bg-[#070709] px-3 py-1.5 text-sm font-mono text-white"
                    />
                  </div>

                  <textarea
                    rows={2}
                    value={draft.description}
                    onChange={(e) => setDraft({ ...draft, description: e.target.value })}
                    placeholder="Resumo do evento"
                    className="w-full rounded-xl border border-white/10 bg-[#070709] px-3 py-2 text-xs text-white"
                  />

                  <div className="flex justify-end gap-2 pt-1">
                    <button
                      type="button"
                      onClick={() => setDraft(null)}
                      className="px-4 py-2 text-xs text-zinc-400 hover:text-white"
                    >
                      Limpar
                    </button>
                    <button
                      type="submit"
                      className="px-4 py-2 text-xs font-semibold rounded-xl bg-white text-black hover:bg-zinc-200"
                    >
                      Salvar evento
                    </button>
                  </div>
                </form>
              )}

              {!draft && !closedFallbackMsg && (
                <div className="pt-2 border-t border-white/[0.06] flex items-center justify-between gap-2">
                  <span className="text-[11px] text-zinc-500">
                    Link do Instagram ou print no celular?
                  </span>
                  <button
                    type="button"
                    onClick={() => {
                      setShowQuickCapture(false);
                      onOpenAgent(
                        'Extraia os detalhes deste evento do print que estou enviando:',
                        false,
                        true
                      );
                    }}
                    className="inline-flex items-center gap-1.5 text-xs font-medium text-zinc-200 hover:text-white"
                  >
                    <Camera className="w-3.5 h-3.5" />
                    <span>Enviar print direto →</span>
                  </button>
                </div>
              )}
            </motion.div>
          </motion.div>
        )}
      </AnimatePresence>
    </div>
  );
}
