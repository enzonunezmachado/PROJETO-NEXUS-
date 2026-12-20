import { useCallback, useEffect, useRef, useState } from 'react';

interface BeforeInstallPromptEvent extends Event {
  prompt: () => Promise<void>;
  userChoice: Promise<{ outcome: 'accepted' | 'dismissed'; platform: string }>;
}

export function useOnlineStatus(): boolean {
  const [online, setOnline] = useState<boolean>(() =>
    typeof navigator !== 'undefined' ? navigator.onLine : true
  );

  useEffect(() => {
    const onOnline = () => setOnline(true);
    const onOffline = () => setOnline(false);
    window.addEventListener('online', onOnline);
    window.addEventListener('offline', onOffline);
    return () => {
      window.removeEventListener('online', onOnline);
      window.removeEventListener('offline', onOffline);
    };
  }, []);

  return online;
}

export function usePWAInstall() {
  const [deferredPrompt, setDeferredPrompt] = useState<BeforeInstallPromptEvent | null>(null);
  const [isInstalled, setIsInstalled] = useState<boolean>(() => {
    if (typeof window === 'undefined') return false;
    return (
      window.matchMedia('(display-mode: standalone)').matches ||
      (window.navigator as Navigator & { standalone?: boolean }).standalone === true
    );
  });

  const isIOS =
    typeof navigator !== 'undefined' &&
    /iPad|iPhone|iPod/.test(navigator.userAgent) &&
    !(window as unknown as { MSStream?: unknown }).MSStream;

  useEffect(() => {
    const handleBeforeInstall = (e: Event) => {
      e.preventDefault();
      setDeferredPrompt(e as BeforeInstallPromptEvent);
    };
    const handleInstalled = () => {
      setIsInstalled(true);
      setDeferredPrompt(null);
    };

    window.addEventListener('beforeinstallprompt', handleBeforeInstall);
    window.addEventListener('appinstalled', handleInstalled);
    return () => {
      window.removeEventListener('beforeinstallprompt', handleBeforeInstall);
      window.removeEventListener('appinstalled', handleInstalled);
    };
  }, []);

  const triggerInstall = useCallback(async () => {
    if (!deferredPrompt) return false;
    await deferredPrompt.prompt();
    const { outcome } = await deferredPrompt.userChoice;
    setDeferredPrompt(null);
    if (outcome === 'accepted') {
      setIsInstalled(true);
      return true;
    }
    return false;
  }, [deferredPrompt]);

  return {
    canPromptInstall: Boolean(deferredPrompt) && !isInstalled,
    isInstalled,
    isIOS,
    triggerInstall,
  };
}

/**
 * Integrates modal/drawer lifecycle with browser History API so Android's native Back gesture
 * closes the active overlay instead of minimizing or exiting the standalone PWA.
 */
export function useBackButtonOverlay(isOpen: boolean, onClose: () => void, overlayKey: string) {
  const pushedRef = useRef(false);
  const closedByPopRef = useRef(false);
  const onCloseRef = useRef(onClose);
  onCloseRef.current = onClose;

  useEffect(() => {
    if (!isOpen) return;

    pushedRef.current = true;
    closedByPopRef.current = false;
    try {
      window.history.pushState({ notyrOverlay: overlayKey }, '');
    } catch {
      pushedRef.current = false;
    }

    const handlePopState = () => {
      if (pushedRef.current) {
        pushedRef.current = false;
        closedByPopRef.current = true;
        onCloseRef.current();
      }
    };

    window.addEventListener('popstate', handlePopState);
    return () => {
      window.removeEventListener('popstate', handlePopState);
      if (pushedRef.current && !closedByPopRef.current) {
        pushedRef.current = false;
        try {
          if (window.history.state?.notyrOverlay === overlayKey) {
            window.history.back();
          }
        } catch {
          // ignore history restrictions inside sandboxed iframes
        }
      }
    };
  }, [isOpen, overlayKey]);
}

export interface SharedInboxPayload {
  text?: string;
  url?: string;
  title?: string;
  imageDataUrl?: string;
  imageMimeType?: string;
  fileName?: string;
}

const SHARE_CACHE_NAME = 'notyr-share-inbox-v1';

/**
 * Reads any pending Android Web Share Target payload stashed by /sw.js,
 * clears the temporary cache entry, and returns it to open the Agent composer.
 */
export async function consumePendingSharePayload(): Promise<SharedInboxPayload | null> {
  if (typeof caches === 'undefined') return null;
  try {
    const cache = await caches.open(SHARE_CACHE_NAME);
    const metaResp = await cache.match('/__share_meta');
    const fileResp = await cache.match('/__share_file');

    if (!metaResp && !fileResp) return null;

    const payload: SharedInboxPayload = {};
    if (metaResp) {
      const meta = (await metaResp.json()) as { title?: string; text?: string; url?: string };
      payload.title = meta.title;
      payload.text = meta.text;
      payload.url = meta.url;
    }

    if (fileResp) {
      const blob = await fileResp.blob();
      const reader = new FileReader();
      const dataUrl = await new Promise<string>((resolve, reject) => {
        reader.onload = () => resolve(String(reader.result || ''));
        reader.onerror = () => reject(new Error('Falha ao ler print compartilhado.'));
        reader.readAsDataURL(blob);
      });
      payload.imageDataUrl = dataUrl;
      payload.imageMimeType = blob.type || 'image/png';
      payload.fileName = fileResp.headers.get('X-Notyr-Filename') || 'shared-image';
    }

    await cache.delete('/__share_meta');
    await cache.delete('/__share_file');
    return payload;
  } catch {
    return null;
  }
}
