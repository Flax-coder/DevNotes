-- =====================================================================
-- V9 - Recupero password: link monouso inviati per email.
-- Del token si salva solo l'impronta SHA-256 (64 caratteri esadecimali):
-- chi leggesse il database non potrebbe comunque usare i link.
-- Un link usato viene cancellato subito (insieme agli altri dello stesso utente).
-- =====================================================================

CREATE TABLE password_reset_tokens (
  id          BIGINT      NOT NULL AUTO_INCREMENT,
  user_id     BIGINT      NOT NULL,
  token_hash  CHAR(64)    NOT NULL,
  expires_at  TIMESTAMP   NOT NULL,                          -- dopo questa ora il link non vale più
  created_at  TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_password_reset_token_hash (token_hash),
  KEY idx_password_reset_user_created (user_id, created_at), -- limite di richieste per utente
  -- Eliminando l'utente spariscono anche i suoi link.
  CONSTRAINT fk_password_reset_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
