# Test di carico

Test di carico di DevNotes con [k6](https://k6.io), su uno stack di prova separato
(progetto docker `devnotes-loadtest`) con i tetti di risorse di un VPS piccolo: 2 vCPU e 4 GB.
Lo stack di sviluppo e la produzione non vengono toccati.

```bash
./loadtest/loadtest.sh up       # stack di prova su https://localhost:8443
./loadtest/loadtest.sh seed     # 100 bot già verificati, poi note, follow, reazioni e commenti via API
./loadtest/loadtest.sh volume   # aggiunge i dati di un social avviato (20.000 utenti, 200.000 note...)
./loadtest/loadtest.sh smoke    # 4 utenti per un minuto e mezzo
./loadtest/loadtest.sh load     # 100 utenti (80 visitatori, 20 iscritti) per 8 minuti a regime
./loadtest/loadtest.sh stress   # fino a 400 utenti, per trovare il limite
./loadtest/loadtest.sh soak     # 100 utenti per un'ora (memoria che cresce?)
./loadtest/loadtest.sh limits   # i limiti per IP e per account scattano?
./loadtest/loadtest.sh stats    # CPU e memoria dei container
./loadtest/loadtest.sh down     # spegne tutto e cancella i dati di prova
```

## Come funziona

- **Bot:** creati direttamente nel database, già verificati, con email `@loadtest.invalid`.
  Così nessuna email parte. La password è casuale, sta in `loadtest/.bot-password` (fuori da git)
  e sparisce con `down`.
- **Contenuti:** li creano i bot passando dalle API, con i limiti per account attivi.
- **Un IP per utente simulato:** k6 gira nella rete interna di Docker e parla direttamente con nginx,
  che accetta `X-Forwarded-For` solo da lì. Ogni utente virtuale si presenta con un indirizzo
  diverso della rete `198.18.0.0/15`, riservata ai test (RFC 2544), come visitatori veri.
  Da internet questo non è possibile: Caddy sostituisce l'header con l'IP reale.
- **Utenti realistici:** pause da persona che legge, apertura di una nota con le sue richieste
  (nota, commenti, reazioni), ogni tanto una reazione, un commento, un follow o una nota nuova.
- **Obiettivi:** errori sotto l'1%; letture con il 95% delle risposte sotto i 500 ms;
  scritture con il 95% sotto il secondo. Se uno non è rispettato, k6 finisce con errore.
- **Risultati:** riepilogo in italiano a schermo, dettagli completi in `loadtest/results/` (fuori da git).

## Risultati (dicembre 2026, tetti da VPS 2 vCPU / 4 GB)

| Test | Utenti | Richieste/s | p95 letture | Errori | CPU backend | RAM backend |
|---|---|---|---|---|---|---|
| load | 100 | 32 | < 11 ms | 0% | < 10% di 1 core | ~470 MB |
| stress | fino a 400 | 68 | < 10 ms | 0% | max 24% di 1 core | ~477 MB |

Dati: 100 bot, circa 870 note, 1.200 commenti, 4.000 reazioni. Con 400 utenti insieme il limite
non è ancora stato raggiunto.

### Test di volume: un social già avviato

`volume` aggiunge direttamente nel database (`volume.sql`) 20.000 utenti, 200.000 note
(autori sbilanciati: pochi scrivono molto), circa 2 milioni di reazioni, 500.000 follow
e 400.000 commenti. Stessi 100 utenti simulati, stesso test `load`:

| | Prima delle correzioni | Dopo |
|---|---|---|
| Richieste/s | 2,4 | 34,7 |
| Errori | migliaia di timeout (30 s) | 0,06% (404 voluti) |
| p95 letture | oltre 30 s | tutte sotto 250 ms |
| feed / ricerca / pagina tag (mediana) | 30 s / 30 s / 30 s | 7 / 19 / 4 ms |

Gli errori rimasti sono reazioni e commenti su note nascoste dalla moderazione (404: corretto).

Cosa ha trovato il test di volume, e che è stato corretto:
- **conteggi totali** a ogni pagina (home, feed, ricerca): home e feed ora chiedono una nota in più
  per sapere se c'è una pagina dopo, senza contare tutto;
- **feed**: MySQL scorreva tutte le note del sito controllando l'autore; ora parte dalla lista
  delle persone seguite e usa l'indice (autore, stato, data);
- **profilo**: arrivavano tutte le note dell'autore insieme; ora a pagine con «Carica altri»;
- **ricerca** con `LIKE '%parola%'` su ogni nota: ora indice FULLTEXT (V13), prima le parole intere
  e solo se non trovano niente l'inizio di parola; ordine per pertinenza calcolata da MySQL
  (aggiungere altri criteri all'ordine gli impediva di prendere le prime note già ordinate dall'indice);
- **tag popolari, suggerimenti dei tag, «Persone da seguire»**: contavano tutte le note a ogni
  richiesta; ora i conteggi stanno in memoria e si rifanno ogni 10 minuti;
- **pagina di un tag molto usato**: leggeva e ordinava tutte le sue note; ora, se il tag è diffuso,
  scorre le note dalla più recente e si ferma appena ne ha abbastanza.

Ancora da fare: chi capita nell'istante in cui scadono i conteggi in memoria aspetta il ricalcolo
(fino a 1,5 s, una richiesta ogni 10 minuti). Con più istanze del backend, i limiti per IP e per
account (oggi in memoria) andranno spostati in un archivio condiviso (es. Redis).

Cosa hanno trovato i test, e che è stato corretto:
- due note pubblicate insieme con lo stesso tag nuovo facevano fallire la seconda (409);
- la ricerca restituiva tutti i risultati in una volta, e con la query vuota tutte le note (1,5 MB);
  ora è a pagine come la home;
- il backend, senza un tetto di memoria, su un server da 4 GB ne avrebbe presi 3.
