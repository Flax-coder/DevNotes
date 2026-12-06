# Test di carico

Test di carico di DevNotes con [k6](https://k6.io), su uno stack di prova separato
(progetto docker `devnotes-loadtest`) con i tetti di risorse di un VPS piccolo: 2 vCPU e 4 GB.
Lo stack di sviluppo e la produzione non vengono toccati.

```bash
./loadtest/loadtest.sh up       # stack di prova su https://localhost:8443
./loadtest/loadtest.sh seed     # 100 bot già verificati, poi note, follow, reazioni e commenti via API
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
non è ancora stato raggiunto. Il prossimo passo è il test di volume (molti più dati).

Cosa hanno trovato i test, e che è stato corretto:
- due note pubblicate insieme con lo stesso tag nuovo facevano fallire la seconda (409);
- la ricerca restituiva tutti i risultati in una volta, e con la query vuota tutte le note (1,5 MB);
  ora è a pagine come la home;
- il backend, senza un tetto di memoria, su un server da 4 GB ne avrebbe presi 3.
