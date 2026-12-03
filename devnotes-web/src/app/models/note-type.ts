/** Che cos'è una nota (come l'enum NoteType del backend), nell'ordine in cui si mostrano. */
export type NoteType = 'TIL' | 'BUG_FIX' | 'GUIDE' | 'PROJECT' | 'REFLECTION';

export const DEFAULT_NOTE_TYPE: NoteType = 'TIL';

export const NOTE_TYPES: readonly { type: NoteType; emoji: string; label: string; hint: string }[] = [
  { type: 'TIL', emoji: '💡', label: 'Ho imparato', hint: 'Un concetto, un comando o un trucco scoperto oggi' },
  { type: 'BUG_FIX', emoji: '🐛', label: 'Bug risolto', hint: 'Il problema, la causa e come l\'hai risolto' },
  { type: 'GUIDE', emoji: '📘', label: 'Guida', hint: 'Una spiegazione passo per passo, da riprendere in mano' },
  { type: 'PROJECT', emoji: '🛠️', label: 'Progetto', hint: 'Cosa hai costruito, come e cosa ti ha insegnato' },
  { type: 'REFLECTION', emoji: '💬', label: 'Riflessione', hint: 'Percorso, colloqui, carriera, bilanci' },
];

const BY_TYPE = new Map(NOTE_TYPES.map((t) => [t.type, t]));

/** Dati del tipo; un valore mancante o sconosciuto vale "Ho imparato". */
export function noteTypeInfo(type: NoteType | null | undefined) {
  return BY_TYPE.get(type ?? DEFAULT_NOTE_TYPE) ?? NOTE_TYPES[0];
}

/** Riepilogo per il profilo, es. "2 bug risolti" (solo i tipi usati, nell'ordine standard). */
export function noteTypeSummary(counts: Partial<Record<NoteType, number>> | null | undefined) {
  return NOTE_TYPES
    .map((t) => ({ ...t, count: counts?.[t.type] ?? 0 }))
    .filter((t) => t.count > 0);
}
