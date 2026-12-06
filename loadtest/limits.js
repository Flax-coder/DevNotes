// Collaudo dei limiti: devono scattare quando un solo IP o un solo account esagera.
// Non serve a misurare: controlla che le protezioni ci siano e rispondano 429.
import http from 'k6/http';
import { check } from 'k6';
import { BASE, headers, ipFor, login } from './lib.js';

export const options = {
  scenarios: { limits: { executor: 'shared-iterations', vus: 1, iterations: 1 } },
  thresholds: { checks: ['rate==1'] },
};

function burst(n, fn) {
  const reqs = [];
  for (let i = 0; i < n; i++) reqs.push(fn(i));
  const res = http.batch(reqs);
  const count = (s) => res.filter((r) => r.status === s).length;
  return { ok: count(200), limited: count(429), other: res.length - count(200) - count(429) };
}

export default function () {
  // 1) nginx, un solo IP che legge a raffica: 150 richieste insieme.
  //    Passano la tolleranza (40) più quelle del ritmo normale, il resto 429.
  const ip1 = ipFor(20001);
  const a = burst(150, () => ['GET', `${BASE}/api/articles?page=0&size=10`, null, { headers: headers(ip1) }]);
  console.log(`nginx /api, 150 richieste da un IP: ${a.ok} ok, ${a.limited} rifiutate (429), ${a.other} altro`);
  check(a, { 'nginx limita un IP che esagera': (x) => x.limited > 50 && x.ok >= 40 });

  // 2) Lo stesso IP intanto non disturba gli altri visitatori.
  const other = http.get(`${BASE}/api/articles?page=0&size=10`, { headers: headers(ipFor(20002)) });
  check(other, { 'un altro IP passa': (r) => r.status === 200 });

  // 3) Login: password sbagliate per un'email inesistente (non blocca nessun bot vero).
  //    Al sesto tentativo il backend risponde 429 anche con la password giusta.
  const ip3 = ipFor(20003);
  const statuses = [];
  for (let i = 0; i < 6; i++) {
    const r = http.post(`${BASE}/api/auth/login`,
      JSON.stringify({ email: 'nessuno@loadtest.invalid', password: `sbagliata-${i}` }),
      { headers: headers(ip3, null, { 'Content-Type': 'application/json' }) });
    statuses.push(r.status);
  }
  console.log(`login con password sbagliata, 6 tentativi: ${statuses.join(' ')}`);
  check(statuses, { 'dopo 5 errori il login si blocca (429)': (s) => s[5] === 429 && s.slice(0, 5).every((x) => x === 401) });

  // 4) Limite per account: un bot che pubblica commenti a raffica (20 all'ora).
  const ip4 = ipFor(20004);
  const token = login(100, ip4);
  const list = http.get(`${BASE}/api/articles?page=0&size=1`, { headers: headers(ip4) });
  const id = list.json('items')[0].id;
  let created = 0;
  let limited = 0;
  for (let i = 0; i < 25; i++) {
    const r = http.post(`${BASE}/api/articles/${id}/comments`, JSON.stringify({ body: `Commento di prova ${i}` }),
      { headers: headers(ip4, token, { 'Content-Type': 'application/json' }) });
    if (r.status === 201) created++;
    if (r.status === 429) limited++;
  }
  console.log(`commenti a raffica da un account: ${created} pubblicati, ${limited} rifiutati (429)`);
  check(limited, { 'il limite per account scatta': (x) => x > 0 && created <= 20 });
}
