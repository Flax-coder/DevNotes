import { Marked, Renderer, Tokens } from 'marked';
import DOMPurify from 'dompurify';
import hljs from 'highlight.js/lib/core';

// Solo i linguaggi utili (con i loro alias: ts, js, html, sh, yml, py...): il bundle resta leggero.
import java from 'highlight.js/lib/languages/java';
import typescript from 'highlight.js/lib/languages/typescript';
import javascript from 'highlight.js/lib/languages/javascript';
import sql from 'highlight.js/lib/languages/sql';
import bash from 'highlight.js/lib/languages/bash';
import json from 'highlight.js/lib/languages/json';
import xml from 'highlight.js/lib/languages/xml';
import css from 'highlight.js/lib/languages/css';
import yaml from 'highlight.js/lib/languages/yaml';
import python from 'highlight.js/lib/languages/python';

hljs.registerLanguage('java', java);
hljs.registerLanguage('typescript', typescript);
hljs.registerLanguage('javascript', javascript);
hljs.registerLanguage('sql', sql);
hljs.registerLanguage('bash', bash);
hljs.registerLanguage('json', json);
hljs.registerLanguage('xml', xml);
hljs.registerLanguage('css', css);
hljs.registerLanguage('yaml', yaml);
hljs.registerLanguage('python', python);

/**
 * full  = articoli: tutto il Markdown (titoli, liste, tabelle, immagini, codice...).
 * basic = commenti: grassetto, corsivo, link, codice e liste; niente titoli, immagini, tabelle.
 */
export type MarkdownMode = 'full' | 'basic';

function escapeHtml(text: string): string {
  return text
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&#39;');
}

const renderer = new Renderer();

// SICUREZZA 1/3: l'HTML scritto a mano nel testo non viene interpretato, ma mostrato come testo.
renderer.html = ({ text }: Tokens.HTML | Tokens.Tag) => escapeHtml(text);

// Blocchi di codice colorati con highlight.js (se il linguaggio è tra quelli registrati).
renderer.code = ({ text, lang }: Tokens.Code) => {
  const language = (lang ?? '').trim().split(/\s+/)[0].toLowerCase();
  const known = language && hljs.getLanguage(language);
  const body = known ? hljs.highlight(text, { language, ignoreIllegals: true }).value : escapeHtml(text);
  const cls = known ? `hljs language-${escapeHtml(language)}` : 'hljs';
  return `<pre><code class="${cls}">${body}</code></pre>\n`;
};

// gfm: tabelle, ~~barrato~~, link automatici. breaks: un singolo "a capo" va davvero a capo.
const marked = new Marked({ gfm: true, breaks: true, renderer });

// SICUREZZA 3/3 (rifinitura): i link esterni si aprono in una nuova scheda, senza dare accesso alla pagina.
DOMPurify.addHook('afterSanitizeAttributes', (node) => {
  if (node.tagName === 'A' && /^https?:\/\//i.test(node.getAttribute('href') ?? '')) {
    node.setAttribute('target', '_blank');
    node.setAttribute('rel', 'noopener noreferrer nofollow');
  }
});

/** Tag ammessi nei commenti: il resto viene tolto (il testo che contengono resta). */
const BASIC_TAGS = ['p', 'br', 'strong', 'em', 'del', 'code', 'pre', 'span', 'a', 'ul', 'ol', 'li', 'blockquote'];

/**
 * Markdown -> HTML sicuro da inserire con [innerHTML].
 * SICUREZZA 2/3: DOMPurify toglie script, attributi on*, URL javascript: e simili;
 * Angular, con [innerHTML], fa un ulteriore controllo (nessun bypassSecurityTrust).
 */
export function renderMarkdown(source: string | null | undefined, mode: MarkdownMode = 'full'): string {
  if (!source) return '';

  const rawHtml = marked.parse(source, { async: false }) as string;

  return DOMPurify.sanitize(rawHtml, {
    FORBID_ATTR: ['style'], // niente stili inline: l'aspetto lo decide il sito
    ...(mode === 'basic' ? { ALLOWED_TAGS: BASIC_TAGS, ALLOWED_ATTR: ['href', 'class', 'target', 'rel'] } : {}),
  });
}
