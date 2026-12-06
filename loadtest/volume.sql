-- =====================================================================
-- Test di VOLUME: riempie il database di prova con i numeri di un social avviato.
-- Lo esegue loadtest.sh volume (solo sul progetto docker devnotes-loadtest).
--   20.000 utenti, 200.000 note, ~400.000 tag collegati, 2 milioni di reazioni,
--   500.000 follow, 400.000 commenti. Distribuzione sbilanciata come nella realtà:
--   pochi utenti scrivono molto e poche note ricevono la maggior parte delle reazioni.
-- Variabile richiesta: @pw_hash (hash bcrypt della password dei bot).
-- =====================================================================

SET SESSION foreign_key_checks = 0;   -- gli id generati sono validi per costruzione

-- Numeri da 0 a 999.999, per generare righe senza ricorsione. Tabelle normali e non
-- temporanee (MySQL non permette di usare due volte una tabella temporanea nella stessa query);
-- si cancellano alla fine.
DROP TABLE IF EXISTS loadtest_digits, loadtest_seq;
CREATE TABLE loadtest_digits (n INT PRIMARY KEY);
INSERT INTO loadtest_digits VALUES (0),(1),(2),(3),(4),(5),(6),(7),(8),(9);
CREATE TABLE loadtest_seq (n INT PRIMARY KEY);
INSERT INTO loadtest_seq
SELECT a.n + 10 * b.n + 100 * c.n + 1000 * e.n + 10000 * f.n + 100000 * g.n
FROM loadtest_digits a, loadtest_digits b, loadtest_digits c, loadtest_digits e, loadtest_digits f, loadtest_digits g;

-- ---------------------------------------------------------------- utenti

INSERT INTO users (username, handle, email, email_verified_at, password, bio, role_title, token_version, created_at)
SELECT CONCAT(ELT(1 + n % 20, 'Giulia', 'Marco', 'Sara', 'Luca', 'Chiara', 'Andrea', 'Elena', 'Davide', 'Marta',
                  'Simone', 'Francesca', 'Matteo', 'Alessia', 'Paolo', 'Irene', 'Stefano', 'Valentina', 'Nicola',
                  'Federica', 'Giorgio'), ' ', ELT(1 + (n DIV 20) % 10, 'R.', 'B.', 'C.', 'M.', 'F.', 'G.', 'L.', 'P.', 'S.', 'T.'),
              ' (vol ', n, ')'),
       CONCAT('vol_', n),
       CONCAT('vol', n, '@loadtest.invalid'),
       NOW(), @pw_hash,
       'Utente simulato per il test di volume.',
       ELT(1 + n % 4, 'Junior developer', 'Studente', 'Backend developer', 'Frontend developer'),
       0, NOW() - INTERVAL FLOOR(RAND() * 730) DAY
FROM loadtest_seq WHERE n < 20000;

SELECT MIN(id), MAX(id), COUNT(*) INTO @u0, @u1, @uc FROM users WHERE email LIKE 'vol%@loadtest.invalid';
SELECT IF(@u1 - @u0 + 1 = @uc, 'utenti: id contigui', 'ATTENZIONE: id utenti non contigui') AS controllo;

-- ---------------------------------------------------------------- tag

INSERT IGNORE INTO tags (name)
SELECT CONCAT('tema-', n) FROM loadtest_seq WHERE n < 300;
SELECT MIN(id), MAX(id) INTO @t0, @t1 FROM tags;

-- ---------------------------------------------------------------- note

-- Autore sbilanciato: POW(RAND(), 3) favorisce gli id bassi (pochi utenti molto attivi).
INSERT INTO articles (title, subtitle, body, publish_date, status, note_type, created_at, user_id)
SELECT title, 'Appunti dal test di volume', body, DATE(created), status, note_type, created, user_id
FROM (
  SELECT CONCAT(ELT(1 + n % 6, 'Oggi ho capito', 'Il bug che', 'Guida pratica:', 'Il mio progetto:', 'Riflessione su', 'Una cosa su'),
                ' ', ELT(1 + (n DIV 6) % 12, 'Java', 'Spring Boot', 'Angular', 'TypeScript', 'SQL', 'Docker', 'Git', 'CSS',
                                            'Python', 'JavaScript', 'i test', 'Linux'), ' #', n) AS title,
         CONCAT('Testo della nota ', n, '. ',
                REPEAT('All''inizio pensavo fosse un problema di configurazione, invece era tutto nel codice. ', 4),
                '\n\n## Il punto\n\n',
                REPEAT('Con un test piccolo il problema si vedeva subito, e la soluzione era una riga. ', 6),
                '\n\n```java\nList<String> nomi = utenti.stream().map(Utente::nome).toList();\n```\n') AS body,
         IF(n % 100 = 0, 'HIDDEN', 'PUBLISHED') AS status,
         ELT(1 + n % 5, 'TIL', 'BUG_FIX', 'GUIDE', 'PROJECT', 'REFLECTION') AS note_type,
         NOW() - INTERVAL FLOOR(RAND() * 730 * 24 * 60) MINUTE AS created,
         @u0 + FLOOR(POW(RAND(), 3) * @uc) AS user_id
  FROM loadtest_seq WHERE n < 200000
) x;

SELECT MIN(id), MAX(id), COUNT(*) INTO @a0, @a1, @ac FROM articles WHERE subtitle = 'Appunti dal test di volume';
SELECT IF(@a1 - @a0 + 1 = @ac, 'note: id contigui', 'ATTENZIONE: id note non contigui') AS controllo;

-- Uno o due tag per nota (i tag con id basso sono i più usati).
INSERT IGNORE INTO article_tags (article_id, tag_id)
SELECT @a0 + n % @ac, @t0 + FLOOR(POW(RAND(), 2) * (@t1 - @t0 + 1))
FROM loadtest_seq WHERE n < 400000 - 1 AND n < @ac * 2;

-- ---------------------------------------------------------------- reazioni, follow, commenti

-- Note popolari: POW(RAND(), 4) concentra le reazioni su poche note.
INSERT IGNORE INTO article_reactions (article_id, user_id, type, created_at)
SELECT @a0 + FLOOR(POW(RAND(), 4) * @ac), @u0 + FLOOR(RAND() * @uc),
       ELT(1 + FLOOR(RAND() * 5), 'HEART', 'FIRE', 'MIND_BLOWN', 'RAISED_HANDS', 'LIGHTBULB'), NOW()
FROM loadtest_seq;
INSERT IGNORE INTO article_reactions (article_id, user_id, type, created_at)
SELECT @a0 + FLOOR(POW(RAND(), 4) * @ac), @u0 + FLOOR(RAND() * @uc),
       ELT(1 + FLOOR(RAND() * 5), 'HEART', 'FIRE', 'MIND_BLOWN', 'RAISED_HANDS', 'LIGHTBULB'), NOW()
FROM loadtest_seq;

-- Chi è seguito di più: POW(RAND(), 3).
INSERT IGNORE INTO follows (follower_id, followed_id, created_at)
SELECT @u0 + FLOOR(RAND() * @uc), @u0 + FLOOR(POW(RAND(), 3) * @uc), NOW()
FROM loadtest_seq WHERE n < 500000;
DELETE FROM follows WHERE follower_id = followed_id;

-- I bot del test di carico seguono 300 utenti ciascuno: il loro feed è quello "pesante".
INSERT IGNORE INTO follows (follower_id, followed_id, created_at)
SELECT b.id, @u0 + FLOOR(RAND() * @uc), NOW()
FROM users b JOIN loadtest_seq ON loadtest_seq.n < 300
WHERE b.handle LIKE 'bot\_%';

INSERT INTO comments (body, created_at, article_id, user_id)
SELECT ELT(1 + n % 5, 'Grazie, utilissimo!', 'Mi è successa la stessa cosa.', 'Spiegato benissimo.',
           'Io lo risolvo in un altro modo, ma il tuo è più leggibile.', 'Scriverai il seguito?'),
       CURDATE() - INTERVAL FLOOR(RAND() * 700) DAY,
       @a0 + FLOOR(POW(RAND(), 3) * @ac), @u0 + FLOOR(RAND() * @uc)
FROM loadtest_seq WHERE n < 400000;

SET SESSION foreign_key_checks = 1;
DROP TABLE loadtest_digits, loadtest_seq;

ANALYZE TABLE users, articles, tags, article_tags, article_reactions, follows, comments;

SELECT (SELECT COUNT(*) FROM users) AS utenti, (SELECT COUNT(*) FROM articles) AS note,
       (SELECT COUNT(*) FROM article_tags) AS tag_collegati, (SELECT COUNT(*) FROM article_reactions) AS reazioni,
       (SELECT COUNT(*) FROM follows) AS follow, (SELECT COUNT(*) FROM comments) AS commenti;
