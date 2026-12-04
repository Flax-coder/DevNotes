-- =====================================================================
-- V10 - Conferma dell'email.
-- * users.email_verified_at: quando l'utente ha dimostrato che l'email è sua.
--   NULL = account appena creato e non ancora confermato: non può accedere
--   e viene cancellato dopo 48 ore. Gli account esistenti risultano già confermati.
-- * email_tokens: link monouso inviati per email, di due tipi:
--   VERIFY = conferma della registrazione, CHANGE = conferma della nuova email
--   (in new_email). Come per il recupero password si salva solo l'impronta SHA-256.
-- =====================================================================

ALTER TABLE users
  ADD COLUMN email_verified_at TIMESTAMP NULL AFTER email;

UPDATE users SET email_verified_at = COALESCE(created_at, CURRENT_TIMESTAMP);

CREATE TABLE email_tokens (
  id          BIGINT       NOT NULL AUTO_INCREMENT,
  user_id     BIGINT       NOT NULL,
  purpose     VARCHAR(10)  NOT NULL,                          -- VERIFY oppure CHANGE
  new_email   VARCHAR(255) NULL,                              -- solo per CHANGE
  token_hash  CHAR(64)     NOT NULL,
  expires_at  TIMESTAMP    NOT NULL,
  created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_email_token_hash (token_hash),
  KEY idx_email_token_user_created (user_id, created_at),    -- limite di invii per utente
  CONSTRAINT chk_email_token_purpose CHECK (purpose IN ('VERIFY', 'CHANGE')),
  -- Eliminando l'utente spariscono anche i suoi link.
  CONSTRAINT fk_email_token_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
