package io.github.flaxcoder.devnotes.controllers.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import io.github.flaxcoder.devnotes.dtos.api.ArticleApiDto;
import io.github.flaxcoder.devnotes.models.Article;
import io.github.flaxcoder.devnotes.models.ArticleStatus;
import io.github.flaxcoder.devnotes.models.Category;
import io.github.flaxcoder.devnotes.models.ReactionType;
import io.github.flaxcoder.devnotes.models.User;
import io.github.flaxcoder.devnotes.repositories.ArticleReactionRepository;
import io.github.flaxcoder.devnotes.repositories.ArticleRepository;
import io.github.flaxcoder.devnotes.repositories.CategoryRepository;
import io.github.flaxcoder.devnotes.repositories.UserRepository;
import io.github.flaxcoder.devnotes.services.ArticleService;
import jakarta.persistence.EntityManager;

/**
 * Reazioni sul database vero, passando da sicurezza + controller: query, vincolo unico
 * e ON DELETE CASCADE della V7. @Transactional: a fine test tutto viene annullato.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ReactionsIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired UserRepository userRepository;
    @Autowired CategoryRepository categoryRepository;
    @Autowired ArticleRepository articleRepository;
    @Autowired ArticleReactionRepository reactionRepository;
    @Autowired ArticleService articleService;
    @Autowired EntityManager em;

    private User author;
    private User reader;
    private Long articleId;

    @BeforeEach
    void setUp() {
        String t = UUID.randomUUID().toString().substring(0, 8);
        author = newUser("autore_" + t);
        reader = newUser("lettore_" + t);

        Category c = new Category();
        c.setName("cat_" + t);
        c = categoryRepository.save(c);

        Article a = new Article();
        a.setTitle("articolo");
        a.setSubtitle("sottotitolo");
        a.setBody("testo");
        a.setUser(author);
        a.setCategory(c);
        a.setStatus(ArticleStatus.PUBLISHED);
        articleId = articleRepository.save(a).getId();
    }

    private User newUser(String handle) {
        User u = new User();
        u.setUsername(handle);
        u.setHandle(handle);
        u.setEmail(handle + "@test.devnotes");
        u.setPassword("x");
        return userRepository.save(u);
    }

    private static RequestPostProcessor as(User u) {
        return user(u.getEmail());
    }

    @Test
    void aggiungereDueVolteContaUnaSolaReazione() throws Exception {
        mvc.perform(put("/api/articles/{id}/reactions/FIRE", articleId).with(as(reader)))
                .andExpect(status().isOk());
        mvc.perform(put("/api/articles/{id}/reactions/FIRE", articleId).with(as(reader)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[1].type").value("FIRE"))
                .andExpect(jsonPath("$[1].count").value(1))
                .andExpect(jsonPath("$[1].reacted").value(true))
                .andExpect(jsonPath("$[0].reacted").value(false));
    }

    @Test
    void piuReazioniDiverseDelloStessoUtente() throws Exception {
        mvc.perform(put("/api/articles/{id}/reactions/HEART", articleId).with(as(reader)));
        mvc.perform(put("/api/articles/{id}/reactions/LIGHTBULB", articleId).with(as(reader)));
        mvc.perform(put("/api/articles/{id}/reactions/HEART", articleId).with(as(author)));

        // Il visitatore vede i conteggi ma nessun "reacted"
        mvc.perform(get("/api/articles/{id}/reactions", articleId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(5))
                .andExpect(jsonPath("$[0].count").value(2))
                .andExpect(jsonPath("$[4].count").value(1))
                .andExpect(jsonPath("$[0].reacted").value(false));
    }

    @Test
    void toglierePiuVolteNonDaErrore() throws Exception {
        mvc.perform(put("/api/articles/{id}/reactions/HEART", articleId).with(as(reader)));
        mvc.perform(delete("/api/articles/{id}/reactions/HEART", articleId).with(as(reader)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].count").value(0));
        mvc.perform(delete("/api/articles/{id}/reactions/HEART", articleId).with(as(reader)))
                .andExpect(status().isOk());
    }

    @Test
    void tipoSconosciuto400() throws Exception {
        mvc.perform(put("/api/articles/{id}/reactions/PIPPO", articleId).with(as(reader)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void articoloNascostoONonEsistente404() throws Exception {
        Article a = articleRepository.findById(articleId).orElseThrow();
        a.setStatus(ArticleStatus.HIDDEN);
        articleRepository.save(a);
        em.flush();

        mvc.perform(put("/api/articles/{id}/reactions/HEART", articleId).with(as(reader)))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/articles/{id}/reactions", articleId))
                .andExpect(status().isNotFound());
        mvc.perform(put("/api/articles/999999/reactions/HEART").with(as(reader)))
                .andExpect(status().isNotFound());
    }

    @Test
    void leCardMostranoTotaleETipiPiuUsati() throws Exception {
        mvc.perform(put("/api/articles/{id}/reactions/FIRE", articleId).with(as(reader)));
        mvc.perform(put("/api/articles/{id}/reactions/FIRE", articleId).with(as(author)));
        mvc.perform(put("/api/articles/{id}/reactions/HEART", articleId).with(as(reader)));

        ArticleApiDto card = articleService.readPublishedByAuthor(author.getId()).get(0);
        assertEquals(3, card.getReactionsCount());
        assertEquals(List.of(ReactionType.FIRE, ReactionType.HEART), card.getTopReactions());
    }

    @Test
    void eliminandoLArticoloSparisconoLeSueReazioni() throws Exception {
        mvc.perform(put("/api/articles/{id}/reactions/HEART", articleId).with(as(reader)));
        em.flush();
        em.clear();

        articleRepository.deleteById(articleId);
        em.flush();

        assertEquals(0, reactionRepository.countByType(articleId).size());
    }
}
