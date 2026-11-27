package it.aulab.chronicles.controllers.api;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import it.aulab.chronicles.dtos.api.ArticleApiDto;
import it.aulab.chronicles.services.ArticleService;

@RestController
@RequestMapping("/api/review/articles")
public class ReviewRestController {

    private final ArticleService articleService;

    public ReviewRestController(ArticleService articleService) {
        this.articleService = articleService;
    }

    @GetMapping("/pending")
    public List<ArticleApiDto> pending() {
        return articleService.readPendingApi();
    }

    @PatchMapping("/{id}/accept")
    public ResponseEntity<Void> accept(@PathVariable Long id) {
        articleService.setIsAccepted(true, id);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{id}/reject")
    public ResponseEntity<Void> reject(@PathVariable Long id) {
        articleService.setIsAccepted(false, id);
        return ResponseEntity.noContent().build();
    }
}
