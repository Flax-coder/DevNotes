package it.aulab.chronicles.controllers.api;

import java.security.Principal;
import java.util.List;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import it.aulab.chronicles.dtos.api.ArticleApiDto;
import it.aulab.chronicles.models.Article;
import it.aulab.chronicles.services.ArticleService;

@CrossOrigin(origins = "http://localhost:4200")
@RestController
@RequestMapping("/api/articles")
public class ArticleRestController {

    private final ArticleService articleService;

    public ArticleRestController(ArticleService articleService) {
        this.articleService = articleService;
    }

    @GetMapping("/{id:\\d+}")
    public ArticleApiDto show(@PathVariable Long id, Principal principal) {
        return articleService.readApi(id, principal);
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ArticleApiDto store(
            @ModelAttribute Article article,
            Principal principal,
            @RequestParam(name = "file", required = false) MultipartFile[] file
    ) {
        return articleService.create(article, principal, file);
    }

    @GetMapping
    public List<ArticleApiDto> list(@RequestParam(name = "search", required = false) String search) {
        if (search != null && !search.trim().isEmpty()) {
            return articleService.searchApi(search);
        }
        return articleService.readAllApi();
    }

    @GetMapping("/mine")
    public List<ArticleApiDto> mine(Principal principal) {
        return articleService.readMineApi(principal);
    }

    @GetMapping("/mine/{id:\\d+}")
    public ArticleApiDto mineOne(@PathVariable Long id, Principal principal) {
        return articleService.readMineOneApi(id, principal);
    }

    @PutMapping(value="/mine/{id:\\d+}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ArticleApiDto updateMine(
        @PathVariable Long id,
        @ModelAttribute Article article,
        Principal principal,
        @RequestParam(name="file", required=false) MultipartFile file
    ) {
        return articleService.updateMine(id, article, principal, file);
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable Long id, Principal principal) {
        articleService.deleteMine(id, principal);
    }
    
    @GetMapping("/search")
    public List<ArticleApiDto> searchApi(@RequestParam("q") String q) {
        return articleService.searchApi(q);
    }
}

