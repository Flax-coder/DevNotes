package io.github.flaxcoder.devnotes.dtos.api;

import java.time.LocalDate;
import java.util.List;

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
    private String categoryName;
    /** Tag liberi dell'articolo, in ordine alfabetico (es. ["java", "spring-boot"]). */
    private List<String> tags;
    private String imageUrl;
    private List<ImageApiDto> images;
    private Long imagesCount;

    private int likesCount;
    private int commentsCount;
    private boolean likedByCurrentUser;

    public Long getImagesCount() { return imagesCount; }
    public void setImagesCount(Long imagesCount) { this.imagesCount = imagesCount; }
}

