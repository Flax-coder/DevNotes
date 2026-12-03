package io.github.flaxcoder.devnotes.dtos.api;

import java.time.LocalDate;

import io.github.flaxcoder.devnotes.models.ArticleStatus;
import io.github.flaxcoder.devnotes.models.NoteType;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Setter
@Getter
@NoArgsConstructor
public class UpdateAdminArticleRequest {
    private String title;
    private String subtitle;
    private String body;

    /** Tipo di nota; null = non modificare. */
    private NoteType noteType;
    private LocalDate publishDate;
    /** PUBLISHED / HIDDEN; null = non modificare. */
    private ArticleStatus status;
}
