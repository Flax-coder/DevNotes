package io.github.flaxcoder.devnotes.repositories;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import io.github.flaxcoder.devnotes.models.PostLike;

public interface PostLikeRepository extends JpaRepository<PostLike, Long> {

    long countByArticleUserId(Long userId);

    Optional<PostLike> findByUserIdAndArticleId(Long userId, Long articleId);

    long countByArticleId(Long articleId);

    boolean existsByUserEmailIgnoreCaseAndArticleId(String email, Long articleId);

    /** Like per articolo, per una pagina di articoli in una sola query: righe [articleId, count]. */
    @Query("select l.article.id, count(l) from PostLike l where l.article.id in :articleIds group by l.article.id")
    List<Object[]> countByArticleIds(@Param("articleIds") Collection<Long> articleIds);

    /** Tra questi articoli, quelli a cui l'utente ha messo like. */
    @Query("select l.article.id from PostLike l where l.user.id = :userId and l.article.id in :articleIds")
    List<Long> findLikedArticleIds(@Param("userId") Long userId, @Param("articleIds") Collection<Long> articleIds);

    /** Cancellazione account: like messi dall'utente + like ricevuti dai suoi articoli. */
    @Modifying
    @Query("""
        delete from PostLike l
        where l.user.id = :userId
           or l.article.id in (select a.id from Article a where a.user.id = :userId)
    """)
    int deleteAllInvolvingUser(@Param("userId") Long userId);

}
