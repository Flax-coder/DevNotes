-- Ricerca con un indice FULLTEXT su titolo, sottotitolo e testo, al posto di LIKE '%parola%'
-- (che leggeva ogni nota del sito: con 200.000 note, secondi per ogni ricerca).
-- Parole di almeno 3 lettere (innodb_ft_min_token_size, valore predefinito di MySQL).
ALTER TABLE articles ADD FULLTEXT INDEX ft_articles_text (title, subtitle, body);
