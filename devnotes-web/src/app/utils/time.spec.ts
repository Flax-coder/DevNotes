import { readingMinutes, timeAgo } from './time';

describe('timeAgo', () => {
  const now = new Date(2026, 11, 3, 15, 30); // 3 dicembre 2026, pomeriggio

  it('oggi, ieri e i giorni della settimana', () => {
    expect(timeAgo('2026-12-03', now)).toBe('oggi');
    expect(timeAgo('2026-12-02', now)).toBe('ieri');
    expect(timeAgo('2026-11-28', now)).toBe('5 giorni fa');
  });

  it('oltre la settimana mostra giorno e mese', () => {
    expect(timeAgo('2026-11-12', now)).toBe('12 nov');
  });

  it("aggiunge l'anno se non è quello corrente", () => {
    expect(timeAgo('2025-03-09', now)).toBe('9 mar 2025');
  });

  it('una data futura (orologi sfasati) vale come oggi', () => {
    expect(timeAgo('2026-12-04', now)).toBe('oggi');
  });

  it('valori mancanti o non validi danno una stringa vuota', () => {
    expect(timeAgo(null, now)).toBe('');
    expect(timeAgo('ieri', now)).toBe('');
  });
});

describe('readingMinutes', () => {
  it('almeno un minuto, anche per testi vuoti', () => {
    expect(readingMinutes('')).toBe(1);
    expect(readingMinutes(null)).toBe(1);
  });

  it('circa 200 parole al minuto', () => {
    expect(readingMinutes(Array(1000).fill('parola').join(' '))).toBe(5);
  });
});
