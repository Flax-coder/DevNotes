package io.github.flaxcoder.devnotes.repositories;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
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
  /** Profilo pubblico: note di un autore, una pagina alla volta (indice user_id, status, created_at). */
  Slice<Article> findByUserIdAndStatusOrderByCreatedAtDescIdDesc(Long userId, ArticleStatus status, Pageable pageable);

  /** Profilo pubblico filtrato per tipo di nota. */
  Slice<Article> findByUserIdAndStatusAndNoteTypeOrderByCreatedAtDescIdDesc(Long userId, ArticleStatus status,
                                                                            NoteType noteType, Pageable pageable);

  long countByUserIdAndStatus(Long userId, ArticleStatus status);

  /** Profilo: note pubblicate di un autore per tipo, righe [NoteType, count]. */
  @Query("""
    select a.noteType, count(a) from Article a
    where a.user.id = :userId and a.status = io.github.flaxcoder.devnotes.models.ArticleStatus.PUBLISHED
    group by a.noteType
  """)
  List<Object[]> countPublishedByNoteType(@Param("userId") Long userId);

  Optional<Article> findByIdAndUser(Long id, User user);

  /**
   * Ricerca tra le note pubblicate con gli indici FULLTEXT (V13): titolo, sottotitolo e testo.
   * Ordine: solo la pertinenza calcolata da MySQL. Così MySQL prende le prime note già ordinate
   * dall'indice ("Ft_hints: sorted") invece di leggerle tutte: aggiungere la data come spareggio
   * o un peso extra per il titolo faceva passare "guida" (33.000 note) da 17 ms a 1 secondo.
   * booleanQuery è già nel formato di MySQL ("+spring +boot"), costruito da ArticleService
   * solo con lettere e cifre: chi cerca non può scrivere operatori. Niente conteggio totale (Slice).
   */
  @Query(nativeQuery = true, value = """
    SELECT a.* FROM articles a
    WHERE a.status = 'PUBLISHED'
      AND MATCH(a.title, a.subtitle, a.body) AGAINST (:q IN BOOLEAN MODE)
    ORDER BY MATCH(a.title, a.subtitle, a.body) AGAINST (:q IN BOOLEAN MODE) DESC
  """)
  Slice<Article> searchPublished(@Param("q") String booleanQuery, Pageable pageable);

  /** 1 se almeno una nota pubblicata corrisponde alla ricerca, 0 altrimenti (si ferma alla prima). */
  @Query(nativeQuery = true, value = """
    SELECT COUNT(*) FROM (
      SELECT 1 FROM articles a
      WHERE a.status = 'PUBLISHED'
        AND MATCH(a.title, a.subtitle, a.body) AGAINST (:q IN BOOLEAN MODE)
      LIMIT 1) found
  """)
  long countPublishedMatches(@Param("q") String booleanQuery);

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

  /**
   * Home: una pagina di articoli in un certo stato, dal più recente.
   * Slice e non Page: niente conteggio di tutte le note (con molte note costa sempre di più);
   * per sapere se c'è una pagina dopo, Spring chiede una nota in più.
   */
  Slice<Article> findByStatusOrderByCreatedAtDescIdDesc(ArticleStatus status, Pageable pageable);

  /** Home filtrata per tipo di nota (es. solo i bug risolti). */
  Slice<Article> findByStatusAndNoteTypeOrderByCreatedAtDescIdDesc(ArticleStatus status, NoteType noteType, Pageable pageable);

  /** Chi segue l'utente (gli id): serve al feed. */
  @Query("select f.followedId from Follow f where f.followerId = :userId")
  List<Long> findFollowedIds(@Param("userId") Long userId);

  /** Note di alcuni autori, dal più recente: usa l'indice (user_id, status, created_at). */
  Slice<Article> findByUserIdInAndStatusOrderByCreatedAtDescIdDesc(Collection<Long> userIds, ArticleStatus status,
                                                                   Pageable pageable);

  /**
   * Feed: articoli pubblicati dall'utente stesso e da chi segue, dal più recente.
   * Prima si prendono gli autori seguiti, poi solo le loro note: MySQL legge le note di quegli
   * autori dall'indice invece di scorrere tutte le note del sito controllando l'autore di ognuna
   * (con 200.000 note: da 21 secondi a pochi millisecondi). Niente conteggio totale (Slice).
   */
  default Slice<Article> findFeed(Long userId, Pageable pageable) {
    List<Long> authors = new ArrayList<>(findFollowedIds(userId));
    authors.add(userId);
    return findByUserIdInAndStatusOrderByCreatedAtDescIdDesc(authors, ArticleStatus.PUBLISHED, pageable);
  }

  /**
   * Pagina /tag/{nome}, per i tag poco diffusi: prende tutte le note del tag e le ordina per data.
   * Costa quanto il numero di note con quel tag. Niente conteggio (il totale viene da TagService).
   */
  @Query("""
      SELECT a FROM Article a JOIN a.tags t
      WHERE t.name = :tagName
        AND a.status = io.github.flaxcoder.devnotes.models.ArticleStatus.PUBLISHED
      ORDER BY a.createdAt DESC, a.id DESC
      """)
  Slice<Article> findPublishedByTag(@Param("tagName") String tagName, Pageable pageable);

  /**
   * Pagina /tag/{nome}, per i tag molto diffusi: scorre le note pubblicate dalla più recente
   * (indice status, created_at) e si ferma appena ne ha trovate abbastanza con quel tag.
   * Con "ai" su 21.000 delle 200.000 note: 25 ms invece di quasi un secondo.
   * Per un tag raro sarebbe lentissimo (scorrerebbe quasi tutto il sito): sceglie ArticleService.
   */
  @Query(nativeQuery = true, value = """
      SELECT a.* FROM articles a FORCE INDEX (idx_articles_status_created)
      WHERE a.status = 'PUBLISHED'
        AND EXISTS (SELECT 1 FROM article_tags x JOIN tags t ON t.id = x.tag_id
                    WHERE x.article_id = a.id AND t.name = :tagName)
      ORDER BY a.created_at DESC, a.id DESC
      """)
  Slice<Article> findPublishedByTagNewestFirst(@Param("tagName") String tagName, Pageable pageable);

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


  