-- =====================================================================
-- V8 - Il "tipo di nota" sostituisce le categorie.
-- Le categorie dicevano l'argomento (che ora dicono i tag); il tipo dice che cos'è la nota:
-- TIL (Ho imparato), BUG_FIX (Bug risolto), GUIDE (Guida), PROJECT (Progetto), REFLECTION (Riflessione).
-- Niente va perso: le categorie-argomento diventano tag degli articoli,
-- "Tutorial" e "Career" diventano i tipi Guida e Riflessione.
-- =====================================================================

-- 1) Tipo di nota: di base "Ho imparato".
ALTER TABLE articles
  ADD COLUMN note_type VARCHAR(20) NOT NULL DEFAULT 'TIL' AFTER status;

UPDATE articles a
  JOIN categories c ON c.id = a.category_id
   SET a.note_type = CASE c.name
                       WHEN 'Tutorial' THEN 'GUIDE'
                       WHEN 'Career'   THEN 'REFLECTION'
                       ELSE 'TIL'
                     END;

-- 2) Le altre categorie diventano tag, con il formato dei tag:
--    minuscole, cifre e trattini, massimo 30 caratteri (es. "Web Development" -> "web-development").
CREATE TEMPORARY TABLE category_tags AS
SELECT c.id AS category_id,
       TRIM(BOTH '-' FROM LEFT(TRIM(BOTH '-' FROM REGEXP_REPLACE(LOWER(c.name), '[^a-z0-9]+', '-')), 30)) AS tag_name
  FROM categories c
 WHERE c.name NOT IN ('Tutorial', 'Career');

DELETE FROM category_tags WHERE tag_name = '';

INSERT IGNORE INTO tags (name)
SELECT DISTINCT tag_name FROM category_tags;

-- Solo agli articoli che hanno ancora posto (massimo 5 tag ciascuno).
INSERT IGNORE INTO article_tags (article_id, tag_id)
SELECT a.id, t.id
  FROM articles a
  JOIN category_tags ct ON ct.category_id = a.category_id
  JOIN tags t           ON t.name = ct.tag_name
 WHERE (SELECT COUNT(*) FROM article_tags x WHERE x.article_id = a.id) < 5;

DROP TEMPORARY TABLE category_tags;

-- 3) Via le categorie.
ALTER TABLE articles
  DROP FOREIGN KEY fk_articles_category,
  DROP COLUMN category_id;

DROP TABLE categories;

-- Profilo: "quante note di ogni tipo" per autore.
CREATE INDEX idx_articles_user_type ON articles (user_id, note_type);
