// Popola lo stack di prova passando dalle API, come farebbero 100 utenti veri.
//   PHASE=notes  : ogni bot pubblica NOTES_PER_BOT note (1 su 10 con una foto)
//   PHASE=social : ogni bot segue altri bot, reagisce e commenta
// I limiti per account del backend restano attivi: i numeri sono sotto quelli orari.
import http from 'k6/http';
import { check, sleep } from 'k6';
import exec from 'k6/execution';
import {
  BASE, BOTS, REACTIONS, botHandle, chance, headers, ipFor, login, noteForm, pick, randomComment, rnd,
} from './lib.js';

const PHASE = __ENV.PHASE || 'notes';
const NOTES_PER_BOT = parseInt(__ENV.NOTES_PER_BOT || '8', 10);     // limite: 10 all'ora
const FOLLOWS_PER_BOT = 15;                                         // limite: 60 all'ora
const REACTIONS_PER_BOT = 40;                                       // limite: 120 all'ora
const COMMENTS_PER_BOT = 12;                                        // limite: 20 all'ora

export const options = {
  scenarios: {
    seed: { executor: 'per-vu-iterations', vus: BOTS, iterations: 1, maxDuration: '20m' },
  },
  thresholds: { checks: ['rate>0.99'] },
};

export function setup() {
  if (PHASE !== 'social') return {};
  // tutti gli id delle note pubblicate, a pagine da 50
  const ids = [];
  for (let page = 0; page < 100; page++) {
    const res = http.get(`${BASE}/api/articles?page=${page}&size=50`, { headers: headers(ipFor(9999)) });
    ids.push(...res.json('items').map((a) => a.id));
    if (!res.json('hasNext')) break;
  }
  console.log(`note trovate: ${ids.length}`);
  return { ids };
}

export default function (data) {
  const n = exec.vu.idInTest;          // 1..BOTS: un utente virtuale per bot
  const ip = ipFor(n);
  const token = login(n, ip);
  if (!token) return;

  if (PHASE === 'notes') {
    for (let i = 0; i < NOTES_PER_BOT; i++) {
      const form = noteForm(chance(0.1));
      const res = http.post(`${BASE}/api/articles`, form,
        { headers: headers(ip, token), tags: { name: 'POST /api/articles' } });
      check(res, { 'nota creata': (r) => r.status === 200 });
      sleep(0.2);
    }
    return;
  }

  // PHASE=social
  const ids = data.ids;
  for (let i = 0; i < FOLLOWS_PER_BOT; i++) {
    const other = 1 + rnd(BOTS);
    if (other === n) continue;
    const res = http.post(`${BASE}/api/users/${botHandle(other)}/follow`, null,
      { headers: headers(ip, token), tags: { name: 'POST /api/users/:handle/follow' } });
    check(res, { 'follow ok': (r) => r.status === 200 });
  }
  for (let i = 0; i < REACTIONS_PER_BOT; i++) {
    const res = http.put(`${BASE}/api/articles/${pick(ids)}/reactions/${pick(REACTIONS)}`, null,
      { headers: headers(ip, token), tags: { name: 'PUT /api/articles/:id/reactions/:type' } });
    check(res, { 'reazione ok': (r) => r.status === 200 });
  }
  for (let i = 0; i < COMMENTS_PER_BOT; i++) {
    const res = http.post(`${BASE}/api/articles/${pick(ids)}/comments`, JSON.stringify({ body: randomComment() }),
      { headers: headers(ip, token, { 'Content-Type': 'application/json' }), tags: { name: 'POST /api/articles/:id/comments' } });
    check(res, { 'commento ok': (r) => r.status === 201 });
  }
}
