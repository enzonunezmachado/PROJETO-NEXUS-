import { useCallback, useEffect, useMemo, useState } from 'react';
import { motion } from 'motion/react';
import {
  AlertTriangle,
  ArrowRight,
  CheckCircle2,
  FileSpreadsheet,
  Loader2,
  Lock,
  MessageCircle,
  Phone,
  Plus,
  RefreshCw,
  ShieldAlert,
  Sparkles,
  Table2,
  X,
} from 'lucide-react';
import { getLeadContactLinks } from '../utils/phoneLinks';
import { getTodayIso } from '../data/seedData';
import {
  clearSheetsAccessToken,
  connectGoogleSheets,
  getSheetsAccessToken,
} from '../firebase';
import { useBackButtonOverlay } from '../hooks/usePwaAndBackNav';
import {
  SheetsAuthError,
  appendSheetLeadRow,
  extractSpreadsheetId,
  fetchSheetTabLeads,
  fetchSpreadsheetMetadata,
  parseStageFromSheetText,
  suggestStageSheetLabel,
  verifyAndUpdateSheetLeadRow,
  type AnchorVerificationFailure,
  type SheetColumnMap,
  type SheetRowBinding,
  type SpreadsheetMeta,
} from '../services/googleSheetsClient';
import type { KairoStore } from '../store/useKairoStore';
import type { CrmLead } from '../types/kairo';

interface CrmSheetsModuleProps {
  store: KairoStore;
  onOpenAgent: (presetPrompt?: string) => void;
}

const BINDINGS_STORAGE_KEY = 'notyr_sheets_row_bindings_v1';
const LAST_TAB_STORAGE_KEY = 'notyr_sheets_last_tab_v1';

const STAGE_META: Record<
  CrmLead['stage'],
  { label: string; nextAction?: string; nextStage?: CrmLead['stage'] }
> = {
  new: { label: 'Novo Lead', nextAction: 'Agendar Follow-up', nextStage: 'followup' },
  followup: { label: 'Follow-up Hoje', nextAction: 'Criar Site (SGS)', nextStage: 'building' },
  building: { label: 'Site em Criação', nextAction: 'Marcar Fechado', nextStage: 'closed' },
  closed: { label: 'Fechado' },
};

type PendingSheetAction =
  | {
      kind: 'update';
      lead: CrmLead;
      binding: SheetRowBinding;
      targetStage: CrmLead['stage'];
      stageLabel: string;
      notes: string;
      followUp: string;
    }
  | {
      kind: 'append';
      lead: Omit<CrmLead, 'id'>;
      stageLabel: string;
    };

function makeLeadBindingKey(company: string, name: string): string {
  return `${company.trim().toLowerCase()}|${name.trim().toLowerCase()}`;
}

function loadStoredBindings(): Record<string, SheetRowBinding> {
  try {
    const raw = localStorage.getItem(BINDINGS_STORAGE_KEY);
    if (!raw) return {};
    return JSON.parse(raw) as Record<string, SheetRowBinding>;
  } catch {
    return {};
  }
}

function formatBRL(v: number) {
  return new Intl.NumberFormat('pt-BR', { style: 'currency', currency: 'BRL' }).format(v);
}

function formatSyncTime(iso?: string): string | null {
  if (!iso) return null;
  const d = new Date(iso);
  if (Number.isNaN(d.getTime())) return null;
  return d.toLocaleTimeString('pt-BR', { hour: '2-digit', minute: '2-digit' });
}

function GoogleMarkIcon() {
  return (
    <svg viewBox="0 0 48 48" className="w-4 h-4 shrink-0" aria-hidden="true">
      <path
        fill="#EA4335"
        d="M24 9.5c3.54 0 6.71 1.22 9.21 3.6l6.85-6.85C35.9 2.38 30.47 0 24 0 14.62 0 6.51 5.38 2.56 13.22l7.98 6.19C12.43 13.72 17.74 9.5 24 9.5z"
      />
      <path
        fill="#4285F4"
        d="M46.98 24.55c0-1.57-.15-3.09-.38-4.55H24v9.02h12.94c-.58 2.96-2.26 5.48-4.78 7.18l7.73 6c4.51-4.18 7.09-10.36 7.09-17.65z"
      />
      <path
        fill="#FBBC05"
        d="M10.53 28.59c-.48-1.45-.76-2.99-.76-4.59s.27-3.14.76-4.59l-7.98-6.19C.92 16.46 0 20.12 0 24c0 3.88.92 7.54 2.56 10.78l7.97-6.19z"
      />
      <path
        fill="#34A853"
        d="M24 48c6.48 0 11.93-2.13 15.89-5.81l-7.73-6c-2.15 1.45-4.92 2.3-8.16 2.3-6.26 0-11.57-4.22-13.47-9.91l-7.98 6.19C6.51 42.62 14.62 48 24 48z"
      />
    </svg>
  );
}

export function CrmSheetsModule({ store, onOpenAgent }: CrmSheetsModuleProps) {
  const { state } = store;
  const [stageFilter, setStageFilter] = useState<'all' | CrmLead['stage']>('all');
  const [sheetUrl, setSheetUrl] = useState(state.sheetsCsvUrl || '');

  // In-memory Google Sheets OAuth session (never persisted to localStorage)
  const [accessToken, setAccessToken] = useState<string | null>(() => getSheetsAccessToken());
  const [isConnecting, setIsConnecting] = useState(false);
  const [authRecoveryNotice, setAuthRecoveryNotice] = useState<string | null>(null);

  // Real spreadsheet metadata & tab selection (never hardcoded "Sheet1")
  const [meta, setMeta] = useState<SpreadsheetMeta | null>(null);
  const [selectedTab, setSelectedTab] = useState<string>(
    () => localStorage.getItem(LAST_TAB_STORAGE_KEY) || ''
  );
  const [schema, setSchema] = useState<SheetColumnMap | null>(null);
  const [rowBindings, setRowBindings] = useState<Record<string, SheetRowBinding>>(
    () => loadStoredBindings()
  );

  const [isLoadingTabs, setIsLoadingTabs] = useState(false);
  const [isSyncing, setIsSyncing] = useState(false);
  const [syncNotice, setSyncNotice] = useState<string | null>(null);
  const [syncError, setSyncError] = useState<string | null>(null);

  // Explicit confirmation modal for any Google Sheets write (edit or append; never delete)
  const [pendingAction, setPendingAction] = useState<PendingSheetAction | null>(null);
  const [isWritingSheet, setIsWritingSheet] = useState(false);
  const [anchorBlock, setAnchorBlock] = useState<AnchorVerificationFailure | null>(null);
  const [modalError, setModalError] = useState<string | null>(null);

  // Add Lead modal state
  const [showAdd, setShowAdd] = useState(false);
  const [name, setName] = useState('');
  const [company, setCompany] = useState('');
  const [contact, setContact] = useState('');
  const [valueEst, setValueEst] = useState('1500');
  const [notes, setNotes] = useState('');
  const [alsoAppendToSheet, setAlsoAppendToSheet] = useState(true);

  // Clear local token view if user signed out of Firebase
  useEffect(() => {
    if (!store.authUser) {
      setAccessToken(null);
    }
  }, [store.authUser]);

  // Persist non-sensitive row bindings (row index + anchor metadata only, never tokens)
  useEffect(() => {
    try {
      localStorage.setItem(BINDINGS_STORAGE_KEY, JSON.stringify(rowBindings));
    } catch {
      // ignore storage errors
    }
  }, [rowBindings]);

  useEffect(() => {
    if (selectedTab) {
      try {
        localStorage.setItem(LAST_TAB_STORAGE_KEY, selectedTab);
      } catch {
        // ignore
      }
    }
  }, [selectedTab]);

  // Android native Back gesture integration for Sheets Confirmation & Add Lead modals
  const closeAddModal = useCallback(() => setShowAdd(false), []);
  const closeConfirmModal = useCallback(() => {
    if (isWritingSheet) return;
    setPendingAction(null);
    setAnchorBlock(null);
    setModalError(null);
  }, [isWritingSheet]);

  useBackButtonOverlay(showAdd, closeAddModal, 'crm-add-lead');
  useBackButtonOverlay(Boolean(pendingAction), closeConfirmModal, 'crm-sheets-confirm');

  const filtered = useMemo(
    () => state.crmLeads.filter((l) => stageFilter === 'all' || l.stage === stageFilter),
    [state.crmLeads, stageFilter]
  );

  const pipelineValue = useMemo(
    () =>
      state.crmLeads
        .filter((l) => l.stage !== 'closed')
        .reduce((acc, l) => acc + l.valueEstimate, 0),
    [state.crmLeads]
  );

  const closedValue = useMemo(
    () =>
      state.crmLeads
        .filter((l) => l.stage === 'closed')
        .reduce((acc, l) => acc + l.valueEstimate, 0),
    [state.crmLeads]
  );

  const lastSyncFormatted = formatSyncTime(state.lastSheetsSyncAt);
  const activeSpreadsheetId = extractSpreadsheetId(sheetUrl);

  const handleAuthExpiry = useCallback((err: SheetsAuthError) => {
    clearSheetsAccessToken();
    setAccessToken(null);
    setAuthRecoveryNotice(err.message);
  }, []);

  const loadMetadataWithToken = useCallback(
    async (spreadsheetId: string, token: string): Promise<SpreadsheetMeta | null> => {
      setIsLoadingTabs(true);
      setSyncError(null);
      setAuthRecoveryNotice(null);
      try {
        const fetched = await fetchSpreadsheetMetadata(spreadsheetId, token);
        setMeta(fetched);
        if (fetched.tabs.length > 0) {
          setSelectedTab((prev) => {
            if (prev && fetched.tabs.some((t) => t.title === prev)) return prev;
            return fetched.tabs[0].title;
          });
        }
        return fetched;
      } catch (err) {
        if (err instanceof SheetsAuthError) {
          handleAuthExpiry(err);
        } else {
          setSyncError(
            err instanceof Error
              ? err.message
              : 'Não foi possível ler as abas da planilha. Confira o link e a permissão.'
          );
        }
        return null;
      } finally {
        setIsLoadingTabs(false);
      }
    },
    [handleAuthExpiry]
  );

  const syncTabWithToken = useCallback(
    async (
      spreadsheetId: string,
      spreadsheetTitle: string,
      tabTitle: string,
      token: string
    ) => {
      setIsSyncing(true);
      setSyncError(null);
      setSyncNotice(null);
      setAuthRecoveryNotice(null);
      try {
        const { schema: detectedSchema, rows } = await fetchSheetTabLeads(
          spreadsheetId,
          spreadsheetTitle,
          tabTitle,
          token
        );
        setSchema(detectedSchema);

        setRowBindings((prev) => {
          const cleaned: Record<string, SheetRowBinding> = {};
          for (const [k, b] of Object.entries(prev)) {
            if (b.spreadsheetId === spreadsheetId && b.tabTitle === tabTitle) {
              continue;
            }
            cleaned[k] = b;
          }
          for (const r of rows) {
            cleaned[makeLeadBindingKey(r.lead.company, r.lead.name)] = r.binding;
          }
          return cleaned;
        });

        if (rows.length === 0) {
          store.markSheetsSynced();
          setSyncNotice(
            `Aba "${tabTitle}" conectada (nenhum lead encontrado abaixo do cabeçalho).`
          );
        } else {
          const { added, updated } = store.syncCrmLeadsFromSheets(
            rows.map((r) => r.lead),
            sheetUrl.trim() || `https://docs.google.com/spreadsheets/d/${spreadsheetId}`
          );
          const dropdownNote =
            detectedSchema.stageDropdownOptions.length > 0
              ? ` · ${detectedSchema.stageDropdownOptions.length} opções de dropdown detectadas`
              : '';
          setSyncNotice(
            `Aba "${tabTitle}" sincronizada: ${added} novo(s), ${updated} atualizado(s) · Âncora: ${detectedSchema.anchorHeader}${dropdownNote}.`
          );
        }
      } catch (err) {
        if (err instanceof SheetsAuthError) {
          handleAuthExpiry(err);
        } else {
          setSyncError(
            err instanceof Error ? err.message : 'Erro ao sincronizar os dados da planilha.'
          );
        }
      } finally {
        setIsSyncing(false);
      }
    },
    [handleAuthExpiry, sheetUrl, store]
  );

  async function handleConnectGoogleSheets() {
    setIsConnecting(true);
    setAuthRecoveryNotice(null);
    setSyncError(null);
    try {
      const { accessToken: freshToken } = await connectGoogleSheets();
      setAccessToken(freshToken);
      const id = extractSpreadsheetId(sheetUrl);
      if (id) {
        const fetchedMeta = await loadMetadataWithToken(id, freshToken);
        if (fetchedMeta && fetchedMeta.tabs.length > 0) {
          const tabToUse =
            selectedTab && fetchedMeta.tabs.some((t) => t.title === selectedTab)
              ? selectedTab
              : fetchedMeta.tabs[0].title;
          setSelectedTab(tabToUse);
          await syncTabWithToken(id, fetchedMeta.title, tabToUse, freshToken);
        }
      } else {
        setSyncNotice(
          'Google Sheets conectado! Cole o link da sua planilha abaixo e clique em Carregar abas.'
        );
      }
    } catch (err) {
      const code = (err as { code?: string })?.code ?? '';
      if (code === 'auth/popup-blocked') {
        setAuthRecoveryNotice(
          'Pop-up bloqueado pelo navegador/Android PWA. Permita pop-ups para o NOTYR e toque novamente em Conectar Google Sheets.'
        );
      } else if (
        code === 'auth/popup-closed-by-user' ||
        code === 'auth/cancelled-popup-request'
      ) {
        setAuthRecoveryNotice(
          'Conexão cancelada. Toque novamente em Conectar Google Sheets quando quiser sincronizar.'
        );
      } else {
        setAuthRecoveryNotice(
          err instanceof Error
            ? err.message
            : 'Não foi possível conectar o Google Sheets agora. Tente novamente.'
        );
      }
    } finally {
      setIsConnecting(false);
    }
  }

  async function handleLoadTabsSubmit(e: React.FormEvent) {
    e.preventDefault();
    const id = extractSpreadsheetId(sheetUrl);
    if (!id) {
      setSyncError('Cole um link válido do Google Sheets (ou o ID da planilha).');
      return;
    }
    if (!accessToken) {
      setAuthRecoveryNotice(
        'Conecte sua conta Google Sheets acima para ler as abas reais desta planilha.'
      );
      return;
    }
    const fetched = await loadMetadataWithToken(id, accessToken);
    if (fetched && fetched.tabs.length > 0) {
      const targetTab =
        selectedTab && fetched.tabs.some((t) => t.title === selectedTab)
          ? selectedTab
          : fetched.tabs[0].title;
      setSelectedTab(targetTab);
      await syncTabWithToken(id, fetched.title, targetTab, accessToken);
    }
  }

  const handleResyncCurrentTab = useCallback(async () => {
    if (!accessToken) {
      setAuthRecoveryNotice('Reconecte o Google Sheets para ressincronizar.');
      return;
    }
    const id = meta?.spreadsheetId || extractSpreadsheetId(sheetUrl);
    if (!id) {
      setSyncError('Informe o link da planilha primeiro.');
      return;
    }
    // Always re-fetch metadata so newly added, renamed, or deleted tabs appear automatically
    const freshMeta = await loadMetadataWithToken(id, accessToken);
    if (!freshMeta || freshMeta.tabs.length === 0) return;
    const prevTabStillExists =
      Boolean(selectedTab) && freshMeta.tabs.some((t) => t.title === selectedTab);
    const tabToRead = prevTabStillExists ? selectedTab : freshMeta.tabs[0].title;
    setSelectedTab(tabToRead);
    await syncTabWithToken(id, freshMeta.title, tabToRead, accessToken);
  }, [accessToken, loadMetadataWithToken, meta, selectedTab, sheetUrl, syncTabWithToken]);

  // Auto-refresh tabs and rows when returning from Google Sheets while session is active (throttled to 15s)
  useEffect(() => {
    if (!accessToken || !meta?.spreadsheetId) return;
    const onVisibilityChange = () => {
      if (document.visibilityState !== 'visible') return;
      if (isSyncing || isLoadingTabs || isWritingSheet) return;
      const lastSyncMs = state.lastSheetsSyncAt ? new Date(state.lastSheetsSyncAt).getTime() : 0;
      if (Date.now() - lastSyncMs < 15_000) return;
      void handleResyncCurrentTab();
    };
    document.addEventListener('visibilitychange', onVisibilityChange);
    return () => document.removeEventListener('visibilitychange', onVisibilityChange);
  }, [
    accessToken,
    handleResyncCurrentTab,
    isLoadingTabs,
    isSyncing,
    isWritingSheet,
    meta?.spreadsheetId,
    state.lastSheetsSyncAt,
  ]);

  function handleLeadAdvanceClick(lead: CrmLead, nextStage: CrmLead['stage']) {
    const binding = rowBindings[makeLeadBindingKey(lead.company, lead.name)];
    const canWriteToSheet =
      Boolean(binding) &&
      Boolean(accessToken) &&
      Boolean(schema) &&
      binding.spreadsheetId === (meta?.spreadsheetId || activeSpreadsheetId);

    if (canWriteToSheet && binding && schema) {
      setAnchorBlock(null);
      setModalError(null);
      setPendingAction({
        kind: 'update',
        lead,
        binding,
        targetStage: nextStage,
        stageLabel: suggestStageSheetLabel(nextStage, schema.stageDropdownOptions),
        notes: lead.notes,
        followUp: lead.nextFollowUp || getTodayIso(0),
      });
      return;
    }

    // Local/Firestore update directly when lead is not linked to an active sheet session
    store.updateCrmLeadStage(lead.id, nextStage);
  }

  function handleOpenSheetEditForLead(lead: CrmLead) {
    const binding = rowBindings[makeLeadBindingKey(lead.company, lead.name)];
    if (!binding || !schema) return;
    setAnchorBlock(null);
    setModalError(null);
    setPendingAction({
      kind: 'update',
      lead,
      binding,
      targetStage: lead.stage,
      stageLabel:
        binding.rawStageText ||
        suggestStageSheetLabel(lead.stage, schema.stageDropdownOptions),
      notes: lead.notes,
      followUp: lead.nextFollowUp || getTodayIso(0),
    });
  }

  function handleAddLeadSubmit(e: React.FormEvent) {
    e.preventDefault();
    if (!name.trim() || !company.trim()) return;
    const newLead: Omit<CrmLead, 'id'> = {
      name: name.trim(),
      company: company.trim(),
      contact: contact.trim() || 'WhatsApp',
      stage: 'new',
      valueEstimate: Number(valueEst) || 1500,
      nextFollowUp: getTodayIso(0),
      notes: notes.trim() || 'Adicionado no NOTYR.',
    };

    const canAppendToSheet =
      alsoAppendToSheet && Boolean(accessToken) && Boolean(meta) && Boolean(schema) && Boolean(selectedTab);

    setName('');
    setCompany('');
    setContact('');
    setNotes('');
    setShowAdd(false);

    if (canAppendToSheet && schema) {
      setAnchorBlock(null);
      setModalError(null);
      setPendingAction({
        kind: 'append',
        lead: newLead,
        stageLabel: suggestStageSheetLabel('new', schema.stageDropdownOptions),
      });
      return;
    }

    store.addCrmLead(newLead);
  }

  async function handleConfirmSheetWrite() {
    if (!pendingAction) return;
    if (!accessToken) {
      setModalError('Sessão do Google Sheets expirou. Clique em Reconectar abaixo.');
      setAuthRecoveryNotice('Sessão do Google Sheets expirou (~1h). Reconecte para continuar.');
      return;
    }

    setIsWritingSheet(true);
    setModalError(null);
    setAnchorBlock(null);

    try {
      if (pendingAction.kind === 'update') {
        if (!schema) {
          throw new Error('Sincronize a aba antes de gravar alterações na planilha.');
        }
        const result = await verifyAndUpdateSheetLeadRow({
          accessToken,
          binding: pendingAction.binding,
          schema,
          nextStageLabel: pendingAction.stageLabel,
          nextNotes: pendingAction.notes,
          nextFollowUp: pendingAction.followUp,
        });

        if (!result.ok) {
          setAnchorBlock(result);
          return;
        }

        const resolvedStage = parseStageFromSheetText(pendingAction.stageLabel);
        store.updateCrmLead(pendingAction.lead.id, {
          stage: resolvedStage,
          notes: pendingAction.notes,
          nextFollowUp: pendingAction.followUp,
        });
        store.markSheetsSynced();

        const key = makeLeadBindingKey(pendingAction.lead.company, pendingAction.lead.name);
        setRowBindings((prev) => ({
          ...prev,
          [key]: {
            ...pendingAction.binding,
            rawStageText: pendingAction.stageLabel,
            lastSyncedAt: new Date().toISOString(),
          },
        }));

        setSyncNotice(
          `Linha ${result.rowNumber} validada (${pendingAction.binding.anchorHeader}: ${pendingAction.binding.anchorValue}) e atualizada no Google Sheets.`
        );
        setPendingAction(null);
      } else if (pendingAction.kind === 'append') {
        if (!meta || !schema || !selectedTab) {
          throw new Error('Selecione e sincronize uma aba antes de adicionar à planilha.');
        }
        const appended = await appendSheetLeadRow({
          accessToken,
          spreadsheetId: meta.spreadsheetId,
          tabTitle: selectedTab,
          schema,
          lead: pendingAction.lead,
          stageLabel: pendingAction.stageLabel,
        });

        store.addCrmLead(pendingAction.lead);
        store.markSheetsSynced();
        setSyncNotice(
          `Novo lead adicionado em ${appended.updatedRange} no Google Sheets. Sincronizando índice...`
        );
        setPendingAction(null);
        // Refresh tab bindings cleanly so the newly appended row gets its exact rowNumber + anchor
        void syncTabWithToken(meta.spreadsheetId, meta.title, selectedTab, accessToken);
      }
    } catch (err) {
      if (err instanceof SheetsAuthError) {
        handleAuthExpiry(err);
        setModalError(err.message);
      } else {
        setModalError(
          err instanceof Error ? err.message : 'Erro ao gravar alterações no Google Sheets.'
        );
      }
    } finally {
      setIsWritingSheet(false);
    }
  }

  function handleSaveLocalOnlyFromModal() {
    if (!pendingAction) return;
    if (pendingAction.kind === 'update') {
      const resolvedStage = parseStageFromSheetText(pendingAction.stageLabel);
      store.updateCrmLead(pendingAction.lead.id, {
        stage: resolvedStage,
        notes: pendingAction.notes,
        nextFollowUp: pendingAction.followUp,
      });
    } else {
      store.addCrmLead(pendingAction.lead);
    }
    setPendingAction(null);
    setAnchorBlock(null);
    setModalError(null);
  }

  return (
    <div className="space-y-6 pb-24 lg:pb-10">
      {/* Google Sheets Bidirectional Sync Console (Decoupled from OAuth on load) */}
      <section className="rounded-2xl border border-white/[0.08] bg-[#0D0E12] p-5 space-y-4">
        <div className="flex flex-col md:flex-row md:items-start justify-between gap-3">
          <div>
            <h2 className="font-display text-base font-semibold text-white flex items-center gap-2">
              <Table2 className="w-4 h-4 text-emerald-400" />
              <span>CRM · Google Sheets Bidirecional & SGS</span>
            </h2>
            <p className="text-xs text-zinc-400 mt-1">
              Espelho no Firestore carrega na hora sem login. Conecte o Google Sheets quando quiser
              ler abas reais ou gravar mudanças com validação de linha âncora.
            </p>
          </div>
          <div className="flex flex-wrap items-center gap-4 text-xs font-mono tabular-nums shrink-0">
            <span className="text-zinc-400">
              Pipeline: <strong className="text-white">{formatBRL(pipelineValue)}</strong>
            </span>
            <span className="text-emerald-400">
              Fechado: <strong>{formatBRL(closedValue)}</strong>
            </span>
          </div>
        </div>

        {/* OAuth Connection / Recovery Strip */}
        <div className="rounded-xl border border-white/[0.07] bg-[#070709] p-3.5 flex flex-col sm:flex-row sm:items-center justify-between gap-3">
          <div className="space-y-0.5 min-w-0">
            <div className="flex items-center gap-2 text-xs font-medium text-white">
              <FileSpreadsheet className="w-3.5 h-3.5 text-emerald-400 shrink-0" />
              <span className="truncate">
                {accessToken
                  ? meta
                    ? `Conectado · ${meta.title}`
                    : 'Google Sheets conectado nesta sessão'
                  : 'Sessão Google Sheets desconectada (espelho local ativo)'}
              </span>
            </div>
            <p className="text-[11px] text-zinc-500 font-mono tabular-nums">
              {lastSyncFormatted
                ? `Última sincronização: ${lastSyncFormatted}`
                : 'Nenhuma sincronização nesta sessão'}
              {schema ? ` · Âncora: ${schema.anchorHeader}` : ''}
            </p>
          </div>

          <div className="flex flex-wrap items-center gap-2 shrink-0">
            {!accessToken ? (
              <button
                type="button"
                onClick={handleConnectGoogleSheets}
                disabled={isConnecting}
                className="inline-flex items-center justify-center gap-2.5 px-4 py-2 text-xs font-semibold rounded-xl bg-white text-zinc-900 hover:bg-zinc-100 transition-colors disabled:opacity-50 whitespace-nowrap"
              >
                {isConnecting ? (
                  <Loader2 className="w-3.5 h-3.5 animate-spin text-zinc-700" />
                ) : (
                  <GoogleMarkIcon />
                )}
                <span>Conectar Google Sheets</span>
              </button>
            ) : (
              <button
                type="button"
                onClick={handleResyncCurrentTab}
                disabled={isSyncing || isLoadingTabs || !activeSpreadsheetId}
                className="inline-flex items-center justify-center gap-2 px-3.5 py-2 text-xs font-semibold rounded-xl border border-emerald-400/25 bg-emerald-500/10 text-emerald-200 hover:bg-emerald-500/20 transition-colors disabled:opacity-40 whitespace-nowrap"
              >
                {isSyncing || isLoadingTabs ? (
                  <Loader2 className="w-3.5 h-3.5 animate-spin" />
                ) : (
                  <RefreshCw className="w-3.5 h-3.5" />
                )}
                <span>Sincronizar agora</span>
              </button>
            )}
          </div>
        </div>

        {/* 401 / Popup Blocked Recovery Alert */}
        {authRecoveryNotice && (
          <div className="rounded-xl border border-amber-400/25 bg-amber-500/10 px-3.5 py-2.5 flex flex-col sm:flex-row sm:items-center justify-between gap-2.5">
            <div className="flex items-start gap-2 text-xs text-amber-200">
              <AlertTriangle className="w-4 h-4 text-amber-400 shrink-0 mt-0.5" />
              <span>{authRecoveryNotice}</span>
            </div>
            <button
              type="button"
              onClick={handleConnectGoogleSheets}
              disabled={isConnecting}
              className="inline-flex items-center justify-center gap-1.5 px-3 py-1.5 text-xs font-semibold rounded-lg bg-white text-black hover:bg-zinc-200 whitespace-nowrap shrink-0"
            >
              <GoogleMarkIcon />
              <span>Reconectar</span>
            </button>
          </div>
        )}

        {/* Spreadsheet URL + Real Tab Selector */}
        <form
          onSubmit={handleLoadTabsSubmit}
          className="grid grid-cols-1 md:grid-cols-[1fr_auto_auto] gap-2.5 items-stretch"
        >
          <input
            type="text"
            value={sheetUrl}
            onChange={(e) => setSheetUrl(e.target.value)}
            placeholder="Cole o link da planilha (https://docs.google.com/spreadsheets/d/...)"
            className="rounded-xl border border-white/10 bg-[#070709] px-3.5 py-2.5 text-xs text-white placeholder:text-zinc-500 focus:outline-none focus:border-white/30"
          />

          <button
            type="submit"
            disabled={isLoadingTabs || isSyncing}
            className="inline-flex items-center justify-center gap-2 px-4 py-2.5 text-xs font-semibold rounded-xl border border-white/15 bg-white/[0.07] hover:bg-white/[0.14] text-white transition-colors disabled:opacity-50 whitespace-nowrap"
          >
            {isLoadingTabs ? (
              <Loader2 className="w-3.5 h-3.5 animate-spin" />
            ) : (
              <Table2 className="w-3.5 h-3.5" />
            )}
            <span>Carregar abas</span>
          </button>

          <button
            type="button"
            onClick={() =>
              onOpenAgent(
                'Analise meus leads atuais do CRM e escreva um briefing rápido de quem devo fazer follow-up hoje e uma sugestão de mensagem curta no WhatsApp.'
              )
            }
            className="inline-flex items-center justify-center gap-2 px-4 py-2.5 text-xs font-semibold rounded-xl bg-white text-black hover:bg-zinc-200 transition-colors whitespace-nowrap"
          >
            <Sparkles className="w-3.5 h-3.5" />
            <span>Briefing de Leads IA</span>
          </button>
        </form>

        {/* Real Tab Selector (populated from Sheets API metadata, never hardcoded Sheet1) */}
        {meta && meta.tabs.length > 0 && (
          <div className="flex flex-col sm:flex-row sm:items-center gap-2.5 pt-1">
            <label className="text-xs text-zinc-400 shrink-0" htmlFor="notyr-sheet-tab-select">
              Aba da planilha:
            </label>
            <select
              id="notyr-sheet-tab-select"
              value={selectedTab}
              onChange={(e) => {
                const nextTab = e.target.value;
                setSelectedTab(nextTab);
                if (accessToken && meta) {
                  void syncTabWithToken(meta.spreadsheetId, meta.title, nextTab, accessToken);
                }
              }}
              className="flex-1 sm:max-w-xs rounded-xl border border-white/12 bg-[#070709] px-3 py-2 text-xs text-white focus:outline-none focus:border-white/30"
            >
              {meta.tabs.map((tab) => (
                <option key={tab.sheetId} value={tab.title}>
                  {tab.title}
                </option>
              ))}
            </select>
            {schema && schema.stageDropdownOptions.length > 0 && (
              <span className="text-[11px] text-zinc-400">
                Etapas da aba: {schema.stageDropdownOptions.join(' · ')}
              </span>
            )}
          </div>
        )}

        {syncNotice && <p className="text-xs text-emerald-300">{syncNotice}</p>}
        {syncError && <p className="text-xs text-rose-300">{syncError}</p>}
      </section>

      {/* Pipeline Filter & Add */}
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="inline-flex items-center gap-1 p-1 rounded-xl border border-white/[0.08] bg-[#0D0E12] overflow-x-auto max-w-full">
          {(
            [
              { id: 'all', label: `Todos (${state.crmLeads.length})` },
              { id: 'new', label: 'Novos' },
              { id: 'followup', label: 'Follow-up' },
              { id: 'building', label: 'Site em Criação' },
              { id: 'closed', label: 'Fechados' },
            ] as const
          ).map((st) => (
            <button
              key={st.id}
              type="button"
              onClick={() => setStageFilter(st.id)}
              className={`px-3.5 py-1.5 text-xs font-medium rounded-lg transition-colors whitespace-nowrap shrink-0 ${
                stageFilter === st.id ? 'bg-white text-black' : 'text-zinc-400 hover:text-white'
              }`}
            >
              {st.label}
            </button>
          ))}
        </div>

        <button
          type="button"
          onClick={() => setShowAdd(true)}
          className="inline-flex items-center gap-1.5 px-4 py-2 text-xs font-semibold rounded-xl bg-white text-black hover:bg-zinc-200 whitespace-nowrap shrink-0"
        >
          <Plus className="w-3.5 h-3.5" />
          <span>Novo Lead</span>
        </button>
      </div>

      {/* Visual Lead Cards with Direct SGS & Sheets Actions */}
      <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
        {filtered.map((lead) => {
          const metaStage = STAGE_META[lead.stage];
          const binding = rowBindings[makeLeadBindingKey(lead.company, lead.name)];
          const isLinkedLive =
            Boolean(binding) &&
            Boolean(accessToken) &&
            Boolean(schema) &&
            binding.spreadsheetId === (meta?.spreadsheetId || activeSpreadsheetId);
          const phoneLinks = getLeadContactLinks(lead.contact);

          return (
            <motion.div
              key={lead.id}
              layout
              className="rounded-2xl border border-white/[0.08] bg-[#0D0E12] p-5 flex flex-col justify-between gap-4"
            >
              <div className="space-y-1.5">
                <div className="flex items-center justify-between gap-2 text-xs text-zinc-400">
                  <span
                    className={
                      lead.stage === 'closed'
                        ? 'text-emerald-400 font-medium'
                        : lead.stage === 'followup'
                        ? 'text-amber-400 font-medium'
                        : 'text-zinc-300 font-medium'
                    }
                  >
                    {binding?.rawStageText || metaStage.label}
                  </span>
                  <span className="font-mono tabular-nums text-white font-semibold">
                    {formatBRL(lead.valueEstimate)}
                  </span>
                </div>
                <h3 className="font-display text-lg font-semibold text-white">{lead.company}</h3>
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <p className="text-xs text-zinc-400">
                    {lead.name} · <span className="font-mono">{lead.contact}</span>
                  </p>
                  {phoneLinks && (
                    <div className="flex items-center gap-1.5 shrink-0">
                      <a
                        href={phoneLinks.whatsappHref}
                        target="_blank"
                        rel="noopener noreferrer"
                        title={`Abrir conversa no WhatsApp com ${lead.name}`}
                        className="inline-flex items-center gap-1.5 px-2.5 py-1 text-[11px] font-semibold rounded-lg border border-emerald-400/25 bg-emerald-500/10 text-emerald-300 hover:bg-emerald-500/20 transition-colors whitespace-nowrap"
                      >
                        <MessageCircle className="w-3.5 h-3.5" />
                        <span>WhatsApp</span>
                      </a>
                      <a
                        href={phoneLinks.telHref}
                        title={`Ligar para ${lead.name}`}
                        className="inline-flex items-center gap-1.5 px-2.5 py-1 text-[11px] font-medium rounded-lg border border-white/12 bg-white/[0.04] text-zinc-200 hover:bg-white/[0.1] hover:text-white transition-colors whitespace-nowrap"
                      >
                        <Phone className="w-3.5 h-3.5" />
                        <span>Ligar</span>
                      </a>
                    </div>
                  )}
                </div>
                {binding && (
                  <p className="text-[11px] text-zinc-500 font-mono">
                    Sheets: {binding.tabTitle} · Linha {binding.rowNumber} ({binding.anchorHeader})
                  </p>
                )}
                {lead.notes && (
                  <p className="text-xs text-zinc-300 leading-relaxed pt-1">{lead.notes}</p>
                )}
              </div>

              <div className="pt-3 border-t border-white/[0.06] flex flex-wrap items-center justify-between gap-2">
                <span className="text-xs text-zinc-500 font-mono tabular-nums">
                  {lead.nextFollowUp ? `Follow-up: ${lead.nextFollowUp}` : 'Concluído'}
                </span>

                <div className="flex items-center gap-2">
                  {isLinkedLive && (
                    <button
                      type="button"
                      onClick={() => handleOpenSheetEditForLead(lead)}
                      className="px-3 py-1.5 text-xs font-medium rounded-xl border border-white/12 bg-white/[0.04] hover:bg-white/[0.1] text-zinc-200 transition-colors whitespace-nowrap"
                    >
                      Editar na planilha
                    </button>
                  )}

                  {metaStage.nextStage ? (
                    <button
                      type="button"
                      onClick={() => handleLeadAdvanceClick(lead, metaStage.nextStage!)}
                      className="inline-flex items-center gap-1.5 px-3.5 py-1.5 text-xs font-semibold rounded-xl bg-white text-black hover:bg-zinc-200 transition-colors whitespace-nowrap shrink-0"
                    >
                      <span>{metaStage.nextAction}</span>
                      <ArrowRight className="w-3.5 h-3.5" />
                    </button>
                  ) : (
                    <span className="inline-flex items-center gap-1 text-xs text-emerald-400 font-medium">
                      <CheckCircle2 className="w-3.5 h-3.5" />
                      <span>Contrato fechado</span>
                    </span>
                  )}
                </div>
              </div>
            </motion.div>
          );
        })}
      </div>

      {/* Explicit Confirmation Modal for Google Sheets Write (with Anchor-Column Protection) */}
      {pendingAction && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-black/80 backdrop-blur-sm p-4"
          onClick={closeConfirmModal}
        >
          <div
            onClick={(e) => e.stopPropagation()}
            className="w-full max-w-lg rounded-2xl border border-white/12 bg-[#0D0E12] p-6 space-y-4 shadow-2xl"
          >
            <div className="flex items-start justify-between gap-3">
              <div>
                <h2 className="font-display text-lg font-semibold text-white">
                  {pendingAction.kind === 'update'
                    ? 'Confirmar gravação no Google Sheets'
                    : 'Confirmar novo lead no Google Sheets'}
                </h2>
                <p className="text-xs text-zinc-400 mt-0.5">
                  {pendingAction.kind === 'update'
                    ? `${pendingAction.binding.spreadsheetTitle} · Aba "${pendingAction.binding.tabTitle}" · Linha ${pendingAction.binding.rowNumber}`
                    : `${meta?.title || 'Planilha'} · Aba "${selectedTab}" · Inserir nova linha (append)`}
                </p>
              </div>
              <button
                type="button"
                onClick={closeConfirmModal}
                disabled={isWritingSheet}
                className="p-1.5 text-zinc-400 hover:text-white"
              >
                <X className="w-4 h-4" />
              </button>
            </div>

            {/* Anchor Protection Summary */}
            {pendingAction.kind === 'update' && (
              <div className="rounded-xl border border-white/[0.08] bg-[#070709] p-3.5 space-y-2 text-xs">
                <div className="flex items-center gap-2 text-zinc-300 font-medium">
                  <Lock className="w-3.5 h-3.5 text-emerald-400 shrink-0" />
                  <span>
                    Trava de coluna âncora: {pendingAction.binding.anchorHeader} = "
                    {pendingAction.binding.anchorValue}"
                  </span>
                </div>
                <p className="text-[11px] text-zinc-500">
                  Antes de gravar, o NOTYR re-lê a linha {pendingAction.binding.rowNumber} no
                  Google Sheets. Se a planilha tiver sido ordenada ou editada fora daqui, a
                  gravação é bloqueada automaticamente.
                </p>
              </div>
            )}

            {/* Anchor Mismatch Security Block Banner */}
            {anchorBlock && (
              <div className="rounded-xl border border-amber-400/35 bg-amber-500/12 p-4 space-y-3">
                <div className="flex items-start gap-2.5 text-xs text-amber-100">
                  <ShieldAlert className="w-4 h-4 text-amber-400 shrink-0 mt-0.5" />
                  <div className="space-y-1">
                    <p className="font-semibold text-amber-300">
                      Gravação bloqueada por segurança — linha deslocada na planilha
                    </p>
                    <p className="text-amber-100/90 leading-relaxed">
                      A linha {anchorBlock.rowNumber} mudou fora do NOTYR. Esperado em{' '}
                      <strong>{anchorBlock.anchorHeader}</strong>:{' '}
                      <span className="font-mono">"{anchorBlock.expectedAnchor}"</span>. Encontrado
                      agora: <span className="font-mono">"{anchorBlock.actualAnchor}"</span>.
                    </p>
                  </div>
                </div>
                <button
                  type="button"
                  onClick={async () => {
                    setPendingAction(null);
                    setAnchorBlock(null);
                    await handleResyncCurrentTab();
                  }}
                  className="inline-flex items-center gap-2 px-3.5 py-2 text-xs font-semibold rounded-xl bg-amber-400 text-black hover:bg-amber-300 transition-colors"
                >
                  <RefreshCw className="w-3.5 h-3.5" />
                  <span>Ressincronizar planilha agora</span>
                </button>
              </div>
            )}

            {/* Editable Fields Before Confirming */}
            {pendingAction.kind === 'update' ? (
              <div className="space-y-3">
                <div className="space-y-1.5">
                  <label className="text-xs text-zinc-400">
                    Etapa / Status na planilha
                    {schema && schema.stageDropdownOptions.length > 0
                      ? ' (dropdown real da aba)'
                      : ''}
                  </label>
                  {schema && schema.stageDropdownOptions.length > 0 ? (
                    <select
                      value={pendingAction.stageLabel}
                      onChange={(e) =>
                        setPendingAction((prev) =>
                          prev && prev.kind === 'update'
                            ? { ...prev, stageLabel: e.target.value }
                            : prev
                        )
                      }
                      className="w-full rounded-xl border border-white/12 bg-[#070709] px-3.5 py-2.5 text-xs text-white"
                    >
                      {schema.stageDropdownOptions.map((opt) => (
                        <option key={opt} value={opt}>
                          {opt}
                        </option>
                      ))}
                    </select>
                  ) : (
                    <input
                      type="text"
                      value={pendingAction.stageLabel}
                      onChange={(e) =>
                        setPendingAction((prev) =>
                          prev && prev.kind === 'update'
                            ? { ...prev, stageLabel: e.target.value }
                            : prev
                        )
                      }
                      className="w-full rounded-xl border border-white/12 bg-[#070709] px-3.5 py-2.5 text-xs text-white"
                    />
                  )}
                </div>

                <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                  <div className="space-y-1.5">
                    <label className="text-xs text-zinc-400">Próximo follow-up</label>
                    <input
                      type="text"
                      value={pendingAction.followUp}
                      onChange={(e) =>
                        setPendingAction((prev) =>
                          prev && prev.kind === 'update'
                            ? { ...prev, followUp: e.target.value }
                            : prev
                        )
                      }
                      className="w-full rounded-xl border border-white/12 bg-[#070709] px-3 py-2 text-xs font-mono text-white"
                    />
                  </div>
                  <div className="space-y-1.5">
                    <label className="text-xs text-zinc-400">Modo de gravação</label>
                    <div className="rounded-xl border border-white/[0.08] bg-[#070709] px-3 py-2 text-xs font-mono text-zinc-400">
                      USER_ENTERED (sem excluir linhas)
                    </div>
                  </div>
                </div>

                <div className="space-y-1.5">
                  <label className="text-xs text-zinc-400">Observações</label>
                  <textarea
                    rows={2}
                    value={pendingAction.notes}
                    onChange={(e) =>
                      setPendingAction((prev) =>
                        prev && prev.kind === 'update'
                          ? { ...prev, notes: e.target.value }
                          : prev
                      )
                    }
                    className="w-full rounded-xl border border-white/12 bg-[#070709] px-3.5 py-2 text-xs text-white"
                  />
                </div>
              </div>
            ) : (
              <div className="rounded-xl border border-white/[0.08] bg-[#070709] p-3.5 space-y-2 text-xs">
                <div className="flex justify-between">
                  <span className="text-zinc-400">Empresa:</span>
                  <span className="text-white font-medium">{pendingAction.lead.company}</span>
                </div>
                <div className="flex justify-between">
                  <span className="text-zinc-400">Contato:</span>
                  <span className="text-white">
                    {pendingAction.lead.name} ({pendingAction.lead.contact})
                  </span>
                </div>
                <div className="flex justify-between">
                  <span className="text-zinc-400">Etapa inicial:</span>
                  <span className="text-emerald-300 font-medium">{pendingAction.stageLabel}</span>
                </div>
                <div className="flex justify-between">
                  <span className="text-zinc-400">Valor estimado:</span>
                  <span className="font-mono text-white">
                    {formatBRL(pendingAction.lead.valueEstimate)}
                  </span>
                </div>
              </div>
            )}

            {modalError && <p className="text-xs text-rose-300">{modalError}</p>}

            <div className="flex flex-wrap items-center justify-between gap-2 pt-2 border-t border-white/[0.06]">
              <button
                type="button"
                onClick={handleSaveLocalOnlyFromModal}
                disabled={isWritingSheet}
                className="text-xs text-zinc-400 hover:text-white transition-colors"
              >
                Salvar só no NOTYR
              </button>

              <div className="flex items-center gap-2">
                <button
                  type="button"
                  onClick={closeConfirmModal}
                  disabled={isWritingSheet}
                  className="px-3.5 py-2 text-xs text-zinc-400 hover:text-white"
                >
                  Cancelar
                </button>
                <button
                  type="button"
                  onClick={handleConfirmSheetWrite}
                  disabled={isWritingSheet || Boolean(anchorBlock)}
                  className="inline-flex items-center gap-2 px-4 py-2 text-xs font-semibold rounded-xl bg-white text-black hover:bg-zinc-200 disabled:opacity-45 transition-colors"
                >
                  {isWritingSheet && <Loader2 className="w-3.5 h-3.5 animate-spin" />}
                  <span>
                    {pendingAction.kind === 'update'
                      ? 'Confirmar gravação no Sheets'
                      : 'Confirmar append no Sheets'}
                  </span>
                </button>
              </div>
            </div>
          </div>
        </div>
      )}

      {/* Add Lead Modal */}
      {showAdd && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-black/75 backdrop-blur-sm p-4"
          onClick={closeAddModal}
        >
          <form
            onClick={(e) => e.stopPropagation()}
            onSubmit={handleAddLeadSubmit}
            className="w-full max-w-md rounded-2xl border border-white/10 bg-[#0D0E12] p-6 space-y-4"
          >
            <div className="flex items-center justify-between">
              <h2 className="font-display text-lg font-semibold text-white">Novo Lead</h2>
              <button
                type="button"
                onClick={closeAddModal}
                className="p-1.5 text-zinc-400 hover:text-white"
              >
                <X className="w-4 h-4" />
              </button>
            </div>
            <input
              type="text"
              required
              value={company}
              onChange={(e) => setCompany(e.target.value)}
              placeholder="Empresa / Negócio"
              className="w-full rounded-xl border border-white/10 bg-[#070709] px-3.5 py-2.5 text-sm text-white"
            />
            <input
              type="text"
              required
              value={name}
              onChange={(e) => setName(e.target.value)}
              placeholder="Nome do contato"
              className="w-full rounded-xl border border-white/10 bg-[#070709] px-3.5 py-2.5 text-sm text-white"
            />
            <div className="grid grid-cols-2 gap-3">
              <input
                type="text"
                value={contact}
                onChange={(e) => setContact(e.target.value)}
                placeholder="WhatsApp / E-mail"
                className="rounded-xl border border-white/10 bg-[#070709] px-3 py-2 text-xs text-white"
              />
              <input
                type="number"
                value={valueEst}
                onChange={(e) => setValueEst(e.target.value)}
                placeholder="Valor (R$)"
                className="rounded-xl border border-white/10 bg-[#070709] px-3 py-2 text-xs font-mono text-white"
              />
            </div>
            <textarea
              rows={2}
              value={notes}
              onChange={(e) => setNotes(e.target.value)}
              placeholder="Contexto do lead / tipo de site desejado"
              className="w-full rounded-xl border border-white/10 bg-[#070709] px-3.5 py-2 text-xs text-white"
            />

            {accessToken && meta && selectedTab && (
              <label className="flex items-center gap-2.5 text-xs text-zinc-300 cursor-pointer">
                <input
                  type="checkbox"
                  checked={alsoAppendToSheet}
                  onChange={(e) => setAlsoAppendToSheet(e.target.checked)}
                  className="rounded border-white/20 bg-[#070709]"
                />
                <span>
                  Adicionar linha na aba "{selectedTab}" do Google Sheets (com confirmação)
                </span>
              </label>
            )}

            <div className="flex justify-end gap-2">
              <button
                type="button"
                onClick={closeAddModal}
                className="px-4 py-2 text-xs text-zinc-400 hover:text-white"
              >
                Cancelar
              </button>
              <button
                type="submit"
                className="px-4 py-2 text-xs font-semibold rounded-xl bg-white text-black hover:bg-zinc-200"
              >
                Adicionar lead
              </button>
            </div>
          </form>
        </div>
      )}
    </div>
  );
}
