-- =====================================================================
-- V7 - Reazioni agli articoli (❤️ 🔥 🤯 🙌 💡) al posto del semplice "mi piace".
-- Ogni utente può dare più reazioni diverse allo stesso articolo, ognuna una volta.
-- I like esistenti diventano reazioni HEART, poi la vecchia tabella sparisce.
-- =====================================================================

CREATE TABLE article_reactions (
  id         BIGINT      NOT NULL AUTO_INCREMENT,
  article_id BIGINT      NOT NULL,
  user_id    BIGINT      NOT NULL,
  type       VARCHAR(20) NOT NULL,                           -- ReactionType: HEART, FIRE, ...
  created_at TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_article_reactions_user_article_type (user_id, article_id, type),  -- niente doppioni
  KEY idx_article_reactions_article_type (article_id, type),                       -- conteggi per articolo
  -- Eliminando un articolo o un utente spariscono anche le sue reazioni.
  CONSTRAINT fk_article_reactions_article FOREIGN KEY (article_id) REFERENCES articles (id) ON DELETE CASCADE,
  CONSTRAINT fk_article_reactions_user    FOREIGN KEY (user_id)    REFERENCES users (id)    ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- post_likes.created_at era solo una data: diventa la mezzanotte di quel giorno.
INSERT INTO article_reactions (article_id, user_id, type, created_at)
SELECT article_id, user_id, 'HEART', created_at
  FROM post_likes
 WHERE article_id IS NOT NULL AND user_id IS NOT NULL;

DROP TABLE post_likes;
