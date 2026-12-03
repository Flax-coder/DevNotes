
import { REACTIONS, ReactionCount, reactionEmoji, reactionLabel, toggleReaction } from './reaction';

const base: ReactionCount[] = [
  { type: 'HEART', count: 2, reacted: true },
  { type: 'FIRE', count: 0, reacted: false },
];

describe('reazioni', () => {
  it('stesso ordine e tipi del backend', () => {
    expect(REACTIONS.map((r) => r.type)).toEqual(['HEART', 'FIRE', 'MIND_BLOWN', 'RAISED_HANDS', 'LIGHTBULB']);
  });

  it('emoji ed etichette', () => {
    expect(reactionEmoji('FIRE')).toBe('🔥');
    expect(reactionLabel('LIGHTBULB')).toBe('Utile');
  });

  it('un clic aggiunge la tua reazione e incrementa', () => {
    const next = toggleReaction(base, 'FIRE');
    expect(next[1]).toEqual({ type: 'FIRE', count: 1, reacted: true });
    expect(next[0]).toBe(base[0]);
  });

  it('un clic su una reazione già tua la toglie', () => {
    expect(toggleReaction(base, 'HEART')[0]).toEqual({ type: 'HEART', count: 1, reacted: false });
  });

  it('il contatore non scende mai sotto zero', () => {
    const odd: ReactionCount[] = [{ type: 'HEART', count: 0, reacted: true }];
    expect(toggleReaction(odd, 'HEART')[0].count).toBe(0);
  });

  it('non modifica la lista originale', () => {
    toggleReaction(base, 'FIRE');
    expect(base[1].count).toBe(0);
  });
});
