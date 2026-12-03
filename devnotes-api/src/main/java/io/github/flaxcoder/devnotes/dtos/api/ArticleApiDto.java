package io.github.flaxcoder.devnotes.dtos.api;

import java.time.LocalDate;
import java.util.List;

import io.github.flaxcoder.devnotes.models.NoteType;
import io.github.flaxcoder.devnotes.models.ReactionType;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Setter
@Getter
@NoArgsConstructor
public class ArticleApiDto {
    private Long id;
    private String title;
    private String subtitle;
    private String body;
    private LocalDate publishDate;
    /** PUBLISHED oppure HIDDEN (nascosto da un moderatore). */
    private String status;

    private String authorName;
    /** Handle dell'autore, per il link al profilo pubblico (/u/{handle}). */
    private String authorHandle;
    /** Foto profilo dell'autore (può mancare: il frontend mostra l'iniziale). */
    private String authorAvatarUrl;
    private NoteType noteType;
    /** Tag liberi dell'articolo, in ordine alfabetico (es. ["java", "spring-boot"]). */
    private List<String> tags;
    private String imageUrl;
    private List<ImageApiDto> images;
    private Long imagesCount;

    /** Reazioni ricevute in tutto (di ogni tipo). */
    private int reactionsCount;
    /** Fino a 3 tipi di reazione più usati, dal più frequente (per le card). */
    private List<ReactionType> topReactions = List.of();
    private int commentsCount;

    public Long getImagesCount() { return imagesCount; }
    public void setImagesCount(Long imagesCount) { this.imagesCount = imagesCount; }
}

