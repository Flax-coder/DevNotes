import { NOTE_TYPES, noteTypeInfo, noteTypeSummary } from './note-type';

describe('tipi di nota', () => {
  it('stesso ordine e codici del backend', () => {
    expect(NOTE_TYPES.map((t) => t.type)).toEqual(['TIL', 'BUG_FIX', 'GUIDE', 'PROJECT', 'REFLECTION']);
  });

  it('un tipo mancante o sconosciuto vale "Ho imparato"', () => {
    expect(noteTypeInfo(undefined).label).toBe('Ho imparato');
    expect(noteTypeInfo('PIPPO' as never).type).toBe('TIL');
    expect(noteTypeInfo('BUG_FIX').emoji).toBe('🐛');
  });

  it('il riepilogo tiene solo i tipi usati, in ordine standard', () => {
    const s = noteTypeSummary({ REFLECTION: 1, BUG_FIX: 2, GUIDE: 0 });
    expect(s.map((t) => [t.type, t.count])).toEqual([['BUG_FIX', 2], ['REFLECTION', 1]]);
    expect(noteTypeSummary(null)).toEqual([]);
  });
});
