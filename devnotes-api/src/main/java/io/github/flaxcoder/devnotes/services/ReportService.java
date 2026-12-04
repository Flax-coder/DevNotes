package io.github.flaxcoder.devnotes.services;

import java.time.Clock;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import io.github.flaxcoder.devnotes.dtos.api.CreateReportRequest;
import io.github.flaxcoder.devnotes.dtos.api.ReportGroupDto;
import io.github.flaxcoder.devnotes.dtos.api.ResolveReportRequest;
import io.github.flaxcoder.devnotes.models.Article;
import io.github.flaxcoder.devnotes.models.ArticleStatus;
import io.github.flaxcoder.devnotes.models.Comment;
import io.github.flaxcoder.devnotes.models.Report;
import io.github.flaxcoder.devnotes.models.Report.Reason;
import io.github.flaxcoder.devnotes.models.Report.Resolution;
import io.github.flaxcoder.devnotes.models.Report.TargetType;
import io.github.flaxcoder.devnotes.models.User;
import io.github.flaxcoder.devnotes.repositories.ArticleRepository;
import io.github.flaxcoder.devnotes.repositories.CommentRepository;
import io.github.flaxcoder.devnotes.repositories.ReportRepository;

/**
 * Segnalazioni: chi legge segnala una nota o un commento, moderatori e admin decidono
 * (ignorare, nascondere la nota, eliminare il commento).
 *
 * - Si segnala solo ciò che è visibile e non è proprio; una volta per contenuto.
 * - Ai moderatori non si mostra chi ha segnalato: solo quante segnalazioni e i motivi.
 */
@Service
public class ReportService {

    private static final int EXCERPT_LENGTH = 160;

    private final ReportRepository reportRepository;
    private final ArticleRepository articleRepository;
    private final CommentRepository commentRepository;
    private final Clock clock;

    public ReportService(ReportRepository reportRepository,
                         ArticleRepository articleRepository,
                         CommentRepository commentRepository,
                         Clock clock) {
        this.reportRepository = reportRepository;
        this.articleRepository = articleRepository;
        this.commentRepository = commentRepository;
        this.clock = clock;
    }

    /** Registra la segnalazione. Restituisce false se l'utente aveva già segnalato quel contenuto. */
    @Transactional
    public boolean report(User reporter, CreateReportRequest req) {
        String note = req.note() == null || req.note().isBlank() ? null : req.note().trim();
        if (req.reason() == Reason.OTHER && note == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Spiega brevemente il motivo della segnalazione");
        }

        Report r = new Report();
        r.setReporter(reporter);
        r.setReason(req.reason());
        r.setNote(note);
        r.setCreatedAt(clock.instant());

        if (req.type() == TargetType.ARTICLE) {
            Article a = visibleArticle(req.targetId());
            requireNotOwn(a.getUser(), reporter);
            if (reportRepository.existsByReporterIdAndArticleId(reporter.getId(), a.getId())) return false;
            r.setArticle(a);
        } else {
            Comment c = commentRepository.findById(req.targetId())
                    .filter(found -> found.getArticle() != null && found.getArticle().getStatus() == ArticleStatus.PUBLISHED)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Commento non trovato"));
            requireNotOwn(c.getUser(), reporter);
            if (reportRepository.existsByReporterIdAndCommentId(reporter.getId(), c.getId())) return false;
            r.setComment(c);
        }

        reportRepository.save(r);
        return true;
    }

    /** Contenuti con segnalazioni aperte: prima quelli segnalati da più persone, poi i più vecchi. */
    @Transactional(readOnly = true)
    public List<ReportGroupDto> openGroups() {
        Map<String, List<Report>> groups = new LinkedHashMap<>();
        for (Report r : reportRepository.findOpen()) {
            String key = r.getArticle() != null ? "A" + r.getArticle().getId() : "C" + r.getComment().getId();
            groups.computeIfAbsent(key, k -> new ArrayList<>()).add(r);
        }
        return groups.values().stream()
                .map(ReportService::toGroup)
                .sorted(Comparator.comparingInt(ReportGroupDto::count).reversed()
                        .thenComparing(ReportGroupDto::firstReportedAt))
                .toList();
    }

    /** Decisione del moderatore su un contenuto: vale per tutte le sue segnalazioni aperte. */
    @Transactional
    public void resolve(User moderator, ResolveReportRequest req) {
        switch (req.action()) {
            case DISMISS -> close(openReports(req.type(), req.targetId()), moderator, Resolution.DISMISSED);
            case HIDE -> {
                if (req.type() != TargetType.ARTICLE) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Si possono nascondere solo le note");
                }
                Article a = articleRepository.findById(req.targetId())
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Nota non trovata"));
                a.setStatus(ArticleStatus.HIDDEN);
                articleRepository.save(a);
                close(openReports(req.type(), req.targetId()), moderator, Resolution.HIDDEN);
            }
            case DELETE -> {
                if (req.type() != TargetType.COMMENT) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Si possono eliminare solo i commenti");
                }
                Comment c = commentRepository.findById(req.targetId())
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Commento non trovato"));
                // con il commento spariscono anche le sue segnalazioni: non resta niente di quel testo
                reportRepository.deleteAll(reportRepository.findByCommentId(c.getId()));
                commentRepository.delete(c);
            }
        }
    }

    // -----------------------------------------------------------------

    private Article visibleArticle(Long id) {
        return articleRepository.findById(id)
                .filter(a -> a.getStatus() == ArticleStatus.PUBLISHED)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Nota non trovata"));
    }

    private static void requireNotOwn(User author, User reporter) {
        if (author != null && author.getId().equals(reporter.getId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Non puoi segnalare un tuo contenuto");
        }
    }

    private List<Report> openReports(TargetType type, Long id) {
        return type == TargetType.ARTICLE ? reportRepository.findOpenByArticle(id) : reportRepository.findOpenByComment(id);
    }

    private void close(List<Report> reports, User moderator, Resolution resolution) {
        for (Report r : reports) {
            r.setStatus(Report.Status.RESOLVED);
            r.setResolution(resolution);
            r.setResolvedBy(moderator);
            r.setResolvedAt(clock.instant());
        }
        reportRepository.saveAll(reports);
    }

    private static ReportGroupDto toGroup(List<Report> reports) {
        Report first = reports.get(0);
        Map<Reason, Long> byReason = new EnumMap<>(Reason.class);
        List<String> notes = new ArrayList<>();
        for (Report r : reports) {
            byReason.merge(r.getReason(), 1L, Long::sum);
            if (r.getNote() != null) notes.add(r.getNote());
        }
        List<ReportGroupDto.ReasonCount> reasons = byReason.entrySet().stream()
                .map(e -> new ReportGroupDto.ReasonCount(e.getKey().name(), e.getKey().label, e.getValue()))
                .toList();

        boolean isArticle = first.getArticle() != null;
        Article article = isArticle ? first.getArticle() : first.getComment().getArticle();
        User author = isArticle ? article.getUser() : first.getComment().getUser();
        String excerpt = isArticle ? null : excerpt(first.getComment().getBody());

        return new ReportGroupDto(
                isArticle ? TargetType.ARTICLE.name() : TargetType.COMMENT.name(),
                isArticle ? article.getId() : first.getComment().getId(),
                article.getId(),
                article.getTitle(),
                excerpt,
                author != null ? author.getUsername() : null,
                author != null ? author.getHandle() : null,
                reports.size(),
                reasons,
                notes,
                first.getCreatedAt(),
                reports.get(reports.size() - 1).getCreatedAt());
    }

    private static String excerpt(String body) {
        if (body == null) return "";
        String flat = body.replaceAll("\\s+", " ").trim();
        return flat.length() <= EXCERPT_LENGTH ? flat : flat.substring(0, EXCERPT_LENGTH - 1) + "…";
    }
}
