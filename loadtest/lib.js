// Funzioni comuni agli script k6: indirizzi, IP simulati, login dei bot, testi finti.
import http from 'k6/http';
import { check, fail } from 'k6';
import encoding from 'k6/encoding';

export const BASE = __ENV.BASE_URL || 'http://frontend';
export const BOTS = parseInt(__ENV.BOTS || '100', 10);

// Password dei bot: generata a caso da loadtest.sh, mai nel repository.
const BOT_PASSWORD = (() => {
  try { return open('/scripts/.bot-password').trim(); } catch (e) { return ''; }
})();

export function botEmail(n) { return `bot${pad(n)}@loadtest.invalid`; }
export function botHandle(n) { return `bot_${pad(n)}`; }
function pad(n) { return String(n).padStart(3, '0'); }

/**
 * IP simulato per l'utente virtuale `id`: ognuno sembra un visitatore diverso, come nella realtà.
 * 198.18.0.0/15 è la rete riservata ai test di prestazioni (RFC 2544): non è di nessuno.
 * nginx accetta X-Forwarded-For solo dalla rete interna di Docker, dove gira k6.
 */
export function ipFor(id) {
  return `198.18.${Math.floor(id / 250) % 250}.${(id % 250) + 1}`;
}

export function headers(ip, token, extra) {
  const h = Object.assign({ 'X-Forwarded-For': ip }, extra || {});
  if (token) h.Authorization = `Bearer ${token}`;
  return h;
}

export function login(n, ip) {
  if (!BOT_PASSWORD) fail('manca loadtest/.bot-password: esegui prima ./loadtest/loadtest.sh seed');
  const res = http.post(`${BASE}/api/auth/login`,
    JSON.stringify({ email: botEmail(n), password: BOT_PASSWORD }),
    { headers: headers(ip, null, { 'Content-Type': 'application/json' }), tags: { name: 'POST /api/auth/login' } });
  if (!check(res, { 'login 200': (r) => r.status === 200 })) return null;
  return res.json('token');
}

// ---------------------------------------------------------------- casualità

export function rnd(n) { return Math.floor(Math.random() * n); }
export function pick(arr) { return arr[rnd(arr.length)]; }
export function chance(p) { return Math.random() < p; }
/** Pausa da "persona che legge": tra min e max secondi. */
export function think(min, max) { return min + Math.random() * (max - min); }

// ---------------------------------------------------------------- testi finti

const TOPICS = [
  { tag: 'java', name: 'Java', snippet: 'List<String> nomi = utenti.stream()\n    .map(Utente::nome)\n    .toList();', lang: 'java' },
  { tag: 'spring-boot', name: 'Spring Boot', snippet: '@GetMapping("/api/note/{id}")\npublic NotaDto mostra(@PathVariable Long id) {\n    return servizio.trova(id);\n}', lang: 'java' },
  { tag: 'angular', name: 'Angular', snippet: 'readonly conteggio = signal(0);\nincrementa() { this.conteggio.update(n => n + 1); }', lang: 'typescript' },
  { tag: 'typescript', name: 'TypeScript', snippet: 'type Esito<T> = { ok: true; valore: T } | { ok: false; errore: string };', lang: 'typescript' },
  { tag: 'sql', name: 'SQL', snippet: 'SELECT autore, COUNT(*) AS note\nFROM articles\nGROUP BY autore\nORDER BY note DESC;', lang: 'sql' },
  { tag: 'docker', name: 'Docker', snippet: 'FROM eclipse-temurin:21-jre-alpine\nCOPY app.jar /app/app.jar\nENTRYPOINT ["java", "-jar", "/app/app.jar"]', lang: 'dockerfile' },
  { tag: 'git', name: 'Git', snippet: 'git rebase --onto main feature-vecchia feature-nuova', lang: 'bash' },
  { tag: 'css', name: 'CSS', snippet: '.griglia {\n  display: grid;\n  grid-template-columns: repeat(auto-fill, minmax(16rem, 1fr));\n}', lang: 'css' },
  { tag: 'python', name: 'Python', snippet: 'parole = Counter(testo.lower().split())\nprint(parole.most_common(5))', lang: 'python' },
  { tag: 'javascript', name: 'JavaScript', snippet: 'const unici = [...new Set(valori)];', lang: 'javascript' },
  { tag: 'testing', name: 'i test', snippet: '@Test\nvoid sommaDueNumeri() {\n    assertEquals(4, calcolatrice.somma(2, 2));\n}', lang: 'java' },
  { tag: 'linux', name: 'Linux', snippet: 'find . -name "*.log" -mtime +30 -delete', lang: 'bash' },
];

const TYPES = {
  TIL: ['Oggi ho capito {x}', 'Una cosa su {x} che non sapevo', '{x}: il dettaglio che mi mancava'],
  BUG_FIX: ['Il bug di {x} che mi ha fatto perdere un pomeriggio', 'Errore strano con {x}: ecco la causa', 'Risolto: {x} non partiva più'],
  GUIDE: ['Guida pratica a {x} per chi inizia', '{x} in cinque passi', 'Come organizzo un progetto con {x}'],
  PROJECT: ['Il mio progetto con {x}: com\'è andata', 'Ho costruito una piccola app con {x}', 'Diario di progetto: settimana con {x}'],
  REFLECTION: ['Cosa mi ha insegnato {x} sul lavoro di squadra', 'Tre mesi con {x}: riflessioni', 'Perché ho cambiato idea su {x}'],
};

const SENTENCES = [
  'All\'inizio pensavo fosse un problema di configurazione, invece era tutto nel codice.',
  'La documentazione ufficiale lo spiega, ma solo provandolo l\'ho capito davvero.',
  'Il collega più esperto mi ha suggerito di guardare i log prima di cambiare qualsiasi cosa.',
  'Scriverlo qui mi serve per ricordarmelo la prossima volta.',
  'Ho rifatto l\'esempio da zero in un progetto vuoto, e lì il comportamento era chiaro.',
  'La parte difficile non era il codice, ma capire cosa stavo chiedendo davvero.',
  'Con un test piccolo il problema si vedeva subito.',
  'Ho letto tre risposte diverse online, e nessuna spiegava il perché.',
  'Il debugger mi ha mostrato che il valore era già sbagliato due chiamate prima.',
  'Alla fine la soluzione era una riga, ma ci sono arrivato per esclusione.',
  'Se dovessi rifarlo partirei dai test, non dall\'interfaccia.',
  'Mi sono accorto che stavo ottimizzando una cosa che non era il collo di bottiglia.',
];

const COMMENTS = [
  'Grazie, mi è successa la stessa cosa la settimana scorsa!',
  'Utilissimo, me lo salvo.',
  'Hai provato anche con la versione più recente? Credo abbiano cambiato il comportamento.',
  'Spiegato benissimo, finalmente ho capito.',
  'Io lo risolvo in un altro modo, ma il tuo è più leggibile.',
  'Ottimo esempio, soprattutto la parte sui test.',
  'Mi hai fatto risparmiare un pomeriggio 😄',
  'Interessante! Scriverai anche il seguito?',
  'Occhio che in produzione questo può dare problemi con molti dati.',
  'Bella riflessione, mi ci ritrovo molto.',
];

export const REACTIONS = ['HEART', 'FIRE', 'MIND_BLOWN', 'RAISED_HANDS', 'LIGHTBULB'];

export function randomComment() { return pick(COMMENTS); }
export function randomSearch() { return pick(['java', 'docker', 'bug', 'test', 'angular', 'guida', 'sql', 'progetto', 'git', 'css']); }
export function randomTag() { return pick(TOPICS).tag; }

/** Nota finta ma credibile: titolo, sottotitolo, testo Markdown con codice, tag. */
export function randomNote() {
  const topic = pick(TOPICS);
  const type = pick(Object.keys(TYPES));
  const title = pick(TYPES[type]).replace('{x}', topic.name).slice(0, 100);
  const paragraphs = [];
  const n = 2 + rnd(6);
  for (let i = 0; i < n; i++) {
    let p = '';
    const k = 2 + rnd(4);
    for (let j = 0; j < k; j++) p += pick(SENTENCES) + ' ';
    paragraphs.push(p.trim());
  }
  const body = [
    paragraphs[0],
    '## Il punto',
    paragraphs.slice(1, -1).join('\n\n') || paragraphs[0],
    '```' + topic.lang + '\n' + topic.snippet + '\n```',
    '- prima cosa da ricordare\n- seconda cosa da ricordare',
    paragraphs[paragraphs.length - 1],
  ].join('\n\n');
  const tags = [topic.tag];
  if (chance(0.5)) tags.push(randomTag());
  return {
    title,
    subtitle: `Appunti su ${topic.name}`,
    body,
    noteType: type,
    tagNames: [...new Set(tags)].join(','),
  };
}

/**
 * Modulo della nota come lo manda il browser: sempre multipart. Senza foto il campo "file"
 * c'è ma è vuoto (come un <input type="file"> lasciato vuoto), e il backend lo ignora.
 */
export function noteForm(withImage) {
  const form = randomNote();
  form.file = withImage
    ? http.file(TINY_PNG, 'foto.png', 'image/png')
    : http.file('', 'vuoto', 'application/octet-stream');
  return form;
}

// Immagine PNG minuscola e valida (1x1), per provare anche il caricamento delle foto.
export const TINY_PNG = encoding.b64decode(
  'iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNkYPhfDwAChwGA60e6kgAAAABJRU5ErkJggg==', 'std');
