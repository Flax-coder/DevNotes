package io.github.flaxcoder.devnotes.repositories;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import io.github.flaxcoder.devnotes.models.Comment;

public interface CommentRepository extends JpaRepository<Comment, Long> {

    // createdAt è solo una data: a parità di giorno ordiniamo per id (il più recente prima).
    List<Comment> findByArticleIdOrderByCreatedAtDescIdDesc(Long articleId);

    long countByArticleUserId(Long userId);

    /** Commenti per articolo, per una pagina di articoli in una sola query: righe [articleId, count]. */
    @Query("select c.article.id, count(c) from Comment c where c.article.id in :articleIds group by c.article.id")
    List<Object[]> countByArticleIds(@Param("articleIds") Collection<Long> articleIds);

    /** Cancellazione account: commenti scritti dall'utente + commenti sui suoi articoli. */
    @Modifying
    @Query("""
        delete from Comment c
        where c.user.id = :userId
           or c.article.id in (select a.id from Article a where a.user.id = :userId)
    """)
    int deleteAllInvolvingUser(@Param("userId") Long userId);

}
