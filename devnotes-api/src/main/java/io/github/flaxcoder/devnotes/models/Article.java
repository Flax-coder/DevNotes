package io.github.flaxcoder.devnotes.models;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.hibernate.annotations.CreationTimestamp;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.PrePersist;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Setter
@Getter
@NoArgsConstructor
@Entity
@Table(name = "articles")
public class Article {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    @NotEmpty
    @Size(max = 100)
    private String title;

    @Column(nullable = false, length = 100)
    @NotEmpty
    @Size(max = 100)
    private String subtitle;

    /** Testo dell'articolo (in futuro Markdown): MEDIUMTEXT, limite applicativo 50.000 caratteri. */
    @Column(nullable = false, columnDefinition = "MEDIUMTEXT")
    @NotEmpty
    @Size(max = 50_000)
    private String body;

    /** Giorno di pubblicazione: lo imposta il server alla creazione (vedi onCreate). */
    @Column(nullable = false)
    @NotNull
    private LocalDate publishDate;

    /** Momento esatto di creazione: serve per ordinare il feed. */
    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ArticleStatus status = ArticleStatus.PUBLISHED;

    @ManyToOne
    @JoinColumn(name = "user_id")
    @JsonIgnoreProperties({"articles"})
    private User user;

    /** Che cos'è la nota (Ho imparato, Bug risolto, ...). Nei form arriva come "noteType=BUG_FIX". */
    @Enumerated(EnumType.STRING)
    @Column(name = "note_type", nullable = false, length = 20)
    private NoteType noteType; // null nei form = "non indicato"; alla creazione diventa TIL (onCreate)

    @OneToMany(mappedBy = "article", cascade = CascadeType.ALL, orphanRemoval = true)
    @JsonIgnoreProperties("article")
    private List<Image> images = new ArrayList<>();

    @OneToMany(mappedBy = "article", cascade = CascadeType.ALL, orphanRemoval = true)
    @JsonIgnoreProperties({"article"})
    private List<Comment> comments = new ArrayList<>();

    // Le reazioni (ArticleReaction) non sono mappate qui: le cancella il database insieme
    // all'articolo (ON DELETE CASCADE, V7), senza caricarle tutte in memoria.

    /** Tag liberi (massimo Tags.MAX_PER_ARTICLE). Caricati a blocchi grazie a default_batch_fetch_size. */
    @ManyToMany
    @JoinTable(
        name = "article_tags",
        joinColumns = @JoinColumn(name = "article_id"),
        inverseJoinColumns = @JoinColumn(name = "tag_id")
    )
    @JsonIgnoreProperties("articles")
    private Set<Tag> tags = new LinkedHashSet<>();

    @PrePersist
    void onCreate() {
        if (publishDate == null) publishDate = LocalDate.now();
        if (status == null) status = ArticleStatus.PUBLISHED;
        if (noteType == null) noteType = NoteType.TIL;
    }

    /** Visibile a tutti? */
    public boolean isPublished() {
        return status == ArticleStatus.PUBLISHED;
    }

    public void addImage(Image img) {
    images.add(img);
    img.setArticle(this);
    }

    public void removeImage(Image img) {
    images.remove(img);
    img.setArticle(null);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Article)) return false;
        Article article = (Article) o;
        return id != null && id.equals(article.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}
