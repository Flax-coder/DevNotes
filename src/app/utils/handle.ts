/**
 * Regole dell'handle pubblico, le stesse del backend (Handles.java):
 * 3-30 caratteri, solo a-z 0-9 _, inizia con una lettera.
 */
export const HANDLE_PATTERN = /^[a-z][a-z0-9_]{2,29}$/;

export const HANDLE_RULES =
  '3-30 caratteri: lettere minuscole, numeri e _, iniziando con una lettera.';

/** Proposta di handle dal nome: "Niccolò Rossi" -> "niccolo_rossi" (l'unicità la verifica il server). */
export function suggestHandle(displayName: string): string {
  const slug = (displayName ?? '')
    .normalize('NFD')
    .replace(/\p{M}/gu, '') // toglie gli accenti
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, '_')
    .replace(/^_+|_+$/g, '')
    .slice(0, 30)
    .replace(/_+$/g, '');

  return HANDLE_PATTERN.test(slug) ? slug : '';
}
