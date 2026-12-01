-- =====================================================================
-- V2 - Modello "social": si pubblica subito, la moderazione è a posteriori.
-- =====================================================================

-- ---------------------------------------------------------------------
-- 1) Articoli: is_accepted (approvazione preventiva) -> status
--    true / null (in attesa) -> PUBLISHED, false (rifiutato) -> HIDDEN
-- ---------------------------------------------------------------------
ALTER TABLE articles
  ADD COLUMN status VARCHAR(20) NOT NULL DEFAULT 'PUBLISHED' AFTER publish_date;

UPDATE articles
   SET status = CASE WHEN is_accepted = 0 THEN 'HIDDEN' ELSE 'PUBLISHED' END;

ALTER TABLE articles DROP COLUMN is_accepted;

-- Testo lungo (anche Markdown con codice): da VARCHAR(1000) a MEDIUMTEXT.
ALTER TABLE articles MODIFY body MEDIUMTEXT NOT NULL;

-- Feed e liste: "articoli pubblicati, dal più recente".
CREATE INDEX idx_articles_status_created ON articles (status, created_at);

-- ---------------------------------------------------------------------
-- 2) Ruoli: REVISOR diventa MODERATOR, WRITER sparisce (pubblicano tutti)
-- ---------------------------------------------------------------------
UPDATE roles SET name = 'ROLE_MODERATOR' WHERE name = 'ROLE_REVISOR';

-- Le assegnazioni del ruolo WRITER non servono più.
DELETE FROM users_roles
 WHERE role_id = (SELECT id FROM roles WHERE name = 'ROLE_WRITER');

-- Storico delle richieste per diventare WRITER (già evase): riferiscono un ruolo
-- che non esiste più e ne impedirebbero la cancellazione (chiave esterna).
DELETE FROM career_request
 WHERE role_id = (SELECT id FROM roles WHERE name = 'ROLE_WRITER');

DELETE FROM roles WHERE name = 'ROLE_WRITER';
