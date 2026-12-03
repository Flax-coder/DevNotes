package io.github.flaxcoder.devnotes.models;

import java.time.LocalDateTime;

import org.hibernate.annotations.CreationTimestamp;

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
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Una reazione di un utente a un articolo. Lo stesso utente può dare più reazioni diverse
 * allo stesso articolo, ognuna una volta sola (vincolo unico in V7).
 * Le righe spariscono con l'articolo o con l'utente (ON DELETE CASCADE nel database).
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(
    name = "article_reactions",
    uniqueConstraints = @UniqueConstraint(columnNames = {"user_id", "article_id", "type"})
)
public class ArticleReaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "article_id", nullable = false)
    private Article article;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ReactionType type;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public ArticleReaction(Article article, User user, ReactionType type) {
        this.article = article;
        this.user = user;
        this.type = type;
    }
}
