package io.github.flaxcoder.devnotes.controllers.api;

import java.util.ArrayList;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import io.github.flaxcoder.devnotes.dtos.api.ArticleApiDto;
import io.github.flaxcoder.devnotes.dtos.api.UpdateAdminArticleRequest;
import io.github.flaxcoder.devnotes.models.Article;
import io.github.flaxcoder.devnotes.repositories.ArticleRepository;
import io.github.flaxcoder.devnotes.repositories.ImageRepository;
import io.github.flaxcoder.devnotes.services.StoredFiles;

@RestController
@RequestMapping("/api/admin/articles")
public class AdminArticlesRestController {

    private final ArticleRepository articleRepository;
    private final ImageRepository imageRepository;
    private final StoredFiles storedFiles;

    public AdminArticlesRestController(ArticleRepository articleRepository,
                                       ImageRepository imageRepository,
                                       StoredFiles storedFiles) {
        this.articleRepository = articleRepository;
        this.imageRepository = imageRepository;
        this.storedFiles = storedFiles;
    }

    @GetMapping
    public List<ArticleApiDto> getAll() {
        List<ArticleApiDto> out = new ArrayList<>();

        for (var r : articleRepository.findAllForAdmin()) {
            out.add(toDto(r));
        }

        return out;
    }

    @GetMapping("/{id}")
    public ArticleApiDto getOne(@PathVariable Long id) {
        var row = articleRepository.findAdminRowById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Articolo non trovato"));
        return toDto(row);
    }

    @PutMapping("/{id}")
    public ArticleApiDto update(@PathVariable Long id, @RequestBody UpdateAdminArticleRequest req) {

        Article a = articleRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Articolo non trovato"));

        if (req.getTitle() != null) a.setTitle(req.getTitle());
        if (req.getSubtitle() != null) a.setSubtitle(req.getSubtitle());
        if (req.getBody() != null) a.setBody(req.getBody());
        if (req.getStatus() != null) a.setStatus(req.getStatus());

        if (req.getNoteType() != null) a.setNoteType(req.getNoteType());

        articleRepository.save(a);

        var row = articleRepository.findAdminRowById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Articolo non trovato"));

        return toDto(row);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        if (!articleRepository.existsById(id)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Articolo non trovato");
        }
        List<String> files = imageRepository.findPathsByArticleId(id);
        articleRepository.deleteById(id);   // transazione propria: quando ritorna è già confermata
        storedFiles.deleteAfterCommit(files);
    }

    private ArticleApiDto toDto(Object r) {

        ArticleRepository.ArticleAdminRow row = (ArticleRepository.ArticleAdminRow) r;

        ArticleApiDto dto = new ArticleApiDto();
        dto.setId(row.getId());
        dto.setTitle(row.getTitle());
        dto.setSubtitle(row.getSubtitle());
        dto.setBody(row.getBody());
        dto.setPublishDate(row.getPublishDate());
        dto.setStatus(row.getStatus() != null ? row.getStatus().name() : null);

        dto.setAuthorName(row.getAuthorName());
        dto.setNoteType(row.getNoteType());
        dto.setImageUrl(row.getImageUrl());
        dto.setImagesCount(row.getImagesCount());

        return dto;
    }
}