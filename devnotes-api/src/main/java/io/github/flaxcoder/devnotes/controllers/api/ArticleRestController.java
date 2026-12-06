package io.github.flaxcoder.devnotes.controllers.api;

import io.github.flaxcoder.devnotes.services.ContentLimits;
import java.security.Principal;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import io.github.flaxcoder.devnotes.dtos.api.ArticleApiDto;
import io.github.flaxcoder.devnotes.dtos.api.PageDto;
import io.github.flaxcoder.devnotes.models.Article;
import io.github.flaxcoder.devnotes.models.NoteType;
import io.github.flaxcoder.devnotes.models.User;
import io.github.flaxcoder.devnotes.repositories.UserRepository;
import io.github.flaxcoder.devnotes.services.ArticleService;
import io.github.flaxcoder.devnotes.services.TagService;

@RestController
@RequestMapping("/api/articles")
public class ArticleRestController {

    private final ContentLimits contentLimits;
    private final ArticleService articleService;
    private final UserRepository userRepository;
    private final TagService tagService;

    public ArticleRestController(ArticleService articleService, UserRepository userRepository, ContentLimits contentLimits,
                                 TagService tagService) {
        this.contentLimits = contentLimits;
        this.articleService = articleService;
        this.userRepository = userRepository;
        this.tagService = tagService;
    }

    @GetMapping("/{id:\\d+}")
    public ArticleApiDto show(@PathVariable Long id, Principal principal) {
        return articleService.readApi(id, principal);
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ArticleApiDto store(
            @ModelAttribute Article article,
            Principal principal,
            @RequestParam(name = "file", required = false) MultipartFile[] file,
            // "tagNames" e non "tags": un parametro "tags" verrebbe legato a Article.tags (Set<Tag>)
            @RequestParam(name = "tagNames", required = false) String tagNames
    ) {
        contentLimits.check(principal, ContentLimits.Action.NOTE_CREATE);
        contentLimits.check(principal, ContentLimits.Action.IMAGE, countFiles(file));
        tagService.createMissing(tagNames);     // prima della transazione della nota (vedi TagService)
        return articleService.create(article, principal, file, tagNames);
    }

    /** Home: articoli pubblicati, paginati (?page=0&size=10), facoltativamente di un tipo (&type=BUG_FIX). La ricerca è su /search. */
    @GetMapping
    public PageDto<ArticleApiDto> list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) NoteType type
    ) {
        return articleService.readPublishedPage(page, size, type);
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
        // Assente = tag invariati; vuoto = nessun tag. Le immagini si gestiscono da /images.
        @RequestParam(name = "tagNames", required = false) String tagNames
    ) {
        contentLimits.check(principal, ContentLimits.Action.NOTE_EDIT);
        tagService.createMissing(tagNames);
        return articleService.updateMine(id, article, principal, tagNames);
    }

    private static int countFiles(MultipartFile[] files) {
        int n = 0;
        if (files != null) for (MultipartFile f : files) if (f != null && !f.isEmpty()) n++;
        return n;
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable Long id, Principal principal) {
        articleService.deleteMine(id, principal);
    }
    
    /** Ricerca tra titoli, autori e tag, a pagine (?q=java&page=0&size=10). */
    @GetMapping("/search")
    public PageDto<ArticleApiDto> search(
            @RequestParam(name = "q", defaultValue = "") String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        return articleService.searchPage(q, page, size);
    }

    /** Feed personale: i tuoi articoli e quelli di chi segui, paginati. */
    @GetMapping("/feed")
    public PageDto<ArticleApiDto> getFeed(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            Principal principal
    ) {
        User user = userRepository.findByEmail(principal.getName());

        if (user == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }

        return articleService.readFeedPage(user, page, size);
    }
}

