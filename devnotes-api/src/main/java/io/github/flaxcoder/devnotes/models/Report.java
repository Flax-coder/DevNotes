package io.github.flaxcoder.devnotes.models;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Segnalazione di una nota o di un commento (V12): esattamente uno tra article e comment. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "reports")
public class Report {

    public enum TargetType { ARTICLE, COMMENT }

    public enum Reason {
        SPAM("Spam o pubblicità"),
        OFFENSIVE("Offensivo o molesto"),
        PERSONAL_DATA("Dati personali di altre persone"),
        SECRET("Contiene password, chiavi o altri segreti"),
        MISLEADING("Informazioni sbagliate o pericolose"),
        OTHER("Altro");

        public final String label;

        Reason(String label) { this.label = label; }
    }

    public enum Status { OPEN, RESOLVED }

    /** Come è stata chiusa: ignorata, nota nascosta, commento eliminato. */
    public enum Resolution { DISMISSED, HIDDEN, DELETED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "reporter_id", nullable = false)
    private User reporter;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "article_id")
    private Article article;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "comment_id")
    private Comment comment;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Reason reason;

    @Column(length = 500)
    private String note;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Status status = Status.OPEN;

    @Enumerated(EnumType.STRING)
    @Column(length = 10)
    private Resolution resolution;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "resolved_by")
    private User resolvedBy;

    @Column(name = "resolved_at")
    private Instant resolvedAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
}
