package io.github.flaxcoder.devnotes.repositories;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import io.github.flaxcoder.devnotes.models.Report;

public interface ReportRepository extends JpaRepository<Report, Long> {

    boolean existsByReporterIdAndArticleId(Long reporterId, Long articleId);

    boolean existsByReporterIdAndCommentId(Long reporterId, Long commentId);

    /** Segnalazioni aperte, le più vecchie prima, con contenuti e autori già caricati. */
    @Query("""
            select r from Report r
              left join fetch r.article a left join fetch a.user
              left join fetch r.comment c left join fetch c.user left join fetch c.article
            where r.status = io.github.flaxcoder.devnotes.models.Report.Status.OPEN
            order by r.createdAt
            """)
    List<Report> findOpen();

    @Query("select r from Report r where r.status = io.github.flaxcoder.devnotes.models.Report.Status.OPEN and r.article.id = :id")
    List<Report> findOpenByArticle(@Param("id") Long articleId);

    @Query("select r from Report r where r.status = io.github.flaxcoder.devnotes.models.Report.Status.OPEN and r.comment.id = :id")
    List<Report> findOpenByComment(@Param("id") Long commentId);

    /** Tutte le segnalazioni di un commento (prima di eliminarlo). */
    List<Report> findByCommentId(Long commentId);
}
