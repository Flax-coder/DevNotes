/** Un'emoji del selettore, con le parole (in italiano) con cui la si trova cercando. */
export type EmojiItem = { char: string; name: string; keywords?: string };
export type EmojiGroup = { id: string; label: string; icon: string; items: EmojiItem[] };

/**
 * Set curato per una community di developer: poche emoji, scelte e facili da trovare,
 * invece delle migliaia di una libreria completa.
 */
export const EMOJI_GROUPS: EmojiGroup[] = [
  {
    id: 'faces', label: 'Facce', icon: '😀',
    items: [
      { char: '😀', name: 'sorriso', keywords: 'felice contento' },
      { char: '😄', name: 'risata', keywords: 'felice' },
      { char: '😂', name: 'lacrime dal ridere', keywords: 'ridere lol' },
      { char: '🙂', name: 'sorriso leggero' },
      { char: '😉', name: 'occhiolino' },
      { char: '😊', name: 'sorriso timido', keywords: 'contento' },
      { char: '😍', name: 'innamorato', keywords: 'amore cuori' },
      { char: '🤩', name: 'stelle negli occhi', keywords: 'wow entusiasta' },
      { char: '😎', name: 'occhiali da sole', keywords: 'cool figo' },
      { char: '🤓', name: 'nerd', keywords: 'secchione occhiali' },
      { char: '🤔', name: 'pensieroso', keywords: 'dubbio hmm' },
      { char: '🧐', name: 'monocolo', keywords: 'analisi indagare' },
      { char: '😅', name: 'sudore', keywords: 'imbarazzo phew' },
      { char: '🙃', name: 'sottosopra', keywords: 'ironia' },
      { char: '😴', name: 'sonno', keywords: 'stanco dormire' },
      { char: '😢', name: 'triste', keywords: 'lacrima piangere' },
      { char: '😭', name: 'pianto', keywords: 'disperato' },
      { char: '😤', name: 'sbuffo', keywords: 'frustrato' },
      { char: '😡', name: 'arrabbiato', keywords: 'rabbia' },
      { char: '🤯', name: 'testa che esplode', keywords: 'mind blown wow' },
      { char: '😱', name: 'urlo', keywords: 'paura shock' },
      { char: '🥳', name: 'festa', keywords: 'festeggiare' },
      { char: '😇', name: 'angioletto', keywords: 'innocente' },
      { char: '🫡', name: 'saluto', keywords: 'rispetto agli ordini' },
    ],
  },
  {
    id: 'hands', label: 'Gesti', icon: '👍',
    items: [
      { char: '👍', name: 'pollice su', keywords: 'ok bene si' },
      { char: '👎', name: 'pollice giù', keywords: 'no male' },
      { char: '👏', name: 'applauso', keywords: 'bravo complimenti' },
      { char: '🙌', name: 'mani alzate', keywords: 'evviva grande' },
      { char: '🙏', name: 'mani giunte', keywords: 'grazie per favore' },
      { char: '💪', name: 'muscolo', keywords: 'forza forte' },
      { char: '🤝', name: 'stretta di mano', keywords: 'accordo collaborazione' },
      { char: '👋', name: 'saluto con la mano', keywords: 'ciao' },
      { char: '✌️', name: 'vittoria', keywords: 'pace' },
      { char: '🤞', name: 'dita incrociate', keywords: 'speriamo fortuna' },
      { char: '👀', name: 'occhi', keywords: 'guardare vedere' },
      { char: '🫶', name: 'cuore con le mani', keywords: 'amore grazie' },
    ],
  },
  {
    id: 'dev', label: 'Dev', icon: '💻',
    items: [
      { char: '💻', name: 'laptop', keywords: 'computer pc codice' },
      { char: '🖥️', name: 'monitor', keywords: 'computer desktop' },
      { char: '⌨️', name: 'tastiera', keywords: 'scrivere' },
      { char: '🐛', name: 'bug', keywords: 'errore insetto' },
      { char: '🚀', name: 'razzo', keywords: 'deploy lancio veloce' },
      { char: '🔥', name: 'fuoco', keywords: 'hot top' },
      { char: '⚡', name: 'fulmine', keywords: 'veloce performance' },
      { char: '🧠', name: 'cervello', keywords: 'idea imparare' },
      { char: '💡', name: 'lampadina', keywords: 'idea suggerimento tip' },
      { char: '🛠️', name: 'attrezzi', keywords: 'strumenti tool fix' },
      { char: '🔧', name: 'chiave inglese', keywords: 'configurazione fix' },
      { char: '⚙️', name: 'ingranaggio', keywords: 'impostazioni config' },
      { char: '📦', name: 'pacchetto', keywords: 'package npm maven release' },
      { char: '🧪', name: 'provetta', keywords: 'test esperimento' },
      { char: '🔒', name: 'lucchetto', keywords: 'sicurezza security' },
      { char: '🔑', name: 'chiave', keywords: 'password segreto auth' },
      { char: '🗄️', name: 'archivio', keywords: 'database db' },
      { char: '☁️', name: 'nuvola', keywords: 'cloud' },
      { char: '🐳', name: 'balena', keywords: 'docker' },
      { char: '☕', name: 'caffè', keywords: 'java pausa' },
      { char: '📚', name: 'libri', keywords: 'studiare documentazione' },
      { char: '📝', name: 'nota', keywords: 'appunti scrivere' },
      { char: '🎯', name: 'bersaglio', keywords: 'obiettivo goal' },
      { char: '🧩', name: 'puzzle', keywords: 'problema soluzione' },
      { char: '🌐', name: 'globo', keywords: 'web internet' },
      { char: '📱', name: 'smartphone', keywords: 'mobile app' },
      { char: '🤖', name: 'robot', keywords: 'ai bot automazione' },
      { char: '🔍', name: 'lente', keywords: 'cercare debug' },
    ],
  },
  {
    id: 'symbols', label: 'Simboli', icon: '✅',
    items: [
      { char: '✅', name: 'fatto', keywords: 'ok check completato' },
      { char: '❌', name: 'croce', keywords: 'no errore sbagliato' },
      { char: '⚠️', name: 'attenzione', keywords: 'warning avviso' },
      { char: '❓', name: 'domanda', keywords: 'punto interrogativo' },
      { char: '❗', name: 'esclamazione', keywords: 'importante' },
      { char: '💯', name: 'cento', keywords: 'perfetto' },
      { char: '⭐', name: 'stella', keywords: 'preferito' },
      { char: '✨', name: 'scintille', keywords: 'nuovo magia' },
      { char: '🎉', name: 'coriandoli', keywords: 'festa congratulazioni' },
      { char: '🏆', name: 'trofeo', keywords: 'vittoria premio' },
      { char: '❤️', name: 'cuore', keywords: 'amore like' },
      { char: '💚', name: 'cuore verde' },
      { char: '📌', name: 'puntina', keywords: 'importante fissato' },
      { char: '🔗', name: 'link', keywords: 'collegamento' },
      { char: '⏱️', name: 'cronometro', keywords: 'tempo veloce' },
      { char: '🆕', name: 'nuovo', keywords: 'new' },
      { char: '➡️', name: 'freccia destra' },
      { char: '👉', name: 'indice a destra', keywords: 'guarda qui' },
    ],
  },
];

const ALL: EmojiItem[] = EMOJI_GROUPS.flatMap((g) => g.items);

/** Cerca per nome o parola chiave, ignorando maiuscole e accenti. */
export function searchEmoji(query: string): EmojiItem[] {
  const q = normalize(query);
  if (!q) return [];
  return ALL.filter((e) => normalize(`${e.name} ${e.keywords ?? ''}`).includes(q));
}

export function findEmoji(char: string): EmojiItem | undefined {
  return ALL.find((e) => e.char === char);
}

function normalize(s: string): string {
  return s.trim().toLowerCase().normalize('NFD').replace(/[̀-ͯ]/g, '');
}

/**
 * Inserisce il testo dove si trova il cursore (sostituendo l'eventuale selezione) e
 * avvisa Angular con un evento "input": così si aggiornano ngModel, i reactive form
 * e i componenti che ascoltano (input), come l'editor Markdown.
 */
export function insertAtCursor(el: HTMLInputElement | HTMLTextAreaElement, text: string): void {
  const start = el.selectionStart ?? el.value.length;
  const end = el.selectionEnd ?? start;
  el.setRangeText(text, start, end, 'end');
  el.dispatchEvent(new Event('input', { bubbles: true }));
  el.focus();
}
