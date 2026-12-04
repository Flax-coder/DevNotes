-- =====================================================================
-- V11 - Revoca delle sessioni (token di login).
-- * users.token_version: ogni token porta la versione con cui è stato emesso.
--   Aumentarla annulla tutte le sessioni dell'utente su ogni dispositivo
--   (cambio o reset della password, cambio email, "Esci da tutti i dispositivi").
-- * revoked_tokens: token annullati con il logout (solo quel dispositivo).
--   jti = identificativo unico del token; la riga serve solo fino alla scadenza
--   del token, poi viene cancellata.
-- =====================================================================

ALTER TABLE users
  ADD COLUMN token_version INT NOT NULL DEFAULT 0;

CREATE TABLE revoked_tokens (
  jti         CHAR(36)   NOT NULL,
  expires_at  TIMESTAMP  NOT NULL,
  PRIMARY KEY (jti),
  KEY idx_revoked_tokens_expires (expires_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
