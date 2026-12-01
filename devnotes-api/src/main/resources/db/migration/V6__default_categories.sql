-- Categorie di base: ogni articolo deve averne una (articles.category_id NOT NULL),
-- quindi senza queste su un database nuovo non si potrebbe pubblicare nulla.
-- INSERT IGNORE: sui database che le hanno già (stesso nome, colonna UNIQUE) non cambia niente.
INSERT IGNORE INTO `categories` (`name`) VALUES
  ('Tech'),
  ('Web Development'),
  ('AI'),
  ('Career'),
  ('Programming'),
  ('Tutorial');
