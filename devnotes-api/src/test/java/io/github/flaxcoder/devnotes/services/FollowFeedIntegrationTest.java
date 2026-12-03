package io.github.flaxcoder.devnotes.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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

import io.github.flaxcoder.devnotes.dtos.api.ArticleApiDto;
import io.github.flaxcoder.devnotes.models.Article;
import io.github.flaxcoder.devnotes.models.ArticleStatus;
import io.github.flaxcoder.devnotes.models.Category;
import io.github.flaxcoder.devnotes.models.User;
import io.github.flaxcoder.devnotes.repositories.ArticleRepository;
import io.github.flaxcoder.devnotes.repositories.CategoryRepository;
import io.github.flaxcoder.devnotes.repositories.UserRepository;
import jakarta.persistence.EntityManager;

/**
 * Feed e follow sul database vero (MySQL), con le query JPQL reali.
 * @Transactional: alla fine di ogni test tutto viene annullato (rollback), il database resta com'era.
 */
@SpringBootTest
@Transactional
class FollowFeedIntegrationTest {

    @Autowired FollowService followService;
    @Autowired ArticleService articleService;
    @Autowired UserRepository userRepository;
    @Autowired ArticleRepository articleRepository;
    @Autowired CategoryRepository categoryRepository;
    @Autowired EntityManager em;

    private User anna;   // chi segue
    private User bruno;  // seguito da anna
    private User carla;  // non seguita da nessuno
    private Category category;

    @BeforeEach
    void setUp() {
        String tag = UUID.randomUUID().toString().substring(0, 8);
        anna = userRepository.save(user("anna_" + tag));
        bruno = userRepository.save(user("bruno_" + tag));
        carla = userRepository.save(user("carla_" + tag));

        category = new Category();
        category.setName("test_" + tag);
        category = categoryRepository.save(category);
    }

    private static User user(String handle) {
        User u = new User();
        u.setUsername(handle);
        u.setHandle(handle);
        u.setEmail(handle + "@test.devnotes");
        u.setPassword("x");
        return u;
    }

    private Article article(User author, String title, ArticleStatus status) {
        Article a = new Article();
        a.setTitle(title);
        a.setSubtitle("sottotitolo");
        a.setBody("testo");
        a.setUser(author);
        a.setCategory(category);
        a.setStatus(status);
        return articleRepository.save(a);
    }

    private Principal as(User u) {
        return new UsernamePasswordAuthenticationToken(u.getEmail(), null, List.of());
    }

    private List<String> feedTitles(User u) {
        em.flush();
        em.clear();
        return articleService.readFeedPage(u, 0, 50).items().stream().map(ArticleApiDto::getTitle).toList();
    }

    @Test
    void ilFeedMostraIMieiArticoliEQuelliDiChiSeguo() {
        article(anna, "di anna", ArticleStatus.PUBLISHED);
        article(bruno, "di bruno", ArticleStatus.PUBLISHED);
        article(bruno, "di bruno nascosto", ArticleStatus.HIDDEN);
        article(carla, "di carla", ArticleStatus.PUBLISHED);

        followService.follow(bruno.getHandle(), as(anna));

        List<String> titles = feedTitles(anna);

        assertTrue(titles.contains("di anna"), "i miei articoli");
        assertTrue(titles.contains("di bruno"), "articoli di chi seguo");
        assertFalse(titles.contains("di bruno nascosto"), "mai gli articoli nascosti");
        assertFalse(titles.contains("di carla"), "non chi non seguo");
    }

    @Test
    void smettendoDiSeguireSparisconoDalFeed() {
        article(bruno, "di bruno", ArticleStatus.PUBLISHED);

        followService.follow(bruno.getHandle(), as(anna));
        assertTrue(feedTitles(anna).contains("di bruno"));

        followService.unfollow(bruno.getHandle(), as(anna));
        assertFalse(feedTitles(anna).contains("di bruno"));
    }

    @Test
    void listeFollowerESeguiti() {
        followService.follow(bruno.getHandle(), as(anna));
        followService.follow(bruno.getHandle(), as(carla));
        em.flush();

        var followersOfBruno = followService.followers(bruno.getHandle(), 0, 20);
        var followedByAnna = followService.following(anna.getHandle(), 0, 20);

        assertEquals(2, followersOfBruno.totalElements());
        assertEquals(List.of(bruno.getHandle()),
                followedByAnna.items().stream().map(s -> s.handle()).toList());
    }

    @Test
    void iSuggerimentiEscludonoMeEChiSeguoGia() {
        article(bruno, "di bruno", ArticleStatus.PUBLISHED);
        article(carla, "di carla", ArticleStatus.PUBLISHED);
        followService.follow(bruno.getHandle(), as(anna));
        em.flush();

        List<String> suggested = followService.suggestions(as(anna), 10).stream().map(s -> s.handle()).toList();

        assertFalse(suggested.contains(anna.getHandle()), "non me stessa");
        assertFalse(suggested.contains(bruno.getHandle()), "non chi seguo già");
        // carla ha 1 articolo: compare se rientra tra i 10 autori più attivi del database
    }
}
