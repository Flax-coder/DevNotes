package io.github.flaxcoder.devnotes.repositories;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import io.github.flaxcoder.devnotes.models.Image;

public interface ImageRepository extends JpaRepository<Image, Long> {
    List<Image> findByArticleId(Long articleId);
    @Query("""
    select i.path
    from Image i
    where i.article.id = :articleId
    order by i.id desc
    """)
    List<String> findPathsByArticleId(@Param("articleId") Long articleId);

    /** URL delle immagini di tutti gli articoli di un utente (per cancellarne i file). */
    @Query("select i.path from Image i where i.article.user.id = :userId")
    List<String> findPathsOnArticlesOf(@Param("userId") Long userId);

    /** URL di tutte le immagini ancora collegate a un articolo (pulizia dei file orfani). */
    @Query("select i.path from Image i")
    List<String> findAllPaths();

    /** Cancellazione account: immagini (righe DB) degli articoli dell'utente. */
    @Modifying
    @Query("delete from Image i where i.article.id in (select a.id from Article a where a.user.id = :userId)")
    int deleteAllOnArticlesOf(@Param("userId") Long userId);
}
