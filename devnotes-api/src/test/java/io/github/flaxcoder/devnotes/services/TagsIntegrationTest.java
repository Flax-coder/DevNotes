package io.github.flaxcoder.devnotes.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.security.Principal;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import io.github.flaxcoder.devnotes.dtos.api.ArticleApiDto;
import io.github.flaxcoder.devnotes.dtos.api.PageDto;
import io.github.flaxcoder.devnotes.dtos.api.TagUsageDto;
import io.github.flaxcoder.devnotes.models.Article;
import io.github.flaxcoder.devnotes.models.ArticleStatus;
import io.github.flaxcoder.devnotes.models.User;
import io.github.flaxcoder.devnotes.repositories.TagRepository;
import io.github.flaxcoder.devnotes.repositories.UserRepository;
import jakarta.persistence.EntityManager;

/**
 * Tag sul database vero (MySQL), con le query reali.
 * @Transactional: alla fine di ogni test tutto viene annullato (rollback).
 */
@SpringBootTest
@Transactional
class TagsIntegrationTest {

    @Autowired ArticleService articleService;
    @Autowired TagService tagService;
    @Autowired UserRepository userRepository;
    @Autowired TagRepository tagRepository;
    @Autowired EntityManager em;

    private User author;
    private Principal principal;
    /** Prefisso unico per non scontrarsi con tag già presenti nel database. */
    private String t;

    @BeforeEach
    void setUp() {
        t = "zz" + UUID.randomUUID().toString().substring(0, 6);

        User u = new User();
        u.setUsername("Autore " + t);
        u.setHandle("autore_" + t);
        u.setEmail(t + "@test.devnotes");
        u.setPassword("x");
        author = userRepository.save(u);
        principal = new UsernamePasswordAuthenticationToken(author.getEmail(), null, List.of());
    }

    private ArticleApiDto create(String title, String tagNames) {
        Article a = new Article();
        a.setTitle(title);
        a.setSubtitle("sottotitolo");
        a.setBody("testo");
        ArticleApiDto dto = articleService.create(a, principal, null, tagNames);
        em.flush();
        em.clear();
        return dto;
    }

    private List<String> titlesWithTag(String tag) {
        return articleService.readByTagPage(tag, 0, 50).items().stream().map(ArticleApiDto::getTitle).toList();
    }

    @Test
    void creazioneConTagNormalizzatiETrovabiliDallaPaginaDelTag() {
        ArticleApiDto dto = create("con tag", t + "-Java, " + t + " Spring Boot");

        assertEquals(List.of(t + "-java", t + "-spring-boot"), dto.getTags());
        assertEquals(List.of("con tag"), titlesWithTag(t + "-java"));
        assertEquals(List.of("con tag"), titlesWithTag(t.toUpperCase() + " Spring Boot")); // anche non normalizzato
    }

    @Test
    void unTagEsistenteVieneRiusatoNonDuplicato() {
        create("primo", t + "-java");
        create("secondo", t + "-java");

        assertTrue(tagRepository.findByName(t + "-java").isPresent());
        assertEquals(1, tagRepository.findByNameIn(List.of(t + "-java")).size());
        assertEquals(2, titlesWithTag(t + "-java").size());
    }

    @Test
    void gliArticoliNascostiNonCompaionoNellaPaginaDelTag() {
        ArticleApiDto dto = create("nascosto", t + "-java");
        articleService.setStatus(dto.getId(), ArticleStatus.HIDDEN);
        em.flush();

        assertTrue(titlesWithTag(t + "-java").isEmpty());
    }

    @Test
    void piuDiCinqueTagRifiutati() {
        assertThrows(ResponseStatusException.class,
                () -> create("troppi", "a1, b2, c3, d4, e5, f6"));
    }

    @Test
    void autocompleteEPopolari() {
        create("uno", t + "-spring, " + t + "-spring-boot");
        create("due", t + "-spring-boot");

        List<String> suggested = tagService.suggest(t + "-spr", 8).stream().map(TagUsageDto::name).toList();
        // spring-boot (2 articoli) prima di spring (1 articolo)
        assertEquals(List.of(t + "-spring-boot", t + "-spring"), suggested);

        TagUsageDto top = tagService.popular(20).stream()
                .filter(p -> p.name().equals(t + "-spring-boot")).findFirst().orElseThrow();
        assertEquals(2, top.articlesCount());
    }

    @Test
    void laRicercaTrovaAncheITag() {
        create("articolo cercato", t + "-kotlin");

        List<String> found = articleService.searchPage(t + "-kotlin", 0, 10).items().stream().map(ArticleApiDto::getTitle).toList();
        assertEquals(List.of("articolo cercato"), found);
    }

    @Test
    void laRicercaEAPagineEQuellaVuotaNonRestituisceNiente() {
        create(t + " uno", null);
        create(t + " due", null);
        create(t + " tre", null);

        PageDto<ArticleApiDto> first = articleService.searchPage(t, 0, 2);
        assertEquals(List.of(t + " tre", t + " due"), first.items().stream().map(ArticleApiDto::getTitle).toList());
        assertEquals(3, first.totalElements());
        assertTrue(first.hasNext());

        PageDto<ArticleApiDto> second = articleService.searchPage(t, 1, 2);
        assertEquals(List.of(t + " uno"), second.items().stream().map(ArticleApiDto::getTitle).toList());
        assertFalse(second.hasNext());

        assertTrue(articleService.searchPage("   ", 0, 10).items().isEmpty());
    }

    @Test
    void modificaSostituisceOTogliIITag() {
        ArticleApiDto dto = create("da modificare", t + "-java");

        Article changes = new Article();
        changes.setTitle("da modificare");
        changes.setSubtitle("sottotitolo");
        changes.setBody("testo");

        assertEquals(List.of(t + "-go"),
                articleService.updateMine(dto.getId(), changes, principal, t + "-go").getTags());
        assertEquals(List.of(t + "-go"),
                articleService.updateMine(dto.getId(), changes, principal, null).getTags(), "null = invariati");
        assertTrue(articleService.updateMine(dto.getId(), changes, principal, "").getTags().isEmpty());
        assertFalse(titlesWithTag(t + "-go").contains("da modificare"));
    }
}
