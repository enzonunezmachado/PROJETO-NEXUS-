import { useMemo, useState } from 'react';
import { AnimatePresence, motion } from 'motion/react';
import {
  AlertTriangle,
  ArrowDownLeft,
  ArrowUpRight,
  Check,
  History,
  Plus,
  Scale,
  X,
} from 'lucide-react';
import { getTodayIso } from '../data/seedData';
import {
  findDuplicateTransaction,
  getCutoffDateIso,
  type KairoStore,
} from '../store/useKairoStore';
import type { TransactionItem } from '../types/kairo';

interface FinanceModuleProps {
  store: KairoStore;
  initialSubTab?: 'personal' | 'market';
}

function formatBRL(v: number) {
  return new Intl.NumberFormat('pt-BR', { style: 'currency', currency: 'BRL' }).format(v);
}

function Sparkline({ data, positive }: { data: number[]; positive: boolean }) {
  const min = Math.min(...data);
  const max = Math.max(...data);
  const range = max - min || 1;
  const pts = data
    .map((val, i) => {
      const x = (i / Math.max(1, data.length - 1)) * 120;
      const y = 30 - ((val - min) / range) * 24;
      return `${x},${y}`;
    })
    .join(' ');
  return (
    <svg viewBox="0 0 120 34" className="w-28 h-8 overflow-visible" aria-hidden="true">
      <polyline
        fill="none"
        stroke={positive ? '#34D399' : '#FB7185'}
        strokeWidth="1.75"
        strokeLinecap="round"
        strokeLinejoin="round"
        points={pts}
      />
    </svg>
  );
}

export function FinanceModule({ store, initialSubTab = 'personal' }: FinanceModuleProps) {
  const { state } = store;
  const [subTab, setSubTab] = useState<'personal' | 'market'>(initialSubTab);
  const [showAdd, setShowAdd] = useState(false);
  const [showReconcile, setShowReconcile] = useState(false);
  const [reconcileTarget, setReconcileTarget] = useState('');
  const [reconcileNote, setReconcileNote] = useState('');
  const [txType, setTxType] = useState<'expense' | 'income'>('expense');
  const [txTitle, setTxTitle] = useState('');
  const [txAmount, setTxAmount] = useState('');
  const [txDate, setTxDate] = useState(getTodayIso(0));
  const [txCategory, setTxCategory] = useState('Alimentação');
  const [txSource, setTxSource] = useState<TransactionItem['source']>('direct');

  const cutoff90d = useMemo(() => getCutoffDateIso(90), []);

  const visibleTransactions = useMemo(() => {
    const sorted = [...state.transactions].sort((a, b) => b.date.localeCompare(a.date));
    if (store.historyExpanded) return sorted;
    return sorted.filter((t) => t.date >= cutoff90d);
  }, [state.transactions, store.historyExpanded, cutoff90d]);

  const hiddenOlderCount = state.transactions.length - visibleTransactions.length;

  const manualDuplicate = useMemo(() => {
    const numeric = Number(txAmount.replace(',', '.'));
    if (!txTitle.trim() || !numeric || numeric <= 0) return null;
    return findDuplicateTransaction(state.transactions, {
      title: txTitle.trim(),
      amount: numeric,
      date: txDate,
      type: txType,
    });
  }, [state.transactions, txTitle, txAmount, txDate, txType]);

  const summary = useMemo(() => {
    const income = visibleTransactions
      .filter((t) => t.type === 'income')
      .reduce((acc, t) => acc + t.amount, 0);
    const expense = visibleTransactions
      .filter((t) => t.type === 'expense')
      .reduce((acc, t) => acc + t.amount, 0);
    const cardTotal = visibleTransactions
      .filter((t) => t.type === 'expense' && t.source === 'card')
      .reduce((acc, t) => acc + t.amount, 0);
    const fixedTotal = visibleTransactions
      .filter((t) => t.type === 'expense' && t.source === 'fixed')
      .reduce((acc, t) => acc + t.amount, 0);
    const directTotal = Math.max(0, expense - cardTotal - fixedTotal);

    const byCategory = new Map<string, number>();
    for (const tx of visibleTransactions) {
      if (tx.type === 'expense' && tx.category !== 'Reconciliação') {
        byCategory.set(tx.category, (byCategory.get(tx.category) ?? 0) + tx.amount);
      }
    }
    return { income, expense, cardTotal, fixedTotal, directTotal, byCategory };
  }, [visibleTransactions]);

  function handleAdd(e: React.FormEvent) {
    e.preventDefault();
    const numeric = Number(txAmount.replace(',', '.'));
    if (!txTitle.trim() || !numeric || numeric <= 0) return;
    store.addTransaction({
      title: txTitle.trim(),
      type: txType,
      amount: numeric,
      category: txCategory,
      date: txDate || getTodayIso(0),
      source: txSource,
      status: 'paid',
    });
    setTxTitle('');
    setTxAmount('');
    setTxDate(getTodayIso(0));
    setShowAdd(false);
  }

  function handleReconcileSubmit(e: React.FormEvent) {
    e.preventDefault();
    const numeric = Number(reconcileTarget.replace(',', '.'));
    if (!Number.isFinite(numeric)) return;
    store.reconcileBalance(numeric, reconcileNote);
    setReconcileTarget('');
    setReconcileNote('');
    setShowReconcile(false);
  }

  return (
    <div className="space-y-6 pb-24 lg:pb-10">
      {/* Strict Separation: Pessoal | Mercado (contained width, never awkwardly stretched!) */}
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div className="inline-flex items-center gap-1 p-1 rounded-xl border border-white/[0.08] bg-[#0D0E12]">
          <button
            type="button"
            onClick={() => setSubTab('personal')}
            className={`px-4 py-2 text-xs font-medium rounded-lg transition-colors whitespace-nowrap shrink-0 ${
              subTab === 'personal' ? 'bg-white text-black' : 'text-zinc-400 hover:text-white'
            }`}
          >
            Pessoal
          </button>
          <button
            type="button"
            onClick={() => setSubTab('market')}
            className={`px-4 py-2 text-xs font-medium rounded-lg transition-colors whitespace-nowrap shrink-0 ${
              subTab === 'market' ? 'bg-white text-black' : 'text-zinc-400 hover:text-white'
            }`}
          >
            Mercado
          </button>
        </div>

        {subTab === 'personal' && (
          <div className="flex items-center gap-2">
            <button
              type="button"
              onClick={() => {
                setTxType('income');
                setShowAdd(true);
              }}
              className="inline-flex items-center gap-1.5 px-3.5 py-2 text-xs font-medium rounded-xl border border-emerald-500/30 bg-emerald-500/10 text-emerald-200 hover:bg-emerald-500/20 whitespace-nowrap shrink-0"
            >
              <Plus className="w-3.5 h-3.5" />
              <span>Receita</span>
            </button>
            <button
              type="button"
              onClick={() => {
                setTxType('expense');
                setShowAdd(true);
              }}
              className="inline-flex items-center gap-1.5 px-3.5 py-2 text-xs font-semibold rounded-xl bg-white text-black hover:bg-zinc-200 whitespace-nowrap shrink-0"
            >
              <Plus className="w-3.5 h-3.5" />
              <span>Despesa</span>
            </button>
          </div>
        )}
      </div>

      {subTab === 'personal' ? (
        <div className="space-y-5">
          {/* Top KPI Row */}
          <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
            <div className="rounded-2xl border border-white/[0.08] bg-[#0D0E12] p-5 flex flex-col justify-between gap-2">
              <div className="flex items-start justify-between gap-2">
                <p className="text-xs text-zinc-400">Saldo disponível</p>
                <button
                  type="button"
                  onClick={() => {
                    setReconcileTarget(String(state.declaredBalance));
                    setShowReconcile(true);
                  }}
                  className="inline-flex items-center gap-1 text-[11px] text-zinc-400 hover:text-white transition-colors"
                >
                  <Scale className="w-3 h-3" />
                  <span>Ajustar saldo</span>
                </button>
              </div>
              <p className="font-mono tabular-nums text-3xl font-semibold text-white">
                {formatBRL(state.declaredBalance)}
              </p>
              <p className="text-[11px] text-zinc-500 font-mono tabular-nums">
                Corte base: {state.declaredBalanceAt || getTodayIso(0)} · Reconciliação segura
              </p>
            </div>
            <div className="rounded-2xl border border-white/[0.08] bg-[#0D0E12] p-5">
              <p className="text-xs text-zinc-400">Entradas no mês</p>
              <p className="font-mono tabular-nums text-2xl font-semibold text-emerald-400 mt-1">
                {formatBRL(summary.income)}
              </p>
              <p className="text-xs text-zinc-500 mt-2">Projetos SGS e recebimentos diretos</p>
            </div>
            <div className="rounded-2xl border border-white/[0.08] bg-[#0D0E12] p-5">
              <p className="text-xs text-zinc-400">Saídas e faturas</p>
              <p className="font-mono tabular-nums text-2xl font-semibold text-white mt-1">
                {formatBRL(summary.expense)}
              </p>
              <p className="text-xs text-zinc-500 mt-2 font-mono tabular-nums">
                Cartão {formatBRL(summary.cardTotal)} · Fixos {formatBRL(summary.fixedTotal)}
              </p>
            </div>
          </div>

          {/* 2-Column Analytics: Budgets × Categories + Ledger */}
          <div className="grid grid-cols-1 lg:grid-cols-12 gap-5 items-start">
            <div className="lg:col-span-5 rounded-2xl border border-white/[0.08] bg-[#0D0E12] p-5 space-y-4">
              <div>
                <h2 className="font-display text-base font-semibold text-white">
                  Categorias × Orçamento
                </h2>
                <p className="text-xs text-zinc-400 mt-0.5">
                  Quanto cada categoria já consumiu do teto mensal
                </p>
              </div>
              <div className="space-y-4">
                {state.budgets.map((b) => {
                  const spent = summary.byCategory.get(b.category) ?? 0;
                  const pct = Math.min(100, Math.round((spent / b.limit) * 100));
                  const warn = pct >= 85;
                  return (
                    <div key={b.id} className="space-y-1.5">
                      <div className="flex items-center justify-between text-xs">
                        <span className="text-zinc-200 font-medium">{b.category}</span>
                        <span className="font-mono tabular-nums text-zinc-400">
                          {formatBRL(spent)} / {formatBRL(b.limit)} ({pct}%)
                        </span>
                      </div>
                      <div className="h-1.5 rounded-full bg-white/[0.08] overflow-hidden">
                        <div
                          className={`h-full rounded-full ${warn ? 'bg-amber-400' : 'bg-white'}`}
                          style={{ width: `${pct}%` }}
                        />
                      </div>
                    </div>
                  );
                })}
              </div>
            </div>

            <div className="lg:col-span-7 rounded-2xl border border-white/[0.08] bg-[#0D0E12] overflow-hidden">
              <div className="px-5 py-4 border-b border-white/[0.06] flex items-center justify-between gap-2">
                <div>
                  <h2 className="font-display text-base font-semibold text-white">
                    Lançamentos recentes
                  </h2>
                  <p className="text-[11px] text-zinc-500 mt-0.5">
                    {store.historyExpanded ? 'Histórico completo carregado' : 'Janela inicial · últimos 90 dias'}
                  </p>
                </div>
                <span className="text-xs font-mono tabular-nums text-zinc-500">
                  {visibleTransactions.length} registros
                </span>
              </div>
              <div className="divide-y divide-white/[0.06]">
                {visibleTransactions.map((tx) => (
                  <div
                    key={tx.id}
                    className="px-5 py-3.5 flex items-center justify-between gap-4 hover:bg-white/[0.02]"
                  >
                    <div className="flex items-center gap-3 min-w-0">
                      <span
                        className={`w-8 h-8 rounded-xl flex items-center justify-center shrink-0 ${
                          tx.type === 'income'
                            ? 'bg-emerald-500/10 text-emerald-400'
                            : 'bg-white/[0.05] text-zinc-300'
                        }`}
                      >
                        {tx.type === 'income' ? (
                          <ArrowDownLeft className="w-4 h-4" />
                        ) : (
                          <ArrowUpRight className="w-4 h-4" />
                        )}
                      </span>
                      <div className="min-w-0">
                        <p className="text-sm font-medium text-white truncate">{tx.title}</p>
                        <p className="text-xs text-zinc-500">
                          {tx.category} · <span className="font-mono tabular-nums">{tx.date}</span>{' '}
                          · {tx.status === 'paid' ? 'Pago' : 'Pendente'}
                        </p>
                      </div>
                    </div>

                    <div className="flex items-center gap-3 shrink-0">
                      <span
                        className={`text-sm font-mono tabular-nums font-medium ${
                          tx.type === 'income' ? 'text-emerald-400' : 'text-white'
                        }`}
                      >
                        {tx.type === 'income' ? '+' : '-'} {formatBRL(tx.amount)}
                      </span>
                      <button
                        type="button"
                        onClick={() => store.toggleTransactionPaid(tx.id)}
                        title="Alternar pago/pendente"
                        className={`w-7 h-7 rounded-lg border flex items-center justify-center transition-colors ${
                          tx.status === 'paid'
                            ? 'border-emerald-500/40 bg-emerald-500/15 text-emerald-300'
                            : 'border-white/10 text-zinc-500 hover:text-white'
                        }`}
                      >
                        <Check className="w-3.5 h-3.5" />
                      </button>
                    </div>
                  </div>
                ))}
              </div>
              {!store.historyExpanded && (
                <div className="px-5 py-3 border-t border-white/[0.06] flex items-center justify-between gap-2 bg-[#0A0B0F]">
                  <span className="text-[11px] text-zinc-500">
                    {hiddenOlderCount > 0
                      ? `${hiddenOlderCount} lançamento(s) mais antigo(s) oculto(s)`
                      : 'Exibindo os últimos 90 dias para economia de leitura'}
                  </span>
                  <button
                    type="button"
                    onClick={store.loadOlderHistory}
                    className="inline-flex items-center gap-1.5 text-xs font-medium text-zinc-300 hover:text-white transition-colors whitespace-nowrap"
                  >
                    <History className="w-3.5 h-3.5" />
                    <span>Carregar histórico anterior</span>
                  </button>
                </div>
              )}
            </div>
          </div>
        </div>
      ) : (
        /* MARKET TAB — Completely separate from personal accounts */
        <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
          {state.marketAssets.map((asset) => {
            const pos = asset.changePct >= 0;
            return (
              <div
                key={asset.symbol}
                className="rounded-2xl border border-white/[0.08] bg-[#0D0E12] p-5 flex items-center justify-between gap-4"
              >
                <div>
                  <p className="font-mono text-sm font-semibold text-white">{asset.symbol}</p>
                  <p className="text-xs text-zinc-400 mt-0.5">{asset.name}</p>
                  <div className="mt-3 flex items-baseline gap-2.5 font-mono tabular-nums">
                    <span className="text-xl font-semibold text-white">{asset.price}</span>
                    <span className={`text-xs ${pos ? 'text-emerald-400' : 'text-rose-400'}`}>
                      {pos ? '+' : ''}
                      {asset.changePct.toFixed(2)}%
                    </span>
                  </div>
                </div>
                <Sparkline data={asset.sparkline} positive={pos} />
              </div>
            );
          })}
        </div>
      )}

      {/* Add Transaction Modal */}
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
              onSubmit={handleAdd}
              className="w-full max-w-md rounded-2xl border border-white/10 bg-[#0D0E12] p-6 space-y-4"
            >
              <div className="flex items-center justify-between">
                <h2 className="font-display text-lg font-semibold text-white">
                  {txType === 'income' ? 'Nova Receita' : 'Nova Despesa'}
                </h2>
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
                value={txTitle}
                onChange={(e) => setTxTitle(e.target.value)}
                placeholder="Descrição (ex: Site Clínica Vitta, Almoço...)"
                className="w-full rounded-xl border border-white/10 bg-[#070709] px-3.5 py-2.5 text-sm text-white placeholder:text-zinc-500"
              />
              <div className="grid grid-cols-2 gap-3">
                <input
                  type="number"
                  step="0.01"
                  required
                  value={txAmount}
                  onChange={(e) => setTxAmount(e.target.value)}
                  placeholder="Valor (R$)"
                  className="rounded-xl border border-white/10 bg-[#070709] px-3.5 py-2.5 text-sm font-mono text-white placeholder:text-zinc-500"
                />
                <select
                  value={txCategory}
                  onChange={(e) => setTxCategory(e.target.value)}
                  className="rounded-xl border border-white/10 bg-[#070709] px-3 py-2.5 text-xs text-white"
                >
                  <option value="Alimentação">Alimentação</option>
                  <option value="Projetos SGS">Projetos SGS</option>
                  <option value="Cartão">Cartão</option>
                  <option value="Eventos">Eventos</option>
                  <option value="Saúde & Treino">Saúde & Treino</option>
                  <option value="Geral">Geral</option>
                </select>
              </div>
              <div className="grid grid-cols-2 gap-3">
                <input
                  type="date"
                  value={txDate}
                  onChange={(e) => setTxDate(e.target.value)}
                  className="rounded-xl border border-white/10 bg-[#070709] px-3 py-2 text-xs font-mono text-white"
                />
                <select
                  value={txSource}
                  onChange={(e) => setTxSource(e.target.value as TransactionItem['source'])}
                  className="rounded-xl border border-white/10 bg-[#070709] px-3 py-2 text-xs text-white"
                >
                  <option value="direct">Conta / Pix direto</option>
                  <option value="card">Cartão de crédito</option>
                  <option value="fixed">Recorrente / Fixo</option>
                  <option value="installment">Parcelado</option>
                </select>
              </div>
              {txDate < (state.declaredBalanceAt || getTodayIso(0)) && (
                <p className="text-[11px] text-zinc-400">
                  Lançamento anterior ao corte base ({state.declaredBalanceAt}): salvo no histórico sem duplicar o saldo atual.
                </p>
              )}
              {manualDuplicate && (
                <div className="rounded-xl border border-amber-500/35 bg-amber-500/10 px-3 py-2 flex items-start gap-2 text-xs text-amber-200">
                  <AlertTriangle className="w-3.5 h-3.5 text-amber-400 mt-0.5 shrink-0" />
                  <span>
                    Possível duplicidade: já existe <strong>{manualDuplicate.title}</strong> ({formatBRL(manualDuplicate.amount)} em {manualDuplicate.date}).
                  </span>
                </div>
              )}
              <div className="flex justify-end gap-2 pt-2">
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
                  {manualDuplicate ? 'Salvar mesmo assim' : 'Salvar lançamento'}
                </button>
              </div>
            </motion.form>
          </motion.div>
        )}
      </AnimatePresence>

      {/* Explicit Balance Reconciliation Modal */}
      <AnimatePresence>
        {showReconcile && (
          <motion.div
            initial={{ opacity: 0 }}
            animate={{ opacity: 1 }}
            exit={{ opacity: 0 }}
            className="fixed inset-0 z-50 flex items-center justify-center bg-black/75 backdrop-blur-sm p-4"
            onClick={() => setShowReconcile(false)}
          >
            <motion.form
              initial={{ opacity: 0, scale: 0.96 }}
              animate={{ opacity: 1, scale: 1 }}
              exit={{ opacity: 0, scale: 0.96 }}
              onClick={(e) => e.stopPropagation()}
              onSubmit={handleReconcileSubmit}
              className="w-full max-w-md rounded-2xl border border-white/10 bg-[#0D0E12] p-6 space-y-4"
            >
              <div className="flex items-center justify-between">
                <div>
                  <h2 className="font-display text-lg font-semibold text-white">
                    Ajustar saldo real
                  </h2>
                  <p className="text-xs text-zinc-400 mt-0.5">
                    Gera um lançamento explícito de reconciliação para evitar dupla contagem.
                  </p>
                </div>
                <button
                  type="button"
                  onClick={() => setShowReconcile(false)}
                  className="p-1.5 text-zinc-400 hover:text-white"
                >
                  <X className="w-4 h-4" />
                </button>
              </div>

              <div className="space-y-1.5">
                <label className="text-xs text-zinc-400">Saldo atual no banco (R$)</label>
                <input
                  type="number"
                  step="0.01"
                  required
                  value={reconcileTarget}
                  onChange={(e) => setReconcileTarget(e.target.value)}
                  className="w-full rounded-xl border border-white/10 bg-[#070709] px-3.5 py-2.5 text-base font-mono text-white"
                />
              </div>

              <input
                type="text"
                value={reconcileNote}
                onChange={(e) => setReconcileNote(e.target.value)}
                placeholder="Motivo opcional (ex: conferência Nubank)"
                className="w-full rounded-xl border border-white/10 bg-[#070709] px-3.5 py-2.5 text-xs text-white placeholder:text-zinc-500"
              />

              <div className="flex justify-end gap-2 pt-2">
                <button
                  type="button"
                  onClick={() => setShowReconcile(false)}
                  className="px-4 py-2 text-xs text-zinc-400 hover:text-white"
                >
                  Cancelar
                </button>
                <button
                  type="submit"
                  className="px-4 py-2 text-xs font-semibold rounded-xl bg-white text-black hover:bg-zinc-200"
                >
                  Confirmar ajuste
                </button>
              </div>
            </motion.form>
          </motion.div>
        )}
      </AnimatePresence>
    </div>
  );
}
