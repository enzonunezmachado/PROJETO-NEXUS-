import { useState } from 'react';
import { motion, AnimatePresence } from 'motion/react';
import { Plus, Trash2, X } from 'lucide-react';
import type { KairoStore } from '../store/useKairoStore';

interface QuoteLibraryModalProps {
  open: boolean;
  onClose: () => void;
  store: KairoStore;
}

export function QuoteLibraryModal({ open, onClose, store }: QuoteLibraryModalProps) {
  const [text, setText] = useState('');
  const [author, setAuthor] = useState('');

  function handleAdd(e: React.FormEvent) {
    e.preventDefault();
    if (!text.trim()) return;
    store.addQuote(text, author);
    setText('');
    setAuthor('');
  }

  return (
    <AnimatePresence>
      {open && (
        <motion.div
          initial={{ opacity: 0 }}
          animate={{ opacity: 1 }}
          exit={{ opacity: 0 }}
          className="fixed inset-0 z-50 flex items-center justify-center bg-black/75 backdrop-blur-sm p-4"
          onClick={onClose}
        >
          <motion.div
            initial={{ opacity: 0, scale: 0.96, y: 8 }}
            animate={{ opacity: 1, scale: 1, y: 0 }}
            exit={{ opacity: 0, scale: 0.96, y: 8 }}
            transition={{ type: 'spring', stiffness: 380, damping: 32 }}
            onClick={(e) => e.stopPropagation()}
            className="w-full max-w-lg rounded-2xl border border-white/10 bg-[#0D0E12] p-6 space-y-5"
          >
            <div className="flex items-center justify-between gap-4">
              <div>
                <h2 className="font-display text-lg font-semibold text-white">
                  Biblioteca de Frases
                </h2>
                <p className="text-xs text-zinc-400">
                  Acessível direto pelo cabeçalho da tela Hoje — sem duplicação nas configurações.
                </p>
              </div>
              <button
                type="button"
                onClick={onClose}
                aria-label="Fechar"
                className="p-2 rounded-lg text-zinc-400 hover:text-white hover:bg-white/[0.06]"
              >
                <X className="w-4 h-4" />
              </button>
            </div>

            <form onSubmit={handleAdd} className="space-y-3">
              <textarea
                value={text}
                onChange={(e) => setText(e.target.value)}
                rows={2}
                placeholder="Adicione uma frase que faz sentido para sua fase..."
                className="w-full rounded-xl border border-white/10 bg-[#070709] px-3.5 py-2.5 text-sm text-white placeholder:text-zinc-500 focus:outline-none focus:border-white/30"
              />
              <div className="flex items-center gap-2">
                <input
                  type="text"
                  value={author}
                  onChange={(e) => setAuthor(e.target.value)}
                  placeholder="Autoria (opcional)"
                  className="flex-1 rounded-xl border border-white/10 bg-[#070709] px-3.5 py-2 text-xs text-white placeholder:text-zinc-500 focus:outline-none focus:border-white/30"
                />
                <button
                  type="submit"
                  className="inline-flex items-center gap-1.5 px-4 py-2 text-xs font-semibold rounded-xl bg-white text-black hover:bg-zinc-200 whitespace-nowrap shrink-0"
                >
                  <Plus className="w-3.5 h-3.5" />
                  <span>Salvar frase</span>
                </button>
              </div>
            </form>

            <div className="max-h-64 overflow-y-auto divide-y divide-white/[0.06]">
              {store.state.quotes.map((q) => (
                <div key={q.id} className="py-3 flex items-start justify-between gap-3">
                  <div className="text-sm text-zinc-200 leading-relaxed">
                    <p>“{q.text}”</p>
                    {q.author && <p className="text-xs text-zinc-500 mt-1">{q.author}</p>}
                  </div>
                  {store.state.quotes.length > 1 && (
                    <button
                      type="button"
                      onClick={() => store.deleteQuote(q.id)}
                      aria-label="Remover frase"
                      className="p-1.5 text-zinc-500 hover:text-rose-400 transition-colors shrink-0"
                    >
                      <Trash2 className="w-3.5 h-3.5" />
                    </button>
                  )}
                </div>
              ))}
            </div>

            <div className="flex justify-between items-center pt-2 border-t border-white/[0.06]">
              <button
                type="button"
                onClick={store.cycleQuote}
                className="text-xs font-medium text-zinc-300 hover:text-white"
              >
                Trocar frase exibida agora
              </button>
              <button
                type="button"
                onClick={onClose}
                className="px-4 py-2 text-xs font-medium rounded-xl border border-white/10 text-zinc-300 hover:text-white"
              >
                Concluir
              </button>
            </div>
          </motion.div>
        </motion.div>
      )}
    </AnimatePresence>
  );
}
