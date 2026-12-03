/** Formati che il backend accetta per la foto profilo. */
export const AVATAR_TYPES = ['image/jpeg', 'image/png', 'image/webp'];

/** Limite sul file scelto dall'utente: dopo il ritaglio a 256×256 pesa pochi KB. */
export const AVATAR_MAX_INPUT_BYTES = 15 * 1024 * 1024;

/** Ingrandimento massimo rispetto alla foto che riempie appena il riquadro. */
export const MAX_ZOOM = 4;

export type ImageSize = { w: number; h: number };

/**
 * Inquadratura nel riquadro di ritaglio (quadrato di lato `view`, in px):
 * x, y = posizione dell'angolo in alto a sinistra della foto; zoom = 1 quando il lato corto
 * della foto riempie esattamente il riquadro.
 */
export type CropView = { x: number; y: number; zoom: number };

export type CropRect = { sx: number; sy: number; side: number };

/** Scala a cui la foto copre esattamente il riquadro (come object-fit: cover). */
export function coverScale(img: ImageSize, view: number): number {
  return view / Math.min(img.w, img.h);
}

/** Tiene lo zoom tra 1 e MAX_ZOOM e la foto sempre a coprire tutto il riquadro (niente bordi vuoti). */
export function clampView(v: CropView, img: ImageSize, view: number): CropView {
  const zoom = Math.min(MAX_ZOOM, Math.max(1, v.zoom));
  const s = coverScale(img, view) * zoom;
  const minX = view - img.w * s;
  const minY = view - img.h * s;
  return {
    zoom,
    x: Math.min(0, Math.max(minX, v.x)),
    y: Math.min(0, Math.max(minY, v.y)),
  };
}

/**
 * Inquadratura iniziale: foto intera sul lato corto, centrata in orizzontale.
 * Nelle foto verticali il viso di solito è in alto, quindi il riquadro parte più su del centro.
 */
export function initialView(img: ImageSize, view: number): CropView {
  const s = coverScale(img, view);
  const extraX = img.w * s - view;
  const extraY = img.h * s - view;
  return { zoom: 1, x: -extraX / 2, y: -extraY * 0.2 };
}

/** Cambia lo zoom tenendo fermo il punto (cx, cy) del riquadro: quello sotto il cursore o tra le dita. */
export function zoomAt(v: CropView, zoom: number, cx: number, cy: number, img: ImageSize, view: number): CropView {
  const base = coverScale(img, view);
  const s = base * v.zoom;
  const nextZoom = Math.min(MAX_ZOOM, Math.max(1, zoom));
  const s2 = base * nextZoom;
  // punto della foto (in pixel originali) che ora sta sotto (cx, cy)
  const px = (cx - v.x) / s;
  const py = (cy - v.y) / s;
  return clampView({ zoom: nextZoom, x: cx - px * s2, y: cy - py * s2 }, img, view);
}

/** Sposta la foto di (dx, dy) px del riquadro. */
export function panBy(v: CropView, dx: number, dy: number, img: ImageSize, view: number): CropView {
  return clampView({ ...v, x: v.x + dx, y: v.y + dy }, img, view);
}

/** La parte della foto originale (in pixel della foto) che si vede nel riquadro. */
export function cropRect(v: CropView, img: ImageSize, view: number): CropRect {
  const s = coverScale(img, view) * v.zoom;
  return { sx: -v.x / s, sy: -v.y / s, side: view / s };
}

/** Decodifica il file rispettando la rotazione salvata nell'EXIF (foto da telefono). */
export function loadBitmap(file: Blob): Promise<ImageBitmap> {
  return createImageBitmap(file, { imageOrientation: 'from-image' });
}

/**
 * Esporta la parte scelta a size×size. WebP (JPEG se il browser non sa codificare WebP):
 * la foto inviata è leggera e perde i metadati EXIF (posizione GPS compresa).
 */
export async function exportSquare(bitmap: ImageBitmap, rect: CropRect, size = 256): Promise<Blob> {
  const canvas = document.createElement('canvas');
  canvas.width = size;
  canvas.height = size;

  const ctx = canvas.getContext('2d');
  if (!ctx) throw new Error('Canvas non disponibile');
  ctx.imageSmoothingQuality = 'high';
  ctx.drawImage(bitmap, rect.sx, rect.sy, rect.side, rect.side, 0, 0, size, size);

  const webp = await toBlob(canvas, 'image/webp', 0.9);
  if (webp?.type === 'image/webp') return webp;

  const jpeg = await toBlob(canvas, 'image/jpeg', 0.9);
  if (!jpeg) throw new Error('Conversione non riuscita');
  return jpeg;
}

function toBlob(canvas: HTMLCanvasElement, type: string, quality: number): Promise<Blob | null> {
  return new Promise((resolve) => canvas.toBlob(resolve, type, quality));
}
