import { describe, expect, it } from 'vitest';
import { isOwnImage, renderMarkdown } from './markdown';

/** Il risultato inserito in un elemento, per controllarlo come farebbe il browser. */
function dom(html: string): HTMLElement {
  const div = document.createElement('div');
  div.innerHTML = html;
  return div;
}

describe('renderMarkdown', () => {
  describe('formattazione', () => {
    it('converte il Markdown di base', () => {
      const el = dom(renderMarkdown('# Titolo\n\n**grassetto** e *corsivo*'));
      expect(el.querySelector('h1')?.textContent).toBe('Titolo');
      expect(el.querySelector('strong')?.textContent).toBe('grassetto');
      expect(el.querySelector('em')?.textContent).toBe('corsivo');
    });

    it('un singolo a capo diventa <br>', () => {
      expect(dom(renderMarkdown('riga uno\nriga due')).querySelector('br')).not.toBeNull();
    });

    it('colora i blocchi di codice di un linguaggio noto', () => {
      const el = dom(renderMarkdown('```java\npublic class A {}\n```'));
      const code = el.querySelector('pre code');
      expect(code?.classList.contains('language-java')).toBe(true);
      expect(code?.querySelector('.hljs-keyword')?.textContent).toBe('public');
    });

    it('il codice di un linguaggio sconosciuto resta testo semplice', () => {
      const el = dom(renderMarkdown('```brainfuck\n<script>\n```'));
      expect(el.querySelector('pre code')?.textContent).toContain('<script>');
      expect(el.querySelector('script')).toBeNull();
    });

    it('i link esterni si aprono in una nuova scheda in sicurezza', () => {
      const a = dom(renderMarkdown('[sito](https://example.com)')).querySelector('a')!;
      expect(a.getAttribute('target')).toBe('_blank');
      expect(a.getAttribute('rel')).toContain('noopener');
    });
  });

  describe('sicurezza (XSS)', () => {
    it('l\'HTML scritto nel testo viene mostrato, non eseguito', () => {
      const el = dom(renderMarkdown('<script>alert(1)</script>'));
      expect(el.querySelector('script')).toBeNull();
      expect(el.textContent).toContain('<script>alert(1)</script>');
    });

    it('niente attributi on* (es. onerror)', () => {
      const el = dom(renderMarkdown('<img src=x onerror="alert(1)">'));
      expect(el.querySelector('[onerror]')).toBeNull();
    });

    it('niente link javascript:', () => {
      const el = dom(renderMarkdown('[clicca](javascript:alert(1))'));
      const href = el.querySelector('a')?.getAttribute('href') ?? '';
      expect(href.toLowerCase()).not.toContain('javascript:');
    });

    it('niente immagini con URL javascript:', () => {
      const el = dom(renderMarkdown('![x](javascript:alert(1))'));
      expect((el.querySelector('img')?.getAttribute('src') ?? '').toLowerCase()).not.toContain('javascript:');
    });

    it('niente iframe, anche dentro un link', () => {
      const el = dom(renderMarkdown('[<iframe src="https://evil.example"></iframe>](https://ok.example)'));
      expect(el.querySelector('iframe')).toBeNull();
    });

    it('niente stili inline (l\'HTML scritto resta testo visibile, non diventa un elemento)', () => {
      const el = dom(renderMarkdown('<div style="position:fixed">x</div>'));
      expect(el.querySelector('[style]')).toBeNull();
      expect(el.textContent).toContain('<div style="position:fixed">');
    });
  });

  describe('immagini', () => {
    it('quelle caricate su DevNotes si vedono', () => {
      const src = 'http://localhost:9000/media/articles/a.png';   // mediaBaseUrl di sviluppo
      const el = dom(renderMarkdown(`![schema](${src})`));
      expect(el.querySelector('img')?.getAttribute('src')).toBe(src);
      expect(el.querySelector('img')?.getAttribute('alt')).toBe('schema');
    });

    it('quelle di altri siti diventano un link (nessuna richiesta a server esterni)', () => {
      const el = dom(renderMarkdown('![logo](https://altrosito.example/logo.png)'));
      expect(el.querySelector('img')).toBeNull();
      const a = el.querySelector('a');
      expect(a?.getAttribute('href')).toBe('https://altrosito.example/logo.png');
      expect(a?.textContent).toContain('logo (immagine esterna)');
      expect(a?.getAttribute('target')).toBe('_blank');
    });

    it('riconosce le immagini proprie anche con /media relativo (produzione)', () => {
      expect(isOwnImage('/media/articles/a.png', '/media')).toBe(true);
      expect(isOwnImage('/media/../api/x', '/media')).toBe(false);
      expect(isOwnImage('https://altrosito.example/media/a.png', '/media')).toBe(false);
      expect(isOwnImage('//altrosito.example/media/a.png', '/media')).toBe(false);
    });
  });

  describe('modalità commenti (basic)', () => {
    it('niente titoli e immagini, ma il testo resta', () => {
      const el = dom(renderMarkdown('# Titolo\n\n![img](https://example.com/a.png)', 'basic'));
      expect(el.querySelector('h1')).toBeNull();
      expect(el.querySelector('img')).toBeNull();
      expect(el.textContent).toContain('Titolo');
    });

    it('codice e link sì', () => {
      const el = dom(renderMarkdown('`codice` e [link](https://example.com)\n\n```ts\nconst a = 1;\n```', 'basic'));
      expect(el.querySelector('code')).not.toBeNull();
      expect(el.querySelector('a')?.getAttribute('href')).toBe('https://example.com');
      expect(el.querySelector('pre code .hljs-keyword')).not.toBeNull();
    });
  });

  it('testo vuoto o assente: stringa vuota', () => {
    expect(renderMarkdown('')).toBe('');
    expect(renderMarkdown(null)).toBe('');
  });
});
