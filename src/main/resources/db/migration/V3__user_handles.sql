-- =====================================================================
-- V3 - Handle pubblico degli utenti (es. @flavio_trettenero -> /u/flavio_trettenero)
-- "username" resta il nome visualizzato, libero; "handle" è univoco e va negli URL.
-- Regole (vedi Handles.java): 3-30 caratteri, a-z 0-9 _, inizia con una lettera.
-- =====================================================================

ALTER TABLE users ADD COLUMN handle VARCHAR(30) NULL AFTER username;

-- 1) Dal nome: minuscole, tutto ciò che non è a-z/0-9 diventa "_", niente "_" ai bordi.
UPDATE users
   SET handle = LEFT(
         TRIM(BOTH '_' FROM REGEXP_REPLACE(LOWER(username), '[^a-z0-9]+', '_')),
         30);

-- 2) Risultato non valido (vuoto, troppo corto, non inizia con una lettera)
--    o parola riservata del sito: si ripiega su "user_<id>".
UPDATE users
   SET handle = CONCAT('user_', id)
 WHERE handle IS NULL
    OR CHAR_LENGTH(handle) < 3
    OR handle NOT REGEXP '^[a-z]'
    OR handle IN ('admin', 'api', 'me', 'moderation', 'login', 'register', 'profile',
                  'feed', 'search', 'settings', 'u', 'user', 'users', 'devnotes', 'support');

-- 3) Doppioni: il primo utente (id più basso) tiene l'handle, gli altri ricevono "_<id>".
UPDATE users u
  JOIN (SELECT handle, MIN(id) AS keep_id
          FROM users
         GROUP BY handle
        HAVING COUNT(*) > 1) d
    ON u.handle = d.handle AND u.id <> d.keep_id
   SET u.handle = CONCAT(LEFT(u.handle, 29 - CHAR_LENGTH(u.id)), '_', u.id);

ALTER TABLE users
  MODIFY handle VARCHAR(30) NOT NULL,
  ADD CONSTRAINT uk_users_handle UNIQUE (handle);
