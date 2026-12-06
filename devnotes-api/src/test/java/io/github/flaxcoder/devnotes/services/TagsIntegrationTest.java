package io.github.flaxcoder.devnotes.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.security.Principal;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import io.github.flaxcoder.devnotes.dtos.api.ArticleApiDto;
import io.github.flaxcoder.devnotes.dtos.api.PageDto;
import io.github.flaxcoder.devnotes.dtos.api.TagUsageDto;
import io.github.flaxcoder.devnotes.models.Article;
import io.github.flaxcoder.devnotes.models.ArticleStatus;
import io.github.flaxcoder.devnotes.models.User;
import io.github.flaxcoder.devnotes.repositories.ArticleRepository;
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
    @Autowired ArticleRepository articleRepository;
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

    /** I conteggi in memoria di questo test spariscono con il rollback: non lasciarli agli altri test. */
    @AfterEach
    void forgetUsage() {
        tagService.forgetCachedUsage();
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
    void autocompleteDalPiuUsato() {
        create("uno", t + "-spring, " + t + "-spring-boot");
        create("due", t + "-spring-boot");

        tagService.forgetCachedUsage(); // i conteggi in memoria non vedono ancora le due note appena create
        List<String> suggested = tagService.suggest(t + "-spr", 8).stream().map(TagUsageDto::name).toList();
        // spring-boot (2 articoli) prima di spring (1 articolo)
        assertEquals(List.of(t + "-spring-boot", t + "-spring"), suggested);

        TagUsageDto top = tagService.suggest(t + "-spring-boot", 1).stream()
                .filter(p -> p.name().equals(t + "-spring-boot")).findFirst().orElseThrow();
        assertEquals(2, top.articlesCount());
    }

    @Test
    void paginaDelTagIDueModiDiLeggereDannoLeStessePagine() {
        create("primo", t + "-rust");
        create("secondo", t + "-rust");
        create("terzo", t + "-rust");
        create("senza tag", null);

        for (int page = 0; page < 3; page++) {
            var byTag = articleRepository.findPublishedByTag(t + "-rust", PageRequest.of(page, 2));
            var newestFirst = articleRepository.findPublishedByTagNewestFirst(t + "-rust", PageRequest.of(page, 2));
            assertEquals(byTag.getContent().stream().map(Article::getId).toList(),
                    newestFirst.getContent().stream().map(Article::getId).toList(), "pagina " + page);
            assertEquals(byTag.hasNext(), newestFirst.hasNext(), "pagina " + page);
        }
    }

    @Test
    void paginaDelTagTotaleDaiConteggiInMemoria() {
        tagService.popular(1); // conteggi in memoria fatti PRIMA delle note di questo test
        create("uno", t + "-zig");
        create("due", t + "-zig");

        // tag non ancora contato: niente totale, ma le note ci sono
        PageDto<ArticleApiDto> beforeCount = articleService.readByTagPage(t + "-zig", 0, 10);
        assertEquals(PageDto.NOT_COUNTED, beforeCount.totalElements());
        assertEquals(List.of("due", "uno"), beforeCount.items().stream().map(ArticleApiDto::getTitle).toList());

        tagService.forgetCachedUsage();
        PageDto<ArticleApiDto> counted = articleService.readByTagPage(t + "-zig", 0, 1);
        assertEquals(2, counted.totalElements());
        assertEquals(List.of("due"), counted.items().stream().map(ArticleApiDto::getTitle).toList());
        assertTrue(counted.hasNext());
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
