package it.aulab.chronicles.controllers.api;

import java.security.Principal;
import java.util.List;

import org.springframework.web.bind.annotation.*;

import it.aulab.chronicles.dtos.api.ArticleApiDto;
import it.aulab.chronicles.dtos.api.PageDto;
import it.aulab.chronicles.dtos.api.TagUsageDto;
import it.aulab.chronicles.services.ArticleService;
import it.aulab.chronicles.services.TagService;

/** Tag: tutto pubblico (sola lettura). I tag si creano scrivendoli negli articoli. */
@RestController
@RequestMapping("/api/tags")
public class TagRestController {

    private final TagService tagService;
    private final ArticleService articleService;

    public TagRestController(TagService tagService, ArticleService articleService) {
        this.tagService = tagService;
        this.articleService = articleService;
    }

    /** Tag più usati negli articoli pubblicati (riga "Tag popolari" in home). */
    @GetMapping("/popular")
    public List<TagUsageDto> popular(@RequestParam(defaultValue = "10") int limit) {
        return tagService.popular(limit);
    }

    /** Autocomplete del form: ?q=spr -> spring, spring-boot, ... */
    @GetMapping("/suggest")
    public List<TagUsageDto> suggest(@RequestParam("q") String q,
                                     @RequestParam(defaultValue = "8") int limit) {
        return tagService.suggest(q, limit);
    }

    /** Pagina /tag/{nome}: articoli pubblicati con quel tag, paginati. */
    @GetMapping("/{name}/articles")
    public PageDto<ArticleApiDto> articles(@PathVariable String name,
                                           @RequestParam(defaultValue = "0") int page,
                                           @RequestParam(defaultValue = "10") int size,
                                           Principal principal) {
        return articleService.readByTagPage(name, page, size, principal);
    }
}
