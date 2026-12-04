-- =====================================================================
-- V12 - Segnalazioni di note e commenti.
-- Una riga per utente e contenuto: o article_id o comment_id (lo garantisce il codice:
-- MySQL non ammette CHECK su colonne con ON DELETE CASCADE).
-- Eliminando il contenuto o chi ha segnalato, le segnalazioni spariscono con loro.
-- Chi ha segnalato non viene mostrato ai moderatori: vedono solo quante segnalazioni e perché.
-- =====================================================================

CREATE TABLE reports (
  id           BIGINT        NOT NULL AUTO_INCREMENT,
  reporter_id  BIGINT        NOT NULL,
  article_id   BIGINT        NULL,
  comment_id   BIGINT        NULL,
  reason       VARCHAR(20)   NOT NULL,                     -- SPAM, OFFENSIVE, PERSONAL_DATA, SECRET, MISLEADING, OTHER
  note         VARCHAR(500)  NULL,
  status       VARCHAR(10)   NOT NULL DEFAULT 'OPEN',      -- OPEN, RESOLVED
  resolution   VARCHAR(10)   NULL,                         -- DISMISSED, HIDDEN, DELETED
  resolved_by  BIGINT        NULL,
  resolved_at  TIMESTAMP     NULL,
  created_at   TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_report_reporter_article (reporter_id, article_id),
  UNIQUE KEY uk_report_reporter_comment (reporter_id, comment_id),
  KEY idx_report_status_created (status, created_at),
  CONSTRAINT chk_report_reason CHECK (reason IN ('SPAM', 'OFFENSIVE', 'PERSONAL_DATA', 'SECRET', 'MISLEADING', 'OTHER')),
  CONSTRAINT chk_report_status CHECK (status IN ('OPEN', 'RESOLVED')),
  CONSTRAINT fk_report_reporter FOREIGN KEY (reporter_id) REFERENCES users (id) ON DELETE CASCADE,
  CONSTRAINT fk_report_article  FOREIGN KEY (article_id)  REFERENCES articles (id) ON DELETE CASCADE,
  CONSTRAINT fk_report_comment  FOREIGN KEY (comment_id)  REFERENCES comments (id) ON DELETE CASCADE,
  CONSTRAINT fk_report_resolver FOREIGN KEY (resolved_by) REFERENCES users (id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
