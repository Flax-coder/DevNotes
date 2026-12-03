package io.github.flaxcoder.devnotes.repositories;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import io.github.flaxcoder.devnotes.models.Image;

public interface ImageRepository extends JpaRepository<Image, Long> {
    @Modifying
    @Query(value = "DELETE FROM images WHERE path = :path", nativeQuery = true)
    void deleteByPath(@Param("path") String path);
    List<Image> findByArticleId(Long articleId);
    @Query("""
    select i.path
    from Image i
    where i.article.id = :articleId
    order by i.id desc
    """)
    List<String> findPathsByArticleId(@Param("articleId") Long articleId);

    /** Cancellazione account: immagini (righe DB) degli articoli dell'utente. */
    @Modifying
    @Query("delete from Image i where i.article.id in (select a.id from Article a where a.user.id = :userId)")
    int deleteAllOnArticlesOf(@Param("userId") Long userId);
}
