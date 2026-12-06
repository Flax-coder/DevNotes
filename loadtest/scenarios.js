// Traffico simulato: visitatori anonimi che leggono e bot iscritti che leggono e partecipano.
// Ogni utente virtuale ha un suo IP (come visitatori veri) e fa pause da persona che legge.
//
// PROFILE (variabile d'ambiente):
//   smoke  : 4 utenti per un minuto e mezzo, per vedere che tutto risponde
//   load   : 100 utenti (80 visitatori + 20 iscritti) per 8 minuti: un lancio che va bene
//   stress : sale fino a 400 utenti in 10 minuti, per trovare il punto di rottura
//   soak   : 100 utenti per 60 minuti, per vedere se la memoria cresce
import http from 'k6/http';
import { check, group, sleep } from 'k6';
import exec from 'k6/execution';
import {
  BASE, BOTS, REACTIONS, botHandle, chance, headers, ipFor, login, noteForm, pick, randomComment,
  randomSearch, randomTag, rnd, think,
} from './lib.js';

const PROFILE = __ENV.PROFILE || 'smoke';
const VOLUME_USERS = parseInt(__ENV.VOLUME_USERS || '0', 10);   // 20000 dopo "loadtest.sh volume"

function ramp(target, up, hold, down) {
  return [{ duration: up, target }, { duration: hold, target }, { duration: down, target: 0 }];
}

const PROFILES = {
  smoke: { visitors: [{ duration: '1s', target: 2 }, { duration: '90s', target: 2 }], members: [{ duration: '1s', target: 2 }, { duration: '90s', target: 2 }] },
  load: { visitors: ramp(80, '1m', '8m', '1m'), members: ramp(20, '1m', '8m', '1m') },
  stress: {
    visitors: [{ duration: '2m', target: 80 }, { duration: '3m', target: 160 }, { duration: '3m', target: 320 }, { duration: '2m', target: 0 }],
    members: [{ duration: '2m', target: 20 }, { duration: '3m', target: 40 }, { duration: '3m', target: 80 }, { duration: '2m', target: 0 }],
  },
  soak: { visitors: ramp(80, '2m', '56m', '2m'), members: ramp(20, '2m', '56m', '2m') },
};

const NAMES = [
  'GET /api/articles', 'GET /api/articles?page=N', 'GET /api/tags/popular', 'GET /api/articles/:id',
  'GET /api/articles/:id/comments', 'GET /api/articles/:id/reactions', 'GET /api/users/:handle', 'GET /api/users/:handle/articles',
  'GET /api/tags/:name/articles', 'GET /api/articles/search', 'GET /api/tags/suggest', 'GET /api/users/search', 'GET /api/articles/feed',
  'GET /api/users/suggestions', 'GET /api/users/me', 'POST /api/auth/login',
  'PUT /api/articles/:id/reactions/:type', 'POST /api/articles/:id/comments',
  'POST /api/users/:handle/follow', 'POST /api/articles',
];

const p = PROFILES[PROFILE];
if (!p) throw new Error(`PROFILE sconosciuto: ${PROFILE}`);

export const options = {
  scenarios: {
    visitors: { executor: 'ramping-vus', startVUs: 0, stages: p.visitors, exec: 'visitor', gracefulRampDown: '10s' },
    members: { executor: 'ramping-vus', startVUs: 0, stages: p.members, exec: 'member', gracefulRampDown: '10s' },
  },
  // Obiettivi: se uno non è rispettato, k6 finisce con errore e lo dice nel riepilogo.
  thresholds: {
    http_req_failed: ['rate<0.01'],
    'http_req_duration{kind:read}': ['p(95)<500', 'p(99)<1500'],
    'http_req_duration{kind:write}': ['p(95)<1000'],
    checks: ['rate>0.99'],
    // Soglie sempre vere: servono solo perché k6 tenga i tempi separati per ogni tipo di richiesta.
    ...Object.fromEntries(NAMES.map((n) => [`http_req_duration{name:${n}}`, ['max>=0']])),
  },
  summaryTrendStats: ['avg', 'med', 'p(90)', 'p(95)', 'p(99)', 'max'],
};

export function setup() {
  // Note già presenti (le crea seed.js), per aprirle come farebbe chi arriva da un link.
  const res = http.get(`${BASE}/api/articles?page=0&size=50`, { headers: headers(ipFor(9998)) });
  const ids = res.json('items').map((a) => a.id);
  if (ids.length === 0) throw new Error('Nessuna nota: esegui prima ./loadtest/loadtest.sh seed');
  const total = res.json('totalElements');
  // la nota più vecchia: ultima pagina della home
  const last = http.get(`${BASE}/api/articles?page=${Math.floor((total - 1) / 50)}&size=50`, { headers: headers(ipFor(9998)) });
  const all = ids.concat(last.json('items').map((a) => a.id));
  return { ids, total, minId: Math.min(...all), maxId: Math.max(...all) };
}

// ---------------------------------------------------------------- richieste con nome

function get(url, name, ip, token, okStatuses) {
  const ok = okStatuses || [200];
  const res = http.get(`${BASE}${url}`, {
    headers: headers(ip, token),
    tags: { name, kind: 'read' },
    responseCallback: http.expectedStatuses(...ok),
  });
  check(res, { [`${name} ok`]: (r) => ok.includes(r.status) });
  return res;
}

function write(method, url, name, ip, token, body, json) {
  const h = headers(ip, token, json ? { 'Content-Type': 'application/json' } : {});
  const res = http.request(method, `${BASE}${url}`, json ? JSON.stringify(body) : body, { headers: h, tags: { name, kind: 'write' } });
  check(res, { [`${name} ok`]: (r) => r.status >= 200 && r.status < 300 });
  return res;
}

/**
 * Un id di nota: per lo più tra le recenti; a volte una delle prime pagine della home
 * (chi scorre con «Carica altri»); a volte una nota qualunque, anche vecchia (link da fuori).
 */
function someNoteId(data, ip, token) {
  const r = Math.random();
  if (r < 0.6) return pick(data.ids);
  if (r < 0.8) {
    const page = 1 + rnd(Math.min(20, Math.max(1, Math.floor(data.total / 10))));
    const res = get(`/api/articles?page=${page}&size=10`, 'GET /api/articles?page=N', ip, token);
    const items = res.status === 200 ? res.json('items') : [];
    return items.length ? pick(items).id : pick(data.ids);
  }
  return data.minId + rnd(data.maxId - data.minId + 1);
}

/** Un profilo: un bot o, se c'è il test di volume, uno dei 20.000 utenti. */
function someHandle() {
  if (VOLUME_USERS > 0 && chance(0.7)) return `vol_${rnd(VOLUME_USERS)}`;
  return botHandle(1 + rnd(BOTS));
}

/** Apertura di una nota: la pagina chiede la nota, i commenti e le reazioni. */
function openNote(id, ip, token) {
  group('nota', () => {
    // 404 è normale: una nota presa a caso può essere stata nascosta o cancellata
    const note = get(`/api/articles/${id}`, 'GET /api/articles/:id', ip, token, [200, 404]);
    if (note.status !== 200) return;
    get(`/api/articles/${id}/comments`, 'GET /api/articles/:id/comments', ip, token);
    get(`/api/articles/${id}/reactions`, 'GET /api/articles/:id/reactions', ip, token);
  });
}

// ---------------------------------------------------------------- visitatore anonimo

export function visitor(data) {
  // 10000+ : IP diversi da quelli dei bot iscritti
  const ip = ipFor(10000 + exec.vu.idInTest);

  group('home', () => {
    get('/api/articles?page=0&size=10', 'GET /api/articles', ip);
    get('/api/tags/popular?limit=10', 'GET /api/tags/popular', ip);
  });
  sleep(think(2, 6));

  const steps = 2 + rnd(4);
  for (let i = 0; i < steps; i++) {
    const r = Math.random();
    if (r < 0.5) {
      openNote(someNoteId(data, ip), ip);
    } else if (r < 0.65) {
      // come la pagina profilo: dati del profilo, poi la prima pagina di note
      const handle = someHandle();
      get(`/api/users/${handle}`, 'GET /api/users/:handle', ip);
      get(`/api/users/${handle}/articles?page=0&size=10`, 'GET /api/users/:handle/articles', ip);
    } else if (r < 0.8) {
      get(`/api/tags/${randomTag()}/articles?page=0&size=10`, 'GET /api/tags/:name/articles', ip);
    } else if (r < 0.9) {
      // come la pagina di ricerca: note, tag e persone
      const q = randomSearch();
      get(`/api/articles/search?q=${q}&page=0&size=10`, 'GET /api/articles/search', ip);
      get(`/api/tags/suggest?q=${q}&limit=8`, 'GET /api/tags/suggest', ip);
      get(`/api/users/search?q=${q}&limit=5`, 'GET /api/users/search', ip);
    } else {
      get(`/api/articles?page=${1 + rnd(5)}&size=10`, 'GET /api/articles?page=N', ip);
    }
    sleep(think(3, 10));
  }
}

// ---------------------------------------------------------------- bot iscritto

// Ogni utente virtuale "members" è un bot (1..BOTS) e resta connesso finché il test dura.
let token = null;
let botNumber = 0;

export function member(data) {
  if (!botNumber) botNumber = 1 + ((exec.vu.idInTest - 1) % BOTS);
  const ip = ipFor(botNumber);
  if (!token) {
    token = login(botNumber, ip);
    if (!token) { sleep(5); return; }
  }

  // Il token dura 60 minuti: nel test lungo scade, e si rientra come farebbe una persona.
  let expired = false;
  group('feed', () => {
    const feed = http.get(`${BASE}/api/articles/feed?page=0&size=10`,
      { headers: headers(ip, token), tags: { name: 'GET /api/articles/feed', kind: 'read' } });
    if (feed.status === 401) { expired = true; return; }
    check(feed, { 'GET /api/articles/feed 200': (r) => r.status === 200 });
    get('/api/users/suggestions?limit=5', 'GET /api/users/suggestions', ip, token);
    get('/api/users/me', 'GET /api/users/me', ip, token);
  });
  if (expired) { token = null; return; }
  sleep(think(2, 6));

  const steps = 2 + rnd(4);
  for (let i = 0; i < steps; i++) {
    const id = someNoteId(data, ip, token);
    openNote(id, ip, token);
    sleep(think(5, 15));     // lettura

    if (chance(0.3)) {
      write('PUT', `/api/articles/${id}/reactions/${pick(REACTIONS)}`, 'PUT /api/articles/:id/reactions/:type', ip, token);
    }
    if (chance(0.05)) {
      write('POST', `/api/articles/${id}/comments`, 'POST /api/articles/:id/comments', ip, token, { body: randomComment() }, true);
    }
    if (chance(0.05)) {
      const other = 1 + ((botNumber + rnd(BOTS - 1)) % BOTS);   // mai sé stesso
      write('POST', `/api/users/${botHandle(other)}/follow`, 'POST /api/users/:handle/follow', ip, token);
    }
  }

  // Ogni tanto scrive una nota (raramente: il limite è 10 all'ora per account).
  if (chance(0.02)) {
    const form = noteForm(chance(0.2));
    write('POST', '/api/articles', 'POST /api/articles', ip, token, form, false);
  }
  sleep(think(2, 5));
}

export function handleSummary(data) {
  const stamp = new Date().toISOString().replace(/[:.]/g, '-').slice(0, 19);
  return {
    stdout: textSummary(data),
    [`/results/${PROFILE}-${stamp}.json`]: JSON.stringify(data, null, 2),
  };
}

// Riepilogo essenziale in italiano: tempi per richiesta ed errori.
function textSummary(data) {
  const m = data.metrics;
  const lines = [];
  const ms = (v) => (v === undefined ? '-' : `${Math.round(v)} ms`);
  lines.push('');
  lines.push(`=== Test "${PROFILE}" ===`);
  lines.push(`Richieste: ${m.http_reqs.values.count} (${m.http_reqs.values.rate.toFixed(1)} al secondo)`);
  lines.push(`Errori HTTP: ${(m.http_req_failed.values.rate * 100).toFixed(2)}%`);
  if (m.checks) lines.push(`Controlli riusciti: ${(m.checks.values.rate * 100).toFixed(2)}%`);
  lines.push('');
  lines.push('Tempo di risposta per tipo di richiesta (mediana / p95 / p99 / max):');
  const rows = Object.keys(m)
    .filter((k) => k.startsWith('http_req_duration{name:'))
    .map((k) => ({ name: k.slice('http_req_duration{name:'.length, -1), v: m[k].values }))
    .filter((r) => r.v.max > 0)       // tipi di richiesta che in questo test non ci sono stati
    .sort((a, b) => b.v['p(95)'] - a.v['p(95)']);
  for (const r of rows) {
    lines.push(`  ${r.name.padEnd(42)} ${ms(r.v.med).padStart(8)} ${ms(r.v['p(95)']).padStart(8)} ${ms(r.v['p(99)']).padStart(8)} ${ms(r.v.max).padStart(9)}`);
  }
  lines.push('');
  lines.push('Obiettivi:');
  for (const [k, v] of Object.entries(m)) {
    if (!v.thresholds) continue;
    for (const [t, res] of Object.entries(v.thresholds)) if (t !== 'max>=0') lines.push(`  ${res.ok ? 'OK  ' : 'NO  '} ${k} ${t}`);
  }
  return lines.join('\n') + '\n';
}
