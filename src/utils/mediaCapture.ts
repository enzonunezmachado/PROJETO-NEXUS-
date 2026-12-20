export interface CompressedImageResult {
  dataUrl: string;
  mimeType: string;
  sizeKb: number;
  width: number;
  height: number;
}

/**
 * Resizes and compresses a user photo or screenshot on the client (max 1400px longest side,
 * JPEG/WebP) so 5–10 MB phone photos drop to ~200–350 KB before hitting the backend while
 * keeping receipts, PIX proofs, and Teams text crisp and readable.
 */
export async function compressImageFile(
  file: Blob,
  maxDimension = 1400,
  quality = 0.82
): Promise<CompressedImageResult> {
  const objectUrl = URL.createObjectURL(file);
  try {
    const img = await new Promise<HTMLImageElement>((resolve, reject) => {
      const el = new Image();
      el.onload = () => resolve(el);
      el.onerror = () => reject(new Error('Não foi possível ler a imagem selecionada.'));
      el.src = objectUrl;
    });

    const naturalW = img.naturalWidth || img.width || 1;
    const naturalH = img.naturalHeight || img.height || 1;
    const scale = Math.min(1, maxDimension / Math.max(naturalW, naturalH));
    const targetW = Math.max(1, Math.round(naturalW * scale));
    const targetH = Math.max(1, Math.round(naturalH * scale));

    const canvas = document.createElement('canvas');
    canvas.width = targetW;
    canvas.height = targetH;
    const ctx = canvas.getContext('2d');
    if (!ctx) {
      throw new Error('Contexto gráfico indisponível para compressão.');
    }
    ctx.imageSmoothingEnabled = true;
    ctx.imageSmoothingQuality = 'high';
    ctx.drawImage(img, 0, 0, targetW, targetH);

    // Prefer WebP on Chrome/Android, fall back cleanly to JPEG
    let mimeType = 'image/webp';
    let dataUrl = canvas.toDataURL('image/webp', quality);
    if (!dataUrl.startsWith('data:image/webp')) {
      mimeType = 'image/jpeg';
      dataUrl = canvas.toDataURL('image/jpeg', quality);
    }

    // If still larger than ~480 KB, step quality down slightly
    let byteEstimate = Math.round((dataUrl.length * 3) / 4);
    if (byteEstimate > 480 * 1024) {
      dataUrl = canvas.toDataURL(mimeType, 0.72);
      byteEstimate = Math.round((dataUrl.length * 3) / 4);
    }

    return {
      dataUrl,
      mimeType,
      sizeKb: Math.max(1, Math.round(byteEstimate / 1024)),
      width: targetW,
      height: targetH,
    };
  } finally {
    URL.revokeObjectURL(objectUrl);
  }
}

export function pickPreferredAudioMime(): string {
  if (typeof MediaRecorder === 'undefined') return 'audio/webm';
  const candidates = [
    'audio/webm;codecs=opus',
    'audio/webm',
    'audio/ogg;codecs=opus',
    'audio/mp4',
  ];
  for (const mime of candidates) {
    if (typeof MediaRecorder.isTypeSupported === 'function' && MediaRecorder.isTypeSupported(mime)) {
      return mime;
    }
  }
  return 'audio/webm';
}

export function blobToDataUrl(blob: Blob): Promise<string> {
  return new Promise((resolve, reject) => {
    const reader = new FileReader();
    reader.onload = () => resolve(String(reader.result || ''));
    reader.onerror = () => reject(new Error('Falha ao ler arquivo de mídia.'));
    reader.readAsDataURL(blob);
  });
}
