package io.github.flaxcoder.devnotes.controllers.api;

import java.util.List;

import org.springframework.web.bind.annotation.*;

import io.github.flaxcoder.devnotes.dtos.api.ArticleApiDto;
import io.github.flaxcoder.devnotes.models.ArticleStatus;
import io.github.flaxcoder.devnotes.services.ArticleService;

/**
 * Moderazione a posteriori (MODERATOR e ADMIN, vedi SecurityConfig):
 * gli articoli escono subito, il moderatore può nasconderli e ripristinarli.
 */
@RestController
@RequestMapping("/api/moderation/articles")
public class ModerationRestController {

    private final ArticleService articleService;

    public ModerationRestController(ArticleService articleService) {
        this.articleService = articleService;
    }

    /** Elenco per stato: ?status=PUBLISHED (default) oppure ?status=HIDDEN. */
    @GetMapping
    public List<ArticleApiDto> list(@RequestParam(defaultValue = "PUBLISHED") ArticleStatus status) {
        return articleService.readByStatusApi(status);
    }

    @PatchMapping("/{id}/hide")
    public ArticleApiDto hide(@PathVariable Long id) {
        return articleService.setStatus(id, ArticleStatus.HIDDEN);
    }

    @PatchMapping("/{id}/restore")
    public ArticleApiDto restore(@PathVariable Long id) {
        return articleService.setStatus(id, ArticleStatus.PUBLISHED);
    }
}
