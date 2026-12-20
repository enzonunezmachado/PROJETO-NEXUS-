import { useMemo, useState } from 'react';
import { AnimatePresence, motion } from 'motion/react';
import {
  ArrowLeft,
  Check,
  Maximize2,
  MoreHorizontal,
  Search,
  Sparkles,
  X,
} from 'lucide-react';
import {
  KairoMonogramMark,
  KairoWordmark,
  WORDMARK_STYLES,
  type WordmarkStyleMeta,
} from './KairoWordmark';
import type { KairoStore } from '../store/useKairoStore';
import type { NavTab, WordmarkStyleId } from '../types/kairo';

interface BrandStudioPageProps {
  store: KairoStore;
  onNavigate: (tab: NavTab) => void;
}

interface CandidateName {
  letter: string;
  name: string;
  meaning: string;
  trademarkRisk: 'Alto' | 'Médio' | 'Baixo';
  riskNote: string;
}

const CANDIDATE_NAMES: CandidateName[] = [
  {
    letter: 'A',
    name: 'NOTYR',
    meaning: 'Nome oficial escolhido — curto, autoral e marcante em monólito',
    trademarkRisk: 'Baixo',
    riskNote: 'Identidade própria e limpa para crescer como produto real',
  },
  {
    letter: 'B',
    name: 'KADEN',
    meaning: 'Cadência, ritmo e fluidez diária sem peso',
    trademarkRisk: 'Baixo',
    riskNote: 'Curto, forte em PT/EN e livre no nicho de OS pessoal',
  },
  {
    letter: 'C',
    name: 'ORVEX',
    meaning: 'Órbita + Vetor — sua vida orbitando com direção',
    trademarkRisk: 'Baixo',
    riskNote: 'Estética tech autoral e alta chance de registro no INPI',
  },
  {
    letter: 'D',
    name: 'ZENTRA',
    meaning: 'Centro de comando calmo e silencioso',
    trademarkRisk: 'Baixo',
    riskNote: 'Forte para produto comercial e fácil de pronunciar',
  },
  {
    letter: 'E',
    name: 'VEXOR',
    meaning: 'Vetor de execução, precisão e velocidade',
    trademarkRisk: 'Baixo',
    riskNote: 'Presença de hardware/software de alta performance',
  },
  {
    letter: 'F',
    name: 'TACTA',
    meaning: 'Tático, tátil e direto ao ponto',
    trademarkRisk: 'Baixo',
    riskNote: 'Visual minimalista marcante no formato monólito',
  },
  {
    letter: 'G',
    name: 'KAIRO',
    meaning: 'Nome anterior de protótipo (referência histórica)',
    trademarkRisk: 'Alto',
    riskNote: '5+ apps de produtividade e IA já usam o nome nas lojas',
  },
];

type PreviewSurface = 'oled' | 'light' | 'header';
type StyleFilter = 'all' | 'monoliths' | 'emblems' | 'editorial';

export function BrandStudioPage({ store, onNavigate }: BrandStudioPageProps) {
  const { state } = store;

  const [previewName, setPreviewName] = useState(state.appName || 'NOTYR');
  const [customDraft, setCustomDraft] = useState('');
  const [surface, setSurface] = useState<PreviewSurface>('oled');
  const [filter, setFilter] = useState<StyleFilter>('all');
  const [inspected, setInspected] = useState<WordmarkStyleMeta | null>(null);
  const [appliedFlash, setAppliedFlash] = useState<string | null>(null);

  const activeWord = (customDraft.trim() || previewName || 'KAIRO').toUpperCase();

  const currentStyleMeta = useMemo(
    () => WORDMARK_STYLES.find((s) => s.id === state.wordmarkStyle) ?? WORDMARK_STYLES[0],
    [state.wordmarkStyle]
  );

  const visibleStyles = useMemo(() => {
    if (filter === 'all') return WORDMARK_STYLES;
    if (filter === 'monoliths') {
      return WORDMARK_STYLES.filter((s) =>
        ['monolith_kinetik', 'monolith_solid', 'stencil_surgical', 'industrial_wide'].includes(
          s.id
        )
      );
    }
    if (filter === 'emblems') {
      return WORDMARK_STYLES.filter((s) =>
        ['monogram_clean', 'halftone_kinetik', 'orbit_beacon'].includes(s.id)
      );
    }
    return WORDMARK_STYLES.filter((s) =>
      ['architect_thin', 'diagonal_blade', 'swiss_condensed', 'blueprint_inline', 'editorial_dot'].includes(
        s.id
      )
    );
  }, [filter]);

  function handleApplyCombination(styleId: WordmarkStyleId, nameToApply: string) {
    const cleanName = nameToApply.trim().toUpperCase() || 'KAIRO';
    store.setAppName(cleanName);
    store.setWordmarkStyle(styleId);
    const meta = WORDMARK_STYLES.find((s) => s.id === styleId);
    setAppliedFlash(`${meta?.code ?? '01'} · ${cleanName}`);
    setTimeout(() => setAppliedFlash(null), 2400);
  }

  function handleSelectCandidate(name: string) {
    setCustomDraft('');
    setPreviewName(name);
  }

  function getMonogramVariant(styleId: WordmarkStyleId): 'prism' | 'orbit' | 'halftone' {
    if (styleId === 'orbit_beacon') return 'orbit';
    if (styleId === 'halftone_kinetik') return 'halftone';
    return 'prism';
  }

  return (
    <div className="space-y-8 pb-28">
      {/* 1. Editorial Hero & Current Active Status */}
      <section className="flex flex-col md:flex-row md:items-end justify-between gap-4 pt-2 border-b border-white/[0.08] pb-6">
        <div className="space-y-2 max-w-2xl">
          <p className="text-xs text-zinc-400">
            Laboratório de Identidade · 12 protótipos vetoriais · 7 opções de nome
          </p>
          <h1 className="font-display text-3xl sm:text-4xl font-semibold tracking-tight text-white [text-wrap:balance]">
            Protótipos de Wordmark & Marca
          </h1>
          <p className="text-sm text-zinc-400 leading-relaxed">
            Todos os modelos abaixo estão enumerados de <span className="font-mono text-zinc-200">01</span> a{' '}
            <span className="font-mono text-zinc-200">12</span> e os nomes de{' '}
            <span className="font-mono text-zinc-200">A</span> a{' '}
            <span className="font-mono text-zinc-200">G</span>. Troque o nome ou clique em{' '}
            <span className="text-zinc-200">Aplicar</span> para ver ao vivo no topo do app.
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2.5 shrink-0">
          <div className="text-xs text-zinc-400 pr-2 hidden sm:block">
            Ativo agora:{' '}
            <span className="font-mono text-white tabular-nums">
              {currentStyleMeta.code}. {state.appName}
            </span>
          </div>
          <button
            type="button"
            onClick={() => onNavigate('today')}
            className="inline-flex items-center gap-2 px-4 py-2.5 rounded-xl border border-white/[0.14] bg-white/[0.04] hover:bg-white/[0.1] text-xs font-medium text-white transition-colors whitespace-nowrap shrink-0"
          >
            <ArrowLeft className="w-3.5 h-3.5" />
            <span>Voltar para Hoje</span>
          </button>
        </div>
      </section>

      {/* 2. Interactive Specimen Workbench Controls */}
      <section className="rounded-2xl border border-white/[0.08] bg-[#0B0C10] p-4 sm:p-5 space-y-4">
        {/* Row 1: Candidate Names A-G + Custom Input */}
        <div className="flex flex-col lg:flex-row lg:items-center justify-between gap-3">
          <div className="flex flex-wrap items-center gap-1.5">
            {CANDIDATE_NAMES.map((cand) => {
              const selected = !customDraft.trim() && previewName.toUpperCase() === cand.name;
              return (
                <button
                  key={cand.letter}
                  type="button"
                  onClick={() => handleSelectCandidate(cand.name)}
                  className={`px-3 py-2 rounded-xl text-xs font-medium transition-colors whitespace-nowrap shrink-0 flex items-center gap-1.5 ${
                    selected
                      ? 'bg-white text-black font-semibold'
                      : 'bg-white/[0.04] text-zinc-300 hover:bg-white/[0.09] hover:text-white'
                  }`}
                >
                  <span
                    className={`font-mono text-[11px] ${
                      selected ? 'text-black/60' : 'text-zinc-500'
                    }`}
                  >
                    {cand.letter}.
                  </span>
                  <span>{cand.name}</span>
                </button>
              );
            })}
          </div>

          <div className="flex items-center gap-2 shrink-0">
            <input
              type="text"
              maxLength={12}
              value={customDraft}
              onChange={(e) => setCustomDraft(e.target.value)}
              placeholder="Testar outro nome..."
              aria-label="Testar outro nome personalizado nos protótipos"
              className="w-full sm:w-44 rounded-xl border border-white/[0.12] bg-[#050506] px-3.5 py-2 text-xs font-mono uppercase tracking-wider text-white placeholder:normal-case placeholder:tracking-normal placeholder:font-sans placeholder:text-zinc-500 focus:outline-none focus:border-white/35"
            />
          </div>
        </div>

        {/* Row 2: Surface Preview Toggle + Family Filter */}
        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 pt-3 border-t border-white/[0.06]">
          <div className="flex items-center gap-1 p-1 rounded-xl bg-[#050506] border border-white/[0.07] w-fit">
            {(
              [
                { id: 'oled', label: 'OLED Escuro' },
                { id: 'light', label: 'Papel Claro' },
                { id: 'header', label: 'Header Real' },
              ] as const
            ).map((opt) => (
              <button
                key={opt.id}
                type="button"
                onClick={() => setSurface(opt.id)}
                className={`px-3 py-1.5 rounded-lg text-xs font-medium transition-colors whitespace-nowrap shrink-0 ${
                  surface === opt.id
                    ? 'bg-white text-black'
                    : 'text-zinc-400 hover:text-white'
                }`}
              >
                {opt.label}
              </button>
            ))}
          </div>

          <div className="flex flex-wrap items-center gap-1.5">
            {(
              [
                { id: 'all', label: 'Todos (12)' },
                { id: 'monoliths', label: 'Monólitos (01–04)' },
                { id: 'emblems', label: 'Emblemas (06, 07, 11)' },
                { id: 'editorial', label: 'Autorais (05, 08–10, 12)' },
              ] as const
            ).map((tab) => (
              <button
                key={tab.id}
                type="button"
                onClick={() => setFilter(tab.id)}
                className={`px-3 py-1.5 rounded-lg text-xs transition-colors whitespace-nowrap shrink-0 ${
                  filter === tab.id
                    ? 'bg-white/[0.12] text-white font-medium'
                    : 'text-zinc-500 hover:text-zinc-200'
                }`}
              >
                {tab.label}
              </button>
            ))}
          </div>
        </div>
      </section>

      {/* Subtle confirmation toast inline */}
      <AnimatePresence>
        {appliedFlash && (
          <motion.div
            initial={{ opacity: 0, y: -6 }}
            animate={{ opacity: 1, y: 0 }}
            exit={{ opacity: 0, y: -6 }}
            className="flex items-center justify-between gap-4 rounded-xl border border-white/[0.14] bg-white/[0.06] px-4 py-3 text-xs text-white"
          >
            <span>
              Aplicado no topo do aplicativo: <strong className="font-mono">{appliedFlash}</strong>
            </span>
            <button
              type="button"
              onClick={() => onNavigate('today')}
              className="text-zinc-200 underline underline-offset-4 hover:text-white whitespace-nowrap"
            >
              Ver na tela Hoje
            </button>
          </motion.div>
        )}
      </AnimatePresence>

      {/* 3. Enumerated 12-Prototype Specimen Grid */}
      <section aria-label="Galeria numerada de protótipos de wordmark">
        <div className="grid grid-cols-1 lg:grid-cols-2 gap-5">
          {visibleStyles.map((item) => {
            const isActiveInApp =
              state.wordmarkStyle === item.id &&
              state.appName.toUpperCase() === activeWord;
            const isCurrentStyleOnly = state.wordmarkStyle === item.id;

            return (
              <article
                key={item.id}
                className={`rounded-2xl border transition-colors overflow-hidden flex flex-col ${
                  isCurrentStyleOnly
                    ? 'border-white/30 bg-[#0D0E13]'
                    : 'border-white/[0.08] bg-[#0B0C10] hover:border-white/[0.16]'
                }`}
              >
                {/* Card Top Editorial Header */}
                <div className="px-5 pt-4 pb-3 flex items-baseline justify-between gap-3">
                  <div className="flex items-baseline gap-2.5 min-w-0">
                    <span className="font-mono text-sm font-semibold text-white tabular-nums shrink-0">
                      {item.code}.
                    </span>
                    <h2 className="font-display text-base font-semibold text-white truncate">
                      {item.name}
                    </h2>
                  </div>
                  <span className="text-xs text-zinc-500 whitespace-nowrap shrink-0">
                    {item.family}
                  </span>
                </div>

                {/* Unobstructed Specimen Stage */}
                <button
                  type="button"
                  onClick={() => setInspected(item)}
                  aria-label={`Ampliar protótipo ${item.code} ${item.name}`}
                  className={`group relative mx-4 rounded-xl min-h-[152px] px-6 py-8 flex items-center justify-center overflow-hidden transition-colors cursor-pointer ${
                    surface === 'light'
                      ? 'bg-[#F5F5F3] text-[#09090B] border border-black/10'
                      : 'bg-[#050506] text-white border border-white/[0.06]'
                  }`}
                >
                  {surface === 'header' ? (
                    <div className="w-full max-w-[460px] rounded-xl border border-white/[0.1] bg-[#090A0E] px-4 h-14 flex items-center justify-between gap-4 shadow-lg">
                      <KairoWordmark
                        name={activeWord}
                        styleVariant={item.id}
                        height={19}
                        className="text-white max-w-[220px]"
                      />
                      <div className="flex items-center gap-1.5 shrink-0">
                        <span className="w-8 h-8 rounded-full border border-white/[0.12] bg-white/[0.05] text-white flex items-center justify-center">
                          <Sparkles className="w-3.5 h-3.5" />
                        </span>
                        <span className="w-8 h-8 rounded-full border border-white/[0.12] bg-white/[0.05] text-zinc-300 flex items-center justify-center">
                          <Search className="w-3.5 h-3.5" />
                        </span>
                        <span className="w-8 h-8 rounded-full border border-white/[0.12] bg-white/[0.05] text-zinc-300 flex items-center justify-center">
                          <MoreHorizontal className="w-3.5 h-3.5" />
                        </span>
                      </div>
                    </div>
                  ) : (
                    <div className="max-w-full overflow-x-auto py-1 flex items-center justify-center">
                      <KairoWordmark
                        name={activeWord}
                        styleVariant={item.id}
                        height={activeWord.length >= 7 ? 32 : 40}
                      />
                    </div>
                  )}

                  <span
                    className={`absolute top-2.5 right-2.5 p-1.5 rounded-lg opacity-0 group-hover:opacity-100 transition-opacity ${
                      surface === 'light'
                        ? 'bg-black/5 text-black/60'
                        : 'bg-white/[0.06] text-zinc-400'
                    }`}
                  >
                    <Maximize2 className="w-3.5 h-3.5" />
                  </span>
                </button>

                {/* Design Note & Real-Scale Footer */}
                <div className="px-5 pt-3.5 pb-4 flex flex-col gap-3.5 flex-1 justify-between">
                  <div className="space-y-1">
                    <p className="text-xs text-zinc-300 leading-relaxed">{item.tagline}</p>
                    <p className="text-[11px] text-zinc-500">
                      {item.vibe} · {item.bestFor}
                    </p>
                  </div>

                  <div className="flex items-center justify-between gap-3 pt-3 border-t border-white/[0.06]">
                    {/* Real 17px Header Legibility Proof */}
                    <div className="flex items-center gap-2.5 min-w-0">
                      <span className="text-[11px] font-mono text-zinc-500 tabular-nums shrink-0">
                        17px
                      </span>
                      <div className="text-zinc-200 overflow-hidden">
                        <KairoWordmark
                          name={activeWord}
                          styleVariant={item.id}
                          height={15}
                        />
                      </div>
                    </div>

                    <div className="flex items-center gap-2 shrink-0">
                      <button
                        type="button"
                        onClick={() => setInspected(item)}
                        className="px-3 py-2 rounded-xl text-xs text-zinc-400 hover:text-white transition-colors whitespace-nowrap"
                      >
                        Ampliar
                      </button>
                      <button
                        type="button"
                        onClick={() => handleApplyCombination(item.id, activeWord)}
                        className={`inline-flex items-center gap-1.5 px-3.5 py-2 rounded-xl text-xs font-semibold transition-colors whitespace-nowrap ${
                          isActiveInApp
                            ? 'bg-white text-black'
                            : 'bg-white/[0.09] text-white hover:bg-white hover:text-black'
                        }`}
                      >
                        {isActiveInApp && <Check className="w-3.5 h-3.5" />}
                        <span>{isActiveInApp ? 'Aplicado' : `Usar ${item.code}`}</span>
                      </button>
                    </div>
                  </div>
                </div>
              </article>
            );
          })}
        </div>
      </section>

      {/* 4. Enumerated Brand Name Matrix (A - G) */}
      <section className="space-y-4 pt-4 border-t border-white/[0.08]">
        <div className="flex flex-col sm:flex-row sm:items-end justify-between gap-2">
          <div>
            <p className="text-xs text-zinc-400">
              Comparativo de registro · Renderizado no estilo ativo ({currentStyleMeta.code}.{' '}
              {currentStyleMeta.name})
            </p>
            <h2 className="font-display text-2xl font-semibold text-white mt-0.5">
              Opções de Nome (A até G)
            </h2>
          </div>
          <p className="text-xs text-zinc-500">
            Clique em qualquer nome para testar nos 12 estilos acima
          </p>
        </div>

        <div className="rounded-2xl border border-white/[0.08] bg-[#0B0C10] divide-y divide-white/[0.06] overflow-hidden">
          {CANDIDATE_NAMES.map((cand) => {
            const isPreviewing = activeWord === cand.name;
            const isAppActive = state.appName.toUpperCase() === cand.name;
            return (
              <div
                key={cand.letter}
                className={`px-5 py-4 flex flex-col md:flex-row md:items-center justify-between gap-4 transition-colors ${
                  isPreviewing ? 'bg-white/[0.03]' : 'hover:bg-white/[0.02]'
                }`}
              >
                <div className="flex items-center gap-4 min-w-0">
                  <span className="font-mono text-sm font-semibold text-zinc-400 w-6 shrink-0">
                    {cand.letter}.
                  </span>
                  <div className="w-40 sm:w-48 shrink-0 text-white overflow-hidden">
                    <KairoWordmark
                      name={cand.name}
                      styleVariant={state.wordmarkStyle}
                      height={19}
                    />
                  </div>
                  <div className="min-w-0 space-y-0.5">
                    <p className="text-xs text-zinc-200">{cand.meaning}</p>
                    <p className="text-[11px] text-zinc-500">
                      Risco de marca:{' '}
                      <span
                        className={
                          cand.trademarkRisk === 'Alto'
                            ? 'text-amber-300'
                            : cand.trademarkRisk === 'Médio'
                              ? 'text-zinc-300'
                              : 'text-emerald-300'
                        }
                      >
                        {cand.trademarkRisk}
                      </span>{' '}
                      · {cand.riskNote}
                    </p>
                  </div>
                </div>

                <div className="flex items-center gap-2 shrink-0 pl-10 md:pl-0">
                  <button
                    type="button"
                    onClick={() => {
                      handleSelectCandidate(cand.name);
                      window.scrollTo({ top: 0, behavior: 'smooth' });
                    }}
                    className="px-3 py-2 rounded-xl border border-white/[0.12] text-xs text-zinc-300 hover:text-white hover:bg-white/[0.06] transition-colors whitespace-nowrap"
                  >
                    Ver nos 12 estilos
                  </button>
                  <button
                    type="button"
                    onClick={() => handleApplyCombination(state.wordmarkStyle, cand.name)}
                    className={`px-3.5 py-2 rounded-xl text-xs font-semibold transition-colors whitespace-nowrap ${
                      isAppActive
                        ? 'bg-white text-black'
                        : 'bg-white/[0.08] text-white hover:bg-white hover:text-black'
                    }`}
                  >
                    {isAppActive ? 'Nome atual' : `Aplicar ${cand.letter}`}
                  </button>
                </div>
              </div>
            );
          })}
        </div>
      </section>

      {/* 5. Fullscreen Specimen Inspector Modal (Lightbox) */}
      <AnimatePresence>
        {inspected && (
          <motion.div
            initial={{ opacity: 0 }}
            animate={{ opacity: 1 }}
            exit={{ opacity: 0 }}
            className="fixed inset-0 z-50 bg-black/85 backdrop-blur-xl flex items-center justify-center p-4 sm:p-6 overflow-y-auto"
            onClick={() => setInspected(null)}
          >
            <motion.div
              initial={{ opacity: 0, scale: 0.96, y: 10 }}
              animate={{ opacity: 1, scale: 1, y: 0 }}
              exit={{ opacity: 0, scale: 0.96, y: 10 }}
              transition={{ duration: 0.18, ease: [0.16, 1, 0.3, 1] }}
              onClick={(e) => e.stopPropagation()}
              className="w-full max-w-4xl rounded-2xl border border-white/[0.12] bg-[#0B0C10] overflow-hidden shadow-2xl my-auto"
            >
              {/* Inspector Header */}
              <div className="px-6 py-4 border-b border-white/[0.08] flex items-center justify-between gap-4">
                <div className="flex items-baseline gap-2.5 min-w-0">
                  <span className="font-mono text-base font-semibold text-white">
                    {inspected.code}.
                  </span>
                  <h3 className="font-display text-lg font-semibold text-white truncate">
                    {inspected.name}
                  </h3>
                  <span className="text-xs text-zinc-500 hidden sm:inline">
                    · {inspected.family}
                  </span>
                </div>
                <button
                  type="button"
                  onClick={() => setInspected(null)}
                  aria-label="Fechar inspetor"
                  className="w-9 h-9 rounded-full border border-white/[0.12] bg-white/[0.04] hover:bg-white/[0.1] text-zinc-300 hover:text-white flex items-center justify-center transition-colors shrink-0"
                >
                  <X className="w-4 h-4" />
                </button>
              </div>

              <div className="p-6 space-y-6 max-h-[80vh] overflow-y-auto">
                {/* Dark vs Light Dual Showcase */}
                <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
                  <div className="rounded-xl bg-[#050506] border border-white/[0.08] p-8 flex flex-col items-center justify-center gap-4 min-h-[176px]">
                    <KairoWordmark
                      name={activeWord}
                      styleVariant={inspected.id}
                      height={activeWord.length >= 7 ? 38 : 48}
                      className="text-white"
                    />
                    <span className="text-[11px] font-mono text-zinc-500">
                      OLED #050506 · Tinta #FFFFFF
                    </span>
                  </div>
                  <div className="rounded-xl bg-[#F5F5F3] border border-black/10 p-8 flex flex-col items-center justify-center gap-4 min-h-[176px]">
                    <KairoWordmark
                      name={activeWord}
                      styleVariant={inspected.id}
                      height={activeWord.length >= 7 ? 38 : 48}
                      className="text-[#09090B]"
                    />
                    <span className="text-[11px] font-mono text-zinc-500">
                      Claro #F5F5F3 · Tinta #09090B
                    </span>
                  </div>
                </div>

                {/* App Icon + Mobile Header Context */}
                <div className="grid grid-cols-1 md:grid-cols-3 gap-4 items-stretch">
                  <div className="rounded-xl border border-white/[0.08] bg-[#070709] p-5 flex items-center gap-4">
                    <div className="w-16 h-16 rounded-[18px] bg-[#050506] border border-white/[0.14] flex items-center justify-center text-white shadow-inner shrink-0">
                      <KairoMonogramMark
                        name={activeWord}
                        variant={getMonogramVariant(inspected.id)}
                        size={40}
                      />
                    </div>
                    <div className="space-y-0.5 min-w-0">
                      <p className="text-xs font-medium text-white">Ícone na Tela Inicial</p>
                      <p className="text-[11px] text-zinc-500 leading-relaxed">
                        Monograma 1:1 para Android, iOS e favicon.
                      </p>
                    </div>
                  </div>

                  <div className="md:col-span-2 rounded-xl border border-white/[0.08] bg-[#070709] p-5 flex flex-col justify-center gap-3">
                    <p className="text-[11px] text-zinc-500">
                      Simulação em escala real no header do app (19px)
                    </p>
                    <div className="rounded-xl border border-white/[0.1] bg-[#050506] px-4 h-14 flex items-center justify-between">
                      <KairoWordmark
                        name={activeWord}
                        styleVariant={inspected.id}
                        height={19}
                        className="text-white"
                      />
                      <div className="flex items-center gap-1.5">
                        <span className="w-8 h-8 rounded-full border border-white/[0.12] bg-white/[0.05] text-white flex items-center justify-center">
                          <Sparkles className="w-3.5 h-3.5" />
                        </span>
                        <span className="w-8 h-8 rounded-full border border-white/[0.12] bg-white/[0.05] text-zinc-300 flex items-center justify-center">
                          <Search className="w-3.5 h-3.5" />
                        </span>
                        <span className="w-8 h-8 rounded-full border border-white/[0.12] bg-white/[0.05] text-zinc-300 flex items-center justify-center">
                          <MoreHorizontal className="w-3.5 h-3.5" />
                        </span>
                      </div>
                    </div>
                  </div>
                </div>

                {/* Compare All 7 Candidate Names in This Exact Style */}
                <div className="space-y-2.5">
                  <p className="text-xs text-zinc-400">
                    Este estilo ({inspected.code}. {inspected.name}) com todos os nomes sugeridos:
                  </p>
                  <div className="grid grid-cols-2 sm:grid-cols-4 gap-2.5">
                    {CANDIDATE_NAMES.map((cand) => {
                      const picked = activeWord === cand.name;
                      return (
                        <button
                          key={cand.letter}
                          type="button"
                          onClick={() => handleSelectCandidate(cand.name)}
                          className={`rounded-xl border p-3.5 flex flex-col items-start gap-2.5 transition-colors text-left ${
                            picked
                              ? 'border-white/40 bg-white/[0.07]'
                              : 'border-white/[0.08] bg-[#050506] hover:border-white/20'
                          }`}
                        >
                          <span className="text-[11px] font-mono text-zinc-500">
                            {cand.letter}. {cand.name}
                          </span>
                          <div className="text-white overflow-hidden max-w-full">
                            <KairoWordmark
                              name={cand.name}
                              styleVariant={inspected.id}
                              height={17}
                            />
                          </div>
                        </button>
                      );
                    })}
                  </div>
                </div>
              </div>

              {/* Inspector Footer CTA */}
              <div className="px-6 py-4 border-t border-white/[0.08] bg-[#08090D] flex flex-col sm:flex-row sm:items-center justify-between gap-3">
                <p className="text-xs text-zinc-400">{inspected.tagline}</p>
                <div className="flex items-center gap-2 shrink-0">
                  <button
                    type="button"
                    onClick={() => setInspected(null)}
                    className="px-4 py-2 rounded-xl text-xs text-zinc-400 hover:text-white transition-colors"
                  >
                    Fechar
                  </button>
                  <button
                    type="button"
                    onClick={() => {
                      handleApplyCombination(inspected.id, activeWord);
                      setInspected(null);
                    }}
                    className="inline-flex items-center gap-1.5 px-4 py-2 rounded-xl bg-white text-black text-xs font-semibold hover:bg-zinc-200 transition-colors whitespace-nowrap"
                  >
                    <Check className="w-3.5 h-3.5" />
                    <span>
                      Aplicar {inspected.code}. {inspected.name} ({activeWord})
                    </span>
                  </button>
                </div>
              </div>
            </motion.div>
          </motion.div>
        )}
      </AnimatePresence>
    </div>
  );
}
