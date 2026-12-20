import { Component, type ErrorInfo, type ReactNode } from 'react';
import { RefreshCw, ShieldAlert } from 'lucide-react';
import type { FirestoreErrorInfo } from '../firebase';

interface Props {
  children: ReactNode;
}

interface State {
  hasError: boolean;
  errorMessage: string;
  operationInfo: string | null;
}

export class FirebaseErrorBoundary extends Component<Props, State> {
  state: State = {
    hasError: false,
    errorMessage: '',
    operationInfo: null,
  };

  static getDerivedStateFromError(error: Error): State {
    let errorMessage = error.message || 'Ocorreu um erro inesperado ao sincronizar seus dados.';
    let operationInfo: string | null = null;

    try {
      const parsed = JSON.parse(error.message) as Partial<FirestoreErrorInfo>;
      if (parsed && parsed.operationType) {
        if (parsed.error?.toLowerCase().includes('permission')) {
          errorMessage =
            'Permissão negada ao acessar o banco na nuvem. Verifique se você está conectado com sua conta Google verificada.';
        } else if (parsed.error?.toLowerCase().includes('offline')) {
          errorMessage = 'Sem conexão com o servidor da nuvem. Verifique sua internet e tente novamente.';
        } else {
          errorMessage = parsed.error || errorMessage;
        }
        operationInfo = `${parsed.operationType.toUpperCase()} · ${parsed.path || 'firestore'}`;
      }
    } catch {
      // Not a structured FirestoreErrorInfo JSON payload
    }

    return {
      hasError: true,
      errorMessage,
      operationInfo,
    };
  }

  componentDidCatch(error: Error, info: ErrorInfo) {
    console.error('KAIRO ErrorBoundary caught:', error, info.componentStack);
  }

  handleReload = () => {
    this.setState({ hasError: false, errorMessage: '', operationInfo: null });
    window.location.reload();
  };

  render() {
    if (this.state.hasError) {
      return (
        <div className="min-h-screen bg-[#050506] text-[#F4F4F6] flex items-center justify-center p-6">
          <div className="max-w-md w-full rounded-2xl border border-white/12 bg-[#0D0E12] p-6 space-y-4 shadow-2xl">
            <div className="w-10 h-10 rounded-full bg-rose-500/15 border border-rose-500/30 flex items-center justify-center text-rose-400">
              <ShieldAlert className="w-5 h-5" />
            </div>
            <div className="space-y-1.5">
              <h1 className="font-display text-lg font-semibold text-white">
                Falha na sincronização na nuvem
              </h1>
              <p className="text-xs text-zinc-300 leading-relaxed">{this.state.errorMessage}</p>
              {this.state.operationInfo && (
                <p className="text-[11px] font-mono text-zinc-500 pt-1">
                  {this.state.operationInfo}
                </p>
              )}
            </div>
            <button
              type="button"
              onClick={this.handleReload}
              className="w-full inline-flex items-center justify-center gap-2 px-4 py-2.5 rounded-xl bg-white text-black text-xs font-semibold hover:bg-zinc-200 transition-colors"
            >
              <RefreshCw className="w-3.5 h-3.5" />
              <span>Recarregar aplicativo</span>
            </button>
          </div>
        </div>
      );
    }

    return this.props.children;
  }
}
