-- =====================================================================
-- V4 - Follow tra utenti: chi segue chi (per il feed personalizzato).
-- =====================================================================

CREATE TABLE follows (
  follower_id BIGINT    NOT NULL,                            -- chi segue
  followed_id BIGINT    NOT NULL,                            -- chi è seguito
  created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (follower_id, followed_id),                    -- niente follow doppi
  KEY idx_follows_followed (followed_id, created_at),        -- "chi segue X?" (follower)
  -- Eliminando un utente spariscono anche i suoi follow, in entrambe le direzioni.
  CONSTRAINT fk_follows_follower FOREIGN KEY (follower_id) REFERENCES users (id) ON DELETE CASCADE,
  CONSTRAINT fk_follows_followed FOREIGN KEY (followed_id) REFERENCES users (id) ON DELETE CASCADE
  -- "Non seguire te stesso" lo controlla l'applicazione: MySQL non permette CHECK
  -- su colonne usate da chiavi esterne con ON DELETE CASCADE.
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Feed: "articoli pubblicati di questi autori, dal più recente".
CREATE INDEX idx_articles_user_status_created ON articles (user_id, status, created_at);
