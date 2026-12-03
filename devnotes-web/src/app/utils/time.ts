const MONTHS = ['gen', 'feb', 'mar', 'apr', 'mag', 'giu', 'lug', 'ago', 'set', 'ott', 'nov', 'dic'];

/** "2026-12-03" -> Date a mezzanotte locale (new Date("2026-12-03") sarebbe UTC e potrebbe slittare di un giorno). */
function parseDay(value: string): Date | null {
  const m = /^(\d{4})-(\d{2})-(\d{2})/.exec(value);
  if (!m) return null;
  return new Date(Number(m[1]), Number(m[2]) - 1, Number(m[3]));
}

/**
 * Data di pubblicazione in forma relativa: "oggi", "ieri", "3 giorni fa",
 * oltre la settimana "12 nov" (con l'anno se diverso da quello corrente).
 * Le date degli articoli sono giorni (yyyy-MM-dd), senza ora: niente "5 minuti fa".
 */
export function timeAgo(value: string | null | undefined, now: Date = new Date()): string {
  if (!value) return '';
  const day = parseDay(value);
  if (!day) return '';

  const today = new Date(now.getFullYear(), now.getMonth(), now.getDate());
  const days = Math.round((today.getTime() - day.getTime()) / 86_400_000);

  if (days <= 0) return 'oggi';
  if (days === 1) return 'ieri';
  if (days < 7) return `${days} giorni fa`;

  const label = `${day.getDate()} ${MONTHS[day.getMonth()]}`;
  return day.getFullYear() === now.getFullYear() ? label : `${label} ${day.getFullYear()}`;
}

/** Minuti di lettura stimati (circa 200 parole al minuto, minimo 1). Il Markdown conta come testo. */
export function readingMinutes(body: string | null | undefined): number {
  const words = (body ?? '').trim().split(/\s+/).filter(Boolean).length;
  return Math.max(1, Math.round(words / 200));
}

/** "marzo 2026": mese e anno in italiano (es. "Su DevNotes da marzo 2026"). */
export function monthYear(value: string | null | undefined): string {
  if (!value) return '';
  const d = new Date(value);
  if (Number.isNaN(d.getTime())) return '';
  return d.toLocaleDateString('it-IT', { month: 'long', year: 'numeric' });
}
