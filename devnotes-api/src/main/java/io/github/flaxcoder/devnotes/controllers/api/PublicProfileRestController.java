package io.github.flaxcoder.devnotes.controllers.api;

import java.security.Principal;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import io.github.flaxcoder.devnotes.dtos.api.ArticleApiDto;
import io.github.flaxcoder.devnotes.dtos.api.PageDto;
import io.github.flaxcoder.devnotes.dtos.api.PublicProfileDto;
import io.github.flaxcoder.devnotes.models.NoteType;
import io.github.flaxcoder.devnotes.services.PublicProfileService;

/**
 * Profili pubblici, leggibili anche senza login.
 * "/api/users/me" (profilo privato) è un'altra rotta: Spring preferisce sempre
 * il percorso letterale "me" al segnaposto {handle}, e "me" è comunque un handle riservato.
 */
@RestController
@RequestMapping("/api/users")
public class PublicProfileRestController {

    private final PublicProfileService publicProfileService;

    public PublicProfileRestController(PublicProfileService publicProfileService) {
        this.publicProfileService = publicProfileService;
    }

    @GetMapping("/{handle}")
    public PublicProfileDto profile(@PathVariable String handle, Principal principal) {
        return publicProfileService.getByHandle(handle, principal);
    }

    /** Note pubblicate dell'utente, a pagine; type (es. BUG_FIX) per vedere un solo tipo. */
    @GetMapping("/{handle}/articles")
    public PageDto<ArticleApiDto> articles(@PathVariable String handle,
                                           @RequestParam(required = false) NoteType type,
                                           @RequestParam(defaultValue = "0") int page,
                                           @RequestParam(defaultValue = "10") int size) {
        return publicProfileService.articles(handle, type, page, size);
    }
}
