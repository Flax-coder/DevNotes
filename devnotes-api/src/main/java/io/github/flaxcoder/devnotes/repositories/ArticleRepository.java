package io.github.flaxcoder.devnotes.repositories;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.ListCrudRepository;
import org.springframework.data.repository.query.Param;

import io.github.flaxcoder.devnotes.models.Article;
import io.github.flaxcoder.devnotes.models.ArticleStatus;
import io.github.flaxcoder.devnotes.models.NoteType;
import io.github.flaxcoder.devnotes.models.User;

public interface ArticleRepository extends ListCrudRepository<Article, Long> {
  
  long countByUserId(Long userId);

  List<Article> findByUser(User user);

  /** Articoli in un certo stato, dal più recente (a parità di istante, id più alto prima). */
  List<Article> findByStatusOrderByCreatedAtDescIdDesc(ArticleStatus status);

  /** Profilo pubblico: articoli di un autore in un certo stato, dal più recente. */
  List<Article> findByUserIdAndStatusOrderByCreatedAtDescIdDesc(Long userId, ArticleStatus status);

  long countByUserIdAndStatus(Long userId, ArticleStatus status);

  /** Profilo: note pubblicate di un autore per tipo, righe [NoteType, count]. */
  @Query("""
    select a.noteType, count(a) from Article a
    where a.user.id = :userId and a.status = io.github.flaxcoder.devnotes.models.ArticleStatus.PUBLISHED
    group by a.noteType
  """)
  List<Object[]> countPublishedByNoteType(@Param("userId") Long userId);

  Optional<Article> findByIdAndUser(Long id, User user);

  /** Ricerca tra le note pubblicate (titolo, sottotitolo, autore, tag), le più recenti prima, a pagine. */
  @Query(value = """
    SELECT a FROM Article a
    WHERE a.status = io.github.flaxcoder.devnotes.models.ArticleStatus.PUBLISHED AND (
      LOWER(a.title) LIKE LOWER(CONCAT('%', :searchTerm, '%')) OR
      LOWER(a.subtitle) LIKE LOWER(CONCAT('%', :searchTerm, '%')) OR
      LOWER(a.user.username) LIKE LOWER(CONCAT('%', :searchTerm, '%')) OR
      EXISTS (SELECT t FROM a.tags t WHERE t.name LIKE LOWER(CONCAT('%', :searchTerm, '%'))))
    ORDER BY a.createdAt DESC, a.id DESC
  """, countQuery = """
    SELECT COUNT(a) FROM Article a
    WHERE a.status = io.github.flaxcoder.devnotes.models.ArticleStatus.PUBLISHED AND (
      LOWER(a.title) LIKE LOWER(CONCAT('%', :searchTerm, '%')) OR
      LOWER(a.subtitle) LIKE LOWER(CONCAT('%', :searchTerm, '%')) OR
      LOWER(a.user.username) LIKE LOWER(CONCAT('%', :searchTerm, '%')) OR
      EXISTS (SELECT t FROM a.tags t WHERE t.name LIKE LOWER(CONCAT('%', :searchTerm, '%'))))
  """)
  Page<Article> searchPublished(@Param("searchTerm") String searchTerm, Pageable pageable);

  interface ArticleAdminRow {
    Long getId();
    String getTitle();
    String getSubtitle();
    String getBody();
    LocalDate getPublishDate();
    ArticleStatus getStatus();

    String getAuthorName();
    NoteType getNoteType();
    String getImageUrl();
    Long getImagesCount();
  }

  @Query("""
  select
    a.id as id,
    a.title as title,
    a.status as status,
    u.username as authorName,
    a.noteType as noteType,
    count(i) as imagesCount
  from Article a
  left join a.user u
  left join a.images i
  group by a.id, a.title, a.status, u.username, a.noteType
  order by a.id desc
  """)
  List<ArticleAdminRow> findAllForAdmin();

  @Query("""
  select
    a.id as id,
    a.title as title,
    a.subtitle as subtitle,
    a.body as body,
    a.publishDate as publishDate,
    a.status as status,
    u.username as authorName,
    a.noteType as noteType
  from Article a
  left join a.user u
  where a.id = :id
  """)
  Optional<ArticleAdminRow> findAdminRowById(@Param("id") Long id);

  /** Home: una pagina di articoli in un certo stato, dal più recente. */
  Page<Article> findByStatusOrderByCreatedAtDescIdDesc(ArticleStatus status, Pageable pageable);

  /** Home filtrata per tipo di nota (es. solo i bug risolti). */
  Page<Article> findByStatusAndNoteTypeOrderByCreatedAtDescIdDesc(ArticleStatus status, NoteType noteType, Pageable pageable);

  /** Feed: articoli pubblicati dall'utente stesso e da chi segue, dal più recente. */
  @Query(value = """
      SELECT a FROM Article a
      WHERE a.status = io.github.flaxcoder.devnotes.models.ArticleStatus.PUBLISHED
        AND (a.user.id = :userId
             OR a.user.id IN (SELECT f.followedId FROM Follow f WHERE f.followerId = :userId))
      ORDER BY a.createdAt DESC, a.id DESC
      """,
      countQuery = """
      SELECT count(a) FROM Article a
      WHERE a.status = io.github.flaxcoder.devnotes.models.ArticleStatus.PUBLISHED
        AND (a.user.id = :userId
             OR a.user.id IN (SELECT f.followedId FROM Follow f WHERE f.followerId = :userId))
      """)
  Page<Article> findFeed(@Param("userId") Long userId, Pageable pageable);

  /** Pagina /tag/{nome}: articoli pubblicati con quel tag, dal più recente. */
  @Query(value = """
      SELECT a FROM Article a JOIN a.tags t
      WHERE t.name = :tagName
        AND a.status = io.github.flaxcoder.devnotes.models.ArticleStatus.PUBLISHED
      ORDER BY a.createdAt DESC, a.id DESC
      """,
      countQuery = """
      SELECT count(a) FROM Article a JOIN a.tags t
      WHERE t.name = :tagName
        AND a.status = io.github.flaxcoder.devnotes.models.ArticleStatus.PUBLISHED
      """)
  Page<Article> findPublishedByTag(@Param("tagName") String tagName, Pageable pageable);

  /** Riga dei suggerimenti "Persone da seguire". */
  interface AuthorActivity {
    String getHandle();
    String getDisplayName();
    String getAvatarUrl();
    String getRoleTitle();
    Long getArticlesCount();
  }

  /**
   * Autori con più articoli pubblicati, escludendo un utente e chi quell'utente segue già.
   * Per i visitatori si passa un id inesistente (es. -1): non esclude nessuno.
   */
  @Query("""
      SELECT u.handle AS handle, u.username AS displayName, u.avatarUrl AS avatarUrl,
             u.roleTitle AS roleTitle, count(a) AS articlesCount
      FROM Article a JOIN a.user u
      WHERE a.status = io.github.flaxcoder.devnotes.models.ArticleStatus.PUBLISHED
        AND u.id <> :excludeUserId
        AND u.id NOT IN (SELECT f.followedId FROM Follow f WHERE f.followerId = :excludeUserId)
      GROUP BY u.id, u.handle, u.username, u.avatarUrl, u.roleTitle
      ORDER BY count(a) DESC, max(a.createdAt) DESC
      """)
  List<AuthorActivity> findMostActiveAuthors(@Param("excludeUserId") Long excludeUserId, Pageable pageable);

  /** Cancellazione account: elimina tutti gli articoli dell'utente (immagini, like e commenti vanno tolti prima). */
  @Modifying
  @Query("delete from Article a where a.user.id = :userId")
  int deleteAllByAuthor(@Param("userId") Long userId);
}


  