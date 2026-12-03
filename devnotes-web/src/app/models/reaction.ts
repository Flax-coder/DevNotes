/** Reazioni possibili (come l'enum ReactionType del backend), nell'ordine in cui si mostrano. */
export type ReactionType = 'HEART' | 'FIRE' | 'MIND_BLOWN' | 'RAISED_HANDS' | 'LIGHTBULB';

/** Una reazione di un articolo: quante volte è stata data e se l'hai data tu (false per i visitatori). */
export type ReactionCount = { type: ReactionType; count: number; reacted: boolean };

export const REACTIONS: readonly { type: ReactionType; emoji: string; label: string }[] = [
  { type: 'HEART', emoji: '❤️', label: 'Mi piace' },
  { type: 'FIRE', emoji: '🔥', label: 'Top' },
  { type: 'MIND_BLOWN', emoji: '🤯', label: 'Illuminante' },
  { type: 'RAISED_HANDS', emoji: '🙌', label: 'Grazie' },
  { type: 'LIGHTBULB', emoji: '💡', label: 'Utile' },
];

const BY_TYPE = new Map(REACTIONS.map((r) => [r.type, r]));

export function reactionEmoji(type: ReactionType): string {
  return BY_TYPE.get(type)?.emoji ?? '';
}

export function reactionLabel(type: ReactionType): string {
  return BY_TYPE.get(type)?.label ?? type;
}

/**
 * Applica subito un clic (prima della risposta del server): aggiunge o toglie la tua reazione
 * e aggiorna il contatore. Se la tua reazione c'è già la toglie, altrimenti la aggiunge.
 */
export function toggleReaction(list: ReactionCount[], type: ReactionType): ReactionCount[] {
  return list.map((r) =>
    r.type !== type
      ? r
      : { ...r, reacted: !r.reacted, count: Math.max(0, r.count + (r.reacted ? -1 : 1)) },
  );
}
