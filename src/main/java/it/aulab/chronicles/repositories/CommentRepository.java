package it.aulab.chronicles.repositories;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import it.aulab.chronicles.models.Comment;

public interface CommentRepository extends JpaRepository<Comment, Long> {

    // createdAt è solo una data: a parità di giorno ordiniamo per id (il più recente prima).
    List<Comment> findByArticleIdOrderByCreatedAtDescIdDesc(Long articleId);

    long countByArticleUserId(Long userId);

    /** Cancellazione account: commenti scritti dall'utente + commenti sui suoi articoli. */
    @Modifying
    @Query("""
        delete from Comment c
        where c.user.id = :userId
           or c.article.id in (select a.id from Article a where a.user.id = :userId)
    """)
    int deleteAllInvolvingUser(@Param("userId") Long userId);

}
