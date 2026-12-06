package io.github.flaxcoder.devnotes.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.security.Principal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import io.github.flaxcoder.devnotes.dtos.api.ArticleApiDto;
import io.github.flaxcoder.devnotes.dtos.api.PageDto;
import io.github.flaxcoder.devnotes.dtos.api.UserSummaryDto;
import io.github.flaxcoder.devnotes.models.Article;
import io.github.flaxcoder.devnotes.models.User;
import io.github.flaxcoder.devnotes.repositories.ArticleRepository;
import io.github.flaxcoder.devnotes.repositories.UserRepository;

/**
 * Ricerca di note (indici FULLTEXT) e di persone, sul database vero.
 * SENZA @Transactional: MySQL mostra alla ricerca FULLTEXT solo le righe già confermate (commit),
 * quindi le note di prova vengono salvate davvero e cancellate alla fine di ogni test.
 */
@SpringBootTest
class SearchIntegrationTest {

    @Autowired ArticleService articleService;
    @Autowired FollowService followService;
    @Autowired UserRepository userRepository;
    @Autowired ArticleRepository articleRepository;
    @Autowired PlatformTransactionManager txManager;

    private User author;
    private Principal principal;
    /** Parola unica (es. "zq3fa9c1"): nessun'altra nota del database la contiene. */
    private String w;

    @BeforeEach
    void setUp() {
        w = "zq" + UUID.randomUUID().toString().replace("-", "").substring(0, 6);

        User u = new User();
        u.setUsername("Persona " + w);
        u.setHandle("persona_" + w);
        u.setEmail(w + "@test.devnotes");
        u.setPassword("x");
        u.setEmailVerifiedAt(Instant.now());
        author = userRepository.save(u);
        principal = new UsernamePasswordAuthenticationToken(author.getEmail(), null, List.of());
    }

    @AfterEach
    void cleanUp() {
        new TransactionTemplate(txManager).executeWithoutResult(s -> {
            articleRepository.deleteAllByAuthor(author.getId());
            userRepository.deleteById(author.getId());
        });
    }

    private void create(String title, String body) {
        Article a = new Article();
        a.setTitle(title);
        a.setSubtitle("sottotitolo");
        a.setBody(body);
        articleService.create(a, principal, null, null);
    }

    private List<String> titles(PageDto<ArticleApiDto> page) {
        return page.items().stream().map(ArticleApiDto::getTitle).toList();
    }

    @Test
    void primaLePiuPertinenti() {
        create("altro titolo", "la parola " + w + " compare una volta sola");
        create("tutta su " + w, w + " qui, " + w + " là e ancora " + w);

        assertEquals(List.of("tutta su " + w, "altro titolo"), titles(articleService.searchPage(w, 0, 10)));
    }

    @Test
    void aPagineSenzaConteggioESenzaDoppioni() {
        create(w + " uno", "testo");
        create(w + " due", "testo");
        create(w + " tre", "testo");

        PageDto<ArticleApiDto> first = articleService.searchPage(w, 0, 2);
        assertEquals(2, first.items().size());
        assertEquals(PageDto.NOT_COUNTED, first.totalElements());
        assertTrue(first.hasNext());

        PageDto<ArticleApiDto> second = articleService.searchPage(w, 1, 2);
        assertEquals(1, second.items().size());
        assertFalse(second.hasNext());

        List<String> all = new ArrayList<>(titles(first));
        all.addAll(titles(second));
        assertEquals(Set.of(w + " uno", w + " due", w + " tre"), Set.copyOf(all));
        assertEquals(3, all.size(), "nessuna nota su due pagine");
    }

    @Test
    void inizioDiParolaTutteLeParoleEOperatoriIgnorati() {
        create("Appunti su " + w + " e Spring", "testo");
        create("Solo " + w, "testo");

        assertEquals(2, articleService.searchPage(w.substring(0, 5), 0, 10).items().size(), "inizio di parola");
        assertEquals(List.of("Appunti su " + w + " e Spring"),
                titles(articleService.searchPage(w + " spring", 0, 10)), "tutte le parole");
        // "-" e "*" scritti da chi cerca non diventano operatori di MySQL
        assertEquals(2, articleService.searchPage("-" + w + "*", 0, 10).items().size());
        // parole troppo corte o testo vuoto: nessun risultato (e nessun errore)
        assertTrue(articleService.searchPage("e su", 0, 10).items().isEmpty());
        assertTrue(articleService.searchPage("   ", 0, 10).items().isEmpty());
    }

    @Test
    void primaLeParoleInterePoiLInizioDiParola() {
        create("parola intera " + w, "testo");
        create("parola più lunga " + w + "extra", "testo");

        // la parola intera esiste: solo la nota che la contiene
        assertEquals(List.of("parola intera " + w), titles(articleService.searchPage(w, 0, 10)));
        // nessuna parola intera "w + ext": si passa all'inizio di parola
        assertEquals(List.of("parola più lunga " + w + "extra"), titles(articleService.searchPage(w + "ext", 0, 10)));
        // oltre l'ultima pagina resta vuoto (non riparte con l'inizio di parola)
        assertTrue(articleService.searchPage(w, 1, 10).items().isEmpty());
    }

    @Test
    void laQueryPerMySqlContieneSoloLettereECifre() {
        assertEquals("+spring +boot +jwt", ArticleService.toBooleanQuery("Spring Boot, JWT!", false));
        assertEquals("+spring* +boot* +jwt*", ArticleService.toBooleanQuery("Spring Boot, JWT!", true));
        assertEquals("+perché*", ArticleService.toBooleanQuery("perché \"(a)\" ~<>@", true));
        assertEquals("", ArticleService.toBooleanQuery("a b", true));
    }

    @Test
    void personePerHandleNomeOParolaDelNome() {
        List<String> byHandle = followService.searchPeople("@persona_" + w, 5).stream().map(UserSummaryDto::handle).toList();
        assertEquals(List.of("persona_" + w), byHandle);

        List<String> byWordOfName = followService.searchPeople(w, 5).stream().map(UserSummaryDto::handle).toList();
        assertEquals(List.of("persona_" + w), byWordOfName);

        // "_" vale come carattere, non come jolly di LIKE: "person__" + w troverebbe "persona_" + w
        assertTrue(followService.searchPeople("person__" + w, 5).isEmpty());
        assertTrue(followService.searchPeople("p", 5).isEmpty(), "almeno 2 caratteri");
    }
}
