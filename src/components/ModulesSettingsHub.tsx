import { useState } from 'react';
import JSZip from 'jszip';
import {
  Check,
  Cloud,
  Download,
  FolderCode,
  Layers,
  LogIn,
  LogOut,
  Plus,
  RotateCcw,
  Smartphone,
  Trash2,
  Type,
  Upload,
} from 'lucide-react';
import { KairoWordmark } from './KairoWordmark';
import { usePWAInstall } from '../hooks/usePwaAndBackNav';
import type { KairoStore } from '../store/useKairoStore';
import type { BuiltInModuleId, CustomModule, NavTab } from '../types/kairo';

interface ModulesSettingsHubProps {
  store: KairoStore;
  onNavigate: (tab: NavTab) => void;
}

const BUILTIN_CATALOG: Array<{
  id: BuiltInModuleId;
  name: string;
  description: string;
}> = [
  {
    id: 'tasks',
    name: 'Tarefas, Projetos & Kanban',
    description: 'Gestão completa com resumo mastigado por IA, Kanban por projeto e objetivos.',
  },
  {
    id: 'agenda',
    name: 'Agenda Inteligente',
    description: 'Modos Dia, Semana, Mês e Próximos horizontes sem lista infinita.',
  },
  {
    id: 'events',
    name: 'Eventos & Viagens',
    description: 'Poster cards monocromáticos com iluminação ambiente, Maps e checklist.',
  },
  {
    id: 'finance',
    name: 'Finanças & Mercado',
    description: 'Contas pessoais e orçamentos rigorosamente separados da watchlist de mercado.',
  },
  {
    id: 'workout',
    name: 'Treino & Mapa Muscular',
    description: 'Divisão A/B/C com mapa anatômico interativo frente/costas.',
  },
  {
    id: 'habits',
    name: 'Hábitos Gamificados (XP)',
    description: 'Sistema de sequências, nível pessoal e recompensas de XP.',
  },
  {
    id: 'crm',
    name: 'CRM & Planilhas (SGS)',
    description: 'Importação de Google Sheets CSV com pipeline visual e botões de ação.',
  },
];

// Keep legacy Android project files exportable so Enzo's Kotlin work is always preserved
const androidFiles = import.meta.glob('/app/**/*', {
  query: '?raw',
  import: 'default',
  eager: true,
}) as Record<string, string>;

export function ModulesSettingsHub({ store, onNavigate }: ModulesSettingsHubProps) {
  const { state } = store;
  const pwa = usePWAInstall();
  const [appNameDraft, setAppNameDraft] = useState(state.appName);
  const [profileDraft, setProfileDraft] = useState(state.userProfile);
  const [savedNotice, setSavedNotice] = useState<string | null>(null);

  const [newModName, setNewModName] = useState('');
  const [newModDesc, setNewModDesc] = useState('');
  const [backupNotice, setBackupNotice] = useState<string | null>(null);
  const [exportingAndroid, setExportingAndroid] = useState(false);

  function handleSaveIdentity(e: React.FormEvent) {
    e.preventDefault();
    store.setAppName(appNameDraft);
    store.setUserProfile(profileDraft);
    setSavedNotice('Identidade e contexto do agente atualizados.');
    setTimeout(() => setSavedNotice(null), 2500);
  }

  function handleCreateModule(e: React.FormEvent) {
    e.preventDefault();
    if (!newModName.trim()) return;
    const created = store.addCustomModule(
      newModName,
      newModDesc || 'Módulo personalizado conectado ao seu painel.',
      'sky'
    );
    setNewModName('');
    setNewModDesc('');
    onNavigate(`custom:${created.id}`);
  }

  function handleDownloadJsonBackup() {
    const json = store.exportBackupJson();
    const blob = new Blob([json], { type: 'application/json' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `${state.appName.toLowerCase()}-backup-${new Date().toISOString().slice(0, 10)}.json`;
    a.click();
    URL.revokeObjectURL(url);
  }

  function handleImportJsonFile(file: File) {
    const reader = new FileReader();
    reader.onload = () => {
      if (typeof reader.result === 'string') {
        const res = store.importBackupJson(reader.result);
        setBackupNotice(res.message);
      }
    };
    reader.readAsText(file);
  }

  async function handleExportAndroidZip() {
    setExportingAndroid(true);
    try {
      const zip = new JSZip();
      for (const [rawPath, content] of Object.entries(androidFiles)) {
        const clean = rawPath.startsWith('/') ? rawPath.slice(1) : rawPath;
        zip.file(clean, typeof content === 'string' ? content : '');
      }
      const blob = await zip.generateAsync({ type: 'blob' });
      const url = URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = url;
      a.download = 'android-kotlin-source.zip';
      a.click();
      URL.revokeObjectURL(url);
    } finally {
      setExportingAndroid(false);
    }
  }

  return (
    <div className="space-y-6 pb-24 lg:pb-10">
      {/* 0. Google Account & Cloud Sync (Firestore) */}
      <section className="rounded-2xl border border-white/[0.08] bg-[#0D0E12] p-6 flex flex-col md:flex-row md:items-center justify-between gap-4">
        <div className="space-y-1.5 min-w-0">
          <h2 className="font-display text-lg font-semibold text-white flex items-center gap-2">
            <Cloud className="w-4 h-4 text-zinc-400" />
            <span>Conta Google & Banco na Nuvem</span>
          </h2>
          {store.authUser ? (
            <div className="flex items-center gap-3 pt-1">
              {store.authUser.photoURL ? (
                <img
                  src={store.authUser.photoURL}
                  alt=""
                  referrerPolicy="no-referrer"
                  className="w-8 h-8 rounded-full object-cover border border-white/15 shrink-0"
                />
              ) : (
                <span className="w-8 h-8 rounded-full bg-white/10 text-white text-xs font-semibold flex items-center justify-center shrink-0">
                  {(store.authUser.displayName || store.authUser.email || 'K')[0].toUpperCase()}
                </span>
              )}
              <div className="min-w-0">
                <p className="text-sm font-medium text-white truncate">
                  {store.authUser.displayName || 'Usuário Google'}
                </p>
                <p className="text-xs text-zinc-400 truncate">{store.authUser.email}</p>
              </div>
            </div>
          ) : (
            <p className="text-xs text-zinc-400 max-w-xl leading-relaxed">
              Entre com sua conta Google para salvar tarefas, agenda, eventos, finanças, treinos e CRM em tempo real na nuvem e acessar do celular ou computador.
            </p>
          )}
          {store.authMessage && (
            <p className="text-xs text-sky-300 pt-1">{store.authMessage}</p>
          )}
        </div>

        <div className="flex flex-wrap items-center gap-2.5 shrink-0">
          {store.authUser ? (
            <>
              <button
                type="button"
                disabled={store.cloudMigrating}
                onClick={() => void store.syncLocalToCloud()}
                className="inline-flex items-center gap-1.5 px-4 py-2 text-xs font-semibold rounded-xl bg-white text-black hover:bg-zinc-200 transition-colors whitespace-nowrap disabled:opacity-60"
              >
                <Cloud className="w-3.5 h-3.5" />
                <span>
                  {store.cloudMigrating
                    ? 'Sincronizando...'
                    : store.cloudSeeded
                      ? 'Reenviar dados locais'
                      : 'Enviar dados locais para nuvem'}
                </span>
              </button>
              <button
                type="button"
                disabled={store.authLoading}
                onClick={() => void store.signOutAccount()}
                className="inline-flex items-center gap-1.5 px-3.5 py-2 text-xs font-medium rounded-xl border border-white/15 text-zinc-300 hover:text-white hover:bg-white/[0.06] whitespace-nowrap"
              >
                <LogOut className="w-3.5 h-3.5" />
                <span>Sair</span>
              </button>
            </>
          ) : (
            <button
              type="button"
              disabled={store.authLoading}
              onClick={() => void store.signInWithGoogleAccount()}
              className="inline-flex items-center gap-2 px-4 py-2.5 text-xs font-semibold rounded-xl bg-white text-black hover:bg-zinc-200 transition-colors whitespace-nowrap disabled:opacity-60"
            >
              <LogIn className="w-3.5 h-3.5" />
              <span>{store.authLoading ? 'Conectando...' : 'Entrar com Google'}</span>
            </button>
          )}
        </div>
      </section>

      {/* 0B. Install Android / Desktop PWA (auto-hides once running in standalone mode) */}
      {!pwa.isInstalled && (
        <section className="rounded-2xl border border-white/[0.08] bg-[#0D0E12] p-6 flex flex-col md:flex-row md:items-center justify-between gap-4">
          <div className="space-y-1">
            <h2 className="font-display text-base font-semibold text-white flex items-center gap-2">
              <Smartphone className="w-4 h-4 text-zinc-400" />
              <span>Instalar {state.appName} como Aplicativo (Android & Desktop)</span>
            </h2>
            <p className="text-xs text-zinc-400 max-w-xl leading-relaxed">
              Instale em tela cheia sem barras do navegador, com acesso offline em cache e envio direto de prints pelo menu Compartilhar → {state.appName} no Android.
            </p>
          </div>
          {pwa.canPromptInstall ? (
            <button
              type="button"
              onClick={() => void pwa.triggerInstall()}
              className="inline-flex items-center gap-2 px-4 py-2.5 text-xs font-semibold rounded-xl bg-white text-black hover:bg-zinc-200 transition-colors whitespace-nowrap shrink-0"
            >
              <Download className="w-3.5 h-3.5" />
              <span>Instalar {state.appName}</span>
            </button>
          ) : (
            <span className="text-xs text-zinc-400 shrink-0">
              No Chrome Android: menu ⋮ → Instalar aplicativo
            </span>
          )}
        </section>
      )}

      {/* 1. Module Store (Activate / Deactivate Modules) */}
      <section className="rounded-2xl border border-white/[0.08] bg-[#0D0E12] p-6 space-y-4">
        <div className="flex items-center justify-between gap-4">
          <div>
            <h2 className="font-display text-lg font-semibold text-white flex items-center gap-2">
              <Layers className="w-4 h-4 text-zinc-400" />
              <span>Central de Módulos</span>
            </h2>
            <p className="text-xs text-zinc-400 mt-0.5">
              Ligue apenas o que faz sentido agora. A navegação lateral e a IA da tela Hoje se adaptam na hora.
            </p>
          </div>
        </div>

        <div className="grid grid-cols-1 md:grid-cols-2 gap-3">
          {BUILTIN_CATALOG.map((mod) => {
            const active = state.enabledModules[mod.id];
            return (
              <div
                key={mod.id}
                className="rounded-xl border border-white/[0.08] bg-[#121319] p-4 flex items-center justify-between gap-4"
              >
                <div className="min-w-0">
                  <p className="text-sm font-medium text-white">{mod.name}</p>
                  <p className="text-xs text-zinc-400 mt-0.5 leading-relaxed">{mod.description}</p>
                </div>
                <button
                  type="button"
                  onClick={() => store.toggleBuiltInModule(mod.id)}
                  className={`px-3.5 py-1.5 text-xs font-semibold rounded-xl transition-colors whitespace-nowrap shrink-0 ${
                    active
                      ? 'bg-white text-black hover:bg-zinc-200'
                      : 'border border-white/15 text-zinc-400 hover:text-white'
                  }`}
                >
                  {active ? 'Ativo' : 'Ativar'}
                </button>
              </div>
            );
          })}
        </div>
      </section>

      {/* 2. Create Custom Plug-in Module */}
      <section className="rounded-2xl border border-white/[0.08] bg-[#0D0E12] p-6 space-y-4">
        <div>
          <h2 className="font-display text-lg font-semibold text-white">
            Criar Módulo Próprio
          </h2>
          <p className="text-xs text-zinc-400 mt-0.5">
            Adicione um espaço sob medida no menu (ex: Faculdade · Provas, Corrida 10K, Leitura, Ideias de Apps)
          </p>
        </div>

        <form onSubmit={handleCreateModule} className="grid grid-cols-1 md:grid-cols-12 gap-3">
          <input
            type="text"
            value={newModName}
            onChange={(e) => setNewModName(e.target.value)}
            placeholder="Nome do novo módulo"
            className="md:col-span-4 rounded-xl border border-white/10 bg-[#070709] px-3.5 py-2.5 text-xs text-white placeholder:text-zinc-500"
          />
          <input
            type="text"
            value={newModDesc}
            onChange={(e) => setNewModDesc(e.target.value)}
            placeholder="Para que você vai usar este módulo?"
            className="md:col-span-6 rounded-xl border border-white/10 bg-[#070709] px-3.5 py-2.5 text-xs text-white placeholder:text-zinc-500"
          />
          <button
            type="submit"
            className="md:col-span-2 inline-flex items-center justify-center gap-1.5 px-4 py-2.5 text-xs font-semibold rounded-xl bg-white text-black hover:bg-zinc-200 whitespace-nowrap"
          >
            <Plus className="w-3.5 h-3.5" />
            <span>Instalar</span>
          </button>
        </form>

        {state.customModules.length > 0 && (
          <div className="divide-y divide-white/[0.06] border-t border-white/[0.06] pt-2">
            {state.customModules.map((cm) => (
              <div key={cm.id} className="py-3 flex items-center justify-between gap-3">
                <div>
                  <p className="text-sm font-medium text-white">{cm.name}</p>
                  <p className="text-xs text-zinc-400">
                    {cm.description} · {cm.items.length} item(ns)
                  </p>
                </div>
                <div className="flex items-center gap-2">
                  <button
                    type="button"
                    onClick={() => onNavigate(`custom:${cm.id}`)}
                    className="px-3 py-1.5 text-xs rounded-lg border border-white/10 text-zinc-200 hover:text-white"
                  >
                    Abrir
                  </button>
                  <button
                    type="button"
                    onClick={() => store.deleteCustomModule(cm.id)}
                    aria-label={`Remover ${cm.name}`}
                    className="p-1.5 text-zinc-500 hover:text-rose-400"
                  >
                    <Trash2 className="w-3.5 h-3.5" />
                  </button>
                </div>
              </div>
            ))}
          </div>
        )}
      </section>

      {/* 3. App Identity (Goodbye NEXUS) & Agent Memory */}
      <form
        onSubmit={handleSaveIdentity}
        className="rounded-2xl border border-white/[0.08] bg-[#0D0E12] p-6 space-y-4"
      >
        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
          <div>
            <h2 className="font-display text-lg font-semibold text-white">
              Nome do App & Contexto do Agente IA
            </h2>
            <p className="text-xs text-zinc-400 mt-0.5">
              Personalize o nome da plataforma, o estilo do wordmark e o que a IA precisa saber sobre sua rotina
            </p>
          </div>
          <button
            type="button"
            onClick={() => onNavigate('brand')}
            className="inline-flex items-center gap-2 px-3.5 py-2 rounded-xl border border-white/15 bg-white/[0.04] hover:bg-white/[0.1] text-xs font-medium text-white transition-colors whitespace-nowrap shrink-0"
          >
            <Type className="w-3.5 h-3.5 text-zinc-300" />
            <span>Abrir Estúdio de Wordmarks</span>
          </button>
        </div>

        <div className="rounded-xl border border-white/[0.06] bg-[#070709] px-4 py-3 flex items-center justify-between gap-4">
          <span className="text-xs text-zinc-500">Prévia atual no topo</span>
          <KairoWordmark
            name={appNameDraft || state.appName}
            styleVariant={state.wordmarkStyle}
            height={18}
            className="text-white"
          />
        </div>

        <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
          <div>
            <label className="block text-xs text-zinc-400 mb-1.5">Nome do aplicativo</label>
            <input
              type="text"
              value={appNameDraft}
              onChange={(e) => setAppNameDraft(e.target.value)}
              className="w-full rounded-xl border border-white/10 bg-[#070709] px-3.5 py-2.5 text-sm font-display font-semibold text-white"
            />
          </div>
          <div className="md:col-span-2">
            <label className="block text-xs text-zinc-400 mb-1.5">
              Contexto pessoal enviado ao Agente IA
            </label>
            <textarea
              rows={3}
              value={profileDraft}
              onChange={(e) => setProfileDraft(e.target.value)}
              className="w-full rounded-xl border border-white/10 bg-[#070709] px-3.5 py-2.5 text-xs text-white leading-relaxed"
            />
          </div>
        </div>

        <div className="flex items-center justify-between gap-4">
          <span className="text-xs text-emerald-400">{savedNotice || ''}</span>
          <button
            type="submit"
            className="inline-flex items-center gap-1.5 px-4 py-2 text-xs font-semibold rounded-xl bg-white text-black hover:bg-zinc-200"
          >
            <Check className="w-3.5 h-3.5" />
            <span>Salvar contexto</span>
          </button>
        </div>
      </form>

      {/* 4. Backup JSON + Legacy Android Source Export */}
      <section className="rounded-2xl border border-white/[0.08] bg-[#0D0E12] p-6 flex flex-col md:flex-row md:items-center justify-between gap-4">
        <div className="space-y-1">
          <h2 className="font-display text-base font-semibold text-white">
            Backup JSON & Código Android Preservado
          </h2>
          <p className="text-xs text-zinc-400">
            Exporte seus dados a qualquer momento ou baixe o ZIP do projeto Kotlin original ({Object.keys(androidFiles).length} arquivos em /app).
          </p>
          {backupNotice && <p className="text-xs text-sky-300 pt-1">{backupNotice}</p>}
        </div>

        <div className="flex flex-wrap items-center gap-2.5 shrink-0">
          <button
            type="button"
            onClick={handleDownloadJsonBackup}
            className="inline-flex items-center gap-1.5 px-3.5 py-2 text-xs font-medium rounded-xl border border-white/15 text-white hover:bg-white/[0.08] whitespace-nowrap"
          >
            <Download className="w-3.5 h-3.5" />
            <span>Exportar JSON</span>
          </button>

          <label className="inline-flex items-center gap-1.5 px-3.5 py-2 text-xs font-medium rounded-xl border border-white/15 text-white hover:bg-white/[0.08] cursor-pointer whitespace-nowrap">
            <Upload className="w-3.5 h-3.5" />
            <span>Importar JSON</span>
            <input
              type="file"
              accept="application/json"
              className="hidden"
              onChange={(e) => {
                const f = e.target.files?.[0];
                if (f) handleImportJsonFile(f);
              }}
            />
          </label>

          {Object.keys(androidFiles).length > 0 && (
            <button
              type="button"
              onClick={handleExportAndroidZip}
              disabled={exportingAndroid}
              className="inline-flex items-center gap-1.5 px-3.5 py-2 text-xs font-medium rounded-xl border border-white/10 text-zinc-300 hover:text-white whitespace-nowrap"
            >
              <FolderCode className="w-3.5 h-3.5" />
              <span>{exportingAndroid ? 'Gerando...' : 'Baixar Kotlin (.zip)'}</span>
            </button>
          )}

          <button
            type="button"
            onClick={store.resetDemoData}
            className="inline-flex items-center gap-1.5 px-3 py-2 text-xs text-zinc-500 hover:text-rose-400 whitespace-nowrap"
          >
            <RotateCcw className="w-3.5 h-3.5" />
            <span>Resetar exemplo</span>
          </button>
        </div>
      </section>
    </div>
  );
}

export function CustomModuleView({
  module,
  store,
}: {
  module: CustomModule;
  store: KairoStore;
}) {
  const [title, setTitle] = useState('');
  const [meta, setMeta] = useState('');

  function handleAdd(e: React.FormEvent) {
    e.preventDefault();
    if (!title.trim()) return;
    store.addCustomModuleItem(module.id, title.trim(), meta.trim());
    setTitle('');
    setMeta('');
  }

  return (
    <div className="space-y-6 pb-24 lg:pb-10">
      <div className="rounded-2xl border border-white/[0.08] bg-[#0D0E12] p-6 space-y-4">
        <div>
          <h2 className="font-display text-2xl font-semibold text-white">{module.name}</h2>
          <p className="text-xs text-zinc-400 mt-1">{module.description}</p>
        </div>

        <form onSubmit={handleAdd} className="flex flex-col sm:flex-row gap-2.5">
          <input
            type="text"
            required
            value={title}
            onChange={(e) => setTitle(e.target.value)}
            placeholder="Novo registro neste módulo..."
            className="flex-1 rounded-xl border border-white/10 bg-[#070709] px-3.5 py-2.5 text-sm text-white placeholder:text-zinc-500"
          />
          <input
            type="text"
            value={meta}
            onChange={(e) => setMeta(e.target.value)}
            placeholder="Detalhe / nota (opcional)"
            className="sm:w-56 rounded-xl border border-white/10 bg-[#070709] px-3.5 py-2.5 text-xs text-white placeholder:text-zinc-500"
          />
          <button
            type="submit"
            className="inline-flex items-center justify-center gap-1.5 px-4 py-2.5 text-xs font-semibold rounded-xl bg-white text-black hover:bg-zinc-200 whitespace-nowrap"
          >
            <Plus className="w-3.5 h-3.5" />
            <span>Adicionar</span>
          </button>
        </form>
      </div>

      <div className="rounded-2xl border border-white/[0.08] bg-[#0D0E12] divide-y divide-white/[0.06]">
        {module.items.map((item) => (
          <button
            key={item.id}
            type="button"
            onClick={() => store.toggleCustomModuleItem(module.id, item.id)}
            className="w-full px-5 py-3.5 flex items-center justify-between gap-3 text-left hover:bg-white/[0.02]"
          >
            <div className="flex items-center gap-3 min-w-0">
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
                className={`text-sm truncate ${
                  item.done ? 'line-through text-zinc-500' : 'text-white'
                }`}
              >
                {item.title}
              </span>
            </div>
            {item.meta && <span className="text-xs text-zinc-500 shrink-0">{item.meta}</span>}
          </button>
        ))}
        {module.items.length === 0 && (
          <p className="p-8 text-center text-xs text-zinc-500">
            Nenhum item ainda. Adicione o primeiro registro acima.
          </p>
        )}
      </div>
    </div>
  );
}
