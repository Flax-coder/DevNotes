-- =====================================================================
-- V5 - Tag liberi sugli articoli (es. "spring-boot", "java"), massimo 5 per articolo.
-- La categoria resta: una sola per articolo, gestita dall'admin.
-- Regole del nome (vedi Tags.java): a-z 0-9 e "-", 1-30 caratteri.
-- =====================================================================

CREATE TABLE tags (
  id   BIGINT      NOT NULL AUTO_INCREMENT,
  name VARCHAR(30) NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_tags_name (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE article_tags (
  article_id BIGINT NOT NULL,
  tag_id     BIGINT NOT NULL,
  PRIMARY KEY (article_id, tag_id),
  KEY idx_article_tags_tag (tag_id),                 -- "articoli con il tag X"
  -- Eliminando un articolo (anche con una delete in blocco) spariscono i suoi collegamenti ai tag.
  CONSTRAINT fk_article_tags_article FOREIGN KEY (article_id) REFERENCES articles (id) ON DELETE CASCADE,
  CONSTRAINT fk_article_tags_tag     FOREIGN KEY (tag_id)     REFERENCES tags (id)     ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
