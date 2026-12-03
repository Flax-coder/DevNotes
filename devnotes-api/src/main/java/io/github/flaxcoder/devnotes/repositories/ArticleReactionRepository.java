package io.github.flaxcoder.devnotes.repositories;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import io.github.flaxcoder.devnotes.models.ArticleReaction;
import io.github.flaxcoder.devnotes.models.ReactionType;

public interface ArticleReactionRepository extends JpaRepository<ArticleReaction, Long> {

    /** Reazioni ricevute da tutti gli articoli di un autore (profilo). */
    long countByArticleUserId(Long userId);

    boolean existsByUserIdAndArticleIdAndType(Long userId, Long articleId, ReactionType type);

    @Transactional
    @Modifying
    @Query("delete from ArticleReaction r where r.user.id = :userId and r.article.id = :articleId and r.type = :type")
    int deleteOne(@Param("userId") Long userId, @Param("articleId") Long articleId, @Param("type") ReactionType type);

    /** Conteggi di un articolo: righe [ReactionType, count]. */
    @Query("select r.type, count(r) from ArticleReaction r where r.article.id = :articleId group by r.type")
    List<Object[]> countByType(@Param("articleId") Long articleId);

    /** Reazioni che l'utente ha dato a questo articolo. */
    @Query("select r.type from ArticleReaction r where r.user.id = :userId and r.article.id = :articleId")
    List<ReactionType> findTypesByUser(@Param("userId") Long userId, @Param("articleId") Long articleId);

    /** Conteggi per una pagina di articoli in una sola query: righe [articleId, ReactionType, count]. */
    @Query("""
        select r.article.id, r.type, count(r) from ArticleReaction r
        where r.article.id in :articleIds
        group by r.article.id, r.type
    """)
    List<Object[]> countByArticleIdsAndType(@Param("articleIds") Collection<Long> articleIds);

    /** Cancellazione account: reazioni date dall'utente + quelle ricevute dai suoi articoli. */
    @Modifying
    @Query("""
        delete from ArticleReaction r
        where r.user.id = :userId
           or r.article.id in (select a.id from Article a where a.user.id = :userId)
    """)
    int deleteAllInvolvingUser(@Param("userId") Long userId);
}
