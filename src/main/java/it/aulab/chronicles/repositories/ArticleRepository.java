package it.aulab.chronicles.repositories;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.ListCrudRepository;
import org.springframework.data.repository.query.Param;

import it.aulab.chronicles.models.Article;
import it.aulab.chronicles.models.ArticleStatus;
import it.aulab.chronicles.models.Category;
import it.aulab.chronicles.models.User;

public interface ArticleRepository extends ListCrudRepository<Article, Long> {
  
  long countByUserId(Long userId);

  List<Article> findByCategory(Category category);
  List<Article> findByUser(User user);

  /** Articoli in un certo stato, dal più recente (a parità di istante, id più alto prima). */
  List<Article> findByStatusOrderByCreatedAtDescIdDesc(ArticleStatus status);

  /** Profilo pubblico: articoli di un autore in un certo stato, dal più recente. */
  List<Article> findByUserIdAndStatusOrderByCreatedAtDescIdDesc(Long userId, ArticleStatus status);

  long countByUserIdAndStatus(Long userId, ArticleStatus status);

  Optional<Article> findByIdAndUser(Long id, User user);

  @Query("""
    SELECT a FROM Article a WHERE
      LOWER(a.title) LIKE LOWER(CONCAT('%', :searchTerm, '%')) OR
      LOWER(a.subtitle) LIKE LOWER(CONCAT('%', :searchTerm, '%')) OR
      LOWER(a.user.username) LIKE LOWER(CONCAT('%', :searchTerm, '%')) OR
      LOWER(a.category.name) LIKE LOWER(CONCAT('%', :searchTerm, '%'))
  """)
  List<Article> search(@Param("searchTerm") String searchTerm);

  interface ArticleAdminRow {
    Long getId();
    String getTitle();
    String getSubtitle();
    String getBody();
    LocalDate getPublishDate();
    ArticleStatus getStatus();

    String getAuthorName();
    String getCategoryName();
    String getImageUrl();
    Long getImagesCount();
  }

  @Query("""
  select
    a.id as id,
    a.title as title,
    a.status as status,
    u.username as authorName,
    c.name as categoryName,
    count(i) as imagesCount
  from Article a
  left join a.user u
  left join a.category c
  left join a.images i
  group by a.id, a.title, a.status, u.username, c.name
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
    c.name as categoryName
  from Article a
  left join a.user u
  left join a.category c
  where a.id = :id
  """)
  Optional<ArticleAdminRow> findAdminRowById(@Param("id") Long id);

  @Query("""
      SELECT a FROM Article a
      WHERE a.status = it.aulab.chronicles.models.ArticleStatus.PUBLISHED
      ORDER BY a.createdAt DESC, a.id DESC
  """)
  List<Article> findAllForFeed();

  /** Cancellazione account: elimina tutti gli articoli dell'utente (immagini, like e commenti vanno tolti prima). */
  @Modifying
  @Query("delete from Article a where a.user.id = :userId")
  int deleteAllByAuthor(@Param("userId") Long userId);
}


  