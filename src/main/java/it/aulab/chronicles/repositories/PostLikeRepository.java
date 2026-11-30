package it.aulab.chronicles.repositories;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import it.aulab.chronicles.models.PostLike;

public interface PostLikeRepository extends JpaRepository<PostLike, Long> {

    long countByArticleUserId(Long userId);

    Optional<PostLike> findByUserIdAndArticleId(Long userId, Long articleId);

    long countByArticleId(Long articleId);

    boolean existsByUserEmailIgnoreCaseAndArticleId(String email, Long articleId);

    /** Cancellazione account: like messi dall'utente + like ricevuti dai suoi articoli. */
    @Modifying
    @Query("""
        delete from PostLike l
        where l.user.id = :userId
           or l.article.id in (select a.id from Article a where a.user.id = :userId)
    """)
    int deleteAllInvolvingUser(@Param("userId") Long userId);

}
