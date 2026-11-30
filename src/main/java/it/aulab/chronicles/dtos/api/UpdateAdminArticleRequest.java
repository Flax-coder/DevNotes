package it.aulab.chronicles.dtos.api;

import java.time.LocalDate;

import it.aulab.chronicles.models.ArticleStatus;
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

    private Long categoryId;     
    private LocalDate publishDate;
    /** PUBLISHED / HIDDEN; null = non modificare. */
    private ArticleStatus status;
}
