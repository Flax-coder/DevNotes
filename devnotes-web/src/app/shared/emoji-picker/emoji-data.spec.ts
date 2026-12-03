import { insertAtCursor, searchEmoji } from './emoji-data';

describe('searchEmoji', () => {
  it('trova per nome e per parola chiave', () => {
    expect(searchEmoji('razzo').map((e) => e.char)).toContain('🚀');
    expect(searchEmoji('deploy').map((e) => e.char)).toContain('🚀');
  });

  it('ignora maiuscole e accenti', () => {
    expect(searchEmoji('CAFFE').map((e) => e.char)).toContain('☕');
  });

  it('ricerca vuota: nessun risultato', () => {
    expect(searchEmoji('  ')).toEqual([]);
  });
});

describe('insertAtCursor', () => {
  it('inserisce nella posizione del cursore e avvisa con un evento input', () => {
    const ta = document.createElement('textarea');
    ta.value = 'ciao mondo';
    ta.setSelectionRange(4, 4);
    let inputs = 0;
    ta.addEventListener('input', () => inputs++);

    insertAtCursor(ta, ' 👋');

    expect(ta.value).toBe('ciao 👋 mondo');
    expect(ta.selectionStart).toBe(4 + ' 👋'.length);
    expect(inputs).toBe(1);
  });

  it('sostituisce il testo selezionato', () => {
    const input = document.createElement('input');
    input.value = 'fatto: no';
    input.setSelectionRange(7, 9);

    insertAtCursor(input, '✅');

    expect(input.value).toBe('fatto: ✅');
  });
});
